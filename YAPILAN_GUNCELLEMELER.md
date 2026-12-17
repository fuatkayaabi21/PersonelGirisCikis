# Yapılan Güncellemeler ve Sürüm Geçmişi

## v0.7.0 — Kurumsal Çoklu Kapı, Vardiya/İzin Motoru ve Modüler Güvenlik Sürümü
- **Veritabanı Geçişi (`v1 → v2`):** Mevcut `v0.6.0` kurulumlarındaki personel, birim, vardiya ve hareket kayıtlarını koruyan `MIGRATION_1_2` geçişi ile `leave_entries` tablosu, çoklu kapı etiketi (`gateLabel`), zaman damgalı çakışma çözümü (`updatedAtEpoch`, `isDeleted`) ve `shiftId <= 0` otomatik onarımı eklendi.
- **19 Tercihli Modül & Yetki Ayrımı:** Çoklu vardiya, esnek mesai, sabit ara dinlenme, otomatik vardiya kapatma, kişiye özel hafta tatili, görev bitiş tarihi, ön kamera kanıt fotoğrafı, `LockTask` ekran sabitleme + yan tuş uyarısı, belirgin onay kartı, Türkçe TTS karşılama, bağımsız bakiye/devam sorgulama, Kiosk duyuru bandı, ekran yanma koruması, çift okutma onayı, Wi-Fi/GPS konum çiti, harici okuyucu dinleyicisi, gece otomatik yedekleme ve `BOOT_COMPLETED` / güç-ısı izleme eklendi.
- **Çoklu Kapı Çift Yönlü Senkronizasyon:** Google Sheets (`SYNC_MULTI_GATE`) ve görsel destekli tam JSON yedekleme üzerinden tabletler arası kesintisiz puantaj ve ayar eşitlemesi sağlandı.
- **Raporlama ve Yaka Kartı PDF Çıktıları:** 1–31 Gün Renkli Puantaj Matrisi ekranı ve PDF'i, 45 saat fazla mesai + tatil mesaisi ayrıştırmalı Muhasebe Puantaj CSV, Canlı "Kim İçeride?" panosu + İSG Acil Durum Yoklama PDF ve fotoğraflı/karekodlu toplu QR Yaka Kartı PDF üreticisi eklendi.
- **Uygulama İçi PDF Kılavuzlar:** `KULLANIM_KILAVUZU.pdf` ve `OZELLIK_TANITIMI.pdf` belgeleri hem proje köküne hem APK `assets` dizinine gömüldü; yerleşik `PdfRenderer` okuyucu eklendi.

## v0.6.0
- Aydınlık ve Kurumsal Koyu tema desteği, merkezi birim yönetimi, toplu CSV personel aktarımı, JSON yedekleme/geri yükleme, 3 dakika yetkili oturum zaman aşımı ve akıllı saat giriş alanları eklendi.
