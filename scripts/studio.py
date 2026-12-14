"""Build the portable voice bank index and Opus audition clips from the prepared Piper model."""
import hashlib
import json
from pathlib import Path
import subprocess
from array import array
import sys

root = Path(__file__).resolve().parents[1]
bank = root / "catalog"
samples = bank / "samples"
samples.mkdir(exist_ok=True)
(bank / "studio").mkdir(exist_ok=True)
model = "en_US-libritts_r"
speech = root / "androidApp/src/main/assets/speech"
# Each character has a distinct trained speaker, separate from the five default voices.
roles = [
    ("Hana", "Хана", 29, 2.4, 1.07),
    ("Copper", "Медный лис", 19, 1.2, 1.03), ("Fin", "Финн", 11, 2.0, 1.06),
    ("Willow", "Ива", 40, 0, .94), ("Ada", "Ада", 14, 0, 1), ("Orion", "Орион", 6, -1, .95),
    ("Freya", "Фрейя", 20, -1, .92), ("Luna", "Луна", 9, 1, 1), ("Ember", "Искра", 2, 1, 1.1),
    ("Echo", "Эхо", 24, 0, .97), ("Jade", "Джейд", 23, -1, .96), ("Jelly", "Медуза", 12, 1.5, 1.02),
    ("Leon", "Леон", 22, -1, .92), ("Aero", "Аэро", 16, 0, 1), ("Felix", "Феликс", 28, 0, 1.04),
    ("Silver", "Сильва", 38, 0, 1), ("Moss", "Мох", 32, -1, .95), ("Ruby", "Руби", 4, .5, 1.07),
    ("Bolt", "Болт", 35, 1, 1), ("Neon", "Неон", 8, 0, 1.05), ("Flora", "Флора", 15, 0, .98),
    ("Pip", "Пип", 17, 1.2, 1.03), ("Morgan", "Морган", 13, -1, 1), ("Merlin", "Мерлин", 27, -1, .9),
    ("Crow", "Ворон", 3, 0, .93), ("Peach", "Пич", 18, 1, 1.05), ("Dusk", "Сумрак", 5, -.8, .96),
    ("Frost", "Иней", 7, .5, 1), ("Coral", "Коралл", 39, 0, .95), ("Briar", "Вереск", 33, 1, 1.01),
    ("Nova", "Нова", 30, 0, .94),
]
base_ids = ["ru_RU-dmitri", "ru_RU-denis", "ru_RU-ruslan", "en_US-ljspeech", model]
entries = []
for slot, key in enumerate(base_ids):
    row = json.loads((bank / f"voices/{key}.json").read_text(encoding="utf-8"))
    entries.append(dict(id=key, model=key, name=row["name"], speaker=row["speaker"], pitch=0, tempo=1,
                        portrait=slot, preview=row["preview"], sha256=row["sha256"]))
engine = None
for slot, (en, ru, sid, pitch, tempo) in enumerate(roles, 5):
    raw = Path(sys.argv[1]) / f"{sid}.raw" if len(sys.argv) > 1 else None
    if raw and raw.is_file():
        data = raw.read_bytes()
    else:
        if engine is None:
            import sherpa_onnx as sh
            vits = sh.OfflineTtsVitsModelConfig(model=str(speech/model/"model.onnx"), tokens=str(speech/model/"tokens.txt"),
                        data_dir=str(speech/"espeak-ng-data"), noise_scale=.5, noise_scale_w=.333)
            engine = sh.OfflineTts(sh.OfflineTtsConfig(model=sh.OfflineTtsModelConfig(vits=vits, num_threads=2)))
        data = array("f", engine.generate("The streetlights just came on. Welcome to our evening show.", sid=sid).samples).tobytes()
    target = samples / (en.lower() + ".ogg")
    factor = 2 ** (pitch / 12)
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", "22050", "-ac", "1",
                    "-i", "pipe:0", "-af", f"asetrate={round(22050*factor)},aresample=24000,atempo={tempo/factor}",
                    "-c:a", "libopus", "-b:a", "56k", str(target)], input=data, check=True)
    entries.append(dict(id="en_US-" + en.lower(), name=dict(en=en, ru=ru), speaker=sid, model=model, pitch=pitch,
                        tempo=tempo, portrait=slot, preview=target.relative_to(root).as_posix(),
                        sha256=hashlib.sha256(target.read_bytes()).hexdigest()))
index = dict(version=1, atlas="androidApp/src/main/res/drawable-nodpi/portraits.png", voices=entries)
(bank / "studio/bank.json").write_text(json.dumps(index, ensure_ascii=False, indent=2)+"\n", encoding="utf-8", newline="\n")
