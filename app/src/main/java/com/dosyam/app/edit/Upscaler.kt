package com.dosyam.app.edit

import android.content.Context
import android.graphics.Bitmap
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.gpu.CompatibilityList
import org.tensorflow.lite.gpu.GpuDelegate
import java.io.Closeable
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

/** Modelin girdi karesi ve büyütme oranı (realesr-general-x4v3, 256 → 1024). */
const val UPSCALE_TILE = 256
const val UPSCALE_MODEL_SCALE = 4
/** Karolar arasında bağlam: kenarlarda dikiş izi kalmasın diye her yandan bu kadar fazla okunur, çıktıda atılır. */
const val UPSCALE_PAD = 8
/** Çıktı en fazla bu kadar piksel (16 MP): üstü bellekte taşar, zaten büyük fotoğrafı büyütmenin anlamı da yok. */
const val UPSCALE_MAX_OUTPUT = 16_000_000L

/** [w]x[h] bir fotoğraf için izin verilen büyütme oranları (2×, 4×). */
fun upscaleFactors(w: Int, h: Int): List<Int> = listOf(2, 4).filter { w.toLong() * h * it * it <= UPSCALE_MAX_OUTPUT }

/** Bir kenar boyunca karoların çekirdek başlangıçları: her karo [UPSCALE_TILE] - 2×[UPSCALE_PAD] piksel üretir. */
fun tileCores(length: Int): List<Int> = (0 until length step (UPSCALE_TILE - 2 * UPSCALE_PAD)).toList()

/**
 * Yapay zekâyla fotoğraf büyütme: Real-ESRGAN (realesr-general-x4v3, BSD-3, Xintao Wang) telefonda, internetsiz.
 * Fotoğraf örtüşen 256 px karolara bölünür; her karo 4× büyütülür; 2× istenirse her 2x2 blok ortalanır.
 * GPU varsa GPU, yoksa işlemci kullanılır.
 */
class Upscaler(context: Context) : Closeable {
    private val gpu: GpuDelegate?
    private val interpreter: Interpreter

    init {
        val model = context.assets.openFd(MODEL).use { fd ->
            FileInputStream(fd.fileDescriptor).channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
        }
        fun cpu() = Interpreter(model, Interpreter.Options().setNumThreads(Runtime.getRuntime().availableProcessors().coerceAtMost(8)))
        var g: GpuDelegate? = null
        interpreter = runCatching {
            val compat = CompatibilityList()
            check(compat.isDelegateSupportedOnThisDevice)
            // Yarım duyarlıklı (fp16) hesap: ağırlıklar zaten fp16, fark gözle görülmez, hız ~2 kat.
            // GPU programı ilk açılışta derlenir (~15 sn); önbelleğe yazılır, sonraki açılışlar hızlı.
            g = GpuDelegate(
                compat.bestOptionsForThisDevice
                    .setPrecisionLossAllowed(true)
                    .setInferencePreference(GpuDelegate.Options.INFERENCE_PREFERENCE_SUSTAINED_SPEED)
                    .setSerializationParams(context.codeCacheDir.absolutePath, MODEL_TOKEN),
            )
            Interpreter(model, Interpreter.Options().addDelegate(g))
        }.getOrElse {
            g?.close()
            g = null
            cpu()
        }
        gpu = g
    }

    val usesGpu: Boolean get() = gpu != null

    /** [src]'yi [factor] (2 ya da 4) kat büyütür; [cancelled] true dönerse durur ve null verir. */
    fun upscale(src: Bitmap, factor: Int, cancelled: () -> Boolean, onProgress: (Float) -> Unit): Bitmap? {
        require(factor == 2 || factor == 4)
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h).also { src.getPixels(it, 0, w, 0, 0, w, h) }
        val out = Bitmap.createBitmap(w * factor, h * factor, Bitmap.Config.ARGB_8888)
        val input = ByteBuffer.allocateDirect(UPSCALE_TILE * UPSCALE_TILE * 3 * 4).order(ByteOrder.nativeOrder())
        val outSide = UPSCALE_TILE * UPSCALE_MODEL_SCALE
        val output = ByteBuffer.allocateDirect(outSide * outSide * 3 * 4).order(ByteOrder.nativeOrder())
        val core = UPSCALE_TILE - 2 * UPSCALE_PAD
        val xs = tileCores(w)
        val ys = tileCores(h)
        val total = xs.size * ys.size
        var done = 0
        for (cy in ys) for (cx in xs) {
            if (cancelled()) { out.recycle(); return null }
            // Girdi: çekirdeğin çevresiyle; görüntü dışı kenar pikseli tekrarlanır.
            input.rewind()
            val fb = input.asFloatBuffer()
            for (ty in 0 until UPSCALE_TILE) {
                val sy = (cy - UPSCALE_PAD + ty).coerceIn(0, h - 1)
                for (tx in 0 until UPSCALE_TILE) {
                    val p = pixels[sy * w + (cx - UPSCALE_PAD + tx).coerceIn(0, w - 1)]
                    fb.put(((p shr 16) and 0xFF) / 255f).put(((p shr 8) and 0xFF) / 255f).put((p and 0xFF) / 255f)
                }
            }
            output.rewind()
            interpreter.run(input, output)
            val ob = output.also { it.rewind() }.asFloatBuffer()
            // Çekirdeğin çıktısı (görüntü içinde kalan kısmı) yerine yazılır.
            val cw = minOf(core, w - cx)
            val ch = minOf(core, h - cy)
            val step = UPSCALE_MODEL_SCALE / factor
            val rw = cw * factor
            val rh = ch * factor
            val row = IntArray(rw * rh)
            val off = UPSCALE_PAD * UPSCALE_MODEL_SCALE
            for (oy in 0 until rh) for (ox in 0 until rw) {
                var r = 0f; var g = 0f; var b = 0f
                for (dy in 0 until step) for (dx in 0 until step) {
                    val i = ((off + oy * step + dy) * outSide + off + ox * step + dx) * 3
                    r += ob.get(i); g += ob.get(i + 1); b += ob.get(i + 2)
                }
                val n = 255f / (step * step)
                row[oy * rw + ox] = (0xFF shl 24) or (channel(r * n) shl 16) or (channel(g * n) shl 8) or channel(b * n)
            }
            out.setPixels(row, 0, rw, cx * factor, cy * factor, rw, rh)
            done++
            onProgress(done.toFloat() / total)
        }
        return out
    }

    private fun channel(v: Float) = Math.round(v).coerceIn(0, 255)

    override fun close() {
        interpreter.close()
        gpu?.close()
    }

    private companion object {
        const val MODEL = "realesr_general_x4v3.tflite"
        /** Model değişirse bu da değişmeli (eski derlenmiş GPU programı kullanılmasın). */
        const val MODEL_TOKEN = "realesr_general_x4v3_256_fp16_v1"
    }
}
