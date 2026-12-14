# Yapılan Güncellemeler (v0.3.0)

## v0.3.0 Yenilikleri ve Düzeltmeleri
1. **Derleme Yapılandırması Sabitlendi:** `gradle.properties` (`android.useAndroidX=true`), `gradle/libs.versions.toml` (`androidx.compose` BOM grubu) ve `app/build.gradle.kts` (Version Catalog nokta sözdizimi) doğrudan pakete işlendi.
2. **Kamera Çökme Koruması + Galeri Seçimi:** Kamera uygulaması olmayan cihazlarda (LDPlayer vb.) çökme engellendi; hem personel fotoğrafı hem kurum logosu için galeriden resim seçme eklendi.
3. **Personel Listeleme ve Düzenleme:** Personel arama, mevcut kayıtları düzenleme (NFC UID, QR/Barkod, PIN yenileme, fotoğraf, aktif/pasif durumu) eklendi.
4. **Kurum Adı ve Logosu:** Yönetici ayarlarından kurum adı ve logosu tanımlanabilir; Kiosk ana ekranında üst başlıkta gösterilir.
5. **Üst Panel Geri Bildirimleri:** Kiosk Modu, Elde Taşıma ve Sheets Senkron butonlarına aktif durum vurgusu ve anlık `Snackbar` bildirimi eklendi.
6. **Eksik Arayüzler Tamamlandı:** Kiosk QR/Barkod giriş kutusu, Hareket Geçmişi ve Manuel Kayıt Düzeltme, Yetkili PIN Değiştirme, Tatil Silme ve Denetim Kayıtları (`Audit Logs`) ekranları eklendi.
