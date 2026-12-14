"""Rebuild deterministic ASUF archives from the bilingual rehearsal scripts."""
import hashlib
import json
import re
import zipfile
from pathlib import Path

root = Path(__file__).resolve().parents[1]
src = (root / "androidApp/src/main/java/app/voxaglass/Screens.kt").read_text(encoding="utf-8")
templates = src.split("fun templates(")[1].split("return lines.mapIndexed")[0]
rows = [line.split("|") for line in re.findall(r'^\s*"([^"]+\|[^"]+)",', templates, re.M)]
assert len(rows) == 10
catalog = root / "catalog"
(catalog / "scripts").mkdir(exist_ok=True, parents=True)
index = dict(schemaVersion=2, updatedAt="2026-12-13T18:00:00Z", voices=[], scripts=[])
for i, (title, *lines) in enumerate(rows):
    lang = "ru" if i < 5 else "en"
    key = f"{lang}-{i%5+1:02d}"
    name = f"{key}.asuf"
    cells = [dict(id=f"{key}-{j}", text=line, pause=1800 if i%5 == 2 else 450) for j, line in enumerate(lines)]
    manifest = dict(version=1, title=title, language=lang, encrypted=False, voice_ids=[])
    project = dict(id=key, title=title, cells=cells)
    dest = catalog / "scripts" / name
    with zipfile.ZipFile(dest, "w") as archive:
        for path, obj in (("manifest.json", manifest), ("notebook.json", project)):
            entry = zipfile.ZipInfo(path)
            # Keep the central directory identical on Windows, Linux and macOS.
            entry.create_system = 0
            entry.external_attr = 0o600 << 16
            archive.writestr(entry, json.dumps(obj, ensure_ascii=False))
    index["scripts"].append(dict(
        id=key, title=dict(ru=rows[i%5][0], en=rows[i%5+5][0]), language=lang, cellsCount=len(cells),
        category=["podcast", "diction", "meditation", "studio", "stories"][i%5],
        estimatedDurationSec=round(sum(len(c["text"].split()) * .41 + c["pause"]/1000 for c in cells)),
        downloadUrl="https://raw.githubusercontent.com/buferu/VoxaGlass/main/catalog/scripts/" + name,
        sha256=hashlib.sha256(dest.read_bytes()).hexdigest(),
    ))
    dest.with_suffix(".json").write_text(json.dumps(index["scripts"][-1], ensure_ascii=False, indent=2) + "\n",
                                         encoding="utf-8", newline="\n")
(catalog / "index.json").write_text(json.dumps(index, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")
