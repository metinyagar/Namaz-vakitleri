# Namaz Vakti

Türkiye odaklı, **reklamsız**, **üyeliksiz** ve **çevrimdışı öncelikli** çalışan Android namaz vakti, akıllı alarm, kıble pusulası, ilmihal, kaza takip ve ana ekran widget uygulaması.

> [!NOTE]
> Bu uygulama **resmî Diyanet İşleri Başkanlığı uygulaması değildir**. Vakit verilerini cihaz içinde (Room veritabanında) saklar ve internetsiz ortamlarda da kesintisiz çalışır.

---

## İndirme (APK)

Hazır Android kurulum dosyasına (**APK**) doğrudan GitHub Releases sayfasından ulaşabilirsiniz:

- **[Son Sürüm APK İndir (Releases)](https://github.com/metinyagar/Namaz-vakitleri/releases/latest)**

### Kurulum Adımları
1. Yukarıdaki bağlantıdan `namaz-vakti-v*.apk` dosyasını telefonunuza indirin.
2. Android cihazınızda **Bilinmeyen kaynaklardan uygulama yükleme** iznine onay verin.
3. APK dosyasına dokunup kurulumu tamamlayın.
4. Güvenilir vakit alarmları için uygulama içindeki **Alarmlar → Alarm Sağlığı** ekranından bildirim, tam ekran alarm ve pil optimizasyonu ayarlarını doğrulayın.

---

## Özellikler

### 1. Günlük Vakitler, Canlı Geri Sayım, Hava Durumu ve Kerahet Göstergesi (`Vakitler`)
- **6 Vakit Takibi:** İmsak, Güneş, Öğle, İkindi, Akşam ve Yatsı vakitleri ile sıradaki/şu anki vakte canlı geri sayım.
- **Kerahet Vakti Göstergesi (`KerahatCalculator`):** Güneş doğuşu (İşrak), İstiva (Zeval) ve Akşam öncesi (İsfirar) kerahet vakitleri için canlı durum, geri sayım çubuğu ve ayrıntılı vakit şeridi.
- **Canlı Hava Durumu (`WeatherRepository`):** Seçili il/ilçe koordinatları için Open-Meteo üzerinden anlık sıcaklık, hissedilen sıcaklık, gün içi en düşük/yüksek sıcaklık, nem ve rüzgar bilgisi.
- **3B Gökyüzü / Kıble Sahnesi:** Günün vaktine göre değişen etkileşimli gökyüzü sahnesi (`CelestialSanctuary3DScene`).
- **Hicrî ve Miladî Tarih:** Türkçe Hicrî tarih gösterimi ve veri kaynağı şeffaflık rozeti.
- **Hızlı Şehir ve Tema Seçimi:** Üst bardan kayıtlı şehirler arasında tek dokunuşla geçiş ve anlık tema/renk paleti seçimi.

### 2. Akıllı ve Güvenilir Alarmlar (`Alarmlar`)
- **Vakte Özel Kurallar:** Her vakit için ayrı açık/kapalı durumu, vakitten `-90 dk` önce ile `+60 dk` sonra arası kaydırma (ör. Sahur veya Güneş uyarısı).
- **3 Bildirim Türü:** Sessiz bildirim, sesli bildirim veya kilit ekranında açılan tam ekran alarm (`FullScreenAlarmActivity`).
- **Ses ve Davranış Seçenekleri:** Sistem alarm sesi, sistem bildirim sesi veya cihazdan özel ses dosyası seçimi; kademeli ses artışı, titreşim, erteleme süresi ve haftanın günlerine göre filtreleme.
- **Cuma Namazı Hatırlatması:** Cuma günleri için özelleştirilebilir özel hatırlatıcı.
- **Alarm Sağlığı ve 1 Dakika Testi:** `AlarmManager` tabanlı 1 dakikalık gerçek alarm testi (bekleyen testi iptal etme ve çalan alarmı uygulama içinden tek dokunuşla kapatma/erteleme kontrolleriyle); tam zamanlı alarm izni, bildirim izni ve pil kısıtlaması kontrol ekranı (`AlarmHealthScreen`).
- **Yeniden Başlatma Koruması:** Cihaz yeniden başlatıldığında, saat veya saat dilimi değiştiğinde alarmlar otomatik olarak yeniden planlanır (`AlarmRescheduleReceiver`).

### 3. Rehber Merkezi (`Rehber`)
- **Kıble Pusulası (`QiblaCompassView`):** Cihaz sensörleri ile canlı Kâbe yönü, kalibrasyon uyarısı ve sensörsüz cihazlar için gerçek kuzey açısı göstergesi.
- **Yakındaki Camiler (`NearbyMosquesView`):** Cihaz konumu veya seçili şehir merkezine göre 1 / 2 / 5 km yarıçapındaki cami ve mescitleri OpenStreetMap Overpass üzerinden mesafe, yürüme süresi ve yön bilgisiyle listeler; harita uygulamasıyla tek dokunuşta yol tarifi açar.
- **Telif Haklarına Saygılı İlmihal (`IlmihalView`):** Diyanet resmî PDF / e-kitap kaynaklarına doğrudan yönlendirme ve izinli çevrimdışı JSON ilmihal paketi içe aktarma, yer imi ve yazı boyutu ayarı.
- **Kaza Namazı Takibi (`KazaTrackerView`):** Sabah, Öğle, İkindi, Akşam, Yatsı ve Vitir için tekli artırma/azaltma, doğrudan değer girme, gün/ay/yıl bazlı toplu ekleme ve geri alma (**veriler yalnız cihazda saklanır**).
- **Dinî Günler ve Geceler:** Yıllık kandil, mübarek gece ve bayram listesi.

### 4. Aylık Takvim ve Ramazan İmsakiyesi (`Takvim`)
- Aylar arası gezinme, bugüne hızlı dönüş, Ramazan ayında imsakiye vurgusu, Bayram namazı saatleri ve yıllık dinî günler.

### 5. Şehirler, Konum ve Görünüm (`Şehirler`)
- **81 İl Başlangıç Kataloğu:** Çevrimdışı kullanıma hazır 81 il merkezi ve koordinatları (`TurkeyCityCatalog`).
- **Gizlilik Odaklı Konum Bulma:** GPS/yaklaşık konum (`ACCESS_COARSE_LOCATION`) cihaz dışına gönderilmeden Haversine formülü ile en yakın şehri yerel olarak eşleştirir.
- **6 Renk Paleti ve Tema Modu:** *Kehribar Taş*, *Zümrüt Kubbe*, *İznik Çini*, *Gece Safiri*, *Gül & Bakır* ve *Dinamik Sistem* (Material You); Sistem / Açık / Koyu modları ve **Büyük Yazı Boyutu** desteği.
- **Uygulama İçi Güncelleme (`AppUpdateRepository`):** GitHub Releases üzerinden yeni sürümü otomatik veya manuel denetleme, uygulama içinden APK indirme ve kurulum başlatma.

### 6. Ana Ekran Widget'ı (`NamazVaktiWidget`)
- Jetpack Glance ile geliştirilen kompakt ve geniş boyutlu ana ekran widget'ı: aktif şehir, sıradaki vakit, kalan süre ve günün vakitleri.

---

## Veri Kaynakları ve Gizlilik Mimarisi

Uygulama **telefon öncelikli (phone-first)** bir strateji izler ve tüm verileri cihaz içi Room veritabanında (`NamazVaktiDatabase`) ve DataStore'da (`UserPreferencesDataStore`) saklar:

1. **Yerel Room Önbelleği:** Doğrulanmış Diyanet verisi cihazda mevcutsa ağ bağlantısı olmadan anında sunulur.
2. **Birincil Diyanet Kaynağı:** `ezanvakti.imsakiyem.com` üzerinden yıllık/aylık Diyanet verileri (WorkManager ile 30 günde bir arka plan eşitlemesi).
3. **Yedek Diyanet Aynası:** `ezanvakti.emushaf.net` üzerinden 30 günlük Diyanet vakitleri.
4. **Uygulama İçi Paket (Opsiyonel):** `assets/prayer_data/times/{year}/{cityId}.json` paketi varsa çevrimdışı yükleme.
5. **Kullanıcı Onaylı AlAdhan Yedeği (Opsiyonel):** Yalnız kullanıcı açıkça onay verirse `api.aladhan.com` (`method=13`) üzerinden tahmini kontrol.
6. **Cihaz İçi Çevrimdışı Hesaplama (`OfflineAdhanCalculator`):** İnternet yoksa uçak modunda bile `adhan` kütüphanesi ile Türkiye parametrelerine göre geçici çevrimdışı hesaplama (arayüzde açıkça *"Tahmini"* uyarısıyla gösterilir).

### Statik Veri Boru Hattı (`data-pipeline/`)
Depo ayrıca Diyanet Awqat Salah API'sinden (`https://awqatsalah.diyanet.gov.tr`) kota korumalı (`quota_ledger.json`) statik JSON üreten ve doğrulayan Python 3.12 boru hattı ile GitHub Actions iş akışını (`.github/workflows/sync-prayer-times.yml`) içerir. Ayrıntılar için [data-pipeline/README.md](data-pipeline/README.md) dosyasına bakın.

---

## Teknoloji Yığını

- **Dil ve Arayüz:** Kotlin, Jetpack Compose, Material 3, Jetpack Glance (Widget)
- **Yerel Depolama:** Room (KSP), Preferences DataStore
- **Arka Plan ve Alarmlar:** WorkManager (aylık veri eşitleme), AlarmManager + Foreground Service (dakik vakit alarmları)
- **Ağ ve JSON:** Retrofit, OkHttp, Moshi
- **Çevrimdışı Vakit Hesaplama:** `com.batoulapps.adhan:adhan`
- **Derleme Sistemi:** Gradle 9.3.1, Android Gradle Plugin 9.1.1, Compile/Target SDK 36, Min SDK 26 (Android 8.0+)
- **Veri Boru Hattı:** Python 3.12 (`unittest`, JSON şema doğrulama)

---

## Geliştirici Kurulumu ve Derleme

### Gereksinimler
- **JDK 21** (Robolectric SDK 36 testleri ve AGP 9 için gereklidir)
- **Android SDK** (Platform 36)
- **Python 3.12+** (veri hattı testleri için, isteğe bağlı)

### Projeyi Klonlama
```bash
git clone https://github.com/metinyagar/Namaz-vakitleri.git
cd Namaz-vakitleri
```

### Birim Testlerini Çalıştırma

**Android birim testleri:**
```bash
# Linux / macOS
./gradlew testDebugUnitTest

# Windows (CMD / PowerShell)
.\gradlew.bat testDebugUnitTest
```

**Python veri hattı testleri:**
```bash
python -m unittest discover -s data-pipeline/tests -v
```

### APK Derleme

**Debug APK:**
```bash
# İlk derlemede proje kökünde debug.keystore yoksa oluşturun:
keytool -genkeypair -v -keystore debug.keystore -storetype PKCS12 -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -storepass android -keypass android -dname "CN=Android Debug, O=Android, C=US"

./gradlew assembleDebug
# Çıktı: app/build/outputs/apk/debug/app-debug.apk
```

**İmzalı Release APK:**
`app/build.gradle.kts` içindeki `release` imzalama yapılandırması ortam değişkenlerini kullanır:
```bash
export KEYSTORE_PATH=/yol/my-upload-key.jks
export STORE_PASSWORD=depo_parolasi
export KEY_PASSWORD=anahtar_parolasi
./gradlew assembleRelease
# Çıktı: app/build/outputs/apk/release/app-release.apk
```

> [!TIP]
> GitHub Actions üzerinden otomatik APK üretmek ve GitHub Release yayınlamak için `.github/workflows/android-release.yml` iş akışını kullanabilirsiniz. Etiket (`v1.0.0` gibi) gönderildiğinde veya **Actions** sekmesinden manuel tetiklendiğinde testler çalıştırılır, APK derlenir ve Release'e eklenir. Kalıcı imzalama için depo Secrets bölümüne `ANDROID_KEYSTORE_BASE64`, `STORE_PASSWORD` ve `KEY_PASSWORD` ekleyebilirsiniz (eklenmezse geçici anahtar ile imzalanır).

---

## Proje Yapısı

```text
Namaz-vakitleri/
├── .github/workflows/
│   ├── android-release.yml      # APK derleme, test ve GitHub Release iş akışı
│   └── sync-prayer-times.yml    # Kota korumalı Diyanet statik JSON senkronizasyonu
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/java/com/example/
│       │   ├── alarm/           # AlarmManager, ForegroundService, tam ekran alarm, sağlık kontrolü
│       │   ├── data/            # Room, DataStore, Retrofit API, fallback hesaplayıcı, WorkManager
│       │   ├── domain/          # Geri sayım, kıble hesabı, veri doğrulama
│       │   ├── ibadet/          # Kaza namazı takip deposu ve reducer
│       │   ├── ilmihal/         # Telif uyumlu ilmihal kataloğu ve JSON paket yükleyici
│       │   ├── qibla/           # Pusula sensör yöneticisi
│       │   ├── ui/              # Compose ekranlar, 3B sahne ve temalar
│       │   └── widget/          # Jetpack Glance ana ekran widget'ı
│       └── test/                # JUnit & Robolectric birim testleri
├── data-pipeline/               # Python Diyanet veri çekici, kota defteri ve şemalar
├── gradle/                      # Version catalog (libs.versions.toml) ve Gradle wrapper
├── gradlew / gradlew.bat        # Linux/macOS ve Windows Gradle başlatıcıları
└── LICENSE                      # MIT Lisansı
```

---

## Lisans

Bu proje [MIT Lisansı](LICENSE) ile lisanslanmıştır.
