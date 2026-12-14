# Yapılan Güncellemeler ve Denetim Geçmişi (Changelog)

Bu belge, geliştirme ve 60 turluk teknik denetim sürecinde tamamlanan modülleri, yakalanan hataları ve uygulanan kesin düzeltmeleri özetler.

---

## Sürüm `0.2.0` — İlk Derlemeye Hazır Nihai Paket

### Eklenen ve Tamamlanan Modüller
* **Veri Katmanı (Room):** `work_schedules`, `employees`, `attendance_logs`, `holiday_entries`, `role_credentials`, `app_settings`, `audit_logs` tabloları ve DAO arayüzleri tamamlandı.
* **Kiosk & Rol Ekranları:** `KioskClockScreen`, `RolePortalScreen`, `MonthlyReportScreen`, `ManagerAiScreen` ve `MainActivity` tam olarak bağlandı.
* **Saha Donanım Modülleri:** `EmployeePhotoCapture` (kamera fotoğraf kaydı), `NfcTagReader`, `QrBarcodeLookup`, `ClockSkewGuard` ve `KioskModeController` eklendi.
* **Raporlama ve Entegrasyon:** `MonthlyReportCalculator`, `ReportExporter` (CSV/Excel/PDF + `FileProvider`), `GoogleSheetsSyncClient`, `HolidaySeeder`, `ManagerAiAssistant` ve `apps-script/Code.gs` tamamlandı.
* **CI/CD & Testler:** GitHub Actions (`android.yml`), `gradle-wrapper.properties`, `MonthlyReportCalculatorTest` ve `PinHasherTest` eklendi.

---

### Denetim Turlarında Yakalanan ve Düzeltilen Kritik Hatalar

#### 1. Derleme, Gradle ve Manifest Düzeltmeleri
* **AAPT2 Tema Hatası:** XML Material bağımlılığı gerektiren `Theme.Material3.DayNight.NoActionBar` yerine yerleşik `@android:style/Theme.Material.Light.NoActionBar` kullanıldı.
* **Gradle Wrapper Bağımlılığı:** `.github/workflows/android.yml` içinde `gradle/actions/setup-gradle@v4` (Gradle 8.9) tanımlanarak `gradlew` eksikliği kaynaklı kırılma giderildi.
* **Kamera İzni Çakışması:** `TakePicturePreview` sistem kamerasını kullandığı için `SecurityException` riskine yol açan `CAMERA` manifest izni kaldırıldı.
* **FileProvider & `core-ktx`:** Rapor paylaşımı için `androidx.core:core-ktx`, `FileProvider` ve `res/xml/file_paths.xml` eklendi.
* **Eksik Sınıf ve Importlar:** `MonthlyEmployeeMetrics` data class'ı ve `MainActivity` içindeki `LaunchedEffect`, `NfcTagReader`, `WorkScheduleEntity` importları tamamlandı.

#### 2. Veritabanı, İş Parçacığı ve Çökme Korumaları
* **İlk Açılış SQLite Çökmesi:** `AttendanceDatabase.onCreate` içindeki `"Atatürk'ü Anma..."` kesme işareti kaynaklı SQL söz dizimi hatası parametreli `execSQL(sql, arrayOf(...))` ile giderildi.
* **`LazyColumn` Anahtar Çakışması:** `RolePortalScreen` içindeki `employees` ve `holidays` listelerinin `id = 1` çakışması `"emp_${it.id}"` ve `"hol_${it.id}"` önekleriyle çözüldü.
* **Ana İş Parçacığında `runBlocking`:** Aylık rapor hesaplama ve dışa aktarım tamamen `suspend` + `StateFlow` akışına taşındı.
* **Tekil İndeks ve Çakışma Koruması:** `holiday_entries.holidayDate`, `employees.nfcTagId` ve `employees.qrCode` tekil indeksleri eklendi; personel eklemede `runCatching` ile `SQLiteConstraintException` çökmesi engellendi.
* **Manuel Tatillerin Ezilmesi:** `HolidayDao.insertIgnoreAll` ve `holidays_seeded_once` bayrağı eklenerek yöneticinin elle girdiği tatillerin korunması sağlandı.
* **Güvenli Tarih Parse:** `LocalDate.parse` çağrıları `runCatching` içine alındı.

#### 3. İş Kuralları, Gece Vardiyası ve Raporlama Düzeltmeleri
* **Gece Vardiyası ve Ay Sonu Geçişi:** `shiftEndMinutes < shiftStartMinutes` durumunda ertesi güne ve ertesi ayın 1'ine (+18 saat penceresi) sarkan çıkışların aynı oturuma bağlanması ve erken çıkış ortalamasının normalize edilmesi sağlandı.
* **Birim Testi `id = 0L` Çakışması:** Kullanılan çıkış kayıtlarının takibi `id` yerine benzersiz `logUuid` üzerinden yapıldı.
* **Toplu Tatil Ayracı Hatası:** `YYYY-MM-DD` tarihini bölen `"-"` karakteri ayraç listesinden çıkarıldı (`"|"` ve `";"` bırakıldı).
* **Çok Sayfalı PDF ve Türkçe Karakter:** A4 PDF çıktısı çoklu sayfa ve 2 satırlı taşma korumalı düzene geçirildi; `"Giriş yaptı, çıkış yapmadı"` ifadesi standartlaştırıldı. `titlePaint` mutasyonu ayrı `namePaint` ile giderildi.
* **Paylaşım Çökme Koruması:** Çıplak tabletlerde `shareReportFile` için `runCatching` eklendi.

#### 4. Kiosk Güvenliği, Donanım ve Ağ Düzeltmeleri
* **PIN Maskeleme ve Otomatik Temizleme:** Tüm PIN alanlarına `PasswordVisualTransformation()` eklendi; işlem sonrası Kiosk formu temizlenir hale getirildi.
* **Ardışık Hatalı PIN Kilidi:** 5 hatalı denemede 30 saniye bekleme kilidi eklendi.
* **Otomatik Oturum Kapatma:** Panelden Kiosk ekranına dönüşte `logoutRole()` zorunlu hale getirildi.
* **NFC ve Kiosk Ekran Kilidi:** NFC okuma yalnızca Kiosk ekranı aktifken çalışacak şekilde sınırlandı (`isKioskScreenActive`); kaydedilen `tablet_usage_mode` açılışta geri yüklenip `FLAG_KEEP_SCREEN_ON` uygulanır hale getirildi.
* **Ayarların Boşla Ezilmesi:** `RolePortalScreen` açılışta kayıtlı `AdminIntegrationConfig` ve `WorkScheduleEntity` değerlerini yükleyecek şekilde güncellendi; `aiApiKey` giriş alanı eklendi.
* **Ağ ve Apps Script Korumaları:** Tüm `URL(...).openConnection()` çağrıları `try` bloğuna alındı. Apps Script `doPost` boş tablo (`lastRow > 1`) koruması eklendi. İstemcide `301..303` yönlendirmesi ve `{"ok": true}` JSON yanıtı doğrulanmadan `SYNCED` işaretlenmemesi sağlandı; eşzamanlı senkronizasyon için `isSyncing` kilidi eklendi.
