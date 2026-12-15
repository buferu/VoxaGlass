"""Check the committed catalog and optional GitHub draft using the active gh account."""
import argparse
import base64
import hashlib
import json
from pathlib import Path
import re
import subprocess

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--repo", default="buferu/VoxaGlass")
parser.add_argument("--ref", default="main")
parser.add_argument("--release", type=Path, help="directory with the local APKs, AAB and SHA256SUMS.txt")
args = parser.parse_args()
assert re.fullmatch(r"[a-zA-Z0-9._-]+/[a-zA-Z0-9._-]+", args.repo)
assert re.fullmatch(r"[a-zA-Z0-9._-]+", args.ref)


def api(path, raw=False):
    cmd = ["gh", "api", f"repos/{args.repo}/{path}"]
    data = json.loads(subprocess.check_output(cmd))
    if not raw:
        return data
    assert data["encoding"] == "base64"
    return base64.b64decode(data["content"])


sha = api(f"commits/{args.ref}")["sha"]
root = Path(__file__).resolve().parents[1]
print("Commit", sha, flush=True)
if args.release:
    name = args.release.name
    draft, = [r for r in api("releases?per_page=100") if r["tag_name"] == name]
    print(draft["html_url"], "draft" if draft["draft"] else "published")
    assert draft["target_commitish"] in {sha, args.ref}
    assets = {asset["name"]: asset for asset in draft["assets"]}
    expected = ["SHA256SUMS.txt", f"VoxaGlass-{name}-arm64-v8a.apk",
                f"VoxaGlass-{name}-universal.apk", f"VoxaGlass-{name}.aab"]
    assert sorted(assets) == sorted(expected)
    for filename in expected:
        local = args.release / filename
        remote = assets[filename]
        assert remote["state"] == "uploaded"
        assert remote["size"] == local.stat().st_size
        with local.open("rb") as file:
            digest = hashlib.file_digest(file, "sha256").hexdigest()
        assert remote.get("digest") == "sha256:" + digest, filename
        print(filename, remote["size"], digest, flush=True)

bank_path = "catalog/studio/bank.json"
bank = api(f"contents/{bank_path}?ref={sha}", raw=True)
assert bank == (root / bank_path).read_bytes()
assets = {e["path"]: e for e in api("git/trees/voice-assets?recursive=1")["tree"]}
assert assets["bank-2/bank.json"]["sha"] == hashlib.sha1(f"blob {len(bank)}\0".encode() + bank).hexdigest()
for pack in json.loads(bank)["packages"].values():
    assert assets["bank-2/" + pack["file"]]["size"] == pack["bytes"]
print("Voice assets and catalog manifest OK", flush=True)
tree = {entry["path"]: entry["sha"] for entry in api(f"git/trees/{sha}?recursive=1")["tree"]}
for item in [row["preview"] for row in json.loads(bank)["voices"]]:
    data = (root / item).read_bytes()
    assert tree[item] == hashlib.sha1(f"blob {len(data)}\0".encode() + data).hexdigest(), item

index = api(f"contents/catalog/index.json?ref={sha}", raw=True)
assert index == (root / "catalog/index.json").read_bytes()
for record in json.loads(index)["scripts"]:
    key = record["id"]
    assert re.fullmatch(r"[a-z0-9_-]+", key)
    archive = api(f"contents/catalog/scripts/{key}.asuf?ref={sha}", raw=True)
    assert hashlib.sha256(archive).hexdigest() == record["sha256"]
    print(key, len(archive), "OK", flush=True)

for metadata in sorted((root / "catalog/voices").glob("*.json")):
    record = json.loads(metadata.read_text(encoding="utf-8"))
    assert record["preview"] == "catalog/previews/" + metadata.stem + ".ogg"
    clip = api("contents/" + record["preview"] + "?ref=" + sha, raw=True)
    assert hashlib.sha256(clip).hexdigest() == record["sha256"]
    print(metadata.stem, len(clip), "OK", flush=True)
