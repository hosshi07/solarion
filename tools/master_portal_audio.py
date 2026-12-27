# Stable Audio 3 Medium, 8 steps, tools/portal_audio.json
from pathlib import Path
import sys
sys.path.insert(0, str(Path('../cyber_craft/.audio-work/lib').resolve()))
import numpy as np
import soundfile as sf

for seed, name in [(74921,'portal_bloom'),(74922,'portal_warp')]:
    x, sr = sf.read(f'run/portal_audio/{seed}.wav', always_2d=True)
    x = x.mean(axis=1)
    x -= x.mean()
    if name == 'portal_warp':
        n = sr
        theta = np.linspace(0,np.pi/2,n)
        x = np.concatenate([x[n:-n], x[-n:]*np.cos(theta)+x[:n]*np.sin(theta)])
    else:
        x = x[max(0,np.argmax(abs(x)>.04*abs(x).max())-sr//100):]
        x[:sr//500] *= np.linspace(0,1,sr//500)
        x[-sr//5:] *= np.linspace(1,0,sr//5)
    x *= .9/abs(x).max()
    sf.write(f'src/main/resources/assets/solarion/sounds/{name}.ogg',x,sr,subtype='VORBIS')
