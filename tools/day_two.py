"""Generate the hospital print, telephone, chess piece and second-day sounds."""
import json
import math
import random
from PIL import Image, ImageDraw
from archive_audio import root, events, save, time, tone, noise, lib, chunks, np, signal


def write(path, data):
    (root/path).write_text(json.dumps(data,indent=2,ensure_ascii=False)+'\n')


for lang in ('en_us','uk_ua'):
    path=f'lang/{lang}.json'
    write(path, {**json.loads((root/path).read_text()),'item.misterx.photo':'Стара фотографія',
                 'item.misterx.white_king':'Білий король','block.misterx.phone':'Телефон'})
for item in ('photo','white_king'):
    model='misterx:item/'+item
    write(f'items/{item}.json',dict(model=dict(type='minecraft:model',model=model)))
    write(f'models/item/{item}.json',dict(parent='minecraft:item/generated',textures=dict(layer0=model)))

# Draw the courtyard on a sepia print.
rng=random.Random(17)
im=Image.new('RGB',(222,134),'#bfa989')
d=ImageDraw.Draw(im)
def rect(x,y,w,h,c):
    d.rectangle((x,y,x+w-1,y+h-1),c)
for _ in range(70):
    x,y=rng.randrange(222),rng.randrange(45)
    rect(x,y,rng.randrange(9,47),rng.randrange(1,5),rng.choice(['#c9b797','#cebea0','#b4a182']))
rect(0,96,222,38,'#524637')
rect(17,38,188,68,'#86765e')
for y in [38,66,94,102]:
    rect(15,y,192,4,'#463e35')
for x in range(17,206,26):
    rect(x,40,5,61,'#5e5345')
    for y in (48,76):
        rect(x+7,y,16,13,'#302c25')
        rect(x+8,y,14,10,'#594f41')
        rect(x+14,y,1,11,'#2d2b25')
        rect(x+7,y+5,15,1,'#2d2b25')
rect(149,49,4,4,'#171513')
rect(148,53,6,7,'#171513')
rect(93,30,36,40,'#49423b')
rect(96,32,30,34,'#783f2c')
rect(108,38,6,22,'#e1d4b4')
rect(101,46,20,6,'#e1d4b4')
rect(91,27,40,4,'#27251f')
rect(98,72,26,32,'#1b1815')
rect(110,73,2,30,'#655848')
rect(82,68,58,6,'#39352e')
for x in (86,131):
    rect(x,74,5,32,'#b09c81')
for i in range(10):
    rect(91-i*2,104+i*3,40+i*4,2,'#a7967b')
for x in [1,13,32,65,175,197,220]:
    h=rng.randint(10,36) if 20<x<190 else rng.randint(45,90)
    rect(x-2,108-h,4,h,'#322d23')
    for i in range(8):
        w=3+i*2
        rect(x-w,106-h+i*h//11,w*2,h//9,'#3c362b')
for x in range(222):
    for y in range(134):
        grain=rng.randrange(-14,15)-int(28*((x-111)**2/12321+(y-67)**2/4489))
        im.putpixel((x,y),tuple(max(0,v+grain) for v in im.getpixel((x,y))))
im.save(root/'textures/gui/hospital.png')
icon=Image.new('RGBA',(32,32))
d=ImageDraw.Draw(icon)
rect(1,4,30,24,'#e3ceaa')
icon.paste(im.resize((26,17)),(3,6))
icon.save(root/'textures/item/photo.png')
icon=Image.new('RGBA',(32,32))
d=ImageDraw.Draw(icon)
for x,y,w,h in [(14,2,4,8),(11,4,10,3),(8,10,16,5),(11,15,10,3),(13,18,6,6),(10,24,12,3),(7,27,18,4)]:
    rect(x,y,w,h,'#ae8755')
    rect(x+1,y,w-3,h-1,'#fff3d5')
icon.save(root/'textures/item/white_king.png')

dial=Image.new('RGB',(16,16),'#422023')
d=ImageDraw.Draw(dial)
d.ellipse((1,1,14,14),'#b18f65')
for n in range(10):
    x,y=round(7+5*math.cos(.62*n)),round(7+5*math.sin(.62*n))
    rect(x,y,2,2,'#261919')
dial.save(root/'textures/block/dial.png')
body=Image.new('RGB',(16,16),'#311d20')
ImageDraw.Draw(body).rectangle((0,0,15,15),outline='#1d1416')
ImageDraw.Draw(body).line((1,1,14,1),'#633738')
body.save(root/'textures/block/bakelite.png')
boxes=[]
for a,b,skin in [([2,0,2],[14,3,14],'body'),([5,3,4],[13,4,12],'dial'),
                 ([2,3,1],[6,7,5],'body'),([2,3,11],[6,7,15],'body'),([2,6,2],[6,8,14],'body')]:
    boxes.append({'from':a,'to':b,'faces':{f:dict(texture='#'+(skin if f=='up' else 'body'),uv=[0,0,16,16])
                 for f in ('north','south','east','west','up','down')}})
write('models/block/phone.json',dict(textures=dict(body='misterx:block/bakelite',dial='misterx:block/dial',
      particle='misterx:block/bakelite'),elements=boxes))
for part in boxes[2:]:
    for bound in ('from','to'):
        part[bound][1]+=1
        part[bound][0]+=1
write('models/block/lifted.json',dict(textures=dict(body='misterx:block/bakelite',dial='misterx:block/dial',
      particle='misterx:block/bakelite'),elements=boxes))
write('blockstates/phone.json',{'variants':{'lifted=false':{'model':'misterx:block/phone'},
                                            'lifted=true':{'model':'misterx:block/lifted'}}})

t=time(.17)
save('signal',tone(t,1010)*np.exp(-25*t))
t=time(1.5)
save('slam',(tone(t,64)+noise(t,90,2200))*np.exp(-6*t))
t=time(3)
save('pulse',tone(t,58)*(np.exp(-20*(t%.85))+.6*np.exp(-24*((t-.18)%.85))))
save('alarm',np.sin(t*1900+60*np.sin(t*6))*np.sin(t*np.pi)**2)
def speak(text,voice):
    chunks.clear()
    assert lib.espeak_SetVoiceByName(voice)==0
    line=text.encode()
    assert lib.espeak_Synth(line,len(line)+1,0,1,0,1,0,None)==0
    v=np.concatenate(chunks).astype(float)
    return v/max(abs(v))
v=speak("Добрий вечір. Ви часом не бачили мого сина? Він дуже слухняний хлопчик. Просто іноді його потрібно... змусити.",b'uk+f3')
save('telephone',signal.sosfilt(signal.butter(3,[420,3300],fs=22050,btype='band',output='sos'),v)+noise(v,600,4000)*.015)
v=[speak(text,voice) for text,voice in [('Допоможи мені!',b'uk+f5'),('Не слухай його!',b'uk+f3'),('Замовкни!',b'uk+m3')]]
save('chorus',np.tanh(3*sum(np.pad(a,(0,max(map(len,v))-len(a))) for a in v)))
write('sounds.json',events)
