<p align="center">
  <img src="docs/banner-tr.svg" alt="Dosyam — Android için reklamsız, internetsiz dosya yöneticisi" width="100%">
</p>

<p align="center">
  <a href="../../releases/latest"><img src="https://img.shields.io/github/v/release/tariktunaturkmen758/Dosyam?label=s%C3%BCr%C3%BCm&color=2F7BF6" alt="Son sürüm"></a>
  <img src="https://img.shields.io/badge/Android-11%2B-3DDC84?logo=android&logoColor=white" alt="Android 11+">
  <img src="https://img.shields.io/badge/reklam-yok-2FBF8F" alt="Reklam yok">
  <img src="https://img.shields.io/badge/internet%20izni-yok-2FBF8F" alt="İnternet izni yok">
  <img src="https://img.shields.io/badge/dil-8-F2B33D" alt="8 dil">
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin, Jetpack Compose">
  <a href="LICENSE"><img src="https://img.shields.io/badge/lisans-GPL%20v3-blue" alt="GPL v3"></a>
</p>

<p align="center">
  <a href="README.md">English</a> · <b>Türkçe</b>
</p>

**Dosyam**; dosya yöneticisi, medya oynatıcı, belge görüntüleyici, PDF araçları ve şifreli kasayı tek bir reklamsız
uygulamada toplar. **İnternet izni yoktur**: dosyaların, verilerin ve kullanım bilgin telefonundan dışarı çıkmaz.

> Xiaomi, Redmi ve POCO telefonlarda (HyperOS, MIUI) yerleşik dosya, galeri ve video uygulamalarına reklamsız bir
> alternatif olarak günlük kullanılarak geliştirildi; Android 11 ve üstü her telefonda çalışır.

<p align="center">
  <img src="docs/ekran/tr/ana-sayfa.png" width="31%" alt="Ana sayfa">
  <img src="docs/ekran/tr/kopyalar.png" width="31%" alt="Kopya dosyalar">
  <img src="docs/ekran/tr/benzer-cekimler.png" width="31%" alt="Benzer çekimler">
</p>
<p align="center">
  <img src="docs/ekran/tr/depolama.png" width="31%" alt="Depolama">
  <img src="docs/ekran/tr/pdf-araclari.png" width="31%" alt="PDF araçları">
  <img src="docs/ekran/tr/ayarlar.png" width="31%" alt="Ayarlar: simgeler ve vurgu renkleri">
</p>

## ✨ Öne çıkanlar

### 🧹 Başkalarının kaçırdığını bulan depolama temizliği
- **Kopya fotoğraf ve videolar** — WhatsApp'ın farklı ad ve boyutla yeniden sıkıştırdığı kopyalar bile.
  Videolar yalnız boyutla değil, süreleri ve içlerinden alınan karelerle eşleştirilir.
- **Benzer çekimler** — neredeyse aynı ard arda çekilmiş fotoğraflar gruplanır; en iyisini saklayıp gerisini boşaltırsın.
  Defter sayfaları ve belgeler bilerek dışarıda tutulur; farklı sayfalar tek grup sanılmaz.
- Büyük dosyalar, artık APK kurulum dosyaları, boş klasörler. Sildiğin her şey **30 gün çöp kutusunda** bekler.
- İlk tarama her fotoğrafı bir kez okur; sonuçlar saklandığı için **sonraki taramalar saniyeler sürer**.

### 🔐 Gizli kasa
- Dosyalar şifrelenir (AES-256-GCM, akış şifreleme, Google Tink); galeride ve başka uygulamalarda görünmez.
- PIN/parolayla ya da parmak izinle açılır. Uygulama kaldırılıp yeniden kurulsa da kasa kaybolmaz.

### 🎬 Yerleşik oynatıcı ve görüntüleyici
- Hareketlerle parlaklık/ses/sarma, altyazı, oynatma hızı, kaldığın yerden devam ve küçük pencere destekli video
  oynatıcı. Bazı yerleşik oynatıcıların sessiz çaldığı AC3/DTS sesli MKV filmleri çalar.
- Arka planda çalan müzik çalar, fotoğraf görüntüleyici ve düzenleyici (kırp, ışık/renk, filtre, çizim, yazı),
  video kırpma ve birleştirme.
- PDF, Word, Excel, PowerPoint, metin ve CSV uygulamanın içinde açılır.

### 📄 PDF araçları
- Resimden PDF'e, kamerayla kâğıdı PDF'e tarama (belge modu), PDF'den resme.
- Birleştir, böl, sayfaları sırala, döndür ve sil — kayıpsız, yazılar seçilebilir kalır, asıl dosyanın üzerine yazılmaz.

### 🎨 Senin zevkine göre

<p align="center">
  <img src="docs/simgeler.svg" alt="Altı simge rengi: Lacivert, Gün batımı, Orman, Gece, Açık, Amber" width="85%">
</p>

- **Altı uygulama simgesi** ve eşleşen vurgu renkleri; istersen duvar kâğıdının renkleri (Android 12+).
- Açık, koyu (tam siyah) ve sistem teması.
- Doluluğu gösteren ve tek dokunuşla temizlik açan **ana ekran widget'ı**, **hızlı ayarlar kutucuğu** ve simge
  kısayolları (simgeye uzun bas: temizlik, arama, çöp, kasa).

### 🌍 8 dil
English · Türkçe · Español · Português · Русский · हिन्दी · Bahasa Indonesia · 中文（简体）

Uygulama telefonunun dilini izler; **Ayarlar → Dil**'den (Android 13+'da telefonun uygulama dili ayarından da)
başka bir dil seçebilirsin. Tarih ve sayılar da seçilen dile göre yazılır.

## 📲 Kurulum

1. [Releases](../../releases/latest) sayfasından son `Dosyam-vX.Y.Z.apk` dosyasını indir.
2. Telefonda dosyaya dokun; istenirse "Bilinmeyen uygulamaları yükle" iznini ver.
3. Dosyam'ı aç → **İzin ver** → "Tüm dosyalara erişim" listesinde Dosyam'ı aç.

Güncellemeleri kendiliğinden almak için bu depoyu [Obtainium](https://github.com/ImranR98/Obtainium)'a ekleyebilirsin.

"Tüm dosyalara erişim" izni, bir dosya yöneticisinin klasörleri gezip kopyalayabilmesi için gerekir.
İnternet izni olmadığından bu erişim telefonun dışına çıkamaz.

## 🛡️ Gizlilik ve güvenlik

- İnternet izni yok. Reklam, analiz ya da çökme raporu kütüphanesi yok. Uygulama verisi bulut yedeğine girmez.
- Başka uygulamalardan gelen belgeler kilitli bir görüntüleyicide açılır: ağ yok, güvenilmeyen HTML'de JavaScript yok,
  dosya erişimi yok.
- Kasa: 1 MB dilimli AES-256-GCM; ana anahtar, parolandan türetilen anahtarla sarılır (PBKDF2-HMAC-SHA256,
  300.000 tur). Parolayı unutursan dosyalar geri getirilemez. Kasa dosyaları paylaşılan depolamada durduğu için onları
  kopyalayan biri parolayı bilgisayarda deneyebilir — **kısa bir PIN bulunabilir; önemli dosyalar için uzun bir parola seç.**
- Güvenlik açığı bulursan lütfen herkese açık bir issue yerine özel olarak bildir (GitHub → Security → Report a vulnerability).

## 🛠️ Derleme

Gereken: JDK 17+ (Android Studio'nunki olur) ve Android SDK.

```bash
./gradlew testDebugUnitTest   # birim testleri
./gradlew assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
```

İmzalı sürüm için kök klasöre `keystore.properties` koy (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`)
ve `./gradlew assembleRelease` çalıştır. Bu dosya ve anahtar asla depoya eklenmez.

Çeviriler [`tools/ceviri/`](tools/ceviri) altında `anahtar|metin` satırları olarak durur;
`python tools/ceviri_uret.py` bunları Android kaynaklarına çevirir, eksik anahtarları ve bozuk yer tutucuları yakalar.
Uygulama simgeleri ve README görselleri [`tools/simge_uret.py`](tools/simge_uret.py) ve
[`tools/gorsel_uret.py`](tools/gorsel_uret.py) ile üretilir.

## 📜 Lisans

[GNU GPL v3.0](LICENSE). Dosyam'ı kullanabilir, değiştirebilir ve dağıtabilirsin; değiştirilmiş bir sürüm dağıtırsan
kaynak kodunu da aynı lisansla açman gerekir.

Kullanılan kütüphaneler: AndroidX / Jetpack Compose, Media3 (Apache-2.0), Jellyfin media3-ffmpeg-decoder (GPL-3.0),
Coil, Telephoto, Google Tink, PdfBox-Android (Apache-2.0); belge görüntüleyicide gömülü JSZip, docx-preview,
SheetJS CE, pptx-preview (lisansları `app/src/main/assets/belge/LICENSES.txt`). Fotoğraf büyütmede LiteRT (Apache-2.0)
ve Xintao Wang'ın Real-ESRGAN realesr-general-x4v3 modeli TFLite'a çevrilerek kullanılır (BSD-3-Clause, `app/src/main/assets/LICENSE-Real-ESRGAN.txt`).

*Dosyam bağımsız bir projedir; Xiaomi ile bir ilgisi yoktur.*
