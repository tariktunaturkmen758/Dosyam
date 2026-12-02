# Dosyam R8 kuralları — gerekirse eklenir.

# PdfBox-Android: JPEG2000 çözücüsü isteğe bağlı bir eklenti, uygulamada yok.
-dontwarn com.gemalto.jp2.**
# PdfBox yazı tipi/kaynak sınıflarını yansımayla yükler; küçültme bunları silmesin.
-keep class com.tom_roush.** { *; }

# LiteRT (fotoğraf büyütme): GPU temsilcisi sınıfları yansımayla yüklenir.
-keep class org.tensorflow.lite.** { *; }
-dontwarn org.tensorflow.lite.**
