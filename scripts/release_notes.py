"""Build release draft notes from CHANGELOG.md and the certificates on disk."""
from pathlib import Path
import base64
import hashlib
import os
import re
import subprocess
import sys

root = Path(__file__).resolve().parents[1]
dist = Path(sys.argv[1]).resolve()
dest = Path(sys.argv[2])
text = (root / "CHANGELOG.md").read_text(encoding="utf-8")
version = re.match(r"^# VoxaGlass ([0-9][0-9A-Za-z.-]*)\n", text).group(1)
assert "\n## English\n" in text and "\n### Что попробовать\n" in text
sdk = Path(os.environ["ANDROID_HOME"]) / "build-tools/35.0.0"
apksigner = sdk / ("apksigner.bat" if os.name == "nt" else "apksigner")
apks = {
    "ARM64 APK": dist / f"VoxaGlass-v{version}-arm64-v8a.apk",
    "Universal APK": dist / f"VoxaGlass-v{version}-universal.apk",
}
bundle = dist / f"VoxaGlass-v{version}.aab"
certs = set()
for file in apks.values():
    info = subprocess.check_output([str(apksigner), "verify", "--print-certs", str(file)])
    fingerprints = re.findall(rb"certificate SHA-256 digest: ([0-9a-f]{64})", info)
    assert len(fingerprints) == 1, file.name
    certs.add(fingerprints[0].decode("ascii"))

pem = subprocess.check_output(["keytool", "-printcert", "-rfc", "-jarfile", str(bundle)])
leaf = re.search(rb"-----BEGIN CERTIFICATE-----(.*?)-----END CERTIFICATE-----", pem, re.S)
assert leaf, "AAB signing certificate is missing"
certs.add(hashlib.sha256(base64.b64decode(leaf[1])).hexdigest())
assert len(certs) == 1, "Signing certificates do not match"
fingerprint = certs.pop()
assert f"\n{fingerprint}\n" in text, "Review the signing certificate in CHANGELOG.md"

for label, path in {**apks, "AAB": bundle}.items():
    size = f"{path.stat().st_size/1048576:.1f}".replace(".", ",")
    text, count = re.subn(r"\| " + label + r"(?: · [0-9,]+ МиБ)? \|", f"| {label} · {size} МиБ |", text)
    assert count == 1, label

commit = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=root, text=True).strip()
assert re.fullmatch(r"[a-f0-9]{40}", commit)
text = text.replace("/buferu/VoxaGlass/blob/main/", f"/buferu/VoxaGlass/blob/{commit}/")
text += f"\n[Исходный код · Source {commit[:8]}](https://github.com/buferu/VoxaGlass/tree/{commit})\n"
dest.write_text(text, encoding="utf-8", newline="\n")
print("Draft notes", version, commit[:8], fingerprint)
