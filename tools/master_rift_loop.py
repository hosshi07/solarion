"""Run with the Stable Audio ComfyUI Python after --batch tools/rift_loop_audio.json."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path("../cyber_craft/.audio-work/lib").resolve()))
import numpy as np
import soundfile as sf

for name in ('rift_loop','rift_close'):
    data, rate = sf.read('build/rift_audio/'+name+'.wav')
    wave = data.mean(axis=1)
    wave -= wave.mean()
    if name == 'rift_loop':
        wave = wave[int(rate*1.3):int(rate*4.7)]
        n = int(rate*.6)
        angle = np.linspace(0,np.pi/2,n)
        cross = wave[-n:]*np.cos(angle)+wave[:n]*np.sin(angle)
        wave = np.concatenate([cross,wave[n:-n]])
    else:
        # Inward swell peaks at the seam flash. Mirror its last grains for a soft decay.
        wave = wave[-int(rate*.53):]
        wave[:rate//25] *= np.linspace(0,1,rate//25)
        tail = wave[-2:-2-rate//4:-1]
        wave = np.concatenate([wave,tail*np.linspace(1,0,len(tail))**3])
    wave *= min(.72/abs(wave).max(),.11/wave.std())
    path = Path('src/main/resources/assets/solarion/sounds')/(name+'.ogg')
    sf.write(path,wave,rate,subtype='VORBIS')
    x,s = sf.read(path)
    assert x.ndim == 1 and rate == s and .04 < x.std() and abs(x).max()<1
    if name=='rift_loop':
        assert abs(x[-1]-x[0]) < np.max(abs(np.diff(x)))
    print(name,len(x)/s,x.std(),abs(x).max())
