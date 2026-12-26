"""Run after stable_audio.py --batch tools/pocket_audio.json with the ComfyUI Python."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path("../cyber_craft/.audio-work/lib").resolve()))
import numpy as np
import soundfile as sf

clips = {}
for name, start, end, target in [('fold',.17,.98,.145),('drift',1.04,6.22,.115),('unfold',.015,1.37,.13)]:
    wav, rate = sf.read(f'run/pocket_audio/pocket_{name}.wav')
    x = wav[int(start*rate):int(end*rate)].mean(axis=1)
    x -= x.mean()
    if name == 'drift':
        rms = [part.std() for part in np.array_split(x,16)]
        x /= np.interp(np.arange(len(x)),(np.arange(16)+.5)*len(x)/16,rms)**.78
        n = int(.72*rate)
        t = np.linspace(0,np.pi/2,n)
        x[:n] = x[:n]*np.sin(t) + x[-n:]*np.cos(t)
        x = x[:-n]
    else:
        for segment in (x[:int(.006*rate)],x[::-1][:int(.09*rate)]):
            segment *= np.linspace(0,1,len(segment))
    x = .79*np.tanh(x*target/(.79*x.std()))
    path = Path(f'src/main/resources/assets/solarion/sounds/pocket_{name}.ogg')
    sf.write(path,x,rate,subtype='VORBIS')
    y,sr = sf.read(path)
    assert sr==rate and y.ndim==1 and .03<y.std() and abs(y).max()<1
    clips[name] = y
    print(name,len(y)/sr,y.std(),abs(y).max())

preview = np.zeros(rate*9)
for offset in [0,6.5]:
    for key,start,gain in [('fold',offset,.74),('unfold',offset+.8,.64)]:
        a = int(start*rate)
        preview[a:a+len(clips[key])] += clips[key]*gain
bed = np.resize(clips['drift'],int(6.5*rate))*.16
for part in (bed[:rate//2],bed[::-1][:rate//2]):
    part *= np.linspace(0,1,len(part))
preview[int(rate*.8):int(rate*.8)+len(bed)] += bed
sf.write('run/pocket_audio/preview.wav',preview*.85/abs(preview).max(),rate)

