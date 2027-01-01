"""Short non-musical, mono stingers for the hospital chase."""
import json
import subprocess
from pathlib import Path
import numpy as np
from scipy.signal import butter, sosfilt

root = Path(__file__).resolve().parents[1]/'src/main/resources/assets/misterx'
manifest = root/'sounds.json'
events = json.loads(manifest.read_text())
rng = np.random.default_rng(29)
rate = 24000
for name, duration in [('scratch', .48), ('gasp', .39)]:
    t = np.arange(int(rate*duration))/rate
    u = t/duration
    air = sosfilt(butter(3, [480,4600], fs=rate, btype='band', output='sos'), rng.normal(size=len(t)))
    if name == 'scratch':
        wave = (air+.2*np.sin(2*np.pi*(1620*t-930*t*t))) * np.sin(3*np.pi*u)**4
    else:
        wave = air*np.sin(np.pi*u)**2 + 1.6*np.sin(2*np.pi*(156*t-145*t*t))*np.exp(-12*t)
    wave *= .58*(1-u)**.45*np.minimum(t*700,1)/max(abs(wave))
    subprocess.run(['ffmpeg','-loglevel','error','-y','-f','f32le','-ar',str(rate),'-ac','1',
                    '-i','-','-c:a','libvorbis','-q:a','6',str(root/'sounds'/f'{name}.ogg')],
                   input=wave.astype('<f4').tobytes(), check=True)
    events[name] = {'sounds':['misterx:'+name]}
manifest.write_text(json.dumps(events,indent=2)+'\n')
