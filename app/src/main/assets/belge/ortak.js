// Belge sayfalarının ortak güvenlik ağı: kütüphanenin yakalanmamış hataları da Android'e ulaşır
// (sayfa boş ve "hazırlanıyor" durumunda kalmasın). İlk sonuç (hazır ya da hata) kesindir.
(function () {
  var bitti = false;
  function mesaj(e) {
    if (!e) return 'Bilinmeyen hata';
    if (e.message) return String(e.message);
    if (e.reason) return mesaj(e.reason);
    return String(e);
  }
  window.belgeHazir = function () { if (bitti) return; bitti = true; Android.hazir(); };
  window.belgeHata = function (e) { if (bitti) return; bitti = true; Android.hata(mesaj(e)); };
  window.addEventListener('error', function (e) { window.belgeHata(e.error || e.message); });
  window.addEventListener('unhandledrejection', function (e) { window.belgeHata(e.reason); });
})();
