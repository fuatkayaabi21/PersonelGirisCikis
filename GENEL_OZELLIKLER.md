# Personel Giriş-Çıkış Takip — Genel Özellikler ve Mimari (v0.4.0)

**Sürüm:** `0.4.0` (Kurumsal Koyu Tema & Tam Arayüz Tasarımı)  
**Platform:** Android Tablet (`minSdk 26`, `compileSdk 35`, `targetSdk 35`)  
**Mimari:** Çevrimdışı Öncelikli (Offline-First), Room (SQLite), Jetpack Compose, Material 3, GitHub Actions CI/CD

---

## 1. Kurumsal Koyu Arayüz ve Kiosk Ana Ekranı
* **Üst Bilgi Çubuğu:** Kurum logosu, kurum adı, canlı dijital saat ve Türkçe tarih, mod/donanım durum etiketleri (`KIOSK MODU`, `NFC`, `QR`) ve `İK / YÖNETİCİ GİRİŞİ`.
* **Dokunmatik Kiosk Deneyimi:** T.C. son 4 + PIN girişi için dahili dokunmatik sayısal tuş takımı (numpad), renkli işlem butonları (`GİRİŞ YAP`, `ÇIKIŞ YAP`, `MOLA BAŞLAT`, `MOLA BİTİR`, `GÖREVLİ ÇIKIŞ`), hızlı QR/Barkod kutusu ve arka plan NFC okuyucu.
* **Canlı Sağ Panel:** Aynı T.C. son 4 hanesine sahip personeller için fotoğraflı seçim kartları ve gerçek zamanlı `SON HAREKETLER (CANLI AKIŞ)` listesi.

## 2. Sol Menülü İK ve Yönetici Portalı
* **Personel Yönetimi (2 Sütunlu):** Sol sütunda arama ve fotoğraflı personel listesi, sağ sütunda yeni personel ekleme / düzenleme formu (Kamera çökme korumalı + Galeri, NFC UID, QR/Barkod, Aktif/Pasif).
* **Hareketler & Manuel Kayıt:** Son hareketler akışı ve eksik çıkışlar için manuel düzeltme (`isManualOverride`) formu.
* **Mesai & Tatil Ayarları:** Haftalık çalışma günleri, vardiya saatleri, tolerans, mola takibi, toplu tatil ekleme ve tekil silme.
* **Sistem Ayarları (Yönetici):** Kurum adı ve logosu, Kiosk / Elde Taşıma modu, +1 saat e-posta, Google Sheets Web App URL, AI ayarları ve Yönetici/İK PIN değiştirme.
* **Denetim Kayıtları (Audit):** Tüm sistem değişikliklerinin zaman damgalı listesi.

## 3. Aylık Rapor ve Yönetici AI Asistanı
* **Aylık Rapor Paneli:** 4 adet KPI özet kartı, hızlı filtreler (`Tüm Personeller`, `Eksik Çıkışı Olanlar`, `Geç Kalanlar`), tablo görünümü ve Excel/PDF/CSV paylaşımı.
* **Yönetici AI Asistanı:** Hızlı analiz etiketleri ve 4 kartlı yönetici özeti (Yönetici Özeti, Kritik Eksik Çıkış Alarmı, Kronik Gecikme Eğilimleri, AI Aksiyon ve Tavsiyeler).
