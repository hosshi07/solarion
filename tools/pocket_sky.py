"""Bake a seamless spherical field in direction space. Requires numpy and Pillow."""
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path("src/main/resources/assets/solarion/textures/environment")
ROOT.mkdir(exist_ok=True,parents=True)
rng = np.random.default_rng(71822)
noise = rng.standard_normal((64,64,64),dtype=np.float32)
W,H=2048,1024

def sample(x,y,z):
    a,b,c=[np.floor(v).astype(np.int32) for v in (x,y,z)]
    u,v,w=[t*t*(3-2*t) for t in ((x-a).astype('f'),(y-b).astype('f'),(z-c).astype('f'))]
    def row(j,k):
        return (1-u)*noise[a&63,(b+j)&63,(c+k)&63]+u*noise[(a+1)&63,(b+j)&63,(c+k)&63]
    return (1-w)*((1-v)*row(0,0)+v*row(1,0))+w*((1-v)*row(0,1)+v*row(1,1))

def fbm(x,y,z,n=6):
    total=0
    for i in range(n):
        total=total+(.54**i)*sample(x,y,z)
        x,y,z=2.04*y+4,2.04*z-8,2.04*x+13
    return total

def bake(row):
    lon=(np.arange(W,dtype='f')[None,:]+.5)*(2*np.pi/W)
    lat=np.pi/2-(np.arange(row,row+64,dtype='f')[:,None]+.5)*(np.pi/H)
    x,y,z=np.cos(lat)*np.sin(lon),np.sin(lat),np.cos(lat)*np.cos(lon)
    # Differential rotation curls the two stellar arms around the zenith.
    twist=3.8*y+.14*fbm(2*x,2*y,2*z,4)
    a=x*np.cos(twist)-z*np.sin(twist)
    b=z*np.cos(twist)+x*np.sin(twist)
    dust=fbm(a*7,y*6,b*7)
    gas=fbm(3*a,5*y,3*b)
    lane=.62*a+.28*b+.17*y+.10*gas+.034*dust
    veil=np.exp(-lane**2*9)
    arm=np.exp(-lane**2*68)
    wisp=np.exp(-np.abs(lane+.025*dust)*39)
    density=(.62*veil+.72*arm+.58*wisp)*np.clip(.66+.32*dust+.18*gas,0,1.8)
    density*=1-.77*np.exp(-(lane-.048+.019*dust)**2*1320)
    hue=np.clip(.5+.53*b+.24*gas,0,1)
    pale=np.maximum(0,density-.96)**1.4
    bright=np.maximum(0,.28+.17*gas+.13*dust)
    r=6+bright*10+density*(94-82*hue)+pale*55
    g=5+bright*13+density*(25+79*hue)+pale*61
    blue=23+bright*48+density*(110+20*hue)+pale*48
    rgb=np.stack([r,g,blue],axis=-1)
    grain=rng.normal(0,1.5,lane.shape)*(density+.45)
    rgb+=grain[...,None]
    # Faint dust stars cluster in the lanes. Brighter, nearer stars are rendered separately.
    stars=rng.random(lane.shape)<np.cos(lat)*(.003+.028*arm+.006*veil)
    rgb+=(stars*rng.uniform(15,108,lane.shape))[...,None]*[.82,.88,1]
    return np.clip(rgb,0,255).astype('uint8')

Image.fromarray(np.vstack([bake(j) for j in range(0,H,64)])).save(ROOT/'pocket_nebula.png')

