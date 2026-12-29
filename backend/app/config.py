"""Uygulama ayarları. Tüm sırlar ortam değişkenlerinden okunur; koda gömülmez."""

from functools import lru_cache

from pydantic import Field, SecretStr, field_validator
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_prefix="PROFINS_", env_file=".env", extra="ignore")

    meta_app_id: str = Field(default="", description="Meta uygulama kimliği (herkese açık)")
    meta_app_secret: SecretStr = Field(default=SecretStr(""), description="Meta App Secret (gizli)")
    graph_api_version: str = Field(default="v27.0")
    graph_base_url: str = Field(default="https://graph.facebook.com")
    # Meta panelinde "Valid OAuth Redirect URIs" alanına yazılan adres: <public_base_url>/auth/callback
    public_base_url: str = Field(default="http://localhost:8000")
    # Uygulamanın yakaladığı derin bağlantı.
    app_redirect_uri: str = Field(default="profins://auth/callback")
    # IP başına dakikadaki /auth/exchange ve /auth/refresh isteği; 0 sınırı kapatır.
    # Gizlilik politikası sayfasında gösterilecek iletişim adresi (Play ve Meta zorunlu tutar).
    contact_email: str = Field(default="")
    rate_limit_per_minute: int = Field(default=30, ge=0)
    # Yalnızca güvenilen bir ters vekil (ör. Cloud Run) arkasındaysa X-Forwarded-For okunur.
    trust_forwarded_for: bool = Field(default=False)

    # Instagram girişi (isteğe bağlı): Meta panelinde Instagram > API setup with Instagram login.
    instagram_app_id: str = Field(default="", description="Instagram App ID (herkese açık)")
    instagram_app_secret: SecretStr = Field(default=SecretStr(""), description="Instagram App Secret (gizli)")
    instagram_api_base_url: str = Field(default="https://api.instagram.com")
    instagram_graph_base_url: str = Field(default="https://graph.instagram.com")

    @field_validator("*", mode="before")
    @classmethod
    def _strip(cls, value: object) -> object:
        # Panelden kopyalanan değerlerde baştaki/sondaki boşluk veya satır sonu Meta'da
        # "Error validating client secret" hatasına yol açar.
        return value.strip() if isinstance(value, str) else value

    @property
    def instagram_redirect_uri(self) -> str:
        return f"{self.public_base_url.rstrip('/')}/auth/instagram/callback"

    @property
    def is_instagram_configured(self) -> bool:
        return bool(self.instagram_app_id and self.instagram_app_secret.get_secret_value())

    @property
    def oauth_redirect_uri(self) -> str:
        return f"{self.public_base_url.rstrip('/')}/auth/callback"

    @property
    def is_configured(self) -> bool:
        return bool(self.meta_app_id and self.meta_app_secret.get_secret_value())


@lru_cache
def get_settings() -> Settings:
    return Settings()
