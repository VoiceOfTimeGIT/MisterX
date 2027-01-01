"""Generate original mono sound effects with NumPy, SciPy and FFmpeg."""
from pathlib import Path
import json
import subprocess
import numpy as np
from scipy.signal import butter, sosfilt

root = Path(__file__).resolve().parents[1] / "src/main/resources/assets/misterx"
(root / "sounds").mkdir(parents=True, exist_ok=True)
rng = np.random.default_rng(1290)
rate = 32000
manifest = root / "sounds.json"
events = json.loads(manifest.read_text()) if manifest.exists() else {}


def timeline(seconds):
    return np.arange(int(seconds * rate)) / rate


def air(t, lo, hi):
    band = butter(3, [lo, hi], fs=rate, btype="bandpass", output="sos")
    x = sosfilt(band, rng.normal(size=len(t)))
    return x / np.std(x)


def wave(t, hz):
    return np.sin(2 * np.pi * hz * t)


def puff(t, center, width):
    return np.exp(-((t-center)/width)**2)


def save(name, x, echo=0.22):
    y = x.copy()
    for delay, gain in [(0.071, echo), (0.169, -echo*.7), (.321, echo*.45)]:
        n = int(delay * rate)
        y[n:] += gain * x[:-n]
    y[:160] *= np.linspace(0, 1, 160)
    y[-1600:] *= np.linspace(1, 0, 1600)
    y *= .79 / np.max(np.abs(y))
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-f", "f32le",
                    "-ar", str(rate), "-ac", "1", "-i", "-", "-c:a", "libvorbis",
                    "-q:a", "5", str(root / "sounds" / (name+".ogg"))],
                   input=y.astype("<f4").tobytes(), check=True)
    events[name] = {"sounds": ["misterx:"+name]}


t = timeline(2.8)
hiss = air(t, 3800, 6900)
voice = air(t, 550, 860) + .45*air(t, 1500, 1910)
whisper = (puff(t,.45,.19)+puff(t,1.32,.38))*voice + hiss*(
    .8*puff(t,.23,.07)+.6*puff(t,.93,.13)+puff(t,1.95,.24))
save("distant_whisper", whisper, .38)
save("reverse_whisper", whisper[::-1]*.7 + air(t,200,430)*puff(t,2,.43))
save("breathing", (air(t,180,530)+.2*hiss)*puff(t,.74,.48)*(1+.12*wave(t,8)))
# The same double inhalation and falling metallic resonance recur across days.
for day in range(1, 6):
    pulse = puff(t,.47,.14)+1.4*puff(t,1.13,.28)
    rasp = air(t,270,450)+day*.06*air(t,2100,4200)
    ring = wave(t, 183-12*t)+.6*wave(t, 187-11*t)+day*.08*wave(t, 560-38*t)
    save("presence_"+str(day), pulse*rasp*.45 + ring*puff(t,1.38,.59), .28)
t = timeline(7.5)
save("dark_ambience", (wave(t,71)+wave(t,72.3)+.48*air(t,88,119))*puff(t,3.4,1.65))
t = timeline(3.8)
save("tension", (air(t,110,140)+wave(t,98+4*t))*puff(t,2.7,.7))
save("distant_echo", (wave(t,328-6*t)+air(t,310,380))*puff(t,.62,.38), .76)
save("distorted_echo", np.tanh(3*wave(t,141-9*t)+air(t,180,340))*puff(t,1,.5), .57)
t = timeline(.78)
save("knock", (wave(t,116)+.55*wave(t,269)+.32*air(t,290,1100))*np.exp(-13*t)
     + .65*air(t,700,2600)*np.exp(-95*t), .13)
(root / "sounds.json").write_text(json.dumps(events, indent=2)+"\n")
