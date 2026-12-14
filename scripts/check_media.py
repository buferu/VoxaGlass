"""Verify the device test output copied by adb pull."""
import json
import re
import subprocess
from pathlib import Path
import sys

folder = Path(sys.argv[1])
durations = {}
for path in sorted(folder.iterdir()):
    if path.suffix not in {".wav", ".mp3", ".mp4", ".m4a"}:
        continue
    info = subprocess.check_output(["ffprobe", "-v", "error", "-show_streams", "-of", "json", str(path)])
    tracks = json.loads(info)["streams"]
    audio = next(s for s in tracks if s["codec_type"] == "audio")
    assert audio["codec_name"] == {".wav": "pcm_s16le", ".mp3": "mp3"}.get(path.suffix, "aac")
    if path.suffix == ".mp4":
        video = next(s for s in tracks if s["codec_type"] == "video")
        assert video["codec_name"] == "h264" and video["r_frame_rate"] == "60/1"
        assert video["width"] * 16 == video["height"] * 9
        assert abs(float(video["duration"]) - float(audio["duration"])) < .11
    log = subprocess.run(["ffmpeg", "-hide_banner", "-i", str(path), "-vn", "-af",
                          "volumedetect", "-f", "null", "-"], capture_output=True, check=True).stderr.decode()
    level = float(re.search(r"mean_volume: ([-.0-9]+) dB", log).group(1))
    assert level > -55
    print(path.name, audio["codec_name"], audio["duration"], level, "dB")
    if path.stem == "test":
        durations[path.suffix] = float(audio["duration"])
assert len(durations) == 4 and max(durations.values()) - min(durations.values()) < .16
