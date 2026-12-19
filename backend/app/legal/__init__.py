"""Herkese açık gizlilik politikası, kullanım koşulları ve veri silme sayfaları (Play ve Meta bu adresleri ister)."""

import html
import json
from functools import lru_cache
from pathlib import Path

TITLES = {
    "privacy": {"tr": "Gizlilik Politikası", "en": "Privacy Policy"},
    "terms": {"tr": "Kullanım Koşulları", "en": "Terms of Use"},
    "data-deletion": {"tr": "Verilerini silme", "en": "Deleting your data"},
}

DELETION = {
    "tr": [
        "Profins sunucusu kullanıcı verisi saklamaz; tüm veriler yalnızca senin cihazında tutulur.",
        "",
        "Verilerini silmek için",
        "• Uygulamada Ayarlar → Tüm verileri sil'e dokun. Oturum, favoriler, ayarlar, son bakılan hesaplar, önbellek ve indirme geçmişi silinir. İstersen Profins'in galeriye kaydettiği dosyaları da silebilirsin.",
        "• Ya da uygulamayı kaldır; Android uygulamanın tüm verilerini siler.",
        "• Profins'in Instagram/Facebook erişimini kaldırmak için Facebook → Ayarlar ve gizlilik → Ayarlar → Uygulamalar ve web siteleri bölümünden Profins'i kaldır. Meta bunu sunucumuza bildirir; sunucuda silinecek kayıt yoktur.",
    ],
    "en": [
        "The Profins server does not store user data; everything is kept only on your device.",
        "",
        "To delete your data",
        "• In the app, tap Settings → Delete all data. Your session, favourites, settings, recently viewed accounts, cache and download history are removed. You can also choose to delete the files Profins saved to your gallery.",
        "• Or uninstall the app; Android removes all of its data.",
        "• To remove Profins' access to Instagram/Facebook, remove Profins under Facebook → Settings & privacy → Settings → Apps and websites. Meta notifies our server; there is nothing stored there to delete.",
    ],
}


@lru_cache
def _texts() -> dict[str, list[str]]:
    return json.loads((Path(__file__).parent / "texts.json").read_text(encoding="utf-8"))


def lines(page: str, lang: str) -> list[str]:
    if page == "data-deletion":
        return DELETION[lang]
    return _texts()[f"{page}_{lang}"]


def render(page: str, lang: str, contact_email: str) -> str:
    title = TITLES[page][lang]
    body: list[str] = []
    in_list = False
    for raw in lines(page, lang):
        line = raw.strip()
        if line.startswith("• "):
            if not in_list:
                body.append("<ul>")
                in_list = True
            body.append(f"<li>{html.escape(line[2:])}</li>")
            continue
        if in_list:
            body.append("</ul>")
            in_list = False
        if not line:
            continue
        is_heading = len(line) < 48 and not line.endswith((".", ":", "?", "!"))
        body.append(f"<h2>{html.escape(line)}</h2>" if is_heading else f"<p>{html.escape(line)}</p>")
    if in_list:
        body.append("</ul>")
    contact_label = "İletişim" if lang == "tr" else "Contact"
    if contact_email:
        body.append(
            f'<p><strong>{contact_label}:</strong> <a href="mailto:{html.escape(contact_email)}">'
            f"{html.escape(contact_email)}</a></p>"
        )
    other = "en" if lang == "tr" else "tr"
    switch = "English" if lang == "tr" else "Türkçe"
    return f"""<!DOCTYPE html>
<html lang="{lang}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Profins · {html.escape(title)}</title>
<style>
body{{font:16px/1.6 system-ui,-apple-system,"Segoe UI",Roboto,sans-serif;max-width:720px;margin:0 auto;padding:32px 20px;color:#1b1b1f;background:#fffbff}}
h1{{font-size:28px;margin:0 0 4px}} h2{{font-size:18px;margin:28px 0 8px}} a{{color:#6750a4}}
.brand{{color:#6750a4;font-weight:700;letter-spacing:.5px}} nav{{margin:8px 0 24px;font-size:14px}}
@media (prefers-color-scheme:dark){{body{{background:#1c1b1f;color:#e6e1e5}} a,.brand{{color:#d0bcff}}}}
</style>
</head>
<body>
<div class="brand">PROFINS</div>
<h1>{html.escape(title)}</h1>
<nav><a href="?lang={other}">{switch}</a></nav>
{chr(10).join(body)}
</body>
</html>
"""
