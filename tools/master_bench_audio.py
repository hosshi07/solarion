"""Run after stable_audio.py --batch tools/bench_audio.json with the ComfyUI Python."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path("../cyber_craft/.audio-work/lib").resolve()))
import numpy as np
import soundfile as sf

clips = {}
for name, start, end, target in [('start',0,.84,.112),('flow',.66,4.24,.115),('finish',.052,1.35,.12)]:
    wav, rate = sf.read(f'run/bench_audio/bench_{name}.wav')
    x = wav[int(start*rate):int(end*rate)].mean(axis=1)
    x -= x.mean()
    if name == 'flow':
        # Smooth the central swell, then overlap the tail with the head for continuous playback.
        rms = [part.std() for part in np.array_split(x,24)]
        x /= np.interp(np.arange(len(x)),(np.arange(24)+.5)*len(x)/24,rms)
        n = int(.48*rate)
        t = np.linspace(0,np.pi/2,n)
        x[:n] = x[:n]*np.sin(t) + x[-n:]*np.cos(t)
        x = x[:-n]
    else:
        for segment in (x[:int(.003*rate)],x[::-1][:int(.12*rate)]):
            segment *= np.linspace(0,1,len(segment))
    x = .78*np.tanh(x*target/(.78*x.std()))
    path = Path(f'src/main/resources/assets/solarion/sounds/bench_{name}.ogg')
    sf.write(path,x,rate,subtype='VORBIS')
    y,sr = sf.read(path)
    assert sr==rate and y.ndim==1 and .03<y.std() and abs(y).max()<1
    print(name,len(y)/sr,y.std(),abs(y).max())
    clips[name] = y

# Offline audition of the three layers (5 s craft), without engine distance attenuation.
seconds = 5
count = rate*seconds
flow = clips['flow']
phase = np.cumsum(np.linspace(.88,1.2,count)) % len(flow)
bed = np.interp(phase,np.arange(len(flow)),flow,period=len(flow))
bed *= np.linspace(.64,1,count)
for segment in (bed[:rate//5],bed[::-1][:rate//5]):
    segment *= np.linspace(0,1,len(segment))
preview = np.concatenate((bed*.24,clips['finish']*.60))
preview[:len(clips['start'])] += clips['start']*.40
sf.write('run/bench_audio/preview.wav',preview*.85/abs(preview).max(),rate)

