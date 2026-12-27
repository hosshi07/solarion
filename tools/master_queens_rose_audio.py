"""Master Queen's Rose transformation / detransformation SFX into mono Ogg Vorbis.
Run from Solarion root with Stable Audio's Python after:
  python ../cyber_craft/tools/stable_audio.py --batch tools/queens_rose_audio.json
"""
from pathlib import Path
import json
import sys

sys.path.insert(0, str(Path("../cyber_craft/.audio-work/lib").resolve()))
import numpy as np
import soundfile as sf

OUT_DIR = Path("src/main/resources/assets/solarion/sounds")
OUT_DIR.mkdir(parents=True, exist_ok=True)

for job in json.loads(Path("tools/queens_rose_audio.json").read_text("utf-8-sig")):
    source = Path(job["out"])
    data, rate = sf.read(source)
    wave = data.mean(axis=1) if data.ndim > 1 else data.astype(np.float64)
    wave = wave - wave.mean()

    peak_abs = float(np.max(np.abs(wave)))
    active = np.flatnonzero(np.abs(wave) > 0.02 * max(peak_abs, 1e-6))
    if len(active) > 0:
        start = max(0, active[0] - int(0.015 * rate))
        end = min(len(wave), active[-1] + int(0.22 * rate))
        wave = wave[start:end]

    peak = float(np.max(np.abs(wave)))
    rms = float(np.sqrt(np.mean(wave ** 2)))
    is_enter = "transform" in source.stem and "detransform" not in source.stem
    target_peak = 0.88 if is_enter else 0.80
    target_rms = 0.16 if is_enter else 0.13
    wave *= min(target_peak / max(peak, 1e-6), target_rms / max(rms, 1e-6))

    fade_in = min(int(0.006 * rate), max(1, len(wave) // 4))
    fade_out = min(int(0.14 * rate), max(1, len(wave) // 3))
    wave[:fade_in] *= np.linspace(0.0, 1.0, fade_in)
    wave[-fade_out:] *= np.linspace(1.0, 0.0, fade_out)

    path = OUT_DIR / (source.stem + ".ogg")
    sf.write(path, wave, rate, subtype="VORBIS")
    audio, sr = sf.read(path)
    assert sr == rate and audio.ndim == 1 and 0.01 < np.max(np.abs(audio)) < 1.0
    print(source.stem, round(len(audio) / rate, 2), "sec, peak:", round(float(np.max(np.abs(audio))), 3))
