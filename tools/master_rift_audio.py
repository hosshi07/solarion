"""After stable_audio.py --batch tools/rift_audio.json, use the same ComfyUI Python."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path("../cyber_craft/.audio-work/lib").resolve()))
import numpy as np
import soundfile as sf

for name, start, end, tail in [('rift_open', 0, 1.35, .20), ('rift_enter', .052, .41, .082)]:
    data, rate = sf.read('build/rift_audio/'+name+'.wav')
    wave = data[int(start*rate):int(end*rate)].mean(axis=1)
    wave -= wave.mean()
    # Keep the plunge inside the 8 tick transition even at the lower return pitch.
    wave[:int(.003*rate)] *= np.linspace(0, 1, int(.003*rate))
    wave[-int(tail*rate):] *= np.linspace(1, 0, int(tail*rate))
    if name == 'rift_open':
        wave = np.tanh(wave * 6)
    wave *= min(.68/abs(wave).max(), .18/wave.std())
    path = Path('src/main/resources/assets/solarion/sounds')/(name+'.ogg')
    sf.write(path, wave, rate, subtype='VORBIS')
    decoded, sr = sf.read(path)
    assert sr == rate and decoded.ndim == 1 and .05 < abs(decoded).max() < 1
    print(name, len(decoded)/sr, abs(decoded).max(), decoded.std())
