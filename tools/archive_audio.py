"""Original effects. Requires numpy, scipy, ffmpeg and espeakng-loader."""
import ctypes as ct
import json
import subprocess
from pathlib import Path

import espeakng_loader as voice
import numpy as np
from scipy import signal

root = Path('src/main/resources/assets/misterx')
events = json.loads((root/'sounds.json').read_text())
rng = np.random.default_rng(29)
rate = 22050


def save(name, samples):
    samples = samples / max(abs(samples)) * .85
    samples[-120:] *= np.linspace(1,0,120)
    subprocess.run(['ffmpeg','-loglevel','error','-y','-f','f32le','-ar',str(rate),'-ac','1',
                    '-i','-','-c:a','libvorbis','-q:a','6',str(root/'sounds'/f'{name}.ogg')],
                   input=samples.astype('<f4').tobytes(), check=True)
    events[name] = {'sounds':['misterx:'+name]}


def time(seconds):
    return np.arange(int(rate*seconds))/rate


def tone(t,f):
    return np.sin(2*np.pi*f*t)


def noise(t,low,high):
    return signal.sosfilt(signal.butter(3,[low,high],fs=rate,btype='band',output='sos'),rng.normal(size=len(t)))


if __name__ == '__main__':
    for name, duration in [('fold',.32),('unfold',.52),('incident_1',.8)]:
        t = time(duration)
        u = t/duration
        save(name,noise(t,1400,7600)*(np.sin(np.pi*u)**2+.5*np.sin(3*np.pi*u)**8)*(.7+.3*tone(t,36)))

    t = time(.63)
    save('incident_2',noise(t,300,1900)*np.sin(np.pi*t/.63)**4*.18+
         (t>.43)*np.exp(-40*np.maximum(t-.43,0))*(tone(t,580)+tone(t,812)+noise(t,300,5000)))
    t = time(1.6)
    save('incident_3',sum(tone(t,f)*np.exp(-4*t) for f in [824,1893,2934,2942]))
    t = time(2.8)
    save('incident_4',sum(tone(t,f) for f in [932,1210,2254,2445]) *
         np.exp(-46*(t%.054)) * (t%1.55<.9))
    t = time(1.17)
    u = t%.31
    wave = np.cumsum((395+110*tone(u,3)+50*tone(t,1.9))/rate)
    save('incident_5',np.sin(np.pi*u/.31)**2*(tone(wave,1)+.55*tone(wave,2)+.4*tone(wave,3)+
         .22*noise(t,900,5000)))
    t = time(1.8)
    u = t%.6
    save('incident_9',(tone(u,84)+.7*tone(u,158)+.45*tone(u,259)+noise(u,90,1150))*np.exp(-10*u))

# Render a Ukrainian line locally, then add filtered breath and a short room reflection.
lib = voice.load_library()
assert lib.espeak_Initialize(2,0,voice.get_data_path().encode(),0)==rate
assert lib.espeak_SetVoiceByName(b'uk+m3')==0
lib.espeak_SetParameter(1,120,0)
lib.espeak_SetParameter(3,24,0)
chunks = []


@ct.CFUNCTYPE(ct.c_int,ct.POINTER(ct.c_short),ct.c_int,ct.c_void_p)
def collect(data,n,events):
    if n:
        chunks.append(np.ctypeslib.as_array(data, shape=(n,)).copy())
    return 0


lib.espeak_SetSynthCallback(collect)
if __name__ == '__main__':
    line = 'Дивись… мені в очі.'.encode()
    assert lib.espeak_Synth(line,len(line)+1,0,1,0,1,0,None)==0
    v = np.concatenate(chunks).astype(float)
    v /= max(abs(v))
    v += noise(v,1300,5200)*signal.sosfilt(signal.butter(2,45,fs=rate,output='sos'),abs(v))
    save('incident_6',v+.26*np.roll(v,2200)+.11*np.roll(v,3900))
    (root/'sounds.json').write_text(json.dumps(events,indent=2,ensure_ascii=False)+'\n')
