# Profins güvenlik ve test notları

Bu belge 5. aşamada (güvenlik ve test) yapılan denetimi ve her kuralın hangi testle korunduğunu özetler.

## Temel kurallar

| Kural | Nasıl sağlanıyor | Test |
| --- | --- | --- |
| Instagram şifresi istenmez, saklanmaz | Giriş Meta'nın kendi sayfasında (Custom Tabs); uygulama yalnızca tek kullanımlık kod alır | `AuthRepositoryImplTest` |
| API anahtarı APK'da yok | Meta App Secret yalnızca backend ortam değişkeninde; uygulamada yalnızca herkese açık App ID | `ApiParsingTest` (yapılandırma) |
| Token güvenli saklanır | Tink AES-256-GCM, anahtar Android Keystore'da; DataStore'da şifreli; yedekleme ve cihaz aktarımı kapalı | `EncryptedSessionStoreTest` |
| Token loglanmaz | `AuthToken.toString()` maskeli; token URL'de değil `Authorization` başlığında; debug HTTP logunda başlık gizli; release'de HTTP logu yok | `AuthTokenTest`, `ApiParsingTest` |
| CSRF / giriş taklidi | Tek kullanımlık `state` (10 dk), sabit zamanlı karşılaştırma | `AuthRepositoryImplTest` |
| Yalnızca HTTPS | `network_security_config` açık metni kapatır; indirmeler yalnızca `https://` kaynaklardan | `MediaDownloadPlannerTest` |
| Gereksiz veri toplanmaz | Analitik/reklam SDK'sı yok; sunucu veri saklamaz | — |
| Veriler silinebilir | Ayarlar > Tüm verileri sil: oturum, tercihler, favoriler, son bakılanlar, indirme geçmişi, görsel önbelleği; isteğe bağlı olarak Profins'in galeriye kaydettiği dosyalar. Arka plan işleri de kapanır | `AuthUseCasesTest`, `DownloadRepositoryImplTest`, `SettingsScreenTest` |

## Dışa açık girdiler

- **Paylaşım menüsü (ACTION_SEND):** yalnızca `content://` adresleri ve yalnızca görsel/video türleri kabul edilir.
  Uygulamanın kendi sağlayıcılarına işaret eden adresler reddedilir (kötü niyetli bir uygulamanın Profins'in
  özel dosyalarını galeriye kopyalatmasını önler). Test: `SharedMediaIntentTest`.
- **Derin bağlantı `profins://auth/callback`:** `state` doğrulanmadan hiçbir ağ çağrısı yapılmaz.
- **Bildirimden profil açma:** dışarıdan gelen değer yalnızca geçerli bir kullanıcı adıysa kullanılır.
- **Kullanıcı adı araması:** `^[a-z0-9._]{1,30}$` dışındaki girdiler API'ye gönderilmez. Test: `InstagramRepositoryImplTest`.

## Backend

- `/docs`, `/redoc`, `/openapi.json` kapalı.
- 16 KB üstü istek gövdesi 413; callback parametrelerinde uzunluk sınırı.
- Güvenlik başlıkları (HSTS, nosniff, no-referrer, CSP, X-Frame-Options); `/auth/*` yanıtları `no-store`.
- `/auth/exchange` ve `/auth/refresh` için IP başına dakikalık hız sınırı (`PROFINS_RATE_LIMIT_PER_MINUTE`).
- Meta veri silme ve yetki kaldırma geri çağrıları `signed_request` HMAC doğrulamalı.
- Testler: `backend/tests/test_api.py` (16 test).

## Senaryo testleri

| Senaryo | Beklenen davranış | Test |
| --- | --- | --- |
| İnternet yok | Profil ekranında açıklama ve "Tekrar dene"; indirme geri çekilerek yeniden denenir; token silinmez | `ProfileScreenTest`, `DownloadWorkerTest`, `AuthRepositoryImplTest` |
| Token geçersiz/iptal | Oturum kapanır, "Facebook ile bağlan" gösterilir | `InstagramRepositoryImplTest`, `ProfileScreenTest` |
| Hız sınırı | Açıklama gösterilir; Story Magnet çalışmayı durdurur | `InstagramRepositoryImplTest`, `MagnetUseCasesTest` |
| Kişisel/gizli hesap | "Yalnızca profesyonel hesaplar" açıklaması, tekrar dene yok | `ProfileScreenTest` |
| Telifli ses / indirme kapalı | "İndirilemez" olarak sayılır | `MediaDownloadPlannerTest`, `ProfileViewModelTest` |
| Depolama izni reddi (Android 8-9) | İndirme "izin gerekli" hatasıyla biter, uygulama çökmez | `DownloadWorkerTest` |
| Bildirim izni reddi | Bildirim atlanır, iş devam eder | `MagnetNotifierTest` |
| Kaynak süresi dolmuş (403/404) | Boşuna yeniden denenmez | `DownloadWorkerTest` |

## Bilinen sınırlar

- Uygulama gerçek cihazda/emülatörde açılarak test edilmedi; testler JVM ve Robolectric üzerinde çalışıyor.
- Backend için sertifika sabitleme (pinning) eklenmedi: sertifika yenilemelerinde uygulamayı kilitleme riski var;
  yayın öncesi alan adı kesinleşince değerlendirilecek.
- Hız sınırı bellek içidir; birden çok sunucu örneğinde her örnek ayrı sayar.
