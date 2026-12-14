"""Fetch pinned native runtime and quantized Piper models before the Android build."""
import hashlib
import pathlib
import shutil
import sys
import tarfile
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parents[1]
CACHE = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 and sys.argv[1] != "--all" else ROOT / "out" / "downloads"
ASSETS = ROOT / "androidApp/src/main/assets/speech"
BASE = "https://github.com/k2-fsa/sherpa-onnx/releases/download/"
MODELS = {
    "ru_RU-dmitri": "7636793307f634ce54c6e65528a91a61683114f1a6635a08caf64ba6c54e6a63",
    "ru_RU-denis": "d710e29eb7854c42461d16d65d3cef753cc559639ca75806edc75ba71f23af66",
    "ru_RU-ruslan": "93b9f8c7b34c1420bdc253a0ce5ab1cb6b6be2e8fa26c1f3b36c6189233c3e7e",
    "en_US-ljspeech": "24dc3bd77dd48c291e52c297878d3437c9492f245d823d7f6a06c4bbb67f4b6b",
    "en_US-libritts_r": "7e4552e239988f4896872822b56e99e0e9e00958164e3f6bdf5ee14391fbe829",
}


def fetch(remote, target, sha):
    target.parent.mkdir(parents=True, exist_ok=True)
    if not target.exists():
        part = target.with_suffix(".part")
        urllib.request.urlretrieve(BASE + remote, part)
        part.replace(target)
    with target.open("rb") as src:
        if hashlib.file_digest(src, "sha256").hexdigest() != sha:
            raise ValueError(f"SHA256 mismatch: {target}")


fetch("v1.12.20/sherpa-onnx-static-link-onnxruntime-1.12.20.aar",
      ROOT / "androidApp/libs/sherpa.aar",
      "c8a88a8390ea699b24c49a31c56e8b2e3515c5cd5a2a49f8555a3b3fd68d253a")
for i, (name, sha) in enumerate(MODELS.items()):
    if name not in ("ru_RU-dmitri", "en_US-ljspeech") and "--all" not in sys.argv:
        continue
    filename = f"vits-piper-{name}-medium-int8.tar.bz2"
    fetch("tts-models/" + filename, CACHE / filename, sha)
    with tarfile.open(CACHE / filename, "r|bz2") as src:
        for entry in src:
            if not entry.isfile():
                continue
            path = pathlib.PurePosixPath(*pathlib.PurePosixPath(entry.name).parts[1:])
            if ".." in path.parts or path.is_absolute():
                raise ValueError(entry.name)
            if path.parts[0] == "espeak-ng-data":
                if i:
                    continue
                dest = ASSETS / path
            else:
                root = ASSETS if name in ("ru_RU-dmitri", "en_US-ljspeech") else ROOT / "out/speech"
                dest = root / name / ("model.onnx" if path.suffix == ".onnx" else path.name)
            dest.parent.mkdir(parents=True, exist_ok=True)
            with dest.open("wb") as target:
                shutil.copyfileobj(src.extractfile(entry), target)
    print(name, flush=True)
