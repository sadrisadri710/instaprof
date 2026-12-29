import base64
import hashlib
import hmac
import json
from urllib.parse import parse_qs, urlparse

import httpx
import pytest
from fastapi.testclient import TestClient
from pydantic import SecretStr

from app.config import Settings, get_settings
from app.instagram import InstagramClient
from app.main import app, get_instagram_client, get_meta_client
from app.meta import MetaClient

SECRET = "test-secret"


def settings(**overrides) -> Settings:
    values = dict(
        meta_app_id="123",
        meta_app_secret=SecretStr(SECRET),
        public_base_url="https://api.profins.test",
        graph_api_version="v27.0",
    )
    values.update(overrides)
    return Settings(**values)


class FakeGraph:
    """Meta Graph API'nin token uç noktasını taklit eder ve gelen istekleri kaydeder."""

    def __init__(self):
        self.requests: list[httpx.Request] = []
        self.fail_code: int | None = None

    def __call__(self, request: httpx.Request) -> httpx.Response:
        self.requests.append(request)
        assert request.url.path == "/v27.0/oauth/access_token"
        params = dict(request.url.params)
        assert params["client_secret"] == SECRET
        if self.fail_code is not None:
            return httpx.Response(
                400, json={"error": {"message": "Invalid code", "code": self.fail_code}}
            )
        if params.get("grant_type") == "fb_exchange_token":
            return httpx.Response(
                200,
                json={
                    "access_token": f"long-{params['fb_exchange_token']}",
                    "token_type": "bearer",
                    "expires_in": 5183944,
                },
            )
        assert params["redirect_uri"] == "https://api.profins.test/auth/callback"
        return httpx.Response(200, json={"access_token": f"short-{params['code']}"})


@pytest.fixture
def graph():
    return FakeGraph()


@pytest.fixture
def client(graph):
    s = settings()
    http = httpx.AsyncClient(transport=httpx.MockTransport(graph))
    app.dependency_overrides[get_settings] = lambda: s
    app.dependency_overrides[get_meta_client] = lambda: MetaClient(s, http)
    with TestClient(app) as c:
        yield c
    app.dependency_overrides.clear()


def signed(payload: dict, secret: str = SECRET) -> str:
    body = base64.urlsafe_b64encode(json.dumps(payload).encode()).decode().rstrip("=")
    sig = hmac.new(secret.encode(), body.encode(), hashlib.sha256).digest()
    return base64.urlsafe_b64encode(sig).decode().rstrip("=") + "." + body


def test_health(client):
    assert client.get("/health").json() == {
        "status": "ok",
        "configured": True,
        "meta_app_id": "123",
        "meta_app_secret_length": len(SECRET),
        "instagram_configured": False,
    }
    assert SECRET not in client.get("/health").text


def test_exchange_returns_long_lived_token(client, graph):
    response = client.post("/auth/exchange", json={"code": "abc"})
    assert response.status_code == 200
    assert response.json() == {
        "access_token": "long-short-abc",
        "token_type": "bearer",
        "expires_in": 5183944,
    }
    assert len(graph.requests) == 2


def test_exchange_invalid_code_is_401(client, graph):
    graph.fail_code = 100
    response = client.post("/auth/exchange", json={"code": "bad"})
    assert response.status_code == 401
    assert response.json()["meta_code"] == 100


def test_exchange_rejects_empty_code(client):
    assert client.post("/auth/exchange", json={"code": ""}).status_code == 422


def test_refresh(client):
    response = client.post("/auth/refresh", json={"access_token": "tok"})
    assert response.status_code == 200
    assert response.json()["access_token"] == "long-tok"


def test_unconfigured_server_returns_503():
    app.dependency_overrides[get_settings] = lambda: settings(meta_app_id="")
    try:
        with TestClient(app) as c:
            assert c.post("/auth/exchange", json={"code": "x"}).status_code == 503
    finally:
        app.dependency_overrides.clear()


def test_callback_forwards_code_to_app(client):
    response = client.get(
        "/auth/callback", params={"code": "c1", "state": "s1"}, follow_redirects=False
    )
    assert response.status_code == 302
    location = urlparse(response.headers["location"])
    assert f"{location.scheme}://{location.netloc}{location.path}" == "profins://auth/callback"
    assert parse_qs(location.query) == {"code": ["c1"], "state": ["s1"]}


def test_callback_forwards_user_cancel(client):
    response = client.get(
        "/auth/callback",
        params={"error": "access_denied", "error_reason": "user_denied", "state": "s1"},
        follow_redirects=False,
    )
    query = parse_qs(urlparse(response.headers["location"]).query)
    assert query == {"error": ["user_denied"], "state": ["s1"]}


def test_data_deletion_valid_signature(client):
    response = client.post(
        "/meta/data-deletion",
        data={"signed_request": signed({"algorithm": "HMAC-SHA256", "user_id": "42", "issued_at": 1})},
    )
    assert response.status_code == 200
    body = response.json()
    assert body["url"].startswith("https://api.profins.test/meta/data-deletion/status?code=")
    assert len(body["confirmation_code"]) == 16
    status = client.get("/meta/data-deletion/status", params={"code": body["confirmation_code"]})
    assert status.json()["status"] == "completed"


def test_data_deletion_rejects_bad_signature(client):
    response = client.post(
        "/meta/data-deletion",
        data={"signed_request": signed({"algorithm": "HMAC-SHA256", "user_id": "42"}, "wrong")},
    )
    assert response.status_code == 400


def test_deauthorize(client):
    ok = client.post(
        "/meta/deauthorize", data={"signed_request": signed({"algorithm": "HMAC-SHA256"})}
    )
    assert ok.status_code == 200
    bad = client.post("/meta/deauthorize", data={"signed_request": "garbage"})
    assert bad.status_code == 400


def test_security_headers_and_no_store(client):
    response = client.post("/auth/refresh", json={"access_token": "tok"})
    assert response.headers["cache-control"] == "no-store"
    assert response.headers["x-content-type-options"] == "nosniff"
    assert response.headers["referrer-policy"] == "no-referrer"
    assert client.get("/docs").status_code == 404
    assert client.get("/openapi.json").status_code == 404


def test_oversized_body_is_rejected(client):
    response = client.post("/auth/exchange", content=b"x" * 20_000, headers={"content-type": "application/json"})
    assert response.status_code == 413


def test_callback_rejects_huge_params(client):
    response = client.get("/auth/callback", params={"state": "s" * 300}, follow_redirects=False)
    assert response.status_code == 422


def test_rate_limit_per_ip(graph):
    s = settings(rate_limit_per_minute=2)
    http = httpx.AsyncClient(transport=httpx.MockTransport(graph))
    app.dependency_overrides[get_settings] = lambda: s
    app.dependency_overrides[get_meta_client] = lambda: MetaClient(s, http)
    try:
        with TestClient(app) as c:
            codes = [c.post("/auth/refresh", json={"access_token": "t"}).status_code for _ in range(3)]
    finally:
        app.dependency_overrides.clear()
    assert codes == [200, 200, 429]


def test_rate_limiter_window():
    from app.main import RateLimiter

    limiter = RateLimiter()
    assert limiter.allow("ip", 1, now=0.0)
    assert not limiter.allow("ip", 1, now=30.0)
    assert limiter.allow("ip", 1, now=61.0)
    assert limiter.allow("other", 1, now=30.0)
    assert limiter.allow("ip", 0, now=61.0)


def test_legal_pages_are_public_html(client):
    for path in ("/privacy", "/terms", "/data-deletion"):
        response = client.get(path)
        assert response.status_code == 200
        assert response.headers["content-type"].startswith("text/html")
        assert "Profins" in response.text
    english = client.get("/privacy", params={"lang": "en"}).text
    assert "Privacy Policy" in english and 'lang="en"' in english
    assert "Gizlilik Politikası" in client.get("/privacy").text
    assert client.get("/privacy", params={"lang": "de"}).status_code == 422


def test_contact_email_is_shown_and_escaped():
    app.dependency_overrides[get_settings] = lambda: settings(contact_email="destek@profins.example")
    try:
        with TestClient(app) as c:
            assert "mailto:destek@profins.example" in c.get("/privacy").text
    finally:
        app.dependency_overrides.clear()


IG_SECRET = "ig-secret"


class FakeInstagram:
    """api.instagram.com ve graph.instagram.com token uçlarını taklit eder."""

    def __init__(self):
        self.requests: list[httpx.Request] = []
        self.fail = False

    def __call__(self, request: httpx.Request) -> httpx.Response:
        self.requests.append(request)
        if request.url.host == "api.instagram.com":
            assert request.url.path == "/oauth/access_token"
            form = parse_qs(request.content.decode())
            assert form["client_secret"] == [IG_SECRET]
            assert form["grant_type"] == ["authorization_code"]
            assert form["redirect_uri"] == ["https://api.profins.test/auth/instagram/callback"]
            if self.fail:
                return httpx.Response(
                    400, json={"error_type": "OAuthException", "code": 400, "error_message": "Invalid code"}
                )
            code = form["code"][0]
            return httpx.Response(200, json={"data": [{"access_token": f"short-{code}", "user_id": "1784"}]})
        params = dict(request.url.params)
        if request.url.path == "/access_token":
            assert params["grant_type"] == "ig_exchange_token"
            assert params["client_secret"] == IG_SECRET
            return httpx.Response(
                200, json={"access_token": f"long-{params['access_token']}", "token_type": "bearer", "expires_in": 5183944}
            )
        assert request.url.path == "/refresh_access_token"
        assert params["grant_type"] == "ig_refresh_token"
        return httpx.Response(200, json={"access_token": f"fresh-{params['access_token']}", "expires_in": 5183944})


@pytest.fixture
def ig():
    return FakeInstagram()


@pytest.fixture
def ig_client(graph, ig):
    s = settings(instagram_app_id="999", instagram_app_secret=SecretStr(IG_SECRET))
    http = httpx.AsyncClient(transport=httpx.MockTransport(ig))
    app.dependency_overrides[get_settings] = lambda: s
    app.dependency_overrides[get_instagram_client] = lambda: InstagramClient(s, http)
    with TestClient(app) as c:
        yield c
    app.dependency_overrides.clear()


def test_instagram_exchange_returns_long_lived_token(ig_client, ig):
    response = ig_client.post("/auth/instagram/exchange", json={"code": "abc#_"})
    assert response.status_code == 200
    assert response.json() == {"access_token": "long-short-abc", "token_type": "bearer", "expires_in": 5183944}
    assert [r.url.host for r in ig.requests] == ["api.instagram.com", "graph.instagram.com"]


def test_instagram_invalid_code_is_401(ig_client, ig):
    ig.fail = True
    response = ig_client.post("/auth/instagram/exchange", json={"code": "bad"})
    assert response.status_code == 401
    assert response.json()["detail"] == "Invalid code"


def test_instagram_refresh(ig_client):
    response = ig_client.post("/auth/instagram/refresh", json={"access_token": "tok"})
    assert response.status_code == 200
    assert response.json()["access_token"] == "fresh-tok"


def test_instagram_unconfigured_is_503(client):
    assert client.post("/auth/instagram/exchange", json={"code": "x"}).status_code == 503


def test_instagram_callback_strips_fragment_and_redirects(client):
    response = client.get(
        "/auth/instagram/callback", params={"code": "abc#_", "state": "s1"}, follow_redirects=False
    )
    assert response.status_code == 302
    location = urlparse(response.headers["location"])
    assert f"{location.scheme}://{location.netloc}{location.path}" == "profins://auth/callback"
    assert parse_qs(location.query) == {"state": ["s1"], "code": ["abc"]}


def test_data_deletion_accepts_instagram_signature(ig_client):
    response = ig_client.post(
        "/meta/data-deletion",
        data={"signed_request": signed({"algorithm": "HMAC-SHA256", "user_id": "1784", "issued_at": 1}, IG_SECRET)},
    )
    assert response.status_code == 200
    assert "confirmation_code" in response.json()
