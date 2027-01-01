"""Generate Mister O's day-five call with his existing Ukrainian voice."""
import json
from archive_audio import root, events, save, time, tone, noise, lib, chunks, np, signal, rate

text = 'О шостій. Хол лікарні. Коли скло потемніє, торкнись його.'.encode()
chunks.clear()
assert lib.espeak_SetVoiceByName(b'uk+m3') == 0
assert lib.espeak_Synth(text,len(text)+1,0,1,0,1,0,None) == 0
voice = np.concatenate(chunks).astype(float)
voice /= max(abs(voice))
band = signal.butter(3,[280,3300],fs=rate,btype='band',output='sos')
line = signal.sosfilt(band,voice) + .012*noise(voice,600,4000)
t = time(.73)
ring = (.19*tone(t,410)+.13*tone(t,591))*(.65+.35*tone(t,22))
ring *= np.where(t < .6, np.sin(np.pi*(t%.3)/.3)**.5, 0)
save('telephone_o',np.concatenate([ring,line]))
(root/'sounds.json').write_text(json.dumps(events,indent=2,ensure_ascii=False)+'\n')
