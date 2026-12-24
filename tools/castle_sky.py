"""Generate the castle sky and crater relief with NumPy + Pillow. Run from any directory."""
from pathlib import Path
import numpy as np
from PIL import Image

out = Path(__file__).resolve().parents[1]/'src/main/resources/assets/solarion/textures/environment'
out.mkdir(exist_ok=True, parents=True)
rng = np.random.default_rng(18473)


def noise(w, h, nx, ny, octaves, falloff):
    field = np.zeros((h,w), np.float32)
    for i in range(octaves):
        tile = rng.standard_normal((ny,nx)).astype('f')
        # Wrap longitude before bicubic interpolation.
        padded = Image.fromarray(np.tile(tile,(1,3)))
        plane = padded.resize((3*w,h),Image.Resampling.BICUBIC)
        field += falloff**i * np.asarray(plane)[:,w:2*w]
        nx,ny = nx*2,ny*2
    return field/field.std()


def save(name, *channels):
    Image.fromarray(np.clip(np.stack(channels,axis=-1),0,255).astype('uint8')).save(out/(name+'.png'))


def moon():
    n = 1024
    y,x = (np.indices((n,n),dtype='f')+.5-n/2)/(n*.27)
    r = np.hypot(x,y)
    z = np.sqrt(np.maximum(0,1-r*r))
    maria = noise(n,n,8,8,7,.69)
    dust = noise(n,n,48,48,5,.78)
    albedo = .53+.175*np.tanh(1.6*maria)+.05*dust
    relief = np.zeros_like(x)
    # Impact bowls, raised lips and ejecta. Project rim ellipses onto the sphere.
    impacts = [(-.44,-.39,.16),(.37,.29,.22),(-.18,.55,.124),(.52,-.46,.094),(-.64,.22,.085)]
    for _ in range(570):
        a = rng.uniform(0,np.pi*2)
        d = np.sqrt(rng.random())
        impacts.append((np.cos(a)*d,np.sin(a)*d,.005+.067*rng.random()**6))
    for cx,cy,size in impacts:
        u,v = (int(n*(.5+.27*k)) for k in (cx,cy))
        pad = int(n*.27*size*1.7)+2
        s = np.s_[v-pad:v+pad+1,u-pad:u+pad+1]
        dx,dy = x[s]-cx,y[s]-cy
        dist = np.sqrt(dx*dx+dy*dy+(dx*cx+dy*cy)**2/max(.06,1-cx*cx-cy*cy))/size
        dist *= 1+.024*dust[s]+.02*maria[s]
        rim = np.exp(-((dist-1)/.13)**2)
        floor = np.maximum(0,1-dist**3)
        strength = min(1,.24+size*5.5)
        relief[s] += strength*size*(.38*rim-floor+.21*np.exp(-(dist/.21)**2))
        albedo[s] += strength*(.115*rim-.09*floor+.047*np.exp(-((dist-1.12)/.27)**2))
    gy,gx = np.gradient(relief*n*.27)
    light = albedo+.095*gx+.13*gy+.11*z-.12*x-.10*y
    rim = np.exp(-((r-.989)/.013)**2)
    value = np.clip(light,0,1)
    red = 47+242*value+44*rim
    green = 3+84*value**3.3+39*rim
    blue = 16+48*value**3+14*rim
    edge = np.clip((1-r)*n*.27+.5,0,1)
    halo = np.maximum(0,r-1)
    alpha = edge+(1-edge)*(.57*np.exp(-halo*9)+.32*np.exp(-halo*4))*np.clip((1.8-r)*4,0,1)
    save('castle_moon',red*edge+255*(1-edge),green*edge+10*(1-edge),blue*edge+27*(1-edge),255*alpha)


def sky():
    w,h = 2048,1024
    lat = np.linspace(90,-90,h)[:,None]
    cloud = noise(w,h,13,29,7,.64)
    wisps = noise(w,h,32,80,5,.61)
    # Flatten the poles and fade to the terrain fog colour at the horizon.
    veil = np.clip((76-abs(lat))/24,0,1)*np.clip((lat+3)/14,0,1)
    twilight = np.exp(-((lat-2)/34)**2)
    bank = (.5+.5*np.tanh(cloud+wisps*.32)) * veil
    red = 12+48*twilight+bank*(14+wisps*2)-bank**4*28
    green = 3+5*twilight+bank
    blue = 12+11*twilight+bank*2-bank**4*7
    save('castle_night',red,green,blue)


if __name__ == '__main__':
    moon()
    sky()
