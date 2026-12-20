"""Index the catalog-data branch from validated portable archives and the voice bank."""
import hashlib
import json
from pathlib import Path
import re
import subprocess
import zipfile


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def index(root):
    scripts = []
    base = "https://raw.githubusercontent.com/buferu/VoxaGlass/catalog-data/"
    for path in sorted(root.glob("texts/*/*.asuf")):
        relative = path.relative_to(root).as_posix()
        if path.is_symlink() or not re.fullmatch(r"texts/[\w-]+/[\w .-]+\.asuf", relative):
            raise ValueError(relative)
        with zipfile.ZipFile(path) as archive:
            items = archive.infolist()
            if len(items) > 1030 or sum(x.file_size for x in items) > 152000000:
                raise ValueError("Archive too large")
            if len(set(archive.namelist())) != len(items) or any(
                x.filename not in {"manifest.json", "notebook.json", "settings_snapshot.json", "media/", "audio_cache/"}
                and not re.fullmatch(r"(media|audio_cache)/[\w-]+[.]\w{1,5}", x.filename) for x in items
            ):
                raise ValueError("Invalid archive paths")
            meta = json.loads(archive.read("manifest.json"))
            book = json.loads(archive.read("notebook.json"))
            if meta["version"] not in (1, 2) or meta.get("encrypted") or not book["title"].strip():
                raise ValueError(relative)
            if meta["version"] == 2:
                settings = json.loads(archive.read("settings_snapshot.json"))
                if (meta["schemaVersion"] != 2 or meta["title"] != book["title"]
                        or settings["dictionary"] != book["rules"] or settings["speed"] != book["speed"]
                        or len(settings["sound"]["bands"]) != 10):
                    raise ValueError("Inconsistent project")
        from urllib.parse import quote
        modified = subprocess.check_output(["git", "log", "-1", "--format=%ct", "--", relative], cwd=root)
        scripts.append(dict(id=path.parent.name, title=dict(en=book["title"], ru=book["title"]),
                            category=meta.get("category", ""), language=meta.get("language", path.parent.name[:2]),
                            tags=meta.get("tags", []), description=meta.get("description", ""),
                            author=meta.get("author", ""), cellsCount=len(book["cells"]),
                            durationMs=meta.get("durationMs", sum(len(c["text"].split()) * 410 for c in book["cells"])),
                            modified=int(modified.strip() or 0), sha256=digest(path), downloadUrl=base + quote(relative)))
    bank = json.loads((root / "bank.json").read_bytes())
    for voice in bank["voices"]:
        portrait = root / "avatars" / (voice["id"] + ".png")
        voice["avatarSha256"] = digest(portrait)
        voice["avatar"] = base + "avatars/" + portrait.name
    target = root / "index.json"
    target.write_text(json.dumps(dict(schemaVersion=2, scripts=scripts, bank=bank),
                                ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    index(Path.cwd())
