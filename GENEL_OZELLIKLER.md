# Personel Giriş-Çıkış Takip — Genel Özellikler ve Mimari

**Sürüm:** `0.2.0`  
**Platform:** Android Tablet (`minSdk 26`, `compileSdk 35`, `targetSdk 35`)  
**Mimari:** Çevrimdışı Öncelikli (Offline-First), Yerel Room (SQLite), Jetpack Compose, Material 3, GitHub Actions CI/CD

---

## 1. Temel Kimlik Doğrulama ve Kiosk Akışı

* **Varsayılan Giriş Yöntemi:** T.C. Kimlik son 4 hane + PIN kodu (`TC4_PIN`).
* **Çoklu Eşleşme Desteği:** Aynı T.C. son 4 hanesine sahip birden fazla aktif personel bulunduğunda ad-soyad, birim ve profil fotoğraflarının yer aldığı kart listesi açılır; personel kendi kartını seçip PIN onayı ile işlemi tamamlar.
* **Opsiyonel Doğrulama Yöntemleri:**
  * **NFC Kart / Etiket (`NFC`):** Yalnızca Kiosk ekranı aktifken çalışır (`NfcTagReader`), okutulan UID büyük harfe normalize edilerek eşleştirilir.
  * **QR / Barkod (`QR`):** Tekil `qrCode` indeksi üzerinden personel eşleştirme (`QrBarcodeLookup`).
  * **Kamera ile Profil Fotoğrafı (`PHOTO_BIO`):** Tablet kamerasıyla çekilen personel fotoğrafı uygulamanın dahili depolama alanına (`filesDir/employee_photos`) kaydedilir (`EmployeePhotoCapture`).
* **Hareket Türleri:** Otomatik Giriş/Çıkış algılama, manuel `GİRİŞ`, `ÇIKIŞ` ve mola takibi açıksa `MOLA BAŞLA`, `MOLA BİTİR` seçenekleri.
* **Kiosk Güvenliği:**
  * PIN alanları `PasswordVisualTransformation` ile maskelenir.
  * İşlem sonrası form alanları otomatik temizlenir.
  * 60 saniyelik mükerrer okutma koruması (debounce) aktiftir.
  * 5 ardışık hatalı PIN denemesinde 30 saniyelik bekleme kilidi devreye girer.
  * Yönetici/İK panelinden Kiosk ekranına dönüldüğünde yetkili oturumu otomatik kapatılır.
  * Cihaz saat sapması kontrolü (`ClockSkewGuard`) şüpheli tarih/saat durumlarını kayıt notuna işler.

---

## 2. Roller ve Yetki Ayrımı

* **Yönetici (`ADMIN` — Varsayılan PIN: `9999`):**
  * Tam yetki: Personel ekleme, çalışma günleri ve mesai saatleri düzenleme, toplu tatil girişi, Kiosk / Elde Taşıma modu geçişi (`FLAG_KEEP_SCREEN_ON`), Google Sheets webhook ve +1 saat e-posta adresi ayarları, Yönetici AI Asistanı ve tüm işlem geçmişi (`audit_logs`).
* **İK Yetkilisi (`HR` — Varsayılan PIN: `1111`):**
  * Personel ve fotoğraf ekleme, çalışma günleri / mesai saatleri / mola ayarı ve aylık rapor görüntüleme / dışa aktarma.

---

## 3. Çalışma Günleri, Mesai Saatleri ve Tatil Yönetimi

* **Esnek Vardiya Tanımı:** Pazartesi–Pazar gün maskesi (`workDaysMask`), başlangıç/bitiş saati (`shiftStartMinutes`, `shiftEndMinutes`), geç kalma toleransı (`graceMinutes`) ve mola takibi (`breakTrackingEnabled`).
* **Gece Vardiyası Desteği:** Bitiş saati başlangıçtan küçük olan vardiyalarda (ör. `22:00`–`06:00`) ertesi güne ve ay sonuna sarkan çıkışlar aynı vardiya oturumuna bağlanır.
* **Tatil Yönetimi:**
  * İlk kurulumda resmi tatil örnekleri yerel veritabanına güvenli şekilde yüklenir; uzaktan tatil URL'si tanımlıysa tek seferlik çekim yapılır (`HolidaySeeder`).
  * Yönetici panelinden `YYYY-MM-DD | Açıklama` formatında toplu tatil girişi yapılabilir.

---

## 4. Aylık Analiz, Dışa Aktarım ve Google Sheets Entegrasyonu

* **Aylık Metrikler (`MonthlyReportCalculator`):**
  * Giriş yapılan gün sayısı, ortalama başlama saati, geç kalma sayısı ve oranı (%), ortalama erken çıkış saati, ortalama çalışma süresi.
  * **Eksik Çıkış Kuralı:** Çıkış kaydı bulunmayan günler **"Giriş yaptı, çıkış yapmadı"** olarak ayrıştırılır; ortalama mesai süresi ve erken çıkış ortalamalarına dahil edilmez.
* **Dışa Aktarım ve Paylaşım (`ReportExporter`):**
  * **CSV**, **Excel uyumlu BOM'lu CSV** ve **çok sayfalı A4 PDF** çıktısı üretilir.
  * `FileProvider` ve `Intent.ACTION_SEND` ile doğrudan paylaşım menüsü açılır.
* **Google Sheets ve +1 Saat E-Posta Raporu (`GoogleSheetsSyncClient` + `apps-script/Code.gs`):**
  * Her kayıt benzersiz `log_uuid` ile senkronize edilir (mükerrer yazım engellenir).
  * Apps Script `sendOneHourAttendanceReports()` zamanlayıcısı ile giriş ve çıkış saatlerinden 1 saat sonra yönetici e-posta adresine özet gönderilir.

---

## 5. Yönetici AI Asistanı (`ManagerAiAssistant`)

* **Yerel / Çevrimdışı Mod (`LOCAL_RULE_ENGINE`):** İnternet olmadan aylık metrikleri analiz eder; geç kalma oranı en yüksek personelleri ve eksik çıkış özetini üretir.
* **Harici AI Modu (`EXTERNAL_LLM`):** Yönetici ayarlarında tanımlanan özel endpoint URL ve API anahtarı üzerinden özet ve yorum üretir; erişim hatasında otomatik yerel özete düşer.

---

## 6. Derleme ve CI/CD (GitHub Actions)

* `.github/workflows/android.yml` iş akışı `main` dalına her gönderimde:
  1. JDK 17 ve Gradle 8.9 kurulumunu yapar.
  2. `gradle testDebugUnitTest` ile birim testlerini (`MonthlyReportCalculatorTest`, `PinHasherTest`) çalıştırır.
  3. `gradle assembleDebug` ile APK üretir ve `personel-giris-cikis-debug-apk` artefaktı olarak sunar.
