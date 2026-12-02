"""app/src/main/assets/realesr_general_x4v3.tflite dosyasını üretir.

Çalıştır (torch + tensorflow kurulu bir ortamda):
  curl -LO https://github.com/xinntao/Real-ESRGAN/releases/download/v0.2.5.0/realesr-general-x4v3.pth
  python tools/buyutme_modeli_uret.py realesr-general-x4v3.pth app/src/main/assets/realesr_general_x4v3.tflite

Real-ESRGAN realesr-general-x4v3 (SRVGGNetCompact, BSD-3) -> TFLite (256x256 giriş, 1024x1024 çıkış, float16 ağırlık).

PyTorch ağı yeniden kurulur, ağırlıklar Keras eşine aktarılır, iki ağın çıktısı rastgele girdide karşılaştırılır.
"""
import sys
import numpy as np
import torch
import torch.nn as tnn
import tensorflow as tf

TILE = 256
SCALE = 4


class SRVGGNetCompact(tnn.Module):
    def __init__(self, num_feat=64, num_conv=32, upscale=4):
        super().__init__()
        self.upscale = upscale
        self.body = tnn.ModuleList()
        self.body.append(tnn.Conv2d(3, num_feat, 3, 1, 1))
        self.body.append(tnn.PReLU(num_parameters=num_feat))
        for _ in range(num_conv):
            self.body.append(tnn.Conv2d(num_feat, num_feat, 3, 1, 1))
            self.body.append(tnn.PReLU(num_parameters=num_feat))
        self.body.append(tnn.Conv2d(num_feat, 3 * upscale * upscale, 3, 1, 1))
        self.upsampler = tnn.PixelShuffle(upscale)

    def forward(self, x):
        out = x
        for layer in self.body:
            out = layer(out)
        out = self.upsampler(out)
        return out + tnn.functional.interpolate(x, scale_factor=self.upscale, mode='nearest')


def main(pth, out_path):
    state = torch.load(pth, map_location='cpu', weights_only=True)
    state = state.get('params', state)
    net = SRVGGNetCompact()
    net.load_state_dict(state)
    net.eval()

    inp = tf.keras.Input((TILE, TILE, 3), batch_size=1)
    x = inp
    convs = [m for m in net.body if isinstance(m, tnn.Conv2d)]
    prelus = [m for m in net.body if isinstance(m, tnn.PReLU)]
    for i, conv in enumerate(convs):
        w = conv.weight.detach().numpy().transpose(2, 3, 1, 0)  # OIHW -> HWIO
        b = conv.bias.detach().numpy()
        if i == len(convs) - 1:
            # PixelShuffle kanal sırası c*r*r + i*r + j; depth_to_space sırası (i*r + j)*C + c.
            r = SCALE
            perm = [c * r * r + k for k in range(r * r) for c in range(3)]
            w = w[..., perm]
            b = b[perm]
        layer = tf.keras.layers.Conv2D(w.shape[3], 3, padding='same')
        x = layer(x)
        layer.set_weights([w, b])
        if i < len(prelus):
            pl = tf.keras.layers.PReLU(shared_axes=[1, 2])
            x = pl(x)
            pl.set_weights([prelus[i].weight.detach().numpy().reshape(1, 1, -1)])
    x = tf.keras.layers.Lambda(lambda t: tf.nn.depth_to_space(t, SCALE))(x)
    up = tf.keras.layers.UpSampling2D(SCALE, interpolation='nearest')(inp)
    out = tf.keras.layers.Add()([x, up])
    model = tf.keras.Model(inp, out)

    test = np.random.rand(1, TILE, TILE, 3).astype(np.float32)
    ref = net(torch.from_numpy(test.transpose(0, 3, 1, 2))).detach().numpy().transpose(0, 2, 3, 1)
    got = model(test).numpy()
    print('keras/torch en büyük fark:', float(np.abs(ref - got).max()))

    conv = tf.lite.TFLiteConverter.from_keras_model(model)
    conv.optimizations = [tf.lite.Optimize.DEFAULT]
    conv.target_spec.supported_types = [tf.float16]
    data = conv.convert()
    open(out_path, 'wb').write(data)
    print('tflite boyutu:', len(data))

    it = tf.lite.Interpreter(model_content=data)
    it.allocate_tensors()
    it.set_tensor(it.get_input_details()[0]['index'], test)
    it.invoke()
    lite = it.get_tensor(it.get_output_details()[0]['index'])
    print('tflite/torch en büyük fark:', float(np.abs(ref - lite).max()), 'ortalama:', float(np.abs(ref - lite).mean()))


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])
