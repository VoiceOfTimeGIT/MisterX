"""Generate original archive pixel art and item models with Pillow."""
import json
import random
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

base = Path('src/main/resources/assets/misterx')
rng = random.Random(29)
for path in ['items', 'models/item', 'models/block', 'textures/block', 'textures/gui', 'textures/item', 'blockstates', 'lang']:
    (base/path).mkdir(parents=True, exist_ok=True)


def save(path, data):
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2)+'\n')


def font(size):
    return ImageFont.truetype('DejaVuSansMono-Bold.ttf', size)


names = dict(stabilizer='Стабілізатор', injector='Стерильний ін’єктор',
             serum='Сироватка X-29', jagermeister='Jägermeister')
lang = {}
for name, label in names.items():
    lang['item.misterx.'+name] = label
    model = 'misterx:item/'+name
    save(base/f'items/{name}.json', dict(model=dict(type='minecraft:model', model=model)))
    save(base/f'models/item/{name}.json', dict(parent='minecraft:item/generated', textures=dict(layer0=model)))
    icon = Image.new('RGBA', (32,32))
    d = ImageDraw.Draw(icon)
    black = '#15222a'
    if name in ('injector','serum'):
        d.rectangle((15,0,16,10),'#a0b8bd')
        d.rectangle((13,8,18,12),'#587983',black)
        d.rectangle((11,11,20,24),'#d2edf0',black)
        d.rectangle((13,13,18,22),'#c8153a' if name=='serum' else '#70a8ba')
        d.line((12,12,12,21),'white')
        for y in range(14,22,3):
            d.line((17,y,19,y),black)
        d.rectangle((9,23,22,25),'#81979a',black)
        d.rectangle((14,25,17,30),'#81979a',black)
        d.rectangle((11,29,20,31),'#bdcbd3',black)
        icon = icon.rotate(-45)
    elif name=='stabilizer':
        d.polygon([(12,4),(19,4),(19,13),(24,18),(24,28),(7,28),(7,18),(12,13)],'#83adc6',black)
        d.rectangle((9,18,22,26),'#036986')
        d.rectangle((9,18,22,20),'#27eee0')
        d.rectangle((10,4,21,9),'#f3b352',black)
        d.line((10,17,10,24),'white',2)
        d.line((14,10,14,13),'white')
    else:
        d.rounded_rectangle((6,9,25,30),3,'#123425',black)
        d.rectangle((12,3,19,10),'#1c4e36')
        d.rectangle((11,1,20,5),'#ce5020',black)
        d.line((8,12,8,27),'#578c52',2)
        d.rectangle((8,13,23,26),'#e1ce90')
        d.rectangle((8,21,23,24),'#b5350d')
        d.ellipse((12,13,19,20),'#372418')
        d.line((16,14,16,18),'white')
        d.line((14,15,18,15),'white')
    icon.save(base/f'textures/item/{name}.png')

for n, symbol in enumerate(['X','♚','III','04','05','REC','M/O','X','X-29','М','О','МО','III','X','♟'],1):
    key = f'file_{n}'
    lang['block.misterx.'+key] = f'Документ №{n}'
    save(base/f'blockstates/{key}.json', {'variants':{'':{'model':'misterx:block/'+key}}})
    texture = 'misterx:block/'+key
    faces = {side:dict(texture='#page',uv=[0,0,16,16] if side in ['up','down'] else [0,0,16,1])
             for side in ['up','down','north','south','west','east']}
    faces['up']['rotation'] = 90
    save(base/f'models/block/{key}.json',dict(textures=dict(particle=texture,page=texture),
         elements=[{'from':[2,0,3],'to':[14,0.65,13],'faces':faces}]))
    red = '#882e23'
    accent = [red,'#493a2f','#425c44','#4e555c','#856338','#444141',red,red,'#146566','#60365e','#78262a',red,'#443747','#156271','#275890'][n-1]
    paper = Image.new('RGB',(32,32),accent)
    d = ImageDraw.Draw(paper)
    d.rectangle((2,1,30,29),'#e4d3a9')
    d.text((4,1),str(n),accent,font(12))
    for j in range(5):
        d.line((5,13+3*j,rng.randrange(18,29),13+3*j),'#806753')
    d.rectangle((19,4,26,10),accent)
    d.line((3,0,3,8),'#a2a2a2',2)
    paper.save(base/f'textures/block/{key}.png')

    sheet = Image.new('RGB',(304,216))
    for y in range(216):
        for x in range(304):
            grain = rng.randrange(-6,7)-max(0,10-min(x,y,303-x,215-y))*4
            sheet.putpixel((x,y),tuple(c+grain for c in (237,222,190)))
    d = ImageDraw.Draw(sheet)
    d.rectangle((6,6,297,209),outline='#a48d6a')
    d.line((64,7,64,208),'#bf9380')
    d.line((70,42,289,42),accent)
    d.line((70,189,289,189),'#af9676')
    d.rectangle((13,14,56,68),'#fff1d1')
    d.rectangle((15,16,54,63),'#50483c')
    if n==1:
        d.ellipse((20,48,49,75),'#28241e')
        d.ellipse((24,23,45,50),'#bb9f7c')
        d.pieslice((22,20,46,43),180,360,'#281e1a')
        for j in range(5):
            d.line((19,35+j*2,50,31+j*2),'#130d0d',3)
    elif n==2:
        for i in range(64):
            x,y=15+i%8*5,20+i//8*5
            if (i//8+i%8)%2:
                d.rectangle((x,y,x+4,y+4),'#dabd8a')
        for x,y in [(17,21),(27,39),(40,30)]:
            d.rectangle((x,y,x+9,y+12),'#eed7b2')
            d.text((x,y),'♚','#241611',ImageFont.truetype('DejaVuSans.ttf',12))
    elif n in (3,9):
        sheet.paste(icon if n==3 else Image.open(base/'textures/item/serum.png'),(19,23),
                    icon if n==3 else Image.open(base/'textures/item/serum.png'))
    else:
        d.text((35,40),symbol,'#efdbb1',font(15),anchor='mm')
    d.rounded_rectangle((18,0,26,24),4,outline='#686358',width=2)
    d.text((35,83),f'{n:02}',accent,font(20),anchor='mm')
    d.text((35,100),f'{min(13+n,21) if n!=9 else 20}.11',accent,font(9),anchor='mm')
    for _ in range(45):
        x,y = rng.randrange(11,57),rng.randrange(112,202)
        r = rng.choice([1,1,1,2,4,6])
        d.ellipse((x-r,y-r,x+r,y+r),red if n==8 else '#ceb88e')
    d.ellipse((10,141,59,190),outline=accent,width=2)
    d.ellipse((13,144,56,187),outline=accent)
    d.text((35,165),'СЕКРЕТ' if n==7 else 'X / 29',accent,font(9),anchor='mm')
    sheet.save(base/f'textures/gui/{key}.png')

for locale in ('en_us','uk_ua'):
    path = base/f'lang/{locale}.json'
    save(path,{**(json.loads(path.read_text()) if path.exists() else {}),**lang})
recipe = base.parents[1]/'data/misterx/recipe/serum.json'
recipe.parent.mkdir(parents=True,exist_ok=True)
save(recipe,dict(type='minecraft:crafting_shaped',pattern=['RIR','GSG','VFV'],
    key=dict(R='minecraft:redstone',I='misterx:injector',G='minecraft:gold_ingot',
             S='misterx:stabilizer',V='minecraft:glass',F='minecraft:iron_ingot'),
    result=dict(id='misterx:serum')))

# A school notebook sketch, drawn for the final diary page.
sketch=Image.new('RGBA',(208,128))
pen=ImageDraw.Draw(sketch)
ink='#224973'
for row in range(8):
    for col in range(8):
        x,y=72+col*8,53+row*7
        pen.rectangle((x,y,x+8,y+7),fill=ink if (row+col)%2 else None,outline=ink)
for x,side in [(37,1),(171,-1)]:
    pen.ellipse((x-13,21,x+13,48),outline=ink,width=2)
    for dx in (-5,5):
        pen.ellipse((x+dx,30,x+dx+2,33),ink)
    pen.arc((x-6,31,x+7,42),0,180,ink,width=2)
    pen.line([(x,48),(x,85),(x-15,113)],ink,2)
    pen.line([(x,85),(x+15,109)],ink,2)
    pen.line([(x-19*side,75),(x,59),(x+30*side,60)],ink,2)
pen.text((104,19),'МИ ДРУЗІ',ink,font(12),anchor='mm')
sketch.save(base/'textures/gui/sketch.png')
