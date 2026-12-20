# Meta App Review ve kurulum notları

## 1. Meta geliştirici uygulamasını oluşturma (senin hesabınla)

1. https://developers.facebook.com/apps → **Uygulama oluştur** → kullanım durumu: "Diğer" → tür: **İşletme**.
2. **Facebook Login for Business** ve **Instagram Graph API (Facebook Login ile)** ürünlerini ekle.
3. Ayarlar > Temel:
   - Gizlilik politikası URL'si: `https://<backend>/privacy`
   - Kullanım koşulları URL'si: `https://<backend>/terms`
   - Veri silme: **Geri çağırma URL'si** `https://<backend>/meta/data-deletion`
     (alternatif: talimat URL'si `https://<backend>/data-deletion`)
   - Uygulama simgesi: `docs/release/icon-512.png` (1024 px gerekiyorsa aynı kaynaktan üretilir)
4. Facebook Login > Ayarlar > **Geçerli OAuth Yönlendirme URI'leri:** `https://<backend>/auth/callback`
5. Yetkiyi kaldırma geri çağırma URL'si: `https://<backend>/meta/deauthorize`
6. App ID'yi uygulamaya (`PROFINS_META_APP_ID`), App Secret'ı yalnızca backend'e (`PROFINS_META_APP_SECRET`) ver.
7. Geliştirme modunda **Uygulama Rolleri > Test kullanıcıları/Testçiler** bölümüne kendi hesabını ekle; App Review
   onaylanana kadar yalnızca bu hesaplar giriş yapabilir.

## 1b. Instagram ile giriş (isteğe bağlı, Facebook Sayfası gerekmez)

1. Panelde **Instagram > API setup with Instagram login** bölümünü aç. Burada ayrı bir **Instagram App ID** ve
   **Instagram App Secret** görünür.
2. **Set up Instagram business login** → **Business login settings**:
   - OAuth redirect URI: `https://<backend>/auth/instagram/callback`
   - Deauthorize callback URL: `https://<backend>/meta/deauthorize`
   - Data deletion request URL: `https://<backend>/meta/data-deletion`
3. Instagram App ID'yi uygulamaya (`PROFINS_INSTAGRAM_APP_ID`), Instagram App Secret'ı yalnızca backend'e
   (`PROFINS_INSTAGRAM_APP_SECRET`) ver.
4. Geliştirme modunda giriş yapacak Instagram hesabını **App roles > Roles > Instagram testers** ile ekle ve
   Instagram'da Ayarlar > Web sitesi izinleri > Tester davetleri bölümünden kabul et.
5. İstenen izin: yalnızca `instagram_business_basic`. Bu girişle Business Discovery (başka hesapları arama) yoktur.

## 2. İstenecek izinler ve gerekçeleri (Advanced Access)

| İzin | Profins'te nerede kullanılıyor | İnceleme için açıklama |
| --- | --- | --- |
| `instagram_basic` | Kendi profil, gönderi, Reels ve hikâyeler; Business Discovery | "Kullanıcı kendi profesyonel hesabının medyasını görüntüler ve cihazına arşivler; herkese açık profesyonel hesapları kullanıcı adıyla arar." |
| `pages_show_list` | Girişte bağlı Facebook Sayfasından Instagram hesabını bulmak | "Instagram profesyonel hesabı bir Sayfa üzerinden bağlıdır; kullanıcı hesabını seçebilsin diye Sayfa listesi okunur." |
| `pages_read_engagement` | `instagram_business_account` alanını okumak | "Sayfaya bağlı Instagram hesabının kimliğini okumak için gerekir; Sayfa içeriği okunmaz veya yayımlanmaz." |
| `business_management` | Business Manager üzerinden yönetilen Sayfalarda hesabı bulmak | "Sayfası Business Manager'da olan kullanıcıların hesabını bulmak için." |

İçerik yayımlama, yorum, mesaj veya reklam izni **istenmez**.

## 3. İnceleme için ekran kaydı (senaryo)

1. Uygulamayı ilk kez aç: tanıtım ekranları → "Facebook ile bağlan".
2. Facebook giriş ve izin ekranı (izinlerin tek tek görünmesi önemli) → uygulamaya dönüş, ana sayfada bağlı hesap.
3. Ana sayfadaki hesap kartı → kendi profil: Gönderiler, Reels, Hikâyeler sekmeleri → bir gönderiyi indir → İndirilenler.
4. Ara → herkese açık bir işletme hesabı (ör. `@nasa`) → profil → favoriye ekle.
5. Favoriler → bildirim ve otomatik kaydet anahtarları; Ayarlar → Story Magnet sıklığı.
6. Ayarlar → Tüm verileri sil (verilerin silinebildiğini göstermek için).

Kayıtta Türkçe arayüz kullanılırsa inceleme notuna İngilizce kısa açıklama eklenmeli.

## 4. Business Verification

Advanced Access için Meta, işletme doğrulaması ister (şirket belgesi veya vergi kaydı). Süre Meta'ya bağlıdır;
onaya kadar uygulama yalnızca test kullanıcılarıyla çalışır.
