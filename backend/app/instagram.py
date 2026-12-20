"""Instagram girişi (Business Login for Instagram) token işlemleri.

Facebook girişinden ayrı bir Instagram App ID / App Secret çifti kullanır (Meta panelinde
Instagram > API setup with Instagram login). Secret yalnızca burada kullanılır; hiçbir token saklanmaz.
"""

import httpx

from .config import Settings
from .meta import MetaError, Token


class InstagramClient:
    def __init__(self, settings: Settings, http: httpx.AsyncClient):
        self._settings = settings
        self._http = http

    async def _request(self, method: str, url: str, **kwargs) -> dict:
        try:
            response = await self._http.request(method, url, timeout=15.0, **kwargs)
        except httpx.HTTPError as exc:
            raise MetaError("Instagram sunucusuna ulaşılamadı") from exc
        try:
            body = response.json()
        except ValueError as exc:
            raise MetaError("Instagram geçersiz yanıt döndürdü") from exc
        if response.status_code != 200:
            # api.instagram.com {"error_type", "code", "error_message"}; graph.instagram.com {"error": {...}}
            error = body.get("error", body) if isinstance(body, dict) else {}
            if not isinstance(error, dict):
                error = {}
            code = error.get("code")
            message = error.get("message") or error.get("error_message") or "Token alınamadı"
            status = 401 if response.status_code == 400 or code in (100, 190) else 502
            raise MetaError(message, status, code if isinstance(code, int) else None)
        return body

    @staticmethod
    def _token(body: dict) -> Token:
        if "access_token" not in body:
            raise MetaError("Instagram token döndürmedi")
        return Token(
            access_token=body["access_token"],
            token_type=body.get("token_type", "bearer"),
            expires_in=body.get("expires_in"),
        )

    async def exchange_code(self, code: str) -> Token:
        """Yetki kodu -> kısa ömürlü token -> uzun ömürlü (60 gün) token."""
        s = self._settings
        body = await self._request(
            "POST",
            f"{s.instagram_api_base_url.rstrip('/')}/oauth/access_token",
            data={
                "client_id": s.instagram_app_id,
                "client_secret": s.instagram_app_secret.get_secret_value(),
                "grant_type": "authorization_code",
                "redirect_uri": s.instagram_redirect_uri,
                # Instagram yönlendirmede kodun sonuna "#_" ekleyebilir.
                "code": code.removesuffix("#_"),
            },
        )
        # Yanıt {"data": [{...}]} ya da düz nesne olabilir.
        if isinstance(body.get("data"), list) and body["data"]:
            body = body["data"][0]
        short = self._token(body)
        long = await self._request(
            "GET",
            f"{s.instagram_graph_base_url.rstrip('/')}/access_token",
            params={
                "grant_type": "ig_exchange_token",
                "client_secret": s.instagram_app_secret.get_secret_value(),
                "access_token": short.access_token,
            },
        )
        return self._token(long)

    async def refresh(self, access_token: str) -> Token:
        """En az 24 saatlik, süresi dolmamış uzun ömürlü token'ı 60 gün daha uzatır."""
        s = self._settings
        body = await self._request(
            "GET",
            f"{s.instagram_graph_base_url.rstrip('/')}/refresh_access_token",
            params={"grant_type": "ig_refresh_token", "access_token": access_token},
        )
        return self._token(body)
