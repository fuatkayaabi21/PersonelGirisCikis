# Personel Takip Sistemi (PDKS) — v0.6.0

Android tablet ve telefonlar için geliştirilmiş, çevrimdışı öncelikli (Room DB), çoklu doğrulamalı (T.C. Son 4 + PIN, NFC kart/etiket, QR/Barkod) ve Google Sheets entegrasyonlu **Personel Devam Kontrol Sistemi (PDKS)** uygulamasıdır.

## Öne Çıkan Özellikler

- **Çoklu Kimlik Doğrulama (Kiosk Ekranı):**
  - T.C. Kimlik Son 4 Hane + kişisel PIN kodu ile hızlı giriş/çıkış.
  - Aynı T.C. son 4 hanesine sahip personellerde yalnızca **hem T.C. son 4 hem PIN** aynıysa fotoğraflı kart seçimi açılır; tek dokunuşla kayıt tamamlanır.
  - NFC kart/etiket okutma ve QR/Barkod okutma desteği.
  - 60 saniye mükerrer kayıt koruması, 5 hatalı PIN sonrası 30 saniye güvenlik kilidi ve sistem saati sapma denetimi.
- **Yetkili Yönetim Portalı (İK & Yönetici):**
  - **Varsayılan Yönetici PIN:** `9999`
  - **Varsayılan İK Yetkilisi PIN:** `1111`
  - **Otomatik Oturum Zaman Aşımı:** Yetkili portalında 3 dakika işlem yapılmazsa güvenlik nedeniyle oturum otomatik kapatılır.
  - **Merkezi Birim / Departman Yönetimi:** Birimler Yönetici > Sistem Ayarları altından tanımlanır; personel formunda listeden seçilir.
  - **Toplu Personel Aktarımı:** Örnek CSV şablonu indirme ve tek dosyadan toplu personel yükleme.
  - **Tam Yedekleme & Geri Yükleme:** JSON formatında tam veritabanı yedeği alma ve yedekten geri yükleme.
  - **Koyu & Aydınlık Tema:** Yönetici ayarlarından Kurumsal Koyu veya Aydınlık tema seçimi.
- **Mesai, Tatil & Akıllı Saat Girişi:**
  - Varsayılan mesai saatleri `08:00 - 17:00` ve Pazartesi–Pazar tek satır çalışma günü seçimi.
  - Sabit `:` ayraçlı, saat girildiğinde otomatik dakika alanına geçen ve `8:00` girişlerini `08:00` olarak tamamlayan akıllı saat kutuları.
- **Aylık Raporlar & Yönetici AI Asistanı:**
  - Eksik çıkış (`Giriş yaptı, çıkış yapmadı`), geç kalma oranı, ortalama mesai süresi hesaplamaları.
  - **EXCEL (UTF-8 BOM CSV)**, **PDF** ve **CSV** dışa aktarım ve paylaşım.
  - Çevrimdışı yerel analiz motoru ve harici LLM API desteği.
- **Google Sheets & Otomatik Arka Plan Senkronizasyonu:**
  - `apps-script/Code.gs` betiği Google Apps Script üzerinden Web App olarak yayınlandığında her kiosk kaydı arka planda otomatik olarak Google Sheets'e aktarılır.

## Kurulum ve APK Derleme (GitHub Actions)

1. Depoyu GitHub'a yükleyin (`main` dalı).
2. **Actions > Android Tablet Build** iş akışı otomatik çalışır; sabit imzalama anahtarı (`deterministic-debug.keystore`) sayesinde yeni sürümler cihazdaki mevcut veriler silinmeden doğrudan üzerine kurulabilir.
3. İş akışı tamamlandığında **Artifacts** bölümünden `personel-giris-cikis-v0.6.0-apk` dosyasını indirip Android cihazınıza kurun.

## Google Sheets Bağlantısı (`apps-script/Code.gs`)

1. Google Drive'da yeni bir **Google E-Tablolar** dosyası oluşturun.
2. **Uzantılar > Apps Script** menüsünü açın ve `apps-script/Code.gs` içeriğini yapıştırın.
3. **Dağıt > Yeni dağıtım > Web uygulaması** seçeneğiyle erişimi *Herkes (Anyone)* olarak ayarlayıp dağıtın.
4. Oluşan `/exec` URL'sini uygulama içinde **Yönetici Girişi > Sistem Ayarları > Google Sheets Apps Script Web App URL** alanına yapıştırıp kaydedin.
