"""Procedural arena effects, masks and speech. Run at repository root."""
import math, random, json
from PIL import Image, ImageDraw
from archive_audio import root, events, save, time, tone, noise, lib, chunks, np, signal, rate

rng=random.Random(29)
base=root/'textures/entity'
y,x=np.mgrid[-1:1:512j,-1:1:512j]
r=np.hypot(x,y)
a=np.arctan2(y,x)
def image(name,rgb):
    out=Image.fromarray(np.clip(np.stack(rgb,axis=-1),0,255).astype('uint8'))
    out.save(base/(name+'.png'))
grain=np.random.default_rng(29).normal(0,6,x.shape)
iris=80+40*np.sin(134*a+np.sin(25*r))+30*np.cos(91*a+8*r)+60*np.sin(19*r)
veins=np.exp(-80*np.sin(a*23+np.sin(21*r+a*7))**2)
white=220-95*r**3+grain
shine=200*np.exp(-((x+.18)**2+(y+.21)**2)*320)+80*np.exp(-((x-.1)**2+(y-.12)**2)*700)
image('vigil',[np.where(r<.21,5,np.where(r<.47,v,white-veins*w))+shine
               for v,w in [(iris+55,12),(iris*.35,87),(iris*.23,105)]])
hide=100+23*np.sin(20*x+np.sin(y*17))+grain-55*np.exp(-40*np.sin(12*y+np.sin(12*x))**2)
image('grip',[hide*1.6,hide*.7,hide*1.4])
for name,color,count in [('rift',(45,183,255),10),('fracture',(255,63,68),6)]:
    out=Image.new('RGBA',(512,512))
    draw=ImageDraw.Draw(out)
    for n in range(count):
        angle=n*math.tau/count
        points=[(256,256)]
        for i in range(1,13):
            ang=angle+rng.uniform(-.12,.12)
            points.append((256+20*i*math.cos(ang),256+20*i*math.sin(ang)))
        for width,c in [(15,(18,7,27)),(8,color),(2,(246,250,255))]:
            draw.line(points,c,width)
    out.save(base/(name+'.png'))

def say(line,voice):
    chunks.clear()
    assert lib.espeak_SetVoiceByName(voice)==0
    text=line.encode()
    assert lib.espeak_Synth(text,len(text)+1,0,1,0,1,0,None)==0
    v=np.concatenate(chunks).astype(float)
    return v/max(abs(v))

v=say('Я краще знаю, що для тебе добре.',b'uk+f3')
save('grip',v+.14*noise(v,90,430)*np.linspace(0,1,len(v)))
v=say('Від мене нічого не приховаєш.',b'uk+m3')
save('vigil',v+.29*np.roll(v,2700))
v=say('Перестаньте сміятися з мене!',b'uk+m2')
# A remembered lesson: glassware, bubbles, then the outburst.
t=time(3.8)
lab=np.zeros(max(len(t),len(v)+rate//2))
t=np.arange(len(lab))/rate
for start in (.06,.24,1.37,2.45):
    dt=np.maximum(t-start,0)
    lab+=.15*np.exp(-12*dt)*(tone(dt,2210)+.5*tone(dt,3670))
for start in np.arange(.15,2.7,.12):
    dt=np.maximum(t-start,0)
    lab+=.11*np.exp(-35*dt)*tone(dt,rng.uniform(230,520)+dt*900)
n=rate//2
lab[n:n+len(v)]+=np.tanh(v*2)+.2*np.roll(v,3600)
save('fit',lab)
t=time(1.1)
save('rupture',np.exp(-5*t)*(noise(t,100,4100)+tone(t,83)*.6))
voices=[say('А-а-а! Тепер ми одне!',v) for v in (b'uk+m2',b'uk+m3',b'uk+f3')]
save('three',np.tanh(sum(np.pad(v,(0,max(map(len,voices))-len(v))) for v in voices)))
(root/'sounds.json').write_text(json.dumps(events,indent=2,ensure_ascii=False)+'\n')
