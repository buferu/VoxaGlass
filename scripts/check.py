"""Check resources and all catalog records with only the Python standard library."""
from pathlib import Path
import hashlib
import json
import re
import xml.etree.ElementTree as ET
import zipfile

base = Path(__file__).resolve().parents[1]
res = base / "androidApp/src/main/res"
locales = "en ru es de fr pt it pl uk tr ja ko zh ar".split()
keys = None
for language in locales:
    folder = "values" if language == "en" else f"values-{language}"
    xml = ET.parse(res / folder / "strings.xml")
    values = {}
    for entry in xml.findall("string"):
        name = entry.attrib["name"]
        assert name not in values and (entry.text or "").strip(), (language, name)
        values[name] = sorted(re.findall(r"%\d+\$[sdif]", entry.text))
    if keys is None:
        keys = values
    assert keys == values, language
print(f"{len(keys)} resource keys x {len(locales)} locales")
index = json.loads((base / "catalog/index.json").read_text(encoding="utf-8"))
assert index["schemaVersion"] == 2
seen = set()
for kind in ("scripts", "voices"):
    for row in index[kind]:
        assert row["id"] not in seen and re.fullmatch(r"[a-z0-9_-]+", row["id"])
        seen.add(row["id"])
        path = base / "catalog" / kind / (row["id"] + (".asuf" if kind == "scripts" else ".vpack"))
        assert row["downloadUrl"].endswith("/catalog/" + kind + "/" + path.name)
        assert hashlib.sha256(path.read_bytes()).hexdigest() == row["sha256"]
        with zipfile.ZipFile(path) as archive:
            assert archive.testzip() is None
            if kind == "scripts":
                assert json.loads(archive.read("manifest.json"))["version"] == 1
                book = json.loads(archive.read("notebook.json"))
                assert len(book["cells"]) == row["cellsCount"]
                assert all(cell["text"].strip() for cell in book["cells"])
            else:
                assert {"model.onnx", "tokens.txt", "voice.json"} <= set(archive.namelist())
                assert json.loads(archive.read("voice.json"))["license"]
print(f"{len(seen)} verified archive records")
