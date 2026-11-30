"""Mağaza metinlerini fastlane/metadata/android/<dil>/ altına yazar ve Google Play sınırlarını denetler.

Çalıştır: python -X utf8 tools/magaza_uret.py   (depo kökünden)
Sınırlar: ad 30, kısa açıklama 80, uzun açıklama 4000 karakter.
"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "fastlane/metadata/android"

TEXTS = {
    "en-US": dict(
        title="Dosyam: File Manager",
        short="Ad-free file manager with duplicate finder, vault, PDF tools and player",
        full="""Dosyam is a simple, ad-free file manager. It has no internet permission, so your files never leave your phone.

STORAGE CLEANUP
• Find duplicate photos and videos, including copies WhatsApp re-compressed under different names
• Similar shots: spot burst photos that look almost the same and keep only the best one
• Large files, leftover APK install files and empty folders
• Deleted items wait in the trash for 30 days

PRIVATE VAULT
• Files you move to the vault are encrypted and hidden from the gallery and other apps
• Unlock with your PIN or fingerprint

BUILT-IN PLAYER AND VIEWER
• Video player with gestures, subtitles, playback speed and picture-in-picture
• Music player, photo viewer and editor (crop, filters, drawing, text)
• PDF, Word, Excel, PowerPoint and text files open inside the app

PDF TOOLS
• Images to PDF, scan paper to PDF, PDF to images
• Merge, split, reorder, rotate or delete pages; text stays selectable

MADE FOR YOUR PHONE
• Choose from six app icons and matching accent colors, or use your wallpaper colors
• Light, dark and pure black theme
• Home screen widget, Quick Settings tile and app shortcuts
• Available in English, Türkçe, Español, Português, Русский, हिन्दी, Bahasa Indonesia and 中文

Dosyam needs the "All files access" permission to show and manage your files. It never sends them anywhere.""",
    ),
    "tr-TR": dict(
        title="Dosyam: Dosya Yöneticisi",
        short="Reklamsız dosya yöneticisi: kopya bulucu, kasa, PDF araçları ve oynatıcı",
        full="""Dosyam sade ve reklamsız bir dosya yöneticisidir. İnternet izni yoktur; dosyaların telefonundan dışarı çıkmaz.

DEPOLAMA TEMİZLİĞİ
• Kopya fotoğraf ve videoları bul; WhatsApp'ın farklı adla yeniden sıkıştırdığı kopyalar da dahil
• Benzer çekimler: neredeyse aynı ard arda çekilmiş fotoğrafları gör, en iyisini sakla
• Büyük dosyalar, artık APK kurulum dosyaları ve boş klasörler
• Silinenler 30 gün boyunca çöp kutusunda bekler

GİZLİ KASA
• Kasaya taşıdığın dosyalar şifrelenir; galeride ve başka uygulamalarda görünmez
• PIN'in ya da parmak izinle açılır

YERLEŞİK OYNATICI VE GÖRÜNTÜLEYİCİ
• Hareketlerle kontrol, altyazı, oynatma hızı ve küçük pencere destekli video oynatıcı
• Müzik çalar, fotoğraf görüntüleyici ve düzenleyici (kırpma, filtre, çizim, yazı)
• PDF, Word, Excel, PowerPoint ve metin dosyaları uygulamanın içinde açılır

PDF ARAÇLARI
• Resimden PDF'e, kâğıdı PDF'e tara, PDF'den resme
• Birleştir, böl, sayfaları sırala, döndür ya da sil; yazılar seçilebilir kalır

TELEFONUNA GÖRE
• Altı uygulama simgesi ve eşleşen vurgu renkleri; istersen duvar kâğıdının renkleri
• Açık, koyu ve tam siyah tema
• Ana ekran widget'ı, hızlı ayarlar kutucuğu ve simge kısayolları
• Türkçe, English, Español, Português, Русский, हिन्दी, Bahasa Indonesia ve 中文

Dosyam'ın dosyalarını gösterip yönetebilmesi için "Tüm dosyalara erişim" izni gerekir. Dosyaların hiçbir yere gönderilmez.""",
    ),
    "es-ES": dict(
        title="Dosyam: Gestor de archivos",
        short="Gestor de archivos sin anuncios: duplicados, caja fuerte, PDF y reproductor",
        full="""Dosyam es un gestor de archivos sencillo y sin anuncios. No tiene permiso de internet, así que tus archivos nunca salen del teléfono.

LIMPIEZA DE ALMACENAMIENTO
• Encuentra fotos y vídeos duplicados, incluidas las copias que WhatsApp recomprime con otro nombre
• Fotos parecidas: detecta ráfagas casi iguales y conserva solo la mejor
• Archivos grandes, instaladores APK sobrantes y carpetas vacías
• Lo eliminado espera 30 días en la papelera

CAJA FUERTE PRIVADA
• Los archivos que mueves a la caja fuerte se cifran y no aparecen en la galería ni en otras apps
• Desbloquéala con tu PIN o tu huella

REPRODUCTOR Y VISOR INTEGRADOS
• Reproductor de vídeo con gestos, subtítulos, velocidad e imagen en imagen
• Reproductor de música, visor de fotos y editor (recorte, filtros, dibujo, texto)
• PDF, Word, Excel, PowerPoint y archivos de texto se abren dentro de la app

HERRAMIENTAS PDF
• Imágenes a PDF, escanear papel a PDF, PDF a imágenes
• Une, divide, reordena, gira o elimina páginas; el texto sigue siendo seleccionable

A TU MEDIDA
• Seis iconos de app con colores de acento a juego, o los colores de tu fondo de pantalla
• Tema claro, oscuro y negro puro
• Widget de pantalla de inicio, mosaico de ajustes rápidos y accesos directos
• Disponible en Español, English, Türkçe, Português, Русский, हिन्दी, Bahasa Indonesia y 中文

Dosyam necesita el permiso "Acceso a todos los archivos" para mostrar y gestionar tus archivos. Nunca los envía a ningún sitio.""",
    ),
    "pt-BR": dict(
        title="Dosyam: Gerenciar arquivos",
        short="Gerenciador sem anúncios: duplicados, cofre, ferramentas de PDF e player",
        full="""O Dosyam é um gerenciador de arquivos simples e sem anúncios. Ele não tem permissão de internet, então seus arquivos nunca saem do celular.

LIMPEZA DE ARMAZENAMENTO
• Encontre fotos e vídeos duplicados, inclusive cópias que o WhatsApp recompactou com outro nome
• Fotos parecidas: veja fotos em sequência quase iguais e fique só com a melhor
• Arquivos grandes, instaladores APK que sobraram e pastas vazias
• O que você exclui fica 30 dias na lixeira

COFRE PRIVADO
• Os arquivos movidos para o cofre são criptografados e não aparecem na galeria nem em outros apps
• Desbloqueie com PIN ou digital

PLAYER E VISUALIZADOR INTEGRADOS
• Player de vídeo com gestos, legendas, velocidade e picture-in-picture
• Player de música, visualizador e editor de fotos (corte, filtros, desenho, texto)
• PDF, Word, Excel, PowerPoint e arquivos de texto abrem dentro do app

FERRAMENTAS DE PDF
• Imagens para PDF, digitalizar papel para PDF, PDF para imagens
• Junte, divida, reordene, gire ou exclua páginas; o texto continua selecionável

DO SEU JEITO
• Seis ícones de app com cores de destaque combinando, ou as cores do seu papel de parede
• Tema claro, escuro e preto puro
• Widget na tela inicial, bloco de configurações rápidas e atalhos do app
• Disponível em Português, English, Türkçe, Español, Русский, हिन्दी, Bahasa Indonesia e 中文

O Dosyam precisa da permissão "Acesso a todos os arquivos" para mostrar e gerenciar seus arquivos. Ele nunca os envia para lugar nenhum.""",
    ),
    "ru-RU": dict(
        title="Dosyam: файловый менеджер",
        short="Файловый менеджер без рекламы: поиск дубликатов, сейф, PDF и плеер",
        full="""Dosyam — простой файловый менеджер без рекламы. У него нет доступа к интернету, поэтому ваши файлы никогда не покидают телефон.

ОЧИСТКА ПАМЯТИ
• Находите дубликаты фото и видео, в том числе копии, которые WhatsApp пересжал под другими именами
• Похожие снимки: серии почти одинаковых фото — оставьте только лучший
• Большие файлы, лишние установочные APK и пустые папки
• Удалённое 30 дней хранится в корзине

ЛИЧНЫЙ СЕЙФ
• Файлы в сейфе шифруются и не видны в галерее и других приложениях
• Открывайте PIN-кодом или отпечатком пальца

ВСТРОЕННЫЙ ПЛЕЕР И ПРОСМОТР
• Видеоплеер с жестами, субтитрами, скоростью и режимом «картинка в картинке»
• Музыкальный плеер, просмотр и редактор фото (обрезка, фильтры, рисование, текст)
• PDF, Word, Excel, PowerPoint и текстовые файлы открываются в приложении

ИНСТРУМЕНТЫ PDF
• Изображения в PDF, сканирование бумаги в PDF, PDF в изображения
• Объединяйте, разделяйте, меняйте порядок, поворачивайте и удаляйте страницы; текст остаётся выделяемым

ПОД ВАШ ТЕЛЕФОН
• Шесть значков приложения с подходящими цветами акцента или цвета ваших обоев
• Светлая, тёмная и полностью чёрная тема
• Виджет, плитка быстрых настроек и ярлыки приложения
• Языки: Русский, English, Türkçe, Español, Português, हिन्दी, Bahasa Indonesia и 中文

Dosyam нужно разрешение «Доступ ко всем файлам», чтобы показывать файлы и управлять ими. Приложение никуда их не отправляет.""",
    ),
    "hi-IN": dict(
        title="Dosyam: फ़ाइल मैनेजर",
        short="बिना विज्ञापन फ़ाइल मैनेजर: डुप्लिकेट खोज, वॉल्ट, PDF टूल और प्लेयर",
        full="""Dosyam एक आसान, बिना विज्ञापन वाला फ़ाइल मैनेजर है। इसमें इंटरनेट की अनुमति नहीं है, इसलिए आपकी फ़ाइलें कभी फ़ोन से बाहर नहीं जातीं।

स्टोरेज की सफ़ाई
• डुप्लिकेट फ़ोटो और वीडियो ढूँढें, उन कॉपियों समेत जिन्हें WhatsApp ने दूसरे नाम से दोबारा कंप्रेस किया
• मिलते-जुलते शॉट: लगभग एक जैसे बर्स्ट फ़ोटो देखें और सिर्फ़ सबसे अच्छा रखें
• बड़ी फ़ाइलें, बची हुई APK इंस्टॉल फ़ाइलें और खाली फ़ोल्डर
• मिटाई गई चीज़ें 30 दिन तक ट्रैश में रहती हैं

निजी वॉल्ट
• वॉल्ट में ले जाई गई फ़ाइलें एन्क्रिप्ट होती हैं और गैलरी या दूसरे ऐप में नहीं दिखतीं
• PIN या फ़िंगरप्रिंट से खोलें

बिल्ट-इन प्लेयर और व्यूअर
• जेस्चर, सबटाइटल, स्पीड और पिक्चर-इन-पिक्चर वाला वीडियो प्लेयर
• म्यूज़िक प्लेयर, फ़ोटो व्यूअर और एडिटर (क्रॉप, फ़िल्टर, ड्रॉइंग, टेक्स्ट)
• PDF, Word, Excel, PowerPoint और टेक्स्ट फ़ाइलें ऐप के अंदर खुलती हैं

PDF टूल
• इमेज से PDF, कागज़ को PDF में स्कैन करें, PDF से इमेज
• जोड़ें, बाँटें, क्रम बदलें, घुमाएँ या पेज मिटाएँ; टेक्स्ट चुना जा सकता रहता है

आपके फ़ोन के हिसाब से
• छह ऐप आइकन और उनसे मेल खाते रंग, या आपके वॉलपेपर के रंग
• हल्की, गहरी और पूरी काली थीम
• होम स्क्रीन विजेट, क्विक सेटिंग टाइल और ऐप शॉर्टकट
• हिन्दी, English, Türkçe, Español, Português, Русский, Bahasa Indonesia और 中文 में उपलब्ध

आपकी फ़ाइलें दिखाने और प्रबंधित करने के लिए Dosyam को "सभी फ़ाइलों का ऐक्सेस" अनुमति चाहिए। यह उन्हें कहीं नहीं भेजता।""",
    ),
    "id": dict(
        title="Dosyam: Pengelola File",
        short="Pengelola file tanpa iklan: cari duplikat, brankas, alat PDF, dan pemutar",
        full="""Dosyam adalah pengelola file sederhana tanpa iklan. Tidak ada izin internet, jadi file Anda tidak pernah keluar dari ponsel.

PEMBERSIHAN PENYIMPANAN
• Temukan foto dan video duplikat, termasuk salinan yang dikompres ulang WhatsApp dengan nama lain
• Foto mirip: lihat foto beruntun yang hampir sama dan simpan yang terbaik saja
• File besar, sisa file instalasi APK, dan folder kosong
• Item yang dihapus menunggu 30 hari di sampah

BRANKAS PRIBADI
• File yang dipindahkan ke brankas dienkripsi dan tidak muncul di galeri atau aplikasi lain
• Buka dengan PIN atau sidik jari

PEMUTAR DAN PENAMPIL BAWAAN
• Pemutar video dengan gestur, subtitel, kecepatan, dan gambar dalam gambar
• Pemutar musik, penampil dan editor foto (pangkas, filter, gambar, teks)
• PDF, Word, Excel, PowerPoint, dan file teks terbuka di dalam aplikasi

ALAT PDF
• Gambar ke PDF, pindai kertas ke PDF, PDF ke gambar
• Gabungkan, pisahkan, susun ulang, putar, atau hapus halaman; teks tetap bisa dipilih

SESUAI PONSEL ANDA
• Enam ikon aplikasi dengan warna aksen yang serasi, atau warna wallpaper Anda
• Tema terang, gelap, dan hitam pekat
• Widget layar utama, ubin Setelan Cepat, dan pintasan aplikasi
• Tersedia dalam Bahasa Indonesia, English, Türkçe, Español, Português, Русский, हिन्दी, dan 中文

Dosyam memerlukan izin "Akses semua file" untuk menampilkan dan mengelola file Anda. File tidak pernah dikirim ke mana pun.""",
    ),
    "zh-CN": dict(
        title="Dosyam：文件管理器",
        short="无广告文件管理器：查找重复文件、保险箱、PDF 工具和播放器",
        full="""Dosyam 是一款简洁、无广告的文件管理器。它没有网络权限，你的文件绝不会离开手机。

存储清理
• 查找重复的照片和视频，包括被 WhatsApp 以不同名称重新压缩的副本
• 相似照片：找出几乎一样的连拍照片，只保留最好的一张
• 大文件、残留的 APK 安装包和空文件夹
• 删除的项目会在回收站保留 30 天

私密保险箱
• 移入保险箱的文件会被加密，不会出现在图库或其他应用中
• 用 PIN 或指纹解锁

内置播放器和查看器
• 支持手势、字幕、倍速和画中画的视频播放器
• 音乐播放器、照片查看器和编辑器（裁剪、滤镜、画笔、文字）
• PDF、Word、Excel、PowerPoint 和文本文件可在应用内直接打开

PDF 工具
• 图片转 PDF、扫描纸张为 PDF、PDF 转图片
• 合并、拆分、调整顺序、旋转或删除页面；文字仍可选择

随心定制
• 六款应用图标及配套强调色，或使用壁纸配色
• 浅色、深色和纯黑主题
• 主屏幕小部件、快捷设置图块和应用快捷方式
• 支持中文、English、Türkçe、Español、Português、Русский、हिन्दी 和 Bahasa Indonesia

Dosyam 需要“所有文件访问权限”才能显示和管理你的文件。它绝不会把文件发送到任何地方。""",
    ),
}

LIMITS = {"title": 30, "short": 80, "full": 4000}
FILES = {"title": "title.txt", "short": "short_description.txt", "full": "full_description.txt"}


def main():
    bad = 0
    for lang, t in TEXTS.items():
        d = OUT / lang
        d.mkdir(parents=True, exist_ok=True)
        for k, name in FILES.items():
            n = len(t[k])
            if n > LIMITS[k]:
                print(f"{lang} {k}: {n} > {LIMITS[k]}")
                bad += 1
            (d / name).write_text(t[k] + "\n", encoding="utf-8", newline="\n")
        print(f"{lang}: ad {len(t['title'])}, kısa {len(t['short'])}, uzun {len(t['full'])}")
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    main()
