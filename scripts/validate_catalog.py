"""Validate both downloadable archive metadata and built-in preview metadata."""
import json
from pathlib import Path
import jsonschema

root = Path(__file__).resolve().parents[1]
catalog = root / "catalog"
schemas = root / "catalog-schema"


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


index = read(catalog / "index.json")
schema = read(schemas / "index.schema.json")
jsonschema.validate(index, schema, format_checker=jsonschema.FormatChecker())
scripts = sorted((catalog / "scripts").glob("*.json"))
assert len(scripts) == len(index["scripts"])
for f in scripts:
    jsonschema.validate(dict(index, scripts=[read(f)]), schema)

voice_schema = read(schemas / "bundled-voice.schema.json")
for f in (catalog / "voices").glob("*.json"):
    jsonschema.validate(read(f), voice_schema)
print("Catalog schemas passed")
