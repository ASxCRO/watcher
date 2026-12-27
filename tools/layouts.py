import re
from xml.etree import ElementTree as ET
from struct import pack,unpack_from
from io import BytesIO
from pathlib import Path
from zipfile import ZipFile
from PIL import Image,ImageDraw,ImageFont
import math, itertools,lzma
from hashlib import sha256
root=Path('app/src/main/assets')
def var(n):
    assert n>=0
    return bytes([n]) if n<128 else bytes([128+(n&127)])+var(n>>7)

def f(i,v):
    if isinstance(v,int): return var(i*8)+var(v)
    if isinstance(v,str): v=v.encode()
    return var(i*8+2)+var(len(v))+v

def coords(raw):
    return b''.join(f(i+1,int(v)) for i,v in enumerate(raw.split(',')))

def ref(name):
    return name.split('_')[1].split('.')[0]

def layout(config,title,legacy=False):
    head=b''
    for elem in config:
        tag={'background':0,'time':1,'date':2,'widget':3}[elem.get('label')]
        part=f(1,tag)+f(2,0)+(f(3,0) if tag!=3 else b'')+f(4,'')
        for index,child in enumerate(elem):
            a=child.attrib
            mode=int(a['ambient_mode'])
            kind={'single_res':1,'selected_res':2,'combined_res':3,'hand_res':5}[a['draw_type']]
            typ=int(a.get('value_type',0))
            if kind==5:
                item=f(1,ref(a['res_left']))+f(2,coords(a['rotate_rect']))+f(3,coords(a['rotate_point_hand']))+f(4,0)+f(5,360)+f(6,typ)+f(9,mode)
            else:
                item=b''.join(f(1,ref(x)) for x in a['res_name'].split(','))
                pos=coords(a['res_position'])
                if kind==1:item+=f(2,pos)+f(5,mode)
                if kind==2:item+=f(2,pos)+f(3,typ)+f(6,mode)
                if kind==3:
                    item+=(f(2,ref(a['res_invalid'])) if legacy else b'')+f(2,ref(a['res_default']))+f(3,pos)+f(4,1)+f(5,typ)+f(6,'')
                    if not legacy:item+=f(7,0)+f(8,0)
                    item+=f(13,mode)
            if kind==3 and not legacy:
                # Widget containers, v2 Element.8 / Container.6 and Container.8.
                slot={0:10,2:11,9:17}[typ]
                layer=f(1,0)+f(2,kind)+f(6,item)
                part+=f(8,f(1,index)+f(2,0)+f(6,layer)+f(8,slot))
            else:
                part+=f(5,f(1,index)+f(2,kind)+f(kind+3,item))
        head+=f(1,part)
    return head+f(2,title)+f(3,title)

def validate_templates():
    for name in ['DigitalPro','SportGT','TitaniumMinimal','TacticalOLED']:
        with ZipFile(root/(name+'.hwt')) as z,ZipFile(BytesIO(z.read('com.huawei.watchface'))) as w:
            b=w.read('watchface.bin')
            actual=b[16:16+unpack_from('<H',b,2)[0]]
            rendered=layout(ET.fromstring(w.read('watchface/watch_face_config.xml')),name,legacy=True)
            if actual!=rendered:
                i=next((i for i,(l,r) in enumerate(zip(actual,rendered)) if l!=r),0)
                print('OUT',name,i,actual[i:i+30].hex(),rendered[i:i+30].hex())
            assert actual==rendered
    print('OUT verified four source layouts')
validate_templates()

from zipfile import ZipInfo
def unpack(data):
    with ZipFile(BytesIO(data)) as z:
        return {key:z.read(key) for key in z.namelist()}

def archive(files):
    stream = BytesIO()
    with ZipFile(stream, "w") as z:
        for name, data in files.items():
            z.writestr(ZipInfo(name),data,compress_type=0)
    return stream.getvalue()

def serialize(img, fmt):
    buf = BytesIO()
    if fmt=='PNG':img.save(buf,fmt,optimize=True)
    else:img.save(buf,fmt,quality=90,optimize=True)
    return buf.getvalue()

def encode(img):
    pixels=img.convert('RGBA').tobytes('raw','BGRA')
    # Watch resources store either BGRA pixels or runs of repeated pixels.
    raw=bytearray(pack('<IHH',0x88882345,*img.size))
    for match in re.finditer(rb'(.{4})(?:\1)*',pixels,re.S):
        px=match[1]
        count=(match.end()-match.start())//4
        if count>3 or px==b'\x89\x67\x45\x23':
            raw.extend(b'\x89\x67\x45\x23'+px+pack('<I',count))
        else:
            raw.extend(px*count)
    return raw


# Centres of hour pair, minute pair and optional analogue subdial.
from functools import lru_cache

@lru_cache(None)
def font(size,style="Bold"):
    return ImageFont.truetype('/usr/share/fonts/truetype/lato/Lato-'+style+'.ttf',size)

def glyph(text,w,h,color,style='Heavy'):
    face=font(100,style)
    x,y,r,b=face.getbbox(text)
    im=Image.new("RGBA",(r-x,b-y))
    ImageDraw.Draw(im).text((-x,-y),text,font=face,fill=color)
    width=min(w-3,int((r-x)*(h-3)/(b-y)))
    height=min(h-3,int((b-y)*(w-3)/(r-x)*1.12))
    im=im.resize((width,height),Image.Resampling.LANCZOS)
    out=Image.new("RGBA",(w,h))
    out.alpha_composite(im,((w-width)//2,(h-height)//2))
    return out

NAMES=["W301","W302","W303","W304","W305","W306","W307","W308","W309","W310","W311","W312","W313","W314","W315","W316","W317","W318","W319","W320","W321","W322","W323","W324"]
LABELS=["Titanium Minimal","Silver Horizon","Carbon Precision","Midnight Steel","Apex Runner","Endurance","Velocity","Summit","Grid","Pulse","Mono","Terminal","Black Ops","Ranger","Expedition","Night Vision","Heritage","Executive","Metropolitan","Chronograph","Orbit","Eclipse","Liquid Time","Solar"]
CONCEPT=[4,0,3,10,19,18,11,22,16,13,14,17,6,9,7,12,2,1,8,5,20,15,23,21]
def make(i):
    name=NAMES[i]
    i=CONCEPT[i]
    dark='#090b0e'
    light='#f4eddc'
    base,ink,gold=[('#10283b',light,'#f1ba72'),('#f5edda','#141c36','#a43629'),('#eedbb4','#452610','#7f532a'),('#08090a','#f7cc85','#eed9ac'),('#dfe3dd','#172b2f','#bf431f'),('#601e26',light,'#e1cbc0'),
        ('#131619',light,'#ffb438'),('#01463e','#eaffea','#f6a836'),('#d7d5c9','#111723','#c52822'),('#292e22','#eee1c4','#ed8831'),('#102d56',light,'#72dcf0'),('#16191d',light,'#ffc21c'),
        ('#061608','#a4ff75','#75c57f'),(dark,'#a8fcea','#fe4778'),('#101113',light,'#979da1'),('#120b08','#ff9d4c','#ca5626'),('#13151c','#ffe248','#dee1fc'),('#041711','#78ffbf','#42c990'),
        ('#101820',light,'#ffc12e'),('#151119',light,'#ff5545'),('#0a0c1a',light,'#9b95ff'),('#271736',light,'#ffb476'),('#081a25',light,'#6df5cf'),('#1222ad',light,'#d0ff36')][i]
    bg=Image.new('RGBA',(466,466),base)
    draw=ImageDraw.Draw(bg)
    top=ET.Element('watchface')
    groups={key:ET.SubElement(top,'element',label=key,is_support_option='false',res_preview='') for key in ('background','date','widget','time')}
    layers=[None,bg]
    def resource(img):
        layers.append(img)
        return 'A100_%03d.png'%len(layers)
    def add(key,kind,ambient=0,**attrs):
        parent=groups[key]
        return ET.SubElement(parent,'layer',index=str(len(parent)+1),draw_type=kind,ambient_mode=str(ambient),**attrs)
    def xy(x,y):return str(x)+','+str(y)
    add('background','single_res',res_name='A100_002.png',res_position='0,0')
    paint=[]
    def select(group,typ,x,y,w,h,choices,index,color,ambient=0,style='Heavy'):
        pics=[glyph(str(val),w,h,color,style) for val in choices]
        add(group,'selected_res',ambient,value_type=str(typ),res_name=','.join(resource(im) for im in pics),res_position=xy(x,y))
        paint.append((ambient,pics[index],x,y))
    def pair(typ,x,y,w,h,sample,color,ambient=0,style='Heavy'):
        for index in (0,1):
            t=typ+index
            select('date' if t>=70 else 'time',t,x+index*w,y,w,h,range({59:3,61:6,63:6,70:4}.get(t,10)),int(sample[index]),color,ambient,style)
    def label(t,x,y,size,c=ink,serif=False):
        ft=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSerif.ttf',size) if serif else font(size)
        draw.text((x,y),str(t),fill=c,font=ft,anchor='mm')
    def dot(x,y,r,c,edge=None,w=1):
        draw.ellipse((x-r,y-r,x+r,y+r),fill=c,outline=edge,width=w)
    def pt(a,r,x=233,y=233):
        t=math.radians(a)
        return round(x+r*math.sin(t)),round(y-r*math.cos(t))
    def ticks(r,n,length,c,width=1,x=233,y=233):
        for j in range(n):
            a=360*j/n
            draw.line((pt(a,r,x,y),pt(a,r-length,x,y)),fill=c,width=width)
    def date(x,y,c=ink):
        pair(70,x-17,y-13,17,26,'26',c)
    def stat(key,cx,y,color=ink):
        typ={'pulse':2,'steps':0,'battery':9}[key]
        label({'battery':'BAT %','pulse':'BPM','steps':'KORACI'}[key],cx,y-16,12,color)
        width=15
        pics=[glyph(str(k),width,27,color) for k in range(10)]
        names=','.join(resource(im) for im in pics)
        invalid=resource(glyph('-',width,27,color))
        add('widget','combined_res',value_type=str(typ),res_name=names,res_invalid=invalid,res_default=invalid,res_sign='',res_align='center',res_position=xy(cx,y-4))
        paint.append((0,glyph('-',width,27,color),cx-width//2,y-4))
    def sub(x,y,key,r=53):
        dot(x,y,r+3,dark,gold,2)
        ticks(r,30,4,'#aaa59a',1,x,y)
        stat(key,x,y,light)
    def digital(x,y,w,h,c=ink,style='Black'):
        pair(59,x-2*w-10,y-h//2,w,h,'10',c,style=style)
        pair(61,x+10,y-h//2,w,h,'08',c,style=style)
        for z in (-1,1):dot(x,y+z*h//6,max(2,w//12),c)
    if i==13:draw.line([(160,327),(210,327),(224,301),(238,357),(251,319),(263,327),(306,327)],fill=gold,width=4)
    if i==4:dot(233,233,229,'#bfc5cb')
    if i==3:
        for y in range(10,458,8):
            for x in range(0,456,12):draw.rectangle((x+y%16,y,x+y%16+6,y+3),fill='#1d2023')
    if i<12:
        if i in (0,5,7,10):
            import PIL.ImageColor as colors
            rgb=colors.getrgb(base)
            for a in range(1440):
                k=.82+.4*math.cos(math.radians(a/2+40))+.045*(a%3)
                draw.line(((233,233),pt(a/4,228)),fill=tuple(min(255,int(n*k+4)) for n in rgb))
        if i==0:
            for y in range(255,370,9):
                half=int((160**2-(y-233)**2)**.5)
                draw.line((233-half,y,233+half,y),fill='#536e80')
        if i in (7,8,10,11):
            dot(233,233,231,None,dark,37)
            ticks(228,60,6,light,2)
            for n in range(0,60,5):
                label(f'{n:02}',*pt(6*n,209),16,gold if n%15==0 else light)
            if i==7:draw.arc((3,3,463,463),270,355,fill=gold,width=5)
        r=189 if i in (7,8,10,11) else 222
        dot(233,233,r+2,None,gold,2)
        if i!=3:ticks(r-3,60,7,ink,2)
        if i in (0,3,5,8,10):
            ticks(r-5,12,30,ink,9)
            ticks(r-6,12,25,gold,3)
        elif i==7:
            for j in range(12):
                x,y=pt(j*30,161)
                if j%3:dot(x,y,9,ink)
                else:draw.line((pt(j*30,178),pt(j*30,145)),fill=ink,width=14)
        else:
            for n in range(1,13):
                if i==4 and n%3:continue
                if i==6 and n==12:
                    draw.polygon([(233,30),(219,55),(247,55)],fill=ink);continue
                t=['I','II','III','IV','V','VI','VII','VIII','IX','X','XI','XII'][n-1] if i==2 else n
                label(t,*pt(n*30,r-39),25 if i==2 else 32,ink,i in (1,2))
                if i==9:label(n+12,*pt(n*30,145),14,gold)
        if i in (1,2):dot(233,233,154,None,gold)
        label('W A T C H E R',233,125 if i!=9 else 135,14,ink,i in (1,2))
        if i in (5,8,11):
            sub(132,233,'pulse',46);sub(334,233,'battery',46)
            if i==5:sub(233,330,'steps',50)
            elif i==8:date(233,333)
            else:digital(233,328,28,44,gold)
        elif i==10:
            digital(233,319,29,46)
            stat('battery',233,163)
        elif i==6:stat('steps',233,323)
        elif i==4:label('•',233,336,32,gold)
        else:
            x,y=[(364,233),(233,344),(233,327),(368,233),(0,0),(0,0),(0,0),(342,233),(0,0),(233,327)][i]
            draw.rectangle((x-21,y-16,x+21,y+16),fill=dark,outline=gold)
            date(x,y,light)
        for typ,reach,w,c,a in [(150,r*55//100,9,ink,304),(153,r*82//100,6,ink,48),(154,r-14,1,gold if i not in (0,5,8) else '#ff5037',216)]:
            if i in (1,2,3,4):w=max(1,w//2)
            hand=Image.new('RGBA',(26,reach+34))
            pen=ImageDraw.Draw(hand)
            pen.polygon([(13,0),(13+w,22),(13+w,reach+12),(13-w,reach+12),(13-w,22)],fill=c,outline=dark if w>4 else c)
            if w>4:pen.line((13,23,13,reach-24),fill=base,width=3)
            if typ==154:
                pen.line((13,reach,13,reach+31),fill=c,width=3)
                pen.ellipse((7,reach-6,19,reach+6),fill=c)
            add('time','hand_res',value_type=str(typ),res_left=resource(hand),rotate_start_angel='0',rotate_end_angel='360',rotate_point_hand=xy(13,reach),rotate_rect=xy(233-reach,233-reach)+','+xy(2*reach,2*reach))
            sweep=Image.new('RGBA',(466,466))
            sweep.alpha_composite(hand,(220,233-reach))
            paint.append((0,sweep.rotate(-a,resample=Image.Resampling.BICUBIC),0,0))
    elif i in (12,13,16):
        if i==12:
            dot(233,233,232,None,dark,31)
            draw.rectangle((50,160,416,288),outline=ink,width=4)
            label('W A T C H E R    •    N I G H T',233,92,16)
            date(233,132)
        if i==13:
            for j in range(3):draw.arc((16+j*12,)*2+(450-j*12,)*2,195+j*40,345+j*40,fill=[ink,gold,'#e7ff83'][j],width=7)
            label('P U L S E',233,119,20)
        if i==16:
            for x in range(25,450,12):
                for y in range(25,450,12):dot(x,y,1,'#49464d')
            label('M A T R I X',233,106,16,gold)
        for k,t in enumerate((59,60,61,62)):
            x=[72,149,247,324][k]
            pics=[]
            for n in range(3 if k==0 else 6 if k==2 else 10):
                pic=Image.new('RGBA',(70,112))
                p=ImageDraw.Draw(pic)
                for j,(x1,y1,x2,y2) in enumerate([(10,6,60,6),(62,9,62,52),(62,60,62,102),(10,105,60,105),(7,60,7,102),(7,9,7,52),(10,56,60,56)]):
                    if 'abcdefg'[j] not in ['abcdef','bc','abdeg','abcdg','bcfg','acdfg','acdefg','abc','abcdefg','abcdfg'][n]:continue
                    if i==16:
                        for u in range(7):p.ellipse((x1+(x2-x1)*u//6-3,y1+(y2-y1)*u//6-3,x1+(x2-x1)*u//6+3,y1+(y2-y1)*u//6+3),fill=ink)
                    else:p.line((x1,y1,x2,y2),fill=ink if k<2 or i==12 else gold,width=10)
                pics.append(pic)
            add('time','selected_res',value_type=str(t),res_name=','.join(resource(im) for im in pics),res_position=xy(x,169))
            paint.append((0,pics[int('1008'[k])],x,169))
        for y in (203,246):dot(233,y,6,ink)
        stat('steps',166,336);stat('battery',300,336)
    elif i==14:
        label('M O N O',233,92,16,gold)
        for k,x in enumerate((59,144,242,327)):
            draw.rounded_rectangle((x,151,x+80,304),12,fill='#25272a')
            draw.line((x,227,x+80,227),fill=dark,width=4)
        pair(59,60,164,85,128,'10',ink)
        pair(61,242,164,85,128,'08',ink)
        date(233,358)
    elif i==15:
        for x in (100,188,276,364):
            for r,c in [(42,'#442311'),(38,'#773512'),(35,'#22120d')]:
                draw.rounded_rectangle((x-r,218-r-50,x+r,218+r+50),r,fill=c)
            draw.line((x-29,184,x-29,247),fill=gold,width=2)
            dot(x,327,5,gold)
        pair(59,56,161,88,116,'10',ink,style='Regular')
        pair(61,232,161,88,116,'08',ink,style='Regular')
        label('E C L I P S E',233,88,15,gold)
        pair(63,209,352,24,36,'36',ink)
    elif i==17:
        for y in range(20,448,5):draw.line((0,y,466,y),fill='#0e2e21')
        label('> LOCAL_TIME',210,87,18)
        pair(59,90,116,73,109,'10',ink)
        pair(61,90,230,73,109,'08',gold)
        draw.line((255,118,255,339),fill=ink,width=2)
        stat('battery',322,160);stat('pulse',322,233);stat('steps',322,306)
        draw.rectangle((150,367,315,375),fill=gold)
    elif i==18:
        dot(233,233,225,None,gold,7);ticks(213,60,11,gold,2)
        for x,y in [(153,153),(313,153),(153,313),(313,313)]:
            draw.rounded_rectangle((x-77,y-77,x+77,y+77),52,fill='#374453',outline='#91a0b1',width=2)
        pair(59,100,105,53,95,'10',gold);pair(61,260,105,53,95,'08',ink)
        sub(153,313,'pulse',61);sub(313,313,'steps',61)
    elif i==19:
        for j in range(42):
            draw.line((pt(-115+j*5.5,220),pt(-115+j*5.5,199-j%4*3)),fill=gold if j>31 else ink,width=5)
        label('A P E X',233,104,17,gold)
        digital(233,211,77,124)
        stat('pulse',155,327,gold);stat('battery',310,327)
    elif i in (20,21,22):
        import random
        rng=random.Random(i)
        for n in range(150):dot(rng.randrange(466),rng.randrange(466),rng.choice([0,1]),ink)
        if i==20:
            for r in (148,176,208):dot(233,233,r,None,'#48446d')
            for a,r in [(330,148),(56,176),(158,208)]:dot(*pt(a,r),10,gold)
            dot(233,233,122,'#1b1740',gold,2)
            digital(233,228,48,68)
            date(233,300)
        else:
            if i==21:
                dot(232,267,94,gold)
                for y in range(240,360,10):draw.line((139,y,326,y),fill=base,width=4)
            else:
                for x in range(466):
                    y=math.sin(x/47)*30+250
                    draw.line((x,y-52,x,y+34),fill=('#176867','#218883','#24a78c')[x//40%3])
            for j,c in enumerate(['#553e68','#332445','#110e1f'] if i==21 else ['#29536c','#19334c','#091421']):
                draw.polygon([(0,466)]+[(x,rng.randint(218,314)+j*41) for x in range(0,500,43)]+[(466,466)],fill=c)
            digital(233,131,55,80)
            stat('steps' if i==21 else 'battery',233,388)
    else:
        draw.polygon([(0,0),(466,0)]+[(x,235-27*math.sin(x/76)) for x in range(466,-1,-1)],fill=gold)
        pair(59,94,58,98,142,'10',base)
        pair(61,169,252,95,137,'08',ink)
        date(107,322)
    black=Image.new("RGBA",(466,466),'black')
    for y in (222,244):ImageDraw.Draw(black).ellipse((230,y-3,236,y+3),fill='#868686')
    add('background','single_res',1,res_name=resource(black),res_position='0,0')
    for k in range(2):pair(59+k*2,133+k*109,202,45,62,('10','08')[k],'#868686',1,'Regular')
    for group in groups.values():
        if not len(group):top.remove(group)
    cover=bg.copy()
    aod=black.copy()
    for ambient,img,x,y in paint:
        assert x>=0 and y>=0 and x+img.width<=466 and y+img.height<=466
        (aod if ambient else cover).alpha_composite(img,(x,y))
    layers[0]=cover.resize((250,250),Image.Resampling.LANCZOS)
    layers[0]=layers[0].convert('RGB').quantize(colors=32,dither=Image.Dither.NONE).convert('RGBA')
    return name,top,layers,cover,aod

def build(i):
    name,top,layers,cover,aod=make(i)
    title=LABELS[i].replace(" ","")
    (root/(name+'.jpg')).write_bytes(serialize(cover.convert('RGB').resize((160,160),Image.Resampling.LANCZOS),'JPEG'))
    header=layout(top,title)
    table=bytearray()
    data=bytearray.fromhex('5555555501000001')
    files={}
    for i,img in enumerate(layers):
        block=encode(img)
        table.extend(pack('<II',len(data),len(block)))
        data.extend(block)
        files[f'watchface/res/A100_{i+1:03}.png']=serialize(img,'PNG')
    files['watchface.bin']=pack('<HHIII',2,len(header),len(table),len(data),0)+header+table+data
    files['watchface/watch_face_config.xml']=ET.tostring(top,encoding='utf-8',xml_declaration=True)
    with ZipFile(root/'DigitalPro.hwt') as z:
        desc=z.read('description.xml').replace(b'DigitalPro',title.encode())
    files['watchface/watch_face_info.xml']=desc
    body=archive(files)
    hashes=','.join(sha256(d).hexdigest().upper() for d in (desc,body)).encode()
    thumb=serialize(layers[0].convert('RGB'),'JPEG')
    result=archive({'description.xml':desc,'com.huawei.watchface':body,'hashCode':hashes,
        'preview/icon_small.jpg':thumb,'preview/cover.jpg':serialize(cover.convert('RGB'),'JPEG'),
        'preview/aod.jpg':serialize(aod.convert('RGB'),'JPEG')})
    assert len(result)<2097152
    assert layers[1].size==(466,466)
    assert len(header)<65536
    z=unpack(result)
    inner=unpack(z['com.huawei.watchface'])
    binary=inner['watchface.bin']
    ver,h,t,d,_=unpack_from('<HHIII',binary)
    assert ver==2 and len(binary)==16+h+t+d and t==len(layers)*8
    config=ET.fromstring(inner['watchface/watch_face_config.xml'])
    assert layout(config,title)==binary[16:16+h]
    for i,img in enumerate(layers):
        offset,size=unpack_from('<II',binary,16+h+8*i)
        start=16+h+t+offset
        assert binary[start:start+size]==encode(img)
    for layer in config.iter('layer'):
        for field in ('res_name','res_left','res_default','res_invalid'):
            if field in layer.attrib:
                for asset in layer.get(field).split(','):assert 'watchface/res/'+asset in inner
    assert {59,60,61,62} <= {int(v.get("value_type","-1")) for v in config.iter("layer") if v.get("ambient_mode")=="1"}
    (root/(name+'.hwt')).write_bytes(result)
    return sha256(binary).digest()
assert len({build(i) for i in range(24)})==24
print("Verified 24 HWT files")

sheet=Image.new("RGB",(1440,1920),"#0a0c11")
mask=Image.new("L",(300,300))
ImageDraw.Draw(mask).ellipse((0,0,299,299),fill=255)
for j,name in enumerate(NAMES):
    cover=unpack((root/(name+".hwt")).read_bytes())['preview/cover.jpg']
    x,y=j%4*360,j//4*320
    sheet.paste(Image.open(BytesIO(cover)).resize((270,270),Image.Resampling.LANCZOS),(x+45,y+5),mask.resize((270,270)))
    ImageDraw.Draw(sheet).text((x+180,y+295),LABELS[j],font=font(22),anchor="mm",fill="white")
sheet.save("Studio.jpg",quality=94)
Path("Studio-HWT.zip").write_bytes(archive({name+".hwt":(root/(name+".hwt")).read_bytes() for name in NAMES}))
