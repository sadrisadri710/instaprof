# Profins

Instagram profesyonel hesapları için medya arşivi ve takip uygulaması (Android).
Kod adı: Instaprof. Yalnızca Meta'nın resmi Instagram API'lerini kullanır; scraping, oturum
taklidi veya şifre isteme yoktur.

## Yapı

| Modül | Görev |
| --- | --- |
| `app` | Giriş noktası, splash, navigasyon, derin bağlantı (`profins://auth/callback`) |
| `core:domain` | Saf Kotlin modeller, repository arayüzleri, use case'ler, bağlantı çözümleyici |
| `core:data` | Repository uygulamaları, şifreli oturum deposu (Tink + Android Keystore), DataStore |
| `core:network` | Retrofit: Profins token servisi ve Meta Graph API |
| `core:database` | Room (favoriler, indirmeler, son bakılan profiller) |
| `core:download` | WorkManager indirme motoru, MediaStore kaydı, paylaşımdan içe aktarma |
| `core:designsystem` | Tema (açık/koyu, dinamik renk), renkler, ortak Compose bileşenleri |
| `feature:*` | onboarding, home, search, profile, favorites, downloads, settings |
| `backend/` | FastAPI token servisi (bkz. `backend/README.md`) |

Teknolojiler: Kotlin, Jetpack Compose (Material 3), MVVM + Clean Architecture, Hilt, Room,
DataStore, Retrofit/OkHttp, kotlinx.serialization, Coil 3, Navigation Compose (tip güvenli rotalar).

## Giriş akışı

1. Uygulama tek kullanımlık bir `state` üretir ve resmi Facebook Login sayfasını Custom Tabs ile açar.
2. Kullanıcı Meta'nın sayfasında giriş yapar; Meta `<backend>/auth/callback` adresine döner.
3. Backend kodu dokunmadan `profins://auth/callback?code&state` adresine yönlendirir.
4. Uygulama `state`'i doğrular (tek kullanımlık, 10 dk), kodu `POST /auth/exchange` ile ~60 günlük
   token'a çevirir, `GET /me/accounts` ile bağlı Instagram profesyonel hesabını bulur.
5. Token yalnızca cihazda, AES-256-GCM ile şifreli saklanır; yedeklemeye dahil edilmez. Son 7 günde
   `POST /auth/refresh` ile yenilenir.

## Arama ve profil (resmi API sınırları)

- Başka hesaplar **Business Discovery** ile görüntülenir: yalnızca herkese açık işletme ve içerik
  üreticisi hesapları. Kişisel, gizli ve yaş kısıtlı hesaplar API'den dönmez; uygulama bunu açıkça söyler.
- Hikâyeler yalnızca bağlı (kendi) hesap için `/{ig-user-id}/stories` ile gelir. Başkalarının hikâyesi
  resmi API'de yoktur.
- Telifli müzik içeren veya sahibinin indirmeyi kapattığı gönderilerde API `media_url` vermez; bu
  öğeler "İndirilemez" olarak işaretlenir.
- Bağlantıdan gönderi açılamaz (API desteklemez); bağlantıda kullanıcı adı varsa o profil açılır.
- Profil fotoğrafı, API'nin verdiği çözünürlükte kaydedilir.

## Favoriler ve Story Magnet (4. aşama)

- Favori başına bildirim ve otomatik kaydetme anahtarı, yukarı/aşağı sıralama, son kontrol zamanı (Room v4).
- `MagnetWorker` (WorkManager, 6/12/24 saatte bir, Ayarlar'dan): bildirim veya otomatik kaydetme açık
  favorileri Business Discovery ile kontrol eder. İlk kontrol yalnızca başlangıç noktası kaydeder; sonra
  son görülen gönderiden yeni olanlar bildirilir, otomatik kaydetme açıksa indirilir. Bir çalışmada en
  fazla 25 hesap, en uzun süredir bakılmayan önce; hız sınırında çalışma durur.
- `StoryArchiveWorker` (6 saatte bir, isteğe bağlı): kendi aktif hikâyelerini "Hikâyeler" klasörüne kaydeder.
- İşler ağ (Yalnızca Wi-Fi ayarına uyar), pil ve depolama kısıtlarıyla çalışır; çıkışta ve "Tüm verileri sil"de kaldırılır.

## Performans (6. aşama)

- Profil önbelleği (Room v5, en fazla 50 profil): profil anında son kaydedilen bilgilerle açılır, ağ yanıtı
  gelince güncellenir; çevrimdışıyken kayıtlı bilgiler ve bir uyarı gösterilir.
- Coil: bellek önbelleği %20, disk önbelleği 150 MB; ızgaralar küçük resim (`thumbnail_url`) kullanır.
- LazyGrid öğelerinde `key` ve `contentType`.
- `profileinstaller` + `app/src/main/baseline-prof.txt` (elle yazılmış genel kurallar; cihazda Macrobenchmark
  ile üretilmiş profil daha isabetli olur). Release: R8 küçültme ve kaynak budama açık (APK ≈ 3,4 MB, imzasız).

## Güvenlik

Güvenlik denetimi, dışa açık girdiler ve senaryo testleri: [docs/SECURITY.md](docs/SECURITY.md).

## Yapılandırma

`local.properties` (depoya eklenmez) veya ortam değişkenleri:

```properties
profins.metaAppId=META_APP_ID           # PROFINS_META_APP_ID
profins.backendUrl=https://api.alan.com/ # PROFINS_BACKEND_URL
profins.graphApiVersion=v27.0           # PROFINS_GRAPH_API_VERSION
```

Bu değerler boşken uygulama açılır ve gezinilebilir; "Facebook ile bağlan" yapılandırma eksik
mesajı gösterir. Meta App Secret yalnızca backend ortamında durur.

## Derleme ve test

```bash
./gradlew assembleDebug testDebugUnitTest :core:domain:test
cd backend && pip install -r requirements-dev.txt && pytest
```

Gereksinimler: JDK 17+ (CI'da 21), Android SDK platform 37.1 (`compileSdk 37.1`, `targetSdk 36`,
`minSdk 26`). Sürümler `gradle/libs.versions.toml` içinde (AGP 9.5.3, Kotlin 2.4.21, Gradle 9.9.4).

## Yayın (7. aşama)

- **İmzalama:** release derlemesi yükleme anahtarını `PROFINS_KEYSTORE_FILE`, `PROFINS_KEYSTORE_PASSWORD`, `PROFINS_KEY_ALIAS`, `PROFINS_KEY_PASSWORD` ortam değişkenlerinden ya da (git'e eklenmeyen) `keystore.properties` dosyasından okur. Anahtar yoksa release derlemesi imzasız çıkar. Sürüm: `PROFINS_VERSION_CODE` / `PROFINS_VERSION_NAME`.
- **CI:** `.github/workflows/release.yml`, `v*` etiketi itildiğinde testleri ve lint'i çalıştırıp imzalı AAB ve APK üretir. Gerekli GitHub secrets: `PROFINS_KEYSTORE_BASE64`, `PROFINS_KEYSTORE_PASSWORD`, `PROFINS_KEY_ALIAS`, `PROFINS_KEY_PASSWORD`.
- **Yasal sayfalar:** backend `/privacy`, `/terms`, `/data-deletion` adreslerini sunar (`?lang=en` ile İngilizce). Metinlerin kaynağı uygulamanın `strings.xml` dosyalarıdır; değiştirince `python backend/scripts/sync_legal.py` çalıştır. İletişim adresi `PROFINS_CONTACT_EMAIL`.
- **Mağaza materyalleri:** `docs/release/` (Play metinleri, veri güvenliği formu, Meta App Review notları, ekran görüntüleri, 512 px ikon).
- **Ekran görüntülerini yeniden üretme:** `./gradlew :app:testDebugUnitTest --tests '*StoreScreenshots*' -Pprofins.screenshots=<klasör>` (örnek veriler kurgusaldır).
