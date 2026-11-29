# Dosyam — Kurulum ve Kontrol Listesi (v0.9)

## Kurulum (Redmi Note 13 Pro, Android 16)

1. `Dosyam-v0.9.apk` dosyasını telefona at (USB kablo, Telegram'da "Kayıtlı Mesajlar", Drive…).
2. Telefonda dosyaya dokun. "Bilinmeyen uygulamaları yükle" izni sorulursa, dosyayı açtığın uygulamaya izin ver.
3. HyperOS bir güvenlik taraması yapabilir. "Yine de yükle" de; uygulamanın internet izni yok.
4. Dosyam'ı aç → **İzin ver** → "Tüm dosyalara erişim" listesinde Dosyam'ı aç → geri dön.
5. İlk dosya işleminde bildirim izni sorulur. İzin verirsen kopyalama ilerlemesi bildirimde görünür.
6. **Önerilir:** Ayarlar → Uygulamalar → Dosyam → **Pil tasarrufu → Kısıtlama yok**.
   Böylece uzun kopyalamalar ekran kapalıyken de kesilmez. Uygulamanın Ayarlar ekranında bu sayfaya giden bir kısayol var.

Güncellemeler aynı anahtarla imzalanır. Yeni sürümü kurmak için eskisini silmeden APK'yı açman yeterli.

## Telefonda kontrol listesi

Her maddeyi dene, sorun olanları not et.

- [ ] **Hız testi:** 1 GB'lık bir dosyayı (örn. büyük bir video) bir klasörden diğerine kopyala.
  Alttaki kartta MB/s ve kalan süre görünür. Hedef: **15 saniyenin altı** (Fylo'da yaklaşık 1 dk).
  Süreyi ve gösterilen MB/s'yi not et.
- [ ] Aynı dosyayı **Taşı** ile aynı hafıza içinde başka klasöre taşı: anında bitmeli.
- [ ] Kopyalarken **İptal**'e bas: hedefte yarım dosya kalmamalı.
- [ ] Bir dosyayı sil → Ana sayfa → **Çöp kutusu** → geri yükle: dosya eski yerine dönmeli.
- [ ] Çok dosyalı bir klasörü (örn. DCIM/Camera) aç: 1 saniye içinde açılmalı, kaydırma takılmamalı.
- [ ] Bir fotoğrafa dokun: sağa/sola kaydırarak diğer fotoğraflara geçilmeli, iki parmakla yakınlaştırılabilmeli.
- [ ] **Ara** sekmesinde Türkçe bir ad ara (örn. "ışık"): büyük/küçük harf fark etmeden bulmalı.
- [ ] Bir ZIP'e dokun → **Çıkar**. Birkaç dosya seç → Diğer → **ZIP olarak sıkıştır**.
- [ ] Varsa SD kart: Gözat'ta sağ üstteki kart ikonundan SD karta geç ve bir dosya kopyala.

## Faz 2 (v0.2) kontrol listesi — video ve müzik

- [ ] Bir dizi klasöründeki videoya dokun: üstte "3 / 12" gibi sıra görünmeli; ⏮/⏭ ile önceki/sonraki bölüme geçilmeli.
- [ ] Video bitince sonraki kendiliğinden başlamalı (Ayarlar → Video'dan kapatılabilir).
- [ ] Yarıda bırakıp tekrar aç: "Kaldığın yerden devam: …" çıkmalı; listede videonun altında izlenme çubuğu görünmeli.
- [ ] Ekranda yatay kaydır (sarma), sol yarıda dikey kaydır (parlaklık), sağ yarıda dikey kaydır (ses).
- [ ] Sol/sağ kenara çift dokun (±10 sn), uzun bas (2× hız, bırakınca normal), iki parmakla sıkıştır/aç (Sığdır/Doldur/Yakınlaştır).
- [ ] Kilit simgesi: dokunmalar kapanmalı, sol alttaki kilitle geri açılmalı.
- [ ] Videonun yanında aynı adlı `.srt` varsa altyazı kendiliğinden açılmalı; CC menüsünden kapat/aç ve boyut değiştir.
- [ ] **MKV + AC3/DTS sesli bir film** (Xiaomi'nin oynatıcısında sesi çıkmayan türden) dene: ses gelmeli. CC menüsünde birden fazla ses parçası varsa seçilebilmeli.
- [ ] Oynatırken ana ekrana dön: video küçük pencerede sürmeli; pencereye dokununca oynat/duraklat düğmeleri çıkmalı.
- [ ] Galeriden ya da başka bir uygulamadan video → "Birlikte aç" → Dosyam: açılmalı.
- [ ] Bir müzik dosyasına dokun: çalar açılmalı; ana ekrana dönünce müzik sürmeli; bildirimden duraklat/sonraki çalışmalı.

## Faz 3 (v0.3) kontrol listesi — belgeler

- [ ] Bir PDF'e dokun: sayfalar alt alta, üstte "3 / 120"; "Sayfaya git" çalışmalı; sayfa iki parmakla yakınlaşmalı.
- [ ] Çok sayfalı (100+) bir PDF'te hızlıca kaydır: donma ya da kapanma olmamalı.
- [ ] Bir Word (.docx) belgesi: başlıklar, kalın/italik, tablolar, resimler ve madde işaretleri görünmeli; iki parmakla yakınlaşmalı.
- [ ] Bir Excel (.xlsx/.xls) dosyası: birden çok sayfa varsa üstte sekmeler; formül sonuçları görünmeli.
- [ ] Bir PowerPoint (.pptx) sunumu: slaytlar alt alta görünmeli. (Animasyonlar ve bazı özel yazı tipleri farklı görünebilir.)
- [ ] Bir .txt / .log dosyası (Türkçe karakterli): doğru görünmeli.
- [ ] WhatsApp/Telegram'dan gelen bir PDF ya da Word dosyası → "Birlikte aç" → Dosyam: açılmalı.
- [ ] Eski .doc/.ppt dosyaları: başka uygulamada açılır (bilinen kısıt).

## Faz 4 (v0.4) kontrol listesi — fotoğraf düzenleme

- [ ] Bir fotoğrafı aç → alttaki kalem (Düzenle).
- [ ] Kırp: köşeleri sürükle, 1:1 / 16:9 seç, döndür ve aynala.
- [ ] Ayarla: parlaklık/kontrast/doygunluk/sıcaklık kaydırıcıları anında görünmeli.
- [ ] Filtre: sepya, siyah-beyaz vb. önizlemeleri.
- [ ] Çiz ve Yazı: renk seç, yazıyı parmakla taşı; geri al / yinele.
- [ ] Kaydet → "Kopya olarak kaydet": aynı klasörde `ad_duzenlendi.jpg` oluşmalı, orijinal değişmemeli.
- [ ] Kaydet → "Üzerine kaydet": orijinal Çöp'e gitmeli (oradan geri yüklenebilir).
- [ ] Telefonla çekilmiş dik bir fotoğraf düzenleyicide yan yatmamalı.
- [ ] Resim görüntüleyicide yana kaydırınca videolar da gelmeli; "Videoyu oynat" tam oynatıcıyı açmalı.

## Faz 5 (v0.5) kontrol listesi — video düzenleme

- [ ] Bir videoyu oynat → alt çubuktaki kalem (Düzenle). (Galeride video sayfasındaki kalem de açar.)
- [ ] Alttaki çift tutamaçlı çubukla başı/sonu kes; "Süre" güncellenmeli, önizleme yalnız o aralıkta dönmeli.
- [ ] Döndür, sesi kapat, hız (0.5×–2×), kırp (1:1, 16:9…) önizlemede görünmeli.
- [ ] Kaydet: ilerleme yüzdesi; bitince aynı klasörde `ad_duzenlendi.mp4`, orijinal değişmez.
- [ ] Sesli bir videoyu 2× hızla kaydet: ses de hızlanmış olmalı (perde değişmeden).
- [ ] Kaydederken "İptal": yarım dosya kalmamalı.

## v0.6 kontrol listesi — depolama analizi, video birleştirme, yeni görünüm

- [ ] Ana sayfa → "Analiz et": tarama bitince kategori dağılımı ve "Sistem ve uygulamalar" görünmeli.
- [ ] Kopya dosyalar: her gruptan en eski olan "saklanacak" işaretli; bir grubun hepsini seçince silme kapanmalı.
- [ ] Büyük dosyalar / APK'lar / boş klasörler: seç → Çöp'e taşı (boş klasörler kalıcı silinir).
- [ ] Video düzenleyici: "+" ile ikinci bir video ekle, sırasını değiştir, "Müzik ekle" ile şarkı seç, kaydet; tek dosyada birleşmeli, müzik çalmalı.
- [ ] Kırp → "Serbest": köşeleri sürükleyerek çerçeveyi ayarla.
- [ ] Yeni görünüm: koyu ve açık temada ana sayfa, klasörler, arama, ayarlar, müzik çalar.
- [ ] WhatsApp vb.'den bir video "Birlikte aç" → Dosyam: açılmalı.

## v0.7 kontrol listesi — yeni görünüm, video küçük resimleri

- [ ] WhatsApp/Telegram videoları ve `.nomedia` olan klasörlerdeki videolar: listede küçük resim görünmeli (önceden film ikonu çıkıyordu).
- [ ] Ana sayfa: arama kutusuna dokununca Ara sekmesi açılmalı; kategori kareleri, "Analiz" ve kısayollar çalışmalı.
- [ ] Tema "Sistem"den başlar: telefonu koyu moda alınca uygulama da koyu olmalı. (Eski sürümdeki tema seçimi bu sürümde sıfırlanır; istersen Ayarlar → Tema'dan değiştir.)
- [ ] Yazılar telefonun kendi yazı tipiyle (MiSans) görünmeli.
- [ ] Ana ekrandaki simge: mavi zemin üstünde beyaz klasör.
## v0.7.1 kontrol listesi — süre etiketi, okunur yollar

- [ ] Videolar listede "0:13 | 16,4 MB | …" gibi süreyle; ızgara/galeri görünümünde ve ana sayfadaki son eklenenlerde küçük resmin köşesinde süre görünmeli.
- [ ] Ara sonuçlarında ve Çöp kutusunda yol "Dahili depolama › DCIM › Camera" gibi görünmeli.
- [ ] Klasör listeleri, arama sonuçları ve çöp kutusu beyaz (koyu temada koyu gri) kutu içinde olmalı.
- [ ] Kopyalarken alttaki kartta "%45 | 245 MB/s | 12 sn kaldı" görünmeli.
## Bilinen kısıtlar

- `Android/data` ve `Android/obb` klasörleri açılamaz. Android 11+ buna izin vermiyor.
- Eski ikili Office (.doc, .ppt) ve şifreli belgeler uygulama içinde açılmaz; "Başka uygulamayla aç" önerilir.
- Belgeler yalnızca görüntülenir, düzenlenmez.
- Yalnızca ZIP desteklenir (RAR/7z yok).

## v0.8 kontrol listesi

- [ ] Ana sayfada **Dahili depolama** kartına (ya da **Tüm dosyalar**'a) dokun: her dosya en yeni üstte, galeri görünümünde gelmeli. Yeni indirilen .conf gibi dosyalar en üstte olmalı.
- [ ] Bir klasörde aşağı kaydır, bir fotoğrafa dokun, geri dön: liste aynı yerde kalmalı.
- [ ] Bir klasörde sıralamayı "Tarih" yap, başka bir klasöre geç: oradaki sıralama değişmemiş olmalı (görünüm de klasöre özel).
- [ ] Galeride video ile fotoğraf arasında kaydır: takılma olmamalı; video, sayfa yerine oturunca başlar.
- [ ] **Analiz → Kopya dosyalar**: WhatsApp'taki adları farklı aynı fotoğraflar "kopya fotoğraf" grubu olarak görünmeli; her gruptan en kalitelisi "saklanacak".

## v0.9 kontrol listesi — gizli kasa ve PDF araçları

**Gizli kasa**
- [ ] Ana sayfa → **Gizli kasa** → bir parola belirle (en az 4 karakter, iki kez).
- [ ] Gözat'ta bir fotoğraf seç → ⋮ → **Kasaya taşı**: fotoğraf galeriden kaybolmalı, kasada küçük resmiyle görünmeli.
- [ ] Kasada fotoğrafa dokun: açılmalı; Sil/Düzenle düğmeleri görünmemeli.
- [ ] Bir video ve bir PDF de taşı, kasadan aç: oynatılmalı / açılmalı.
- [ ] Kasada ⋮ → **Parmak iziyle açmayı etkinleştir**. Kilit simgesine bas, kasaya tekrar gir: parmak izi sorulmalı.
- [ ] Uygulamadan çık, 1 dakikadan fazla bekle, geri gel: kasa kilitlenmiş olmalı.
- [ ] Bir öğeye uzun bas → **Kasadan çıkar**: eski klasörüne geri dönmeli.
- [ ] Bilgisayara bağla ya da başka dosya uygulamasıyla `.Dosyam_Kasa` klasörüne bak: dosyalar açılamaz (şifreli) olmalı.
- Not: Parolayı unutursan kasadaki dosyalar geri getirilemez.

**PDF araçları** (Ana sayfa → PDF araçları)
- [ ] **Resimden PDF'e**: birkaç fotoğraf seç (seçme sırası = sayfa sırası) → PDF Belgeler/Dosyam'a kaydedilmeli.
- [ ] **PDF'e tara**: kamerayla 2 sayfa çek, Belge modu açık → siyah-beyaz okunaklı PDF.
- [ ] **PDF birleştir**: iki PDF seç → tek dosya; yazılar hâlâ seçilebilir olmalı.
- [ ] **PDF böl**: birkaç sayfa seç → yeni PDF; ya da **Her sayfa ayrı**.
- [ ] **Sayfaları yönet**: sayfa döndür, sil, sırasını değiştir → "(düzenlenmiş)" adıyla yeni dosya; asıl dosya değişmemeli.
- [ ] **PDF'den resme**: her sayfa ayrı JPG, "… resimleri" klasöründe.

**Depolama analizi**
- [ ] Kopyalarda bir grubun hepsini seç: silme artık engellenmemeli; altta kırmızı uyarı, onayda "hiçbir kopyası kalmayacak" yazmalı.
- [ ] Bir şey sildikten sonra "Çöp kutusu" satırındaki boyut güncellenmeli.
