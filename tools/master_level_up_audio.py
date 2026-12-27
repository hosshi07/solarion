"""Stable Audio 3 Medium, 8 steps. Generate tools/level_up_audio.json first."""
from pathlib import Path
import sys
sys.path.insert(0, str(Path('../cyber_craft/.audio-work/lib').resolve()))
import numpy as np
import soundfile as sf

samples, rate = sf.read('run/level_audio/83421.wav', always_2d=True)
x = samples.mean(axis=1)
x -= x.mean()
x = x[max(0, np.argmax(abs(x) > abs(x).max() * .02) - rate // 200):]
x[:rate // 500] *= np.linspace(0, 1, rate // 500)
x[-rate // 5:] *= np.linspace(1, 0, rate // 5)
sf.write('src/main/resources/assets/solarion/sounds/level_up.ogg',
         x * (.88 / abs(x).max()), rate, subtype='VORBIS')
