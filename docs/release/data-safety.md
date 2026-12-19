# Play Console: Veri güvenliği formu yanıtları

Kaynak: kod tabanı (bkz. `docs/SECURITY.md`). Form yayından önce bu yanıtlarla doldurulur.

| Soru | Yanıt | Gerekçe |
| --- | --- | --- |
| Uygulama kullanıcı verisi topluyor veya paylaşıyor mu? | **Hayır (toplanmıyor).** | Veriler cihazdan geliştiriciye/sunucuya aktarılmaz. Token servisi yalnızca kodu token'a çevirip yanıtlar, hiçbir şey saklamaz. Google'ın tanımına göre yalnızca cihazda işlenen ve cihazdan çıkmayan veri "toplanan" sayılmaz. |
| Aktarım sırasında şifreleniyor mu? | Evet | Tüm bağlantılar HTTPS; açık metin trafik kapalı. |
| Kullanıcı verilerinin silinmesini isteyebilir mi? | Evet | Ayarlar > Tüm verileri sil; ayrıca `https://<backend>/data-deletion` sayfası. |
| Hesap oluşturma | Hayır (uygulamaya özel hesap yok) | Giriş Facebook Login ile; uygulama hesap oluşturmaz. Hesap silme URL'si gerekmez, yine de `/data-deletion` sayfası verilebilir. |

Not: Token servisi, Meta'dan gelen erişim token'ını cihaza iletirken bir an için işler (saklamaz). Google'ın
"geçici işleme (ephemeral processing)" istisnası bu durumu kapsar. Formu doldururken bu not "Ek bilgiler"e eklenebilir.

## İzinler ve gerekçeleri

| İzin | Neden |
| --- | --- |
| `INTERNET` | Meta Graph API ve token servisi |
| `POST_NOTIFICATIONS` (13+) | Büyük indirmelerin ilerlemesi ve Story Magnet bildirimleri; reddedilirse uygulama çalışmaya devam eder |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC` | 20 MB üstü videoların indirilmesi (WorkManager ön plan işi). Play Console'da "Ön plan hizmeti" beyanında: kullanıcının başlattığı medya indirmesi |
| `WRITE_EXTERNAL_STORAGE` (yalnızca Android 8-9, `maxSdkVersion=28`) | Galeriye kayıt; Android 10+ MediaStore izin istemez |
