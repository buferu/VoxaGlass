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
                assert json.loads(path.with_suffix(".json").read_text(encoding="utf-8")) == row
                assert json.loads(archive.read("manifest.json"))["version"] == 1
                book = json.loads(archive.read("notebook.json"))
                assert len(book["cells"]) == row["cellsCount"]
                assert all(cell["text"].strip() for cell in book["cells"])
            else:
                assert {"model.onnx", "tokens.txt", "voice.json"} <= set(archive.namelist())
                assert json.loads(archive.read("voice.json"))["license"]
print(f"{len(seen)} verified archive records")

bundled = {"ru_RU-dmitri", "ru_RU-denis", "ru_RU-ruslan", "en_US-ljspeech", "en_US-libritts_r"}
metadata = sorted((base / "catalog/voices").glob("*.json"))
assert {f.stem for f in metadata} == bundled
for f in metadata:
    record = json.loads(f.read_text(encoding="utf-8"))
    assert record["id"] == f.stem
    assert record["preview"] == "catalog/previews/" + f.stem + ".ogg"
    assert record["modelCard"] == "licenses/" + f.stem + ".md"
    assert (base / record["modelCard"]).is_file() and (base / record["cover"]).is_file()
    data = (base / record["preview"]).read_bytes()
    assert hashlib.sha256(data).hexdigest() == record["sha256"]
    assert data.startswith(b"OggS") and data[28:36] == b"OpusHead"
    last_page = data.rindex(b"OggS")
    samples = int.from_bytes(data[last_page + 6:last_page + 14], "little")
    preskip = int.from_bytes(data[38:40], "little")
    assert 3 <= (samples - preskip) / 48000 <= 5, f.stem
bank = json.loads((base / "catalog/studio/bank.json").read_text(encoding="utf-8"))
rows = bank["voices"]
assert bank["version"] == 2
assert len(rows) == len({row["id"] for row in rows}) == len({(row["model"], row["speaker"]) for row in rows})
assert len(rows) >= 46
packages = bank["packages"]
assert set(packages) == {row["model"] for row in rows} - {"ru_RU-dmitri", "en_US-ljspeech"}
for key, pack in packages.items():
    assert pack["file"] == key + ".vpack" and 4096 < pack["bytes"] <= 180_000_000
    assert re.fullmatch("[a-f0-9]{64}", pack["sha256"])
for row in rows:
    assert row["category"] in {"anime", "studio", "character", "retro"}
    audio = (base / row["preview"]).read_bytes()
    assert audio.startswith(b"OggS") and hashlib.sha256(audio).hexdigest() == row["sha256"]
print(f"{len(rows)} distinct speakers with Opus previews")
