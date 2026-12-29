from app.config import Settings


def test_secret_and_id_are_stripped(monkeypatch):
    monkeypatch.setenv("PROFINS_META_APP_ID", " 123 \n")
    monkeypatch.setenv("PROFINS_META_APP_SECRET", "  abc\n")
    s = Settings(_env_file=None)
    assert s.meta_app_id == "123"
    assert s.meta_app_secret.get_secret_value() == "abc"
