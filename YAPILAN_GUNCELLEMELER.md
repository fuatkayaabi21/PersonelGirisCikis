# Yapılan Güncellemeler (v0.4.0)

## v0.4.0 — Kurumsal Koyu Arayüz Tasarımı
1. **Yeni Kurumsal Tema (`Theme.kt`):** Derin lacivert (`#0B1120`), koyu kart yüzeyleri (`#162033`), ince kenarlıklar (`#2A374F`) ve yüksek kontrastlı aksiyon renkleriyle tablet için özel tasarım sistemi.
2. **Kiosk Ana Ekranı Yenilendi (`KioskClockScreen.kt`):** Canlı dijital saat, kurum adı/logosu, dahili dokunmatik sayısal tuş takımı (numpad), renkli işlem butonları, fotoğraflı çoklu aday seçimi ve canlı son hareketler akışı eklendi.
3. **İK & Yönetici Portalı Yenilendi (`RolePortalScreen.kt`):** Sol navigasyon menüsü, üst özet rozetleri, 2 sütunlu Personel Listesi + Düzenleme Formu, Manuel Hareket Düzeltme, Mesai/Tatil, Kurum Markalama, PIN Değiştirme ve Denetim Kayıtları ekranları kurumsal tasarıma geçirildi.
4. **Aylık Rapor Ekranı Yenilendi (`MonthlyReportScreen.kt`):** 4'lü KPI özet kartları, durum filtreleri, arama çubuğu ve renkli durum rozetli tablo görünümü eklendi.
5. **Yönetici AI Ekranı Yenilendi (`ManagerAiScreen.kt`):** Hızlı analiz butonları ve 2x2 yönetici kartları (Executive Summary, Kritik Eksik Çıkışlar, Gecikme Eğilimleri, AI Aksiyonları) eklendi.

## v0.5.0 — Tam Özellikli Üretim Adayı
1. **Personel Formunda NFC Kart Okutma & Otomatik Barkod Üretimi:** Portal ekranında NFC kartı tablete yaklaştırarak doğrudan `NFC Kart UID` alanını doldurma ve tek tıkla benzersiz `QR / Barkod` kodu üretme eklendi.
2. **Aylık Raporda Birim Filtresi & Doğrudan Manuel Düzeltme:** Departman bazlı filtreleme ve her satırdan doğrudan açılan `Manuel Düzelt` penceresiyle eksik çıkışları rapor ekranından ayrılmadan düzeltme eklendi.
3. **Kiosk Sesli Geri Bildirim & Otomatik Temizleme (`KioskSoundFeedback.kt`):** Başarılı giriş/çıkış ve hata durumlarında güvenli sesli uyarı (`ToneGenerator`) ile 6.5 sn sonra durum mesajını otomatik temizleme eklendi.
4. **Tam Veritabanı Yedekleme (`BackupManager.kt`):** Sistem Ayarları sekmesinden personel, vardiya, tatil ve hareket özetini JSON olarak dışa aktarma ve paylaşma eklendi.
