"""Profins token servisi.

Tek görevi Meta App Secret'ı cihaza koymadan OAuth kodunu token'a çevirmek ve token'ı uzatmaktır.
Hiçbir token, medya veya kullanıcı verisi saklanmaz.
"""

import hashlib
from collections.abc import AsyncIterator
from contextlib import asynccontextmanager
from typing import Annotated
from urllib.parse import urlencode

import httpx
from fastapi import Depends, FastAPI, Form, HTTPException, Query, Request
from fastapi.responses import JSONResponse, RedirectResponse
from pydantic import BaseModel, Field

from .config import Settings, get_settings
from .meta import MetaClient, MetaError
from .signed_request import InvalidSignedRequest, parse_signed_request


@asynccontextmanager
async def lifespan(app: FastAPI) -> AsyncIterator[None]:
    async with httpx.AsyncClient() as client:
        app.state.http = client
        yield


app = FastAPI(title="Profins Token Service", version="0.1.0", lifespan=lifespan)


def get_meta_client(
    request: Request, settings: Annotated[Settings, Depends(get_settings)]
) -> MetaClient:
    if not settings.is_configured:
        raise HTTPException(status_code=503, detail="Sunucu Meta bilgileriyle yapılandırılmamış")
    return MetaClient(settings, request.app.state.http)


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
    return {"status": "ok", "configured": settings.is_configured}


@app.get("/auth/callback")
async def auth_callback(
    settings: Annotated[Settings, Depends(get_settings)],
    code: str | None = None,
    state: str | None = None,
    error: str | None = None,
    error_reason: str | None = None,
) -> RedirectResponse:
    """Meta girişten sonra buraya döner; kodu hiç kullanmadan uygulamanın derin bağlantısına aktarır."""
    params: dict[str, str] = {}
    if state:
        params["state"] = state
    if code and not error:
        params["code"] = code
    else:
        params["error"] = error_reason or error or "unknown_error"
    return RedirectResponse(f"{settings.app_redirect_uri}?{urlencode(params)}", status_code=302)


@app.post("/auth/exchange", response_model=TokenResponse)
async def exchange(
    body: ExchangeRequest, meta: Annotated[MetaClient, Depends(get_meta_client)]
) -> TokenResponse:
    token = await meta.exchange_code(body.code)
    return TokenResponse(**token.__dict__)


@app.post("/auth/refresh", response_model=TokenResponse)
async def refresh(
    body: RefreshRequest, meta: Annotated[MetaClient, Depends(get_meta_client)]
) -> TokenResponse:
    token = await meta.extend(body.access_token)
    return TokenResponse(**token.__dict__)


def _verify(signed_request: str, settings: Settings) -> dict:
    try:
        return parse_signed_request(signed_request, settings.meta_app_secret.get_secret_value())
    except InvalidSignedRequest as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc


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
