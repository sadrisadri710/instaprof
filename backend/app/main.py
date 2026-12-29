"""Profins token servisi.

Tek görevi Meta App Secret'ı cihaza koymadan OAuth kodunu token'a çevirmek ve token'ı uzatmaktır.
Hiçbir token, medya veya kullanıcı verisi saklanmaz.
"""

import hashlib
import time
from collections import defaultdict, deque
from collections.abc import AsyncIterator
from contextlib import asynccontextmanager
from typing import Annotated
from urllib.parse import urlencode

import httpx
from fastapi import Depends, FastAPI, Form, HTTPException, Query, Request
from fastapi.responses import HTMLResponse, JSONResponse, RedirectResponse
from pydantic import BaseModel, Field

from . import legal
from .config import Settings, get_settings
from .instagram import InstagramClient
from .meta import MetaClient, MetaError
from .signed_request import InvalidSignedRequest, parse_signed_request


@asynccontextmanager
async def lifespan(app: FastAPI) -> AsyncIterator[None]:
    async with httpx.AsyncClient() as client:
        app.state.http = client
        app.state.limiter = RateLimiter()
        yield


# Belgeleme uçları kapalı: bu servis yalnızca uygulamanın kullandığı birkaç uç sunar.
app = FastAPI(
    title="Profins Token Service",
    version="0.1.0",
    lifespan=lifespan,
    docs_url=None,
    redoc_url=None,
    openapi_url=None,
)

MAX_BODY_BYTES = 16 * 1024

SECURITY_HEADERS = {
    "X-Content-Type-Options": "nosniff",
    "Referrer-Policy": "no-referrer",
    "X-Frame-Options": "DENY",
    "Strict-Transport-Security": "max-age=31536000; includeSubDomains",
    "Content-Security-Policy": "default-src 'none'; style-src 'unsafe-inline'; frame-ancestors 'none'",
}


@app.middleware("http")
async def harden(request: Request, call_next):
    length = request.headers.get("content-length")
    if length is not None and (not length.isdigit() or int(length) > MAX_BODY_BYTES):
        return JSONResponse(status_code=413, content={"detail": "İstek çok büyük"})
    response = await call_next(request)
    for name, value in SECURITY_HEADERS.items():
        response.headers.setdefault(name, value)
    if request.url.path.startswith("/auth/"):
        # Token içeren yanıtlar hiçbir önbellekte tutulmamalı.
        response.headers["Cache-Control"] = "no-store"
    return response


class RateLimiter:
    """Bellek içi kayan pencere. Tek örnekli küçük servis için yeterli; birden çok örnekte her biri ayrı sayar."""

    def __init__(self) -> None:
        self._hits: dict[str, deque[float]] = defaultdict(deque)

    def allow(self, key: str, limit: int, window: float = 60.0, now: float | None = None) -> bool:
        if limit <= 0:
            return True
        now = time.monotonic() if now is None else now
        hits = self._hits[key]
        while hits and now - hits[0] >= window:
            hits.popleft()
        if len(hits) >= limit:
            return False
        hits.append(now)
        return True


def client_ip(request: Request, settings: Settings) -> str:
    if settings.trust_forwarded_for:
        forwarded = request.headers.get("x-forwarded-for", "")
        if forwarded:
            return forwarded.split(",")[0].strip()
    return request.client.host if request.client else "unknown"


def rate_limit(request: Request, settings: Annotated[Settings, Depends(get_settings)]) -> None:
    limiter: RateLimiter = request.app.state.limiter
    if not limiter.allow(client_ip(request, settings), settings.rate_limit_per_minute):
        raise HTTPException(status_code=429, detail="Çok fazla istek; biraz sonra tekrar dene")


def get_meta_client(
    request: Request, settings: Annotated[Settings, Depends(get_settings)]
) -> MetaClient:
    if not settings.is_configured:
        raise HTTPException(status_code=503, detail="Sunucu Meta bilgileriyle yapılandırılmamış")
    return MetaClient(settings, request.app.state.http)


def get_instagram_client(
    request: Request, settings: Annotated[Settings, Depends(get_settings)]
) -> InstagramClient:
    if not settings.is_instagram_configured:
        raise HTTPException(status_code=503, detail="Sunucu Instagram girişi için yapılandırılmamış")
    return InstagramClient(settings, request.app.state.http)


class ExchangeRequest(BaseModel):
    code: str = Field(min_length=1, max_length=2048)


class RefreshRequest(BaseModel):
    access_token: str = Field(min_length=1, max_length=4096)


class TokenResponse(BaseModel):
    access_token: str
    token_type: str
    expires_in: int | None


@app.exception_handler(MetaError)
async def meta_error_handler(_: Request, exc: MetaError) -> JSONResponse:
    return JSONResponse(
        status_code=exc.status_code,
        content={"detail": exc.message, "meta_code": exc.meta_code},
    )


@app.get("/health")
async def health(settings: Annotated[Settings, Depends(get_settings)]) -> dict:
    return {
        "status": "ok",
        "configured": settings.is_configured,
        # Kurulum hatalarını ayıklamak için: App ID herkese açıktır; anahtarın yalnızca uzunluğu
        # gösterilir (Meta App Secret 32 karakterdir), değeri asla gösterilmez.
        "meta_app_id": settings.meta_app_id,
        "meta_app_secret_length": len(settings.meta_app_secret.get_secret_value()),
        "instagram_configured": settings.is_instagram_configured,
    }


@app.get("/auth/callback")
async def auth_callback(
    settings: Annotated[Settings, Depends(get_settings)],
    code: Annotated[str | None, Query(max_length=2048)] = None,
    state: Annotated[str | None, Query(max_length=256)] = None,
    error: Annotated[str | None, Query(max_length=256)] = None,
    error_reason: Annotated[str | None, Query(max_length=256)] = None,
) -> RedirectResponse:
    """Meta girişten sonra buraya döner; kodu hiç kullanmadan uygulamanın derin bağlantısına aktarır."""
    return _redirect_to_app(settings, code, state, error, error_reason)


@app.get("/auth/instagram/callback")
async def instagram_callback(
    settings: Annotated[Settings, Depends(get_settings)],
    code: Annotated[str | None, Query(max_length=2048)] = None,
    state: Annotated[str | None, Query(max_length=256)] = None,
    error: Annotated[str | None, Query(max_length=256)] = None,
    error_reason: Annotated[str | None, Query(max_length=256)] = None,
) -> RedirectResponse:
    """Instagram girişi aynı derin bağlantıya döner; uygulama hangi girişi başlattığını kendisi bilir."""
    return _redirect_to_app(settings, code.removesuffix("#_") if code else None, state, error, error_reason)


def _redirect_to_app(
    settings: Settings, code: str | None, state: str | None, error: str | None, error_reason: str | None
) -> RedirectResponse:
    params: dict[str, str] = {}
    if state:
        params["state"] = state
    if code and not error:
        params["code"] = code
    else:
        params["error"] = error_reason or error or "unknown_error"
    return RedirectResponse(f"{settings.app_redirect_uri}?{urlencode(params)}", status_code=302)


@app.post("/auth/exchange", response_model=TokenResponse, dependencies=[Depends(rate_limit)])
async def exchange(
    body: ExchangeRequest, meta: Annotated[MetaClient, Depends(get_meta_client)]
) -> TokenResponse:
    token = await meta.exchange_code(body.code)
    return TokenResponse(**token.__dict__)


@app.post("/auth/refresh", response_model=TokenResponse, dependencies=[Depends(rate_limit)])
async def refresh(
    body: RefreshRequest, meta: Annotated[MetaClient, Depends(get_meta_client)]
) -> TokenResponse:
    token = await meta.extend(body.access_token)
    return TokenResponse(**token.__dict__)


@app.post("/auth/instagram/exchange", response_model=TokenResponse, dependencies=[Depends(rate_limit)])
async def instagram_exchange(
    body: ExchangeRequest, instagram: Annotated[InstagramClient, Depends(get_instagram_client)]
) -> TokenResponse:
    token = await instagram.exchange_code(body.code)
    return TokenResponse(**token.__dict__)


@app.post("/auth/instagram/refresh", response_model=TokenResponse, dependencies=[Depends(rate_limit)])
async def instagram_refresh(
    body: RefreshRequest, instagram: Annotated[InstagramClient, Depends(get_instagram_client)]
) -> TokenResponse:
    token = await instagram.refresh(body.access_token)
    return TokenResponse(**token.__dict__)


def _verify(signed_request: str, settings: Settings) -> dict:
    """Facebook girişi Meta App Secret, Instagram girişi Instagram App Secret ile imzalar."""
    secrets = [settings.meta_app_secret.get_secret_value(), settings.instagram_app_secret.get_secret_value()]
    last_error: InvalidSignedRequest | None = None
    for secret in filter(None, secrets):
        try:
            return parse_signed_request(signed_request, secret)
        except InvalidSignedRequest as exc:
            last_error = exc
    raise HTTPException(status_code=400, detail=str(last_error or "İmza doğrulanamadı"))


@app.post("/meta/data-deletion")
async def data_deletion(
    settings: Annotated[Settings, Depends(get_settings)],
    signed_request: Annotated[str, Form()],
) -> dict:
    """Meta'nın zorunlu veri silme geri çağrısı. Sunucu kullanıcı verisi tutmadığı için silinecek kayıt yok."""
    data = _verify(signed_request, settings)
    user_id = str(data.get("user_id", ""))
    confirmation = hashlib.sha256(f"{user_id}:{data.get('issued_at', '')}".encode()).hexdigest()[:16]
    status_url = f"{settings.public_base_url.rstrip('/')}/meta/data-deletion/status?code={confirmation}"
    return {"url": status_url, "confirmation_code": confirmation}


@app.get("/meta/data-deletion/status")
async def data_deletion_status(code: Annotated[str, Query(max_length=64)]) -> dict:
    return {
        "confirmation_code": code,
        "status": "completed",
        "message": "Profins sunucusu kullanıcı verisi saklamaz. Cihazdaki veriler uygulama "
        "içinden Ayarlar > Tüm verileri sil ile silinir.",
    }


@app.post("/meta/deauthorize")
async def deauthorize(
    settings: Annotated[Settings, Depends(get_settings)],
    signed_request: Annotated[str, Form()],
) -> dict:
    _verify(signed_request, settings)
    return {"status": "ok"}


def _legal_page(page: str, lang: str, settings: Settings) -> HTMLResponse:
    return HTMLResponse(legal.render(page, lang, settings.contact_email))


Lang = Annotated[str, Query(pattern="^(tr|en)$")]


@app.get("/privacy", response_class=HTMLResponse)
async def privacy(settings: Annotated[Settings, Depends(get_settings)], lang: Lang = "tr") -> HTMLResponse:
    """Play Console ve Meta panelindeki "Privacy Policy URL"."""
    return _legal_page("privacy", lang, settings)


@app.get("/terms", response_class=HTMLResponse)
async def terms(settings: Annotated[Settings, Depends(get_settings)], lang: Lang = "tr") -> HTMLResponse:
    return _legal_page("terms", lang, settings)


@app.get("/data-deletion", response_class=HTMLResponse)
async def data_deletion_page(settings: Annotated[Settings, Depends(get_settings)], lang: Lang = "tr") -> HTMLResponse:
    """Meta panelindeki "Data Deletion Instructions URL" ve Play veri güvenliği formu için."""
    return _legal_page("data-deletion", lang, settings)
