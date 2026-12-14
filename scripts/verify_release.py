"""Verify the checksum inventory and actual ABI/model contents of all release packages."""
from pathlib import Path
import hashlib
import json
import re
import sys
import zipfile

folder = Path(sys.argv[1])
sums = (folder / "SHA256SUMS.txt").read_text(encoding="utf-8").splitlines()
assert len(sums) == 3
expected = {"universal.apk", "arm64-v8a.apk", ".aab"}
voices = {"ru_RU-dmitri", "en_US-ljspeech"}
abis = {"arm64-v8a", "armeabi-v7a", "x86_64"}
for line in sums:
    digest, filename = line.split("  ")
    assert re.fullmatch(r"VoxaGlass-v[0-9A-Za-z.-]+", filename)
    variant = next(key for key in expected if filename.endswith(key))
    expected.remove(variant)
    path = folder / filename
    with path.open("rb") as src:
        assert hashlib.file_digest(src, "sha256").hexdigest() == digest
    prefix = "base/" if variant == ".aab" else ""
    with zipfile.ZipFile(path) as archive:
        assert archive.testzip() is None
        assert archive.read(prefix + "assets/bank.json") == Path("catalog/studio/bank.json").read_bytes()
        files = set(archive.namelist())
        for row in json.loads(archive.read(prefix + "assets/bank.json"))["voices"]:
            data = archive.read(prefix + "assets/" + Path(row["preview"]).name)
            assert hashlib.sha256(data).hexdigest() == row["sha256"]
        libs = {f.split("/")[-2] for f in files if f.endswith("/libsherpa-onnx-jni.so")}
        assert libs == ({"arm64-v8a"} if variant == "arm64-v8a.apk" else abis), libs
        assert {f.split("/")[-2] for f in files if f.endswith("/model.onnx")} == voices
        for voice in voices:
            target = f"{prefix}assets/speech/{voice}/"
            assert archive.getinfo(target + "model.onnx").file_size > 10_000_000
            assert archive.getinfo(target + "tokens.txt").file_size > 100
        assert prefix + "assets/speech/espeak-ng-data/ru_dict" in files
        assert prefix + "assets/speech/espeak-ng-data/en_dict" in files
        assert (prefix + "dex/classes.dex" if prefix else "classes.dex") in files
        assert not any(f.lower().endswith((".keystore", ".p12", ".jks", ".pem", ".clixml")) for f in files)
        print(filename, path.stat().st_size, sorted(libs), len(voices), "models")
assert not expected
