"""Run from Solarion root with Stable Audio's Python after stage8_audio.json."""
from pathlib import Path
import sys
import json
sys.path.insert(0,str(Path("../cyber_craft/.audio-work/lib").resolve()))
import numpy as np
import soundfile as sf

for job in json.loads(Path("tools/stage8_audio.json").read_text("utf-8-sig")):
    source = Path(job["out"])
    data, rate = sf.read(source)
    wave = data.mean(axis=1)
    wave -= wave.mean()
    active = np.flatnonzero(np.abs(wave) > .035*np.max(np.abs(wave)))
    start = max(0,active[0]-int(.008*rate))
    end = min(len(wave),active[-1]+int(.10*rate))
    wave = wave[start:end]
    wave *= min(.79/np.max(np.abs(wave)), .118/np.sqrt(np.mean(wave**2)))
    for samples,part in [(int(.002*rate),wave),(int(.068*rate),wave[::-1])]:
        part[:samples] *= np.linspace(0,1,samples)
    path = Path("src/main/resources/assets/solarion/sounds") / (source.stem+".ogg")
    sf.write(path,wave,rate,subtype="VORBIS")
    audio, sr = sf.read(path)
    assert sr == rate and audio.ndim == 1 and .01 < np.max(np.abs(audio)) < 1
    print(source.stem,len(audio)/rate,round(np.max(np.abs(audio)),2))
