"""Check the live public GitHub index, avatars, demos and ASUF files without credentials."""
import hashlib
import json
from concurrent.futures import ThreadPoolExecutor
from time import sleep
from urllib.request import urlopen

ROOT = "https://raw.githubusercontent.com/buferu/VoxaGlass/"


def download(url, limit, digest=None):
    if not url.startswith(ROOT):
        raise ValueError(url)
    for attempt in range(3):
        try:
            with urlopen(url, timeout=30) as response:
                data = response.read(limit + 1)
            if len(data) > limit or (digest and hashlib.sha256(data).hexdigest() != digest):
                raise ValueError(url)
            return data
        except OSError:
            if attempt == 2:
                raise
            sleep(2 ** attempt)


def voice(item):
    portrait = download(item["avatar"], 256000, item["avatarSha256"])
    if not portrait.startswith(b"\x89PNG\r\n\x1a\n"):
        raise ValueError(item["id"])
    clip = download(ROOT + "main/" + item["preview"], 2000000, item["sha256"])
    if not clip.startswith(b"OggS") or b"OpusHead" not in clip[:128]:
        raise ValueError(item["id"])
    return item["avatarSha256"]


def script(item):
    data = download(item["downloadUrl"], 180000000, item["sha256"])
    if not data.startswith(b"PK"):
        raise ValueError(item["id"])


def main():
    index = json.loads(download(ROOT + "catalog-data/index.json", 1000000))
    with ThreadPoolExecutor(max_workers=3) as pool:
        portraits = list(pool.map(voice, index["bank"]["voices"]))
        if len(portraits) != len(set(portraits)):
            raise ValueError("Duplicate portrait")
        print(len(portraits), "distinct portraits and verified Opus previews", flush=True)
        print(len(list(pool.map(script, index["scripts"]))), "verified notebook archives")


if __name__ == "__main__":
    main()
