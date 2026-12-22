"""Master Heretic Forest ambient and mood audio into Ogg Vorbis.
Run from Solarion root with Stable Audio's Python after stable_audio.py --batch tools/heretic_forest_audio.json.
"""
from pathlib import Path
import json
import sys

sys.path.insert(0, str(Path("../cyber_craft/.audio-work/lib").resolve()))
import numpy as np
import soundfile as sf

OUT_DIR = Path("src/main/resources/assets/solarion/sounds")
OUT_DIR.mkdir(parents=True, exist_ok=True)

for job in json.loads(Path("tools/heretic_forest_audio.json").read_text("utf-8-sig")):
    source = Path(job["out"])
    data, rate = sf.read(source)
    wave = data.mean(axis=1) if data.ndim > 1 else data.astype(np.float64)
    wave = wave - wave.mean()

    if source.stem == "heretic_forest_ambient":
        # Create a seamless loop via 1.5s crossfade at the boundary
        xfade = min(int(1.5 * rate), len(wave) // 4)
        body = wave[:-xfade].copy()
        tail = wave[-xfade:]
        fade = np.linspace(0.0, 1.0, xfade)
        body[:xfade] = body[:xfade] * fade + tail * (1.0 - fade)
        wave = body
        peak = np.max(np.abs(wave))
        rms = np.sqrt(np.mean(wave ** 2))
        wave *= min(0.45 / max(peak, 1e-6), 0.065 / max(rms, 1e-6))
    else:
        active = np.flatnonzero(np.abs(wave) > 0.03 * np.max(np.abs(wave)))
        if len(active) > 0:
            start = max(0, active[0] - int(0.05 * rate))
            end = min(len(wave), active[-1] + int(0.25 * rate))
            wave = wave[start:end]
        peak = np.max(np.abs(wave))
        rms = np.sqrt(np.mean(wave ** 2))
        wave *= min(0.65 / max(peak, 1e-6), 0.095 / max(rms, 1e-6))
        fade_in = min(int(0.04 * rate), len(wave) // 4)
        fade_out = min(int(0.18 * rate), len(wave) // 3)
        wave[:fade_in] *= np.linspace(0.0, 1.0, fade_in)
        wave[-fade_out:] *= np.linspace(1.0, 0.0, fade_out)

    path = OUT_DIR / (source.stem + ".ogg")
    sf.write(path, wave, rate, subtype="VORBIS")
    audio, sr = sf.read(path)
    assert sr == rate and audio.ndim == 1 and 0.005 < np.max(np.abs(audio)) < 1.0
    print(source.stem, round(len(audio) / rate, 2), "sec, peak:", round(float(np.max(np.abs(audio))), 3))
