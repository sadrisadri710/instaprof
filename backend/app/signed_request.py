"""Meta'nın veri silme ve yetki kaldırma geri çağrılarında gönderdiği signed_request doğrulaması."""

import base64
import hashlib
import hmac
import json


class InvalidSignedRequest(Exception):
    pass


def _b64decode(data: str) -> bytes:
    padding = "=" * (-len(data) % 4)
    return base64.urlsafe_b64decode(data + padding)


def parse_signed_request(signed_request: str, app_secret: str) -> dict:
    if not app_secret:
        raise InvalidSignedRequest("App secret yapılandırılmamış")
    try:
        encoded_sig, payload = signed_request.split(".", 1)
        signature = _b64decode(encoded_sig)
        data = json.loads(_b64decode(payload))
    except (ValueError, json.JSONDecodeError) as exc:
        raise InvalidSignedRequest("Biçim hatalı") from exc

    if not isinstance(data, dict) or str(data.get("algorithm", "")).upper() != "HMAC-SHA256":
        raise InvalidSignedRequest("Desteklenmeyen algoritma")

    expected = hmac.new(app_secret.encode(), payload.encode(), hashlib.sha256).digest()
    if not hmac.compare_digest(signature, expected):
        raise InvalidSignedRequest("İmza geçersiz")
    return data
