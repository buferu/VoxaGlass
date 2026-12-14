"""Verify the device test output copied by adb pull."""
import json
import re
import subprocess
from pathlib import Path
import sys
import zipfile

folder = Path(sys.argv[1])
expected = {"test.wav", "test.mp3", "test.m4a", "test.mp4",
            "en_US-libritts_r.wav", "en_US-ljspeech.wav", "ru_RU-denis.wav", "ru_RU-ruslan.wav"}
missing = expected - {f.name for f in folder.iterdir()}
assert not missing, missing
durations = {}
for filename in sorted(expected):
    path = folder / filename
    info = subprocess.check_output(["ffprobe", "-v", "error", "-show_streams", "-of", "json", str(path)])
    tracks = json.loads(info)["streams"]
    audio = next(s for s in tracks if s["codec_type"] == "audio")
    assert audio["codec_name"] == {".wav": "pcm_s16le", ".mp3": "mp3"}.get(path.suffix, "aac")
    if path.suffix == ".mp4":
        video = next(s for s in tracks if s["codec_type"] == "video")
        assert video["codec_name"] == "h264" and video["r_frame_rate"] == "60/1"
        assert video["width"] * 16 == video["height"] * 9
        assert abs(float(video["duration"]) - float(audio["duration"])) < .11
        print(video["codec_name"], video["width"], video["height"], video["r_frame_rate"], video["duration"])
    log = subprocess.run(["ffmpeg", "-hide_banner", "-i", str(path), "-vn", "-af",
                          "volumedetect", "-f", "null", "-"], capture_output=True, check=True).stderr.decode()
    level = float(re.search(r"mean_volume: ([-.0-9]+) dB", log).group(1))
    assert level > -55
    print(path.name, audio["codec_name"], audio["duration"], level, "dB")
    if path.stem == "test":
        durations[path.suffix] = float(audio["duration"])
assert len(durations) == 4 and max(durations.values()) - min(durations.values()) < .16
with zipfile.ZipFile(folder / "test.asuf") as archive:
    assert archive.testzip() is None
    book = json.loads(archive.read("notebook.json"))
    assert book["cells"][0]["text"] == "Город просыпается."
srt = (folder / "test.srt").read_text(encoding="utf-8").strip()
vtt = (folder / "test.vtt").read_text(encoding="utf-8").strip()
assert vtt == "WEBVTT\n\n" + srt.replace(",", ".")
assert srt.splitlines()[2::4] == ["Город", "просыпается"]
matches = re.findall(r"00:00:(\d\d,\d{3}) --> 00:00:(\d\d,\d{3})", srt)
assert len(matches) == 2 and matches[0][0] == "00,000" and matches[0][1] == matches[1][0]
assert 0 < float(matches[0][1].replace(",", ".")) < float(matches[1][1].replace(",", ".")) <= durations[".wav"]
print("ASUF, SRT and WebVTT match the recording")
