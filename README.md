# CarDash — Android Auto + Telefon/Tablet Araç Paneli

**CarDash**, hem **Android Auto** ekranında hem de telefon / tablet / Android teyp üzerinde **yatay (landscape)** çalışan, **Kotlin + Jetpack Compose + Android for Cars App Library + Media3** tabanlı açık kaynak bir araç dashboard uygulamasıdır.

Hız göstergesi, dijital saat, pusula/irtifa, canlı radyo ve medya kontrolünü tek bir ekranda toplar.

## Ekran Görüntüleri

| Gece — medya paneli | Pusula & irtifa | Gündüz — radyo |
|---|---|---|
| ![Gece görünüm](screenshots/ekran-1-gece.jpg) | ![Pusula](screenshots/ekran-2-pusula.jpg) | ![Gündüz](screenshots/ekran-3-gunduz.jpg) |

> Görüntüler, uygulamanın araç içi Android ekranında (Volkswagen Taigo) çalışan gerçek halini gösterir.

## Özellikler

- **Hız göstergesi (km/s)** — GPS tabanlı canlı hız, maksimum hız kaydı ve renkli hız yayı.
- **Dijital saat ve Türkçe tarih** — 24 saatlik biçim, gün/ay adlarıyla.
- **Pusula ve irtifa** — yön (K / KD / D …), derece ve rakım.
- **Kat edilen yol** — oturum boyunca toplam mesafe.
- **Canlı radyo** — `radio-browser.info` üzerinden Türkiye radyoları; Media3 (`MediaLibraryService`) ile arka planda çalar, direksiyon tuşlarını destekler.
- **Medya bilgisi** — Spotify / YouTube Music gibi uygulamalarda çalan şarkı (bildirim erişimi ile).
- **Video paneli** — yalnızca telefon/tablet/Android teyp arayüzünde; hız **≥ 5 km/s** olunca otomatik kilitlenir.
- **Android Auto** — `CarAppService` ile HUD/navigasyon şablonu üzerinde çizilen canlı gösterge.

## Kurulum (APK)

1. Depo sayfasının sağındaki **Releases** bölümünden en son `app-debug.apk` dosyasını indir (veya depo içindeki `app-debug.apk`).
2. Telefonda **Ayarlar → Güvenlik → Bilinmeyen kaynaklardan yükleme** iznini aç.
3. APK'ya dokunup kur; ilk açılışta **konum izni** ver.
4. Çalan medyayı görmek için **Bildirim Erişimi → CarDash** iznini aç.

> ⚠️ Depodaki APK **debug** derlemedir (test içindir). Kendi imzalı sürümünüzü üretmek için aşağıdaki "Kaynaktan Derleme" adımlarını izleyin.

## Android Auto'da Çalıştırmak

Dışarıdan (APK olarak) yüklenen uygulamaların Android Auto'da görünmesi için telefonda **Geliştirici Modu → Bilinmeyen kaynaklar** açılmalıdır:

1. **Ayarlar → Bağlı cihazlar → Bağlantı tercihleri → Android Auto** menüsünü açın.
2. En alttaki **Sürüm** satırına **10 kez** dokunarak geliştirici ayarlarını açın.
3. Sağ üstteki **⋮ → Geliştirici ayarları**'na girin.
4. **Bilinmeyen kaynaklar (Unknown sources)** seçeneğini işaretleyin.
5. **Android Auto → Başlatıcıyı özelleştir** bölümünde **CarDash** ve **CarDash Radyo**'yu işaretleyin.
6. Telefonda `CarDash`'ı en az bir kez açıp **konum izni** verin; medya bilgisi için **Bildirim Erişimi → CarDash** iznini de açın.

> **Not (Android 14+ / bazı araç ekranları):** Bazı yeni Android sürümlerinde Google Play dışından yüklenen `CarAppService` uygulamaları gerçek araç ekranında gizlenebilir. Bu durumda **CarDash Radyo** çoğu zaman yine çalışır; bilgisayarda **Desktop Head Unit (DHU)** emülatörü ile tam test yapılabilir.

### Android Auto'nun bilinen kısıtları
- Google, sürüş sırasında **video/YouTube oynatmaya** izin vermez.
- Spotify arayüzü başka bir uygulamanın içine gömülemez; yalnızca çalan şarkı bilgisi gösterilir.

## Kaynaktan Derleme

Gereksinimler: **Android Studio** (veya JDK 17 + Android SDK), `compileSdk 37`, `minSdk 26`.

```bash
git clone https://github.com/KULLANICI/CarDash.git
cd CarDash
# Android Studio ile açıp çalıştırın ya da:
./gradlew assembleDebug        # Windows: gradlew.bat assembleDebug
```

Çıktı: `app/build/outputs/apk/debug/app-debug.apk`

## Proje Yapısı

```
app/src/main/java/com/ferhat/cardash/
├── MainActivity.kt                 # Telefon/tablet arayüzü
├── CarDashApp.kt
├── auto/                           # Android Auto (CarAppService, HUD, medya, radyo ekranları)
├── data/                           # Konum/hız, radyo çalar, radyo kaynağı
├── model/                          # Veri modelleri
├── service/                        # Bildirim dinleyici (medya bilgisi)
├── ui/                             # Compose ekranlar, bileşenler, tema
└── util/
```

## Katkı

Hata bildirimi, öneri ve pull request'ler memnuniyetle karşılanır. Büyük değişikliklerden önce bir **issue** açmanız önerilir.

## Lisans

Bu proje **MIT Lisansı** ile lisanslanmıştır — ayrıntılar için [LICENSE](LICENSE) dosyasına bakın.

## Teşekkürler

- [Android for Cars App Library](https://developer.android.com/training/cars/apps)
- [Media3 / ExoPlayer](https://developer.android.com/media/media3)
- [radio-browser.info](https://www.radio-browser.info/) — açık radyo istasyonu veritabanı
- [osmdroid](https://github.com/osmdroid/osmdroid) — OpenStreetMap harita görünümü

> Bu proje Volkswagen AG ile ilişkili değildir; araç görseli ve marka adları yalnızca tanıtım amaçlı kullanılmıştır.
