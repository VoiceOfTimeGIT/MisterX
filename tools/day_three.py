"""Third-day inventory art and voice effects."""
import json
from PIL import Image,ImageDraw,ImageFont
from archive_audio import root,events,save,noise,lib,chunks,np,signal


def write(path,data):
    (root/path).write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n')


items={'black_king':('Чорний король','♚'),'family':('Сімейний портрет','♟♟♟'),'note':('Записка від М','М')}
for lang in ('uk_ua','en_us'):
    path=f'lang/{lang}.json'
    write(path,{**json.loads((root/path).read_text()),**{'item.misterx.'+k:v[0] for k,v in items.items()}})
for key,(_,glyph) in items.items():
    model='misterx:item/'+key
    write(f'items/{key}.json',dict(model=dict(type='minecraft:model',model=model)))
    write(f'models/item/{key}.json',dict(parent='minecraft:item/generated',textures=dict(layer0=model)))
    im=Image.new('RGBA',(32,32))
    d=ImageDraw.Draw(im)
    if key!='black_king':
        d.rectangle((1,5,30,26),'#d6b88a',outline='#60473d')
    d.text((16,16),glyph,'#22171d',ImageFont.truetype('DejaVuSans.ttf',10 if key=='family' else 26 if key=='black_king' else 16),anchor='mm',stroke_width=1,stroke_fill='#ae9369')
    im.save(root/f'textures/item/{key}.png')

def speak(text,voice):
    chunks.clear()
    assert lib.espeak_SetVoiceByName(voice)==0
    line=text.encode()
    assert lib.espeak_Synth(line,len(line)+1,0,1,0,1,0,None)==0
    v=np.concatenate(chunks).astype(float)
    return v/max(abs(v))


for key,text in [('cold','Відчини... Мені холодно...'),('lies','Він знову тобі бреше...'),('cry','Залиште мене в спокої!')]:
    v=speak(text,b'uk+f5' if key=='cry' else b'uk+f3')
    save(key,np.tanh(5*v+np.roll(v,2000)) if key=='cry' else v*.45+noise(v,800,6500)*abs(v)*.8)
write('sounds.json',events)
