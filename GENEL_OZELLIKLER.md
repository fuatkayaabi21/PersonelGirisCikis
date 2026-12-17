# Personel Takip Sistemi (PDKS) — Genel Özellikler ve Teknik Mimari (v0.7.0)

## 1. Mimari Yapı ve Mevzuat Uyumu
- **Offline-First SQLite (Room v2):** Tüm veriler cihaz üzerindeki yerel veritabanında tutulur; her kayıt sonrası `WAL checkpoint` çalıştırılarak ani elektrik kesintilerine karşı bütünlük korunur.
- **KVKK 2026/921 Uyumu:** Biyometrik parmak izi veya yüz tanıma şablonu saklanmaz. Kimlik doğrulama T.C. Son 4 + SHA-256 özetli PIN, fiziksel NFC kart ve QR/Barkod üzerinden yapılır. Opsiyonel ön kamera özelliği yalnızca biyometrik eşleştirme yapmayan olay kanıt fotoğrafı kaydeder.

## 2. Rol Bazlı Yetki Dağılımı (`HR` ve `ADMIN`)

| Modül / Ayar Grubu | İK Yetkilisi (`HR`) | Yönetici (`ADMIN`) |
| :--- | :---: | :---: |
| Personel, Birim, Görev Bitiş Tarihi & Kayıp NFC Kart Devri | Tam Yetki | Tam Yetki |
| Çoklu Vardiya, Esnek Mesai, Sabit Mola & Otomatik Kapatma Onayı | Tam Yetki | Tam Yetki |
| Yıllık İzin, Sağlık Raporu, Saatlik Mazeret & Yarım Gün Arife | Tam Yetki | Tam Yetki |
| Canlı Kim İçeride Panosu, 1–31 Puantaj Matrisi & QR Yaka Kartı PDF | Tam Yetki | Tam Yetki |
| Kiosk Duyuru Bandı & Türkçe Sesli Karşılama (TTS) | Tam Yetki | Tam Yetki |
| Kiosk Ekran Sabitleme (`LockTask`), Ön Kamera & Bakiye/Devam Görünürlüğü | Görüntüleme | Tam Yetki |
| Elde Taşıma Wi-Fi/GPS Çiti, Çoklu Kapı Eşitleme, Yedekleme & Şifre/PUK | — | Tam Yetki |

## 3. Tercihli Modül Listesi (19 Seçenekli Özellik)
1. Çoklu Vardiya Sistemi
2. Esnek Saatli / Part-Time Vardiya Modeli
3. Sabit Ara Dinlenme (Yasal Mola) Düşümü
4. Otomatik Vardiya Kapatma
5. Kişiye Özel Hafta Tatili Günü
6. Görev Bitiş Tarihi (Stajyer / Taşeron Otomatik Pasif)
7. Giriş-Çıkışta Ön Kamera Kanıt Fotoğrafı (30 gün / %10 disk korumalı)
8. Tam Ekran Kiosk Sabitleme (`LockTask`) & Yan Tuş Uyarı Şeridi
9. Belirgin "GİRİŞ / ÇIKIŞ BAŞARILI" Onay Kartı
10. Türkçe Sesli İsimli Karşılama (`TextToSpeech`)
11. Kiosk Kalan Yıllık İzin Bakiyesi Sorgulama
12. Kiosk Aylık Devam Durumu Sorgulama
13. Kiosk Duyuru ve Vardiya Notu Bandı
14. Ekran Yanma Koruması & Gece Parlaklık Tasarrufu
15. Minimum Geçiş Aralığı Koruması (Bilinçsiz Çift Okutma Onayı)
16. Elde Taşıma Modu Kurum Wi-Fi (SSID) / GPS Konum Çiti
17. Harici USB / Bluetooth Barkod Okuyucu Global Dinleyicisi
18. Otomatik Gece Yerel Yedekleme Planlayıcısı (`Download/PersonelTakipYedek`, son 7 gün)
19. Cihaz Açılışında Otomatik Başlatma (`BOOT_COMPLETED`) & Güç/Isı İzleme (45°C / %20 pil)
