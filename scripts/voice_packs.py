"""Convert pinned Piper voices and build versioned, individually installable .vpack files."""
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import sys
import urllib.request
import zipfile

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "androidApp/src/main/assets/speech"
CATALOG = ROOT / "catalog"
DIST = ROOT / "out/bank-2"
CACHE = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "out/ru"
REV = "ba4a8c784ff536f71e4dd48bd6815092fb02cd65"
SOURCE = f"https://huggingface.co/rraaww/ru_piper/resolve/{REV}/"
MODELS = {
    "april": ("april682-medium", "Апрель", "April"),
    "dict": ("dict-medium_epoch3874", "Диктор", "Announcer"),
    "fr": ("fr6800-medium", "Фрэн", "Fran"),
    "igm": ("igm3804-medium", "Игорь", "Igor"),
    "kat": ("kat580-medium", "Катя", "Katya"),
    "mari": ("mari-medium_epoch5699", "Мари", "Mari"),
    "nara": ("nara426-medium", "Нара", "Nara"),
    "sova": ("sova200-medium", "Сова", "Owl"),
    "sushkov": ("sushkov_v4-medium", "Сушков", "Sushkov"),
    "terra": ("terra-medium_epoch5839", "Терра", "Terra"),
}


def digest(path):
    with path.open("rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest()


def convert(key, source):
    import onnx
    target = CACHE / key
    target.mkdir(exist_ok=True, parents=True)
    name = "ru_RU-" + source + ".onnx"
    for filename in [name, name + ".json"]:
        if not (CACHE / filename).exists():
            tmp = CACHE / (filename + ".download")
            urllib.request.urlretrieve(SOURCE + filename, tmp)
            tmp.replace(CACHE / filename)
    conf = json.loads((CACHE / (name + ".json")).read_bytes())
    assert conf["num_speakers"] == 1 and conf["audio"]["sample_rate"] == 22050
    assert conf["phoneme_type"] == "espeak" and conf["espeak"]["voice"] == "ru"
    model = onnx.load(CACHE / name)
    onnx.helper.set_model_props(model, dict(model_type="vits", comment="piper", language="Russian",
                                           voice="ru", has_espeak="1", n_speakers="1", sample_rate="22050"))
    onnx.save(model, target / "model.onnx")
    tokens = sorted((ids[0], sym) for sym, ids in conf["phoneme_id_map"].items() if len(sym) == 1)
    (target / "tokens.txt").write_text("".join(f"{s} {i}\n" for i, s in tokens), encoding="utf-8", newline="\n")
    shutil.copyfile(ROOT / "licenses/sherpa-onnx.txt", target / "LICENSE")
    return target


def preview(folder, key, pitch=0, tempo=1):
    import numpy as np
    import sherpa_onnx as sh
    path = CATALOG / "samples" / (key + ".ogg")
    raw = CACHE / (folder.name + ".raw")
    if not raw.exists():
        vits = sh.OfflineTtsVitsModelConfig(model=str(folder/"model.onnx"), tokens=str(folder/"tokens.txt"),
                                           data_dir=str(ASSETS/"espeak-ng-data"), noise_scale=.5, noise_scale_w=.333)
        engine = sh.OfflineTts(sh.OfflineTtsConfig(model=sh.OfflineTtsModelConfig(vits=vits, num_threads=2)))
        audio = engine.generate("За окном уже зажглись фонари. Начинаем вечерний эфир.")
        assert audio.sample_rate == 22050 and len(audio.samples) > 22050
        samples = np.asarray(audio.samples, dtype=np.float32)
        assert np.isfinite(samples).all() and np.max(np.abs(samples)) > .05
        samples.tofile(raw)
        pitches = []
        for i in range(0, len(samples)-1200, 550):
            frame = samples[i:i+1200]
            corr = np.correlate(frame, frame, mode="full")[1199:]
            lag = np.argmax(corr[65:310]) + 65
            if corr[0] > .2 and corr[lag] > .4*corr[0]:
                pitches.append(22050 / lag)
        print(key, round(np.median(pitches or [0])), round(len(samples)/22050, 2), flush=True)
    if not path.exists():
        factor = 2 ** (pitch / 12)
        subprocess.run(["ffmpeg", "-v", "error", "-f", "f32le", "-ar", "22050", "-ac", "1",
                        "-i", str(raw), "-af", f"asetrate={round(22050*factor)},aresample=24000,atempo={tempo/factor}",
                        "-c:a", "libopus", "-b:a", "64k", str(path)], check=True)
    return dict(preview=path.relative_to(ROOT).as_posix(), sha256=digest(path))


def pack(folder, key, ru, en, license_name, source):
    name = key + ".vpack"
    meta = dict(id=key, name_en=en, name_ru=ru, engine="sherpa_vits", license=license_name, source=source,
                changes="Sherpa ONNX metadata and token table; original weights")
    with zipfile.ZipFile(DIST/name, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=2) as z:
        def add(filename, raw):
            z.writestr(zipfile.ZipInfo(filename), raw, compress_type=zipfile.ZIP_DEFLATED, compresslevel=2)
        add("voice.json", json.dumps(meta, ensure_ascii=False).encode())
        for file in ("model.onnx", "tokens.txt"):
            add(file, (folder/file).read_bytes())
        add("LICENSE", (folder/("LICENSE" if (folder/"LICENSE").is_file() else "MODEL_CARD")).read_bytes())
    return dict(file=name, bytes=(DIST/name).stat().st_size, sha256=digest(DIST/name))


if __name__ == "__main__":
    DIST.mkdir(parents=True, exist_ok=True)
    base = json.loads((CATALOG / "base.json").read_bytes())["voices"]
    packages = {}
    local = {"ru_RU-dmitri", "en_US-ljspeech"}
    for row in base:
        key = row["id"]
        row.pop("portrait", None)
        row["category"] = "anime" if key == "en_US-hana" else "character" if row["pitch"] else "studio"
        if key == row["model"] and key not in local:
            packages[key] = pack(ROOT/"out/speech"/key, key, row["name"]["ru"], row["name"]["en"],
                                 "See original MODEL_CARD", "https://github.com/k2-fsa/sherpa-onnx/releases/tag/tts-models")
    extra = []
    for code, (source, ru, en) in MODELS.items():
        key = "ru_RU-" + code
        folder = CACHE / key
        if not (folder/"model.onnx").is_file():
            convert(key, source)
        demo = preview(folder, key)
        filename = DIST / (key + ".vpack")
        if not filename.exists() or code == "fr":
            pack(folder, key, ru, en, "Apache-2.0", SOURCE + "ru_RU-" + source + ".onnx")
        packages[key] = dict(file=filename.name, bytes=filename.stat().st_size, sha256=digest(filename))
        category = {"april":"anime","sova":"character","dict":"retro","sushkov":"retro"}.get(code, "studio")
        extra.append(dict(id=key, model=key, name=dict(ru=ru,en=en), speaker=0, pitch=0, tempo=1,
                          category=category, **demo))
    rows = [base[0], extra[0], base[3], *base[1:3], *extra[1:], *base[4:]]
    catalog = CATALOG/"studio/bank.json"
    catalog.write_text(json.dumps(dict(version=2, packages=packages, voices=rows),
                                  ensure_ascii=False, indent=2)+"\n", encoding="utf-8", newline="\n")
    shutil.copyfile(catalog, DIST/"bank.json")
    files = [DIST/"bank.json", *sorted(DIST.glob("*.vpack"))]
    (DIST/"SHA256SUMS.txt").write_text("".join(f"{digest(p)}  {p.name}\n" for p in files),encoding="ascii",newline="\n")
