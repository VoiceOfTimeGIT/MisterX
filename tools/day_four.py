"""Fourth-day inventory art and voice effects."""
import json
from PIL import Image,ImageDraw,ImageFont
from archive_audio import root,events,save,noise,lib,chunks,np,signal


def write(path,data):
    (root/path).write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n')


items={'key':('Ключ B07','⚿'),'class_photo':('Шкільне фото','♟♟♟'),'letter':('Лист МістераО','О'),
       'tape':('Касета №29','◉ ◉'),'memory':('Останній спогад','♚'),'inside':('Записка','М'),'locked':('Записка','М')}
for lang in ('uk_ua','en_us'):
    path=f'lang/{lang}.json'
    write(path,{**json.loads((root/path).read_text()),**{'item.misterx.'+k:v[0] for k,v in items.items()}})
for key,(_,glyph) in items.items():
    model='misterx:item/'+key
    write(f'items/{key}.json',dict(model=dict(type='minecraft:model',model=model)))
    write(f'models/item/{key}.json',dict(parent='minecraft:item/generated',textures=dict(layer0=model)))
    im=Image.new('RGBA',(32,32))
    d=ImageDraw.Draw(im)
    if key=='key':
        d.ellipse((10,1,22,13),'#dbb466',outline='#513b21',width=2)
        d.ellipse((14,5,18,9),'#241e18')
        d.rectangle((14,12,17,29),'#ddbd69')
        for y in (23,28): d.rectangle((17,y,22,y+2),'#ab7734')
    elif key=='memory':
        d.text((16,16),glyph,'white',ImageFont.truetype('DejaVuSans.ttf',29),anchor='mm',stroke_width=2,stroke_fill='#379bde')
    elif key=='tape':
        d.rounded_rectangle((1,6,30,26),2,'#211f24',outline='#956f52')
        d.rectangle((4,9,27,20),'#e8d3ab')
        for x in (10,21): d.ellipse((x-3,12,x+3,18),'#191719')
    else:
        d.rectangle((1,5,30,26),'#d6b88a',outline='#60473d')
        d.text((16,16),glyph,'#22171d',ImageFont.truetype('DejaVuSans.ttf',10 if key=='class_photo' else 26 if key=='black_king' else 16),anchor='mm',stroke_width=1,stroke_fill='#ae9369')
    im.save(root/f'textures/item/{key}.png')

def speak(text,voice):
    chunks.clear()
    assert lib.espeak_SetVoiceByName(voice)==0
    line=text.encode()
    assert lib.espeak_Synth(line,len(line)+1,0,1,0,1,0,None)==0
    v=np.concatenate(chunks).astype(float)
    return v/max(abs(v))

pause=np.zeros(11025)
lines=[('Запис номер двадцять дев’ять. Пацієнте Ікс, ви мене чуєте?',b'uk+m1'),
       ('Будь ласка... не дозволяйте їм...',b'uk+f5'),
       ('Не бійся, сонечко. Мама завжди буде поруч.',b'uk+f3'),
       ('Дивись мені в очі.',b'uk+m3')]
parts=[]
for text,voice in lines:
    parts.extend([speak(text,voice),pause])
t=np.arange(66150)/22050
crash=noise(t,1000,9200)*np.exp(-3*(t%.6))*1.2+np.sin(t*5600)*np.exp(-4*t)
voices=[speak('Нам тісно!',voice) for voice in (b'uk+f5',b'uk+f3',b'uk+m3')]
chorus=sum(np.pad(v,(0,max(map(len,voices))-len(v))) for v in voices)
v=np.concatenate(parts+[crash,pause,pause,chorus])
save('tape',np.tanh(2*signal.sosfilt(signal.butter(3,[280,4000],fs=22050,btype='band',output='sos'),v))+.025*noise(v,200,8000))
save('look',speak('Подивись на мене.',b'uk+m3'))
save('classroom',sum(np.roll(speak('Ха ха ха!',b'uk+f5'),i) for i in [0,1700,3500]))
save('trip',speak('Відвали! Пішов звідси!',b'uk+m2'))
save('siren',np.sin(2*np.pi*530*t+96*np.sin(t*5))*.6)
write('sounds.json',events)
