"""Meta Graph API ile token işlemleri. App Secret yalnızca burada kullanılır."""

from dataclasses import dataclass

import httpx

from .config import Settings


class MetaError(Exception):
    """Meta'nın döndürdüğü veya ağdan kaynaklanan hata."""

    def __init__(self, message: str, status_code: int = 502, meta_code: int | None = None):
        super().__init__(message)
        self.message = message
        self.status_code = status_code
        self.meta_code = meta_code


@dataclass(frozen=True)
class Token:
    access_token: str
    token_type: str
    expires_in: int | None


class MetaClient:
    def __init__(self, settings: Settings, http: httpx.AsyncClient):
        self._settings = settings
        self._http = http

    @property
    def _token_url(self) -> str:
        s = self._settings
        return f"{s.graph_base_url.rstrip('/')}/{s.graph_api_version}/oauth/access_token"

    async def _get_token(self, params: dict[str, str]) -> Token:
        try:
            response = await self._http.get(self._token_url, params=params, timeout=15.0)
        except httpx.HTTPError as exc:
            raise MetaError("Meta sunucusuna ulaşılamadı") from exc

        try:
            body = response.json()
        except ValueError as exc:
            raise MetaError("Meta geçersiz yanıt döndürdü") from exc

        if response.status_code != 200 or "access_token" not in body:
            error = body.get("error", {}) if isinstance(body, dict) else {}
            code = error.get("code")
            # 100 / 190: geçersiz veya süresi dolmuş kod/token -> istemci hatası
            status = 401 if code in (100, 190) else 502
            raise MetaError(error.get("message", "Token alınamadı"), status, code)

        return Token(
            access_token=body["access_token"],
            token_type=body.get("token_type", "bearer"),
            expires_in=body.get("expires_in"),
        )

    async def exchange_code(self, code: str) -> Token:
        """Yetki kodunu kısa ömürlü token'a, onu da uzun ömürlü (yaklaşık 60 gün) token'a çevirir."""
        s = self._settings
        short = await self._get_token(
            {
                "client_id": s.meta_app_id,
                "client_secret": s.meta_app_secret.get_secret_value(),
                "redirect_uri": s.oauth_redirect_uri,
                "code": code,
            }
        )
        return await self.extend(short.access_token)

    async def extend(self, access_token: str) -> Token:
        """Geçerli bir kullanıcı token'ını uzun ömürlü token ile değiştirir."""
        s = self._settings
        return await self._get_token(
            {
                "grant_type": "fb_exchange_token",
                "client_id": s.meta_app_id,
                "client_secret": s.meta_app_secret.get_secret_value(),
                "fb_exchange_token": access_token,
            }
        )
