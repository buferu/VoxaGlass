"""Regenerate short Opus previews for the bundled models after scripts/prepare.py."""
from array import array
import hashlib
import json
from pathlib import Path
import subprocess
import sys
import sherpa_onnx as sherpa

root = Path(__file__).resolve().parents[1]
speech = root / "androidApp/src/main/assets/speech"
out = root / "catalog/previews"
out.mkdir(exist_ok=True, parents=True)
models = [
    ("ru_RU-dmitri", "Дмитрий", "Dmitri", "prism", 0),
    ("ru_RU-denis", "Денис", "Denis", "mint", 0),
    ("ru_RU-ruslan", "Руслан", "Ruslan", "cinema", 0),
    ("en_US-ljspeech", "Клара", "Clara", "pearl", 0),
    ("en_US-libritts_r", "Артур", "Arthur", "globe", 1),
]
lines = {
    "ru": "За окном уже зажглись фонари. Начинаем вечерний эфир.",
    "en": "The streetlights just came on. Welcome to our evening show.",
}
for key, ru, en, art, speaker in models:
    folder = (speech if key in ("ru_RU-dmitri", "en_US-ljspeech") else root / "out/speech") / key
    vits = sherpa.OfflineTtsVitsModelConfig(
        model=str(folder / "model.onnx"), tokens=str(folder / "tokens.txt"),
        data_dir=str(speech / "espeak-ng-data"), noise_scale=0.5, noise_scale_w=0.333,
    )
    model = sherpa.OfflineTtsModelConfig(vits=vits, num_threads=1)
    engine = sherpa.OfflineTts(sherpa.OfflineTtsConfig(model=model))
    text = lines[key[:2]]
    audio = engine.generate(text, sid=speaker)
    samples = array("f", audio.samples)
    if sys.byteorder != "little":
        samples.byteswap()
    assert audio.sample_rate == 22050 and max(samples) > .01
    duration = len(samples) / audio.sample_rate
    rate = min(1.0, duration / 3.2) if duration < 3.2 else max(1.0, duration / 4.8)
    clip = out / (key + ".ogg")
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(audio.sample_rate),
                    "-ac", "1", "-i", "pipe:0", "-af", f"atempo={rate},alimiter=level=false:limit=0.95",
                    "-c:a", "libopus", "-b:a", "48k", "-application", "voip", str(clip)],
                   input=samples.tobytes(), check=True)
    metadata = dict(id=key, name=dict(ru=ru, en=en), language=key[:5].replace("_", "-"),
                    speaker=speaker, text=text, sampleRate=audio.sample_rate, engine="sherpa_vits_int8",
                    modelCard=f"licenses/{key}.md", cover=f"androidApp/src/main/res/drawable-nodpi/{art}.webp",
                    preview=f"catalog/previews/{clip.name}", sha256=hashlib.sha256(clip.read_bytes()).hexdigest())
    meta = root / f"catalog/voices/{key}.json"
    meta.parent.mkdir(exist_ok=True)
    meta.write_text(json.dumps(metadata, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")
    print(key, round(duration, 3), clip.stat().st_size, flush=True)
    del engine
