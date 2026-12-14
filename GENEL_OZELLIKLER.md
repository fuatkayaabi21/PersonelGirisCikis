# Personel Giriş-Çıkış Takip — Genel Özellikler ve Mimari (v0.3.0)

**Sürüm:** `0.3.0`  
**Platform:** Android Tablet (`minSdk 26`, `compileSdk 35`, `targetSdk 35`)  
**Mimari:** Çevrimdışı Öncelikli (Offline-First), Yerel Room (SQLite), Jetpack Compose, Material 3, GitHub Actions CI/CD

---

## 1. Kurum Markalama ve Kiosk Ana Ekranı
* **Kurum Adı ve Logosu:** Yönetici ayarlarından belirlenen kurum adı ve galeriden seçilen logo, Kiosk ana ekranının üst başlığında görüntülenir.
* **Çoklu Doğrulama:**
  * **T.C. Son 4 + PIN (`TC4_PIN`):** Aynı son 4 haneye sahip birden fazla personel varsa fotoğraflı kart seçimi açılır.
  * **QR / Barkod (`QR`):** Kiosk ekranındaki QR/Barkod kutusu ile (USB/Bluetooth okuyucu veya manuel giriş) hızlı giriş-çıkış.
  * **NFC (`NFC`):** Yalnızca Kiosk ekranı aktifken çalışan arka plan NFC kart okuyucu.
* **Kiosk Güvenliği:** Maskeli PIN, işlem sonrası otomatik temizleme, 60 sn debounce, 5 hatalı denemede 30 sn kilit, panelden çıkışta otomatik oturum kapatma, cihaz saat sapması uyarısı (`ClockSkewGuard`).

## 2. Sekmeli İK ve Yönetici Paneli
* **Personel Sekmesi:** Arama/filtreleme, yeni personel ekleme (Kamera veya Galeri), mevcut personeli düzenleme (Ad, Birim, TC Son 4, Yeni PIN, Fotoğraf, NFC UID, QR/Barkod, Aktif/Pasif).
* **Hareketler Sekmesi:** Son giriş-çıkış kayıtlarını görüntüleme ve eksik çıkışlar için yöneticinin manuel kayıt (`isManualOverride`) ekleyebilmesi.
* **Mesai & Tatil Sekmesi:** Çalışma günleri (`workDaysMask`), vardiya saatleri, tolerans, mola takibi, toplu tatil girişi ve mevcut tatilleri tek tek silebilme.
* **Ayarlar Sekmesi (Yönetici):** Kurum adı/logosu, Kiosk / Elde Taşıma modu (aktif durum vurgulu + anlık bildirim), Yönetici/İK PIN değiştirme, +1 saat rapor e-postası, Google Sheets Web App URL ve AI ayarları.
* **Denetim Sekmesi (Yönetici):** Tüm sistem değişikliklerinin (`audit_logs`) zaman damgalı kaydı.
* **Aylık Rapor & Yönetici AI:** Gece vardiyası destekli metrikler, *"Giriş yaptı, çıkış yapmadı"* ayrıştırması, CSV/Excel/PDF paylaşımı ve çevrimdışı/harici AI özeti.
