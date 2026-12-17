# Personel Takip Sistemi (PDKS) — v0.7.0

Android tablet ve telefonlar için geliştirilmiş, çevrimdışı öncelikli (**Offline-First Room DB**), **KVKK 2026/921** uyumlu, çoklu kapı senkronizasyonlu ve 19 seçenekli modül mimarisine sahip **Personel Devam Kontrol Sistemi (PDKS)** uygulamasıdır.

## Öne Çıkan Özellikler (v0.7.0)

- **Çoklu Kimlik Doğrulama & Kiosk Güvenliği:**
  - T.C. Kimlik Son 4 Hane + kişisel PIN kodu (aynı son 4 ve PIN eşleşmesinde fotoğraflı kart seçimi).
  - Fiziksel NFC kart/anahtarlık okuma (cep telefonlarının `08` ön ekli rastgele dinamik NFC kimliklerini otomatik engeller).
  - Kamera/ekran QR ve odak kaybı olmadan çalışan harici USB/Bluetooth barkod okuyucu dinleyicisi.
  - Seçenekli **Tam Ekran Kiosk Sabitleme (`LockTask`)** ve yan tuşlara basıldığında 3 saniyelik bilgilendirme şeridi.
  - Seçenekli **Belirgin "GİRİŞ / ÇIKIŞ BAŞARILI" Onay Kartı**, **Türkçe Sesli İsimli Karşılama (TTS)**, **Kiosk Duyuru Bandı** ve **Ekran Yanma Koruması**.
  - Birbirinden bağımsız açılıp kapatılabilen **Kiosk İzin Bakiyesi Sorgulama** ve **Aylık Devam Durumu Sorgulama**.
- **Çoklu Kapı ve Çoklu Tablet Eşitleme:**
  - Her tablete özel **Kapı / Konum Etiketi** (*Ana Nizamiye*, *Teknik Ofis* vb.).
  - İnternetli ortamlarda Google Sheets üzerinden çift yönlü hareket, personel, vardiya, izin ve ayar eşitlemesi (`SYNC_MULTI_GATE`); internetsiz ortamlarda ise görsel destekli tam JSON yedek aktarımı.
- **Vardiya, İzin ve 4857 Sayılı Kanun Uyumlu Puantaj:**
  - Seçenekli **Çoklu Vardiya Sistemi** (gece vardiyası dahil), **Esnek Saatli / Part-Time Mesai**, **Sabit Ara Dinlenme Düşümü** ve **Otomatik Vardiya Kapatma**.
  - Yıllık izin, sağlık raporu, ücretsiz/idari izin, saatlik mazeret izni, kişiye özel hafta tatili günü ve yarım gün arife tanımları.
  - Haftalık **45 saat fazla mesai** ve tatil çalışması ayrıştırması; **1–31 Gün Renkli Puantaj Matrisi**, **Muhasebe Puantaj CSV**, **Canlı "Kim İçeride?" Panosu**, **İSG Acil Durum Yoklama PDF** ve **Fotoğraflı QR Yaka Kartı PDF**.
- **Uygulama İçi PDF Dokümanlar:**
  - APK içine gömülü `KULLANIM_KILAVUZU.pdf` (adım adım operasyon rehberi) ve `OZELLIK_TANITIMI.pdf` (kurumsal ürün ve mimari föyü) yerleşik PDF okuyucu ile internetsiz görüntülenip paylaşılabilir.

## Varsayılan Giriş Bilgileri

- **Yönetici (ADMIN) PIN:** `9999` (5 hatalı denemede 8 haneli Acil Durum PUK kodu ile sıfırlanabilir)
- **İK Yetkilisi (HR) PIN:** `1111`

## Kurulum ve APK Derleme (GitHub Actions)

1. Proje dosyalarını GitHub deponuza gönderin (`main` dalı).
2. **Actions > Android Tablet Build** iş akışı gömülü PDF belgelerini ve birim testlerini doğruladıktan sonra sabit imzalama anahtarıyla (`deterministic-debug.keystore`) APK dosyasını üretir.
3. **Artifacts** bölümünden `personel-giris-cikis-v0.7.0-apk` paketini indirip cihazınıza kurun (mevcut `v0.6.0` veritabanı `MIGRATION_1_2` ile veri kaybı olmadan yükselir).

## Google Sheets Bağlantısı (`apps-script/Code.gs`)

1. Google E-Tablolar dosyasında **Uzantılar > Apps Script** menüsünü açın ve `apps-script/Code.gs` içeriğini yapıştırın.
2. **Dağıt > Yeni dağıtım > Web uygulaması** adımıyla *Erişimi olanlar: Herkes (Anyone)* seçip yayınlayın.
3. Oluşan `/exec` adresini **Yönetici Girişi > Sistem Ayarları** ekranına kaydedin.
