"""Uygulamadaki gizlilik politikası ve kullanım koşulları metinlerini backend'e kopyalar.

Tek kaynak uygulamanın strings.xml dosyalarıdır. Metin değişince depo kökünden çalıştırın:
    python backend/scripts/sync_legal.py
"""

import html
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "feature/settings/src/main/res"
TARGET = ROOT / "backend/app/legal/texts.json"


def read(folder: str, key: str) -> list[str]:
    source = (RES / folder / "strings.xml").read_text(encoding="utf-8")
    match = re.search(rf'<string name="legal_{key}_body">(.*?)</string>', source, re.S)
    if match is None:
        raise SystemExit(f"legal_{key}_body bulunamadı: {folder}")
    text = match.group(1).replace("\\'", "'").replace('\\"', '"').replace("\\@", "@")
    return html.unescape(text).split("\\n")


def main() -> None:
    texts = {
        f"{key}_{lang}": read(folder, key)
        for lang, folder in (("tr", "values-tr"), ("en", "values"))
        for key in ("privacy", "terms")
    }
    TARGET.write_text(json.dumps(texts, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"{TARGET.relative_to(ROOT)} güncellendi")


if __name__ == "__main__":
    main()
