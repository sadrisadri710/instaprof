# Profins token servisi (FastAPI)

Meta App Secret'ı uygulamaya gömmemek için kullanılan küçük servis. Veritabanı yoktur;
token, medya veya kullanıcı verisi saklanmaz.

| Uç nokta | Görev |
| --- | --- |
| `GET /health` | Durum ve yapılandırma kontrolü |
| `GET /auth/callback` | Meta girişinden dönen kodu `profins://auth/callback` derin bağlantısına aktarır |
| `POST /auth/exchange` | `{"code"}` → uzun ömürlü (~60 gün) kullanıcı token'ı |
| `POST /auth/refresh` | `{"access_token"}` → yenilenmiş uzun ömürlü token |
| `POST /meta/data-deletion` | Meta'nın zorunlu veri silme geri çağrısı (signed_request doğrulanır) |
| `POST /meta/deauthorize` | Meta yetki kaldırma geri çağrısı |

## Çalıştırma

```bash
cp .env.example .env   # değerleri doldurun
pip install -r requirements-dev.txt
pytest
uvicorn app.main:app --reload
```

Docker: `docker build -t profins-backend . && docker run --env-file .env -p 8080:8080 profins-backend`

## Meta panel ayarları

- Facebook Login > Settings > Valid OAuth Redirect URIs: `<PUBLIC_BASE_URL>/auth/callback`
- Data Deletion Request URL: `<PUBLIC_BASE_URL>/meta/data-deletion`
- Deauthorize Callback URL: `<PUBLIC_BASE_URL>/meta/deauthorize`
