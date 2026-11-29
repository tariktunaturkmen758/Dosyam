# Dosyam

[![Son sürüm](https://img.shields.io/github/v/release/tariktunaturkmen758/Dosyam?label=s%C3%BCr%C3%BCm)](../../releases/latest)
[![Android 11+](https://img.shields.io/badge/Android-11%2B-3DDC84?logo=android&logoColor=white)](#kurulum)
[![Reklamsız](https://img.shields.io/badge/reklam-yok-brightgreen)](#gizlilik-ve-güvenlik)
[![İnternet izni yok](https://img.shields.io/badge/internet%20izni-yok-brightgreen)](#gizlilik-ve-güvenlik)
[![Lisans: GPL v3](https://img.shields.io/badge/lisans-GPL%20v3-blue)](LICENSE)

**Reklamsız, internetsiz, Türkçe dosya yöneticisi — Android 11 ve üstü.**
**Ad-free, offline file manager for Android 11+.** [English ↓](#english)

Dosyam'ın **internet izni yok**: hiçbir dosyan, verin ya da kullanım bilgin telefondan çıkmaz.
Dosya yöneticisi, video ve müzik oynatıcı, belge görüntüleyici, fotoğraf/video düzenleyici,
PDF araçları ve şifreli bir kasa tek uygulamada.

**Xiaomi, Redmi ve POCO kullanıcıları için:** Telefonun yerleşik dosya, galeri ve video uygulamalarına
reklamsız bir alternatif. Redmi Note 13 Pro'da (Android 16) günlük kullanılarak geliştirildi. Uzun kopyalamaların
HyperOS/MIUI pil kısıtlamasına takılmaması için uygulama ilk uzun işlemde ayarın yerini gösterir; video oynatıcısı
bazı yerleşik oynatıcıların sessiz çaldığı MKV + AC3/DTS sesli filmleri çalar.

| Ana sayfa | PDF araçları | Gizli kasa |
|---|---|---|
| ![Ana sayfa](docs/ekran/ana-sayfa.png) | ![PDF araçları](docs/ekran/pdf-araclari.png) | ![Gizli kasa](docs/ekran/gizli-kasa.png) |

## Özellikler

**Dosyalar**
- Hızlı kopyalama/taşıma (ilerleme, kalan süre, iptal; aynı birimde anında taşıma), çakışmada Değiştir/Atla/İkisini de tut
- Çöp kutusu (30 gün), ZIP sıkıştırma/çıkarma (Türkçe adlı Windows ZIP'leri dahil), SD kart ve USB
- Türkçe karakterlere duyarlı arama, kategoriler, klasöre özel sıralama ve görünüm, sık kullanılanlar

**Depolama analizi**
- Tür dağılımı, büyük dosyalar, boş klasörler, APK'lar
- Kopya dosyalar (içerik karşılaştırmalı) ve WhatsApp'ın yeniden sıkıştırdığı aynı fotoğraflar

**Gizli kasa**
- PIN/parola (isteğe bağlı parmak izi) ile açılan, içi **şifreli** kasa: galeride ve başka uygulamalarda görünmez,
  bilgisayara bağlansan da açılamaz. Uygulama kaldırılsa da kasa kaybolmaz.

**PDF araçları**
- Resimden PDF'e, kamerayla PDF'e tarama (belge modu), PDF birleştir, böl, sayfaları yönet (sırala/döndür/sil), PDF'den resme
- Birleştirme/bölme kayıpsızdır; asıl dosyanın üzerine hiç yazılmaz

**Medya ve belgeler**
- Video oynatıcı: hareketlerle parlaklık/ses/sarma, altyazı, kaldığın yerden devam, AC3/DTS ses, resim içinde resim
- Müzik çalar (arka planda, bildirimden kontrol)
- PDF, Word, Excel, PowerPoint, metin ve CSV görüntüleme
- Fotoğraf düzenleme (kırp, döndür, ışık/renk, filtre, çizim ve yazı), video kırpma/birleştirme/müzik ekleme

## Kurulum

1. [Releases](../../releases) sayfasından son `Dosyam-vX.Y.apk` dosyasını indir.
2. Telefonda dosyaya dokun; "Bilinmeyen uygulamaları yükle" iznini ver.
3. Dosyam'ı aç → **İzin ver** → "Tüm dosyalara erişim" listesinde Dosyam'ı aç.

Güncellemeleri kendiliğinden takip etmek için [Obtainium](https://github.com/ImranR98/Obtainium)'a bu deponun adresini ekleyebilirsin.

Uygulama "Tüm dosyalara erişim" izni ister; bir dosya yöneticisinin klasörleri gezip kopyalayabilmesi için gerekli.
İnternet izni olmadığından bu erişim telefonun dışına çıkamaz.

## Gizlilik ve güvenlik

- İnternet izni yok; reklam, analiz ya da çökme raporu kütüphanesi yok.
- Kasa: AES-256-GCM (Google Tink, 1 MB dilimli akış şifreleme); anahtar parolandan PBKDF2-HMAC-SHA256 ile türetilir.
  Parolayı unutursan dosyalar geri getirilemez. Kısa bir PIN, telefonu ele geçiren ve uğraşan biri tarafından
  denenerek bulunabilir; uzun bir parola seç.
- Güvenlik açığı bulursan lütfen herkese açık bir issue yerine özel olarak bildir (GitHub → Security → Report a vulnerability).

## Derleme

Gereken: JDK 17+ (Android Studio'nunki olur), Android SDK.

```bash
./gradlew testDebugUnitTest   # birim testleri
./gradlew assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
```

İmzalı sürüm için kök klasöre `keystore.properties` koy (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`)
ve `./gradlew assembleRelease` çalıştır. Bu dosya ve anahtar asla depoya eklenmez.

## Lisans

[GNU GPL v3.0](LICENSE). Dosyam'ı kullanabilir, değiştirebilir ve dağıtabilirsin; dağıttığın sürümün kaynak kodunu
da aynı lisansla açman gerekir.

Kullanılan kütüphaneler: AndroidX / Jetpack Compose, Media3 (Apache-2.0), Jellyfin media3-ffmpeg-decoder (GPL-3.0),
Coil, Telephoto, Google Tink, PdfBox-Android (Apache-2.0); belge görüntüleyicide gömülü JSZip, docx-preview,
SheetJS CE, pptx-preview (lisansları `app/src/main/assets/belge/LICENSES.txt`).

---

## English

**Dosyam** ("my files" in Turkish) is an **ad-free, offline file manager** for Android 11+.
It has **no internet permission** — nothing ever leaves your phone. The interface is in Turkish.

**Great for Xiaomi / Redmi / POCO phones (HyperOS, MIUI):** an ad-free alternative to the built-in file manager,
gallery and video player. Developed and used daily on a Redmi Note 13 Pro (Android 16).

- **Files:** fast copy/move with progress and cancel, trash bin (30 days), ZIP, SD card and USB, Turkish-aware search
- **Storage cleaner:** large files, empty folders, APKs, duplicate files and re-compressed WhatsApp duplicate photos
- **Encrypted vault:** PIN/password (optional fingerprint); files are encrypted (AES-256-GCM, Google Tink) and hidden from the gallery
- **PDF tools:** images to PDF, scan to PDF with the camera, merge, split, reorder/rotate/delete pages, PDF to images — lossless, originals never overwritten
- **Media & documents:** video player with gestures, subtitles, resume and AC3/DTS audio; background music player;
  PDF, Word, Excel, PowerPoint viewer; photo and video editor

Download the APK from [Releases](../../releases/latest) or track updates with [Obtainium](https://github.com/ImranR98/Obtainium).
Licensed under [GPL v3](LICENSE).

*Dosyam is an independent project and is not affiliated with Xiaomi.*
