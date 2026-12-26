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

def layout(config,title):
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
                if kind==3:item+=f(2,ref(a['res_invalid']))+f(2,ref(a['res_default']))+f(3,pos)+f(4,1)+f(5,typ)+f(6,'')+f(13,mode)
            part+=f(5,f(1,index)+f(2,kind)+f(kind+3,item))
        head+=f(1,part)
    return head+f(2,title)+f(3,title)

def validate_templates():
    for name in ['DigitalPro','SportGT','TitaniumMinimal','TacticalOLED']:
        with ZipFile(root/(name+'.hwt')) as z,ZipFile(BytesIO(z.read('com.huawei.watchface'))) as w:
            b=w.read('watchface.bin')
            actual=b[16:16+unpack_from('<H',b,2)[0]]
            rendered=layout(ET.fromstring(w.read('watchface/watch_face_config.xml')),name)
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
    else:img.save(buf,fmt,quality=58,optimize=True)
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
# Third field is width for numbers and diameter for dials.
def geometry(g,j):
    if g>=12:
        shift=(g-13)*17
        y=233+shift
        return [
            ((178,355,94),(288,355,94),(233,164+shift,196)),
            ((171,111,94),(295,111,94),(233,298+shift,185)),
            ((338,170,90),(338,296,90),(157+shift,233,193)),
            ((128,170,90),(128,296,90),(309+shift,233,193)),
            ((125,130+shift,94),(341,336,94),(233,233,114)),
            ((112,330,90),(352,140+shift,90),(233,233,118)),
            ((120,y,124),(346,y,124),(233,102,94)),
            ((180,301+shift,98),(290,301+shift,98),(233,151,154)),
            ((164,149,116),(300,149,116),(233,317+shift,160)),
            ((233,127+shift,134),(233,311,134),(378,233,102))
        ][j]
    a=j%3-1
    b=j//3-1
    if g==0: # single-line hours, colon, minutes
        y=233+90*b
        return (150+a*23,y,138-12*abs(b)),(316+a*23,y,138-12*abs(b)),None
    if g==1: # high stacked hours
        return (233+67*a,154,144),(233+67*b,312,144),None
    if g==2: # asymmetric hours
        return (161,233+62*a,187),(341,233+96*b,98),None
    if g==3: # long minutes
        return (123,233+94*a,96),(302,233+59*b,182),None
    if g==4: # falling diagonal
        return (154+32*a,140+18*b,114),(310+33*b,315-17*a,114),None
    if g==5: # ascending diagonal
        return (150+25*a,297-28*b,121),(307+26*b,157+21*a,122),None
    if g==6: # time separated by a mechanical centre
        return (101,233+69*a,86),(365,233+69*b,86),(233,233,146)
    if g==7: # meridian
        return (233+64*a,98,86),(233+65*b,368,86),(233,233,150)
    if g==8: # analogue at twelve
        return (155+20*a,310+26*b,106),(305+20*a,310-26*b,106),(233-44*a,141,156)
    if g==9: # analogue at six
        return (156+24*b,153+26*a,110),(310+24*b,153-26*a,110),(233+45*a,322,151)
    if g==10: # regulator left
        return (320+26*a,159,107),(320+26*b,306,107),(145,233+48*a,155)
    return (143+27*a,158,108),(143+27*b,307,108),(320,233+44*b,155)

def box(x,y,w,h):
    return int(x-w//2),int(y-h//2),int(x-w//2+w),int(y-h//2+h)

def inside(rect):
    x,y,r,b=rect
    return all((i-233)**2+(j-233)**2<=226**2 for i in [x,r] for j in [y,b])

def clear(rect,others):
    x,y,r,b=rect
    return all(x>=c+6 or r<=a-6 or y>=d+6 or b<=k-6 for a,k,c,d in others)

def plan(g,j):
    hour,minute,dial=geometry(g,j)
    used=[]
    for x,y,size in (hour,minute):
        w=size//2*2
        h=int(w*.91)
        rect=box(x,y,w,h)
        while not inside(rect) or not clear(rect,used):
            w-=4
            assert w>=66,(g,j,rect,used)
            h=int(w*.91)
            rect=box(x,y,w,h)
        used.append(rect)
    if dial:
        x,y,size=dial
        while not clear(box(x,y,size,size),used) or not inside(box(x,y,size,size)):
            size-=4
            assert size>=94,(g,j,used)
        used.append(box(x,y,size,size))
    if g==0:used.append(box((used[0][2]+used[1][0])//2,hour[1],10,40))
    dims={'date':(92,36),'pulse':(72,59),'steps':(110,59),'battery':(72,59),'kcal':(94,59),'seconds':(56,58)}
    sets=[('date','steps','pulse'),('seconds','date','battery'),('steps','kcal','date'),
          ('pulse','battery','seconds'),('date','battery','steps','pulse'),('seconds','steps','date'),
          ('battery','kcal','pulse'),('steps','seconds','battery','date'),('date','pulse','seconds','kcal')]
    anchors=[(233,66),(233,395),(85,233),(381,233),(124,113),(342,353),(333,115),(122,345)]
    slots={}
    for n,key in enumerate(((('date','battery'),('date',),('date','seconds'))[g-12] if g>=12 else sets[j])):
        ax,ay=anchors[(j*3+g+n*3)%len(anchors)]
        w,h=dims[key]
        options=[]
        for x in range(53,414,10):
            for y in range(53,414,10):
                rect=box(x,y,w,h)
                if inside(rect) and clear(rect,used):
                    score=(x-ax)**2+(y-ay)**2
                    if x==233 or y==233:score-=1250
                    options.append((score,rect))
        if options:
            rect=min(options)[1];slots[key]=rect;used.append(rect)
    assert len(slots)>=(1 if g>=12 else 2),(g,j,slots)
    return used[:2],used[2] if dial else None,slots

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

def make(g,j):
    boxes,dial,slots=plan(g,j)
    name=f'Arc{g+1:02}{j+1}'
    ink='#080c11'
    accent=['#d5fa63','#ff9354','#83cbff','#ff809a','#5ce1c2','#f1cd83','#b9acff','#ff8045','#ceff85','#88d3ff','#ffafac','#65e8c7','#dbba80','#ebebe8','#764424'][g]
    white='#f4f3ec'
    slate='#1d2530'
    if g==12:ink,slate='#081727','#122738'
    if g==13:ink,slate='#000000','#000000'
    if g==14:ink,slate,white='#f3ead5','#fff9ec','#242629'
    bg=Image.new('RGBA',(466,466),ink)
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
    if g==12:
        for i in range(32,440,8):
            dy=int((222**2-(i-233)**2)**.5)
            draw.line((i,233-dy,i,233+dy),fill='#112135')
    if g==14:
        for inset in (4,8):
            draw.ellipse((inset,inset,465-inset,465-inset),outline=accent,width=2)
    paint=[]
    def select(group,typ,x,y,w,h,choices,index,color,ambient=0,style='Heavy'):
        pics=[glyph(str(val),w,h,color,style) for val in choices]
        add(group,'selected_res',ambient,value_type=str(typ),res_name=','.join(resource(im) for im in pics),res_position=xy(x,y))
        paint.append((ambient,pics[index],x,y))
    def pair(typ,x,y,w,h,sample,color,ambient=0,style='Heavy'):
        for index in (0,1):
            t=typ+index
            select('date' if t>=70 else 'time',t,x+index*w,y,w,h,range({59:3,61:6,63:6,70:4}.get(t,10)),int(sample[index]),color,ambient,style)
    if g==0:
        cx=(boxes[0][2]+boxes[1][0])//2
        for dy in (-14,14):
            cy=geometry(g,j)[0][1]+dy
            draw.ellipse((cx-4,cy-4,cx+4,cy+4),fill=accent)
    for k,(x,y,r,b) in enumerate(boxes):
        shade=white if k==0 else accent
        if g in (1,4,8,11):
            draw.rounded_rectangle((x,y,r-1,b-1),radius=17,fill=slate if k==0 else accent)
            if k:shade=ink
        if g in (2,3,7):draw.line((x+10,b-1,r-10,b-1),fill=accent,width=2)
        pair(59+k*2,x+4,y+6,(r-x-8)//2,b-y-12,('10','28')[k],shade,style='Regular' if g==13 else ['Black','Heavy','Bold'][j%3])
    for key,(x,y,r,b) in slots.items():
        cx=(x+r)//2
        if key=='date':
            draw.rounded_rectangle((x,y,r-1,b-1),radius=10,fill=accent)
            select('date',52,x+5,y+7,45,22,['PON','UTO','SRI','ČET','PET','SUB','NED'],5,ink)
            pair(70,x+51,y+4,18,28,'26',ink)
        else:
            title={'pulse':'PULS','battery':'BAT %','steps':'KORACI','kcal':'KCAL','seconds':'SEK'}[key]
            draw.text((cx,y+9),title,fill=accent,font=font(13),anchor='mm')
            if key=='seconds':
                pair(63,cx-20,y+20,20,34,'36',white)
            else:
                typ,num={'pulse':(2,'72'),'steps':(0,'8432'),'kcal':(1,'428'),'battery':(9,'86')}[key]
                width=17 if key!='steps' else 16
                pics=[glyph(str(i),width,30,white) for i in range(10)]
                names=','.join(resource(im) for im in pics)
                invalid=resource(glyph('-',width,30,white))
                add('widget','combined_res',value_type=str(typ),res_name=names,res_invalid=invalid,res_default=invalid,res_sign='',res_align='center',res_position=xy(cx,y+22))
                for i,numchar in enumerate(num):paint.append((0,pics[int(numchar)],cx-len(num)*width//2+i*width,y+22))
    if dial:
        x,y,r,b=dial
        radius=(r-x)//2
        cx,cy=x+radius,y+radius
        draw.ellipse((x,y,x+2*radius,y+2*radius),fill=slate,outline=accent if g>=12 else '#434e5e',width=2)
        def point(angle,length):
            theta=math.radians(angle)
            return round(cx+length*math.sin(theta)),round(cy-length*math.cos(theta))
        if g==14:
            for n,label in enumerate(('XII','III','VI','IX')):
                draw.text(point(n*90,radius-20),label,anchor='mm',font=font(max(10,radius//6)),fill=white)
        for t in range(60):
            if g==13 and t%15:continue
            draw.line((point(t*6,radius-4),point(t*6,radius-(11 if t%5==0 else 6))),fill=accent if t%5==0 else '#657185',width=3 if t%5==0 else 1)
        for typ,scale,color,width,angle in [(150,.50,white,6,314),(153,.79,accent,4,168),(154,.84,'#ff6165',2,216)]:
            reach=int(radius*scale)
            hand=Image.new('RGBA',(12,reach+9))
            ImageDraw.Draw(hand).line((6,1,6,reach+6),fill=color,width=width)
            add('time','hand_res',value_type=str(typ),res_left=resource(hand),rotate_start_angel='0',rotate_end_angel='360',rotate_point_hand=xy(6,reach),rotate_rect=xy(cx-reach,cy-reach)+','+xy(2*reach,2*reach))
            sweep=Image.new('RGBA',(2*radius,2*radius))
            sweep.alpha_composite(hand,(radius-6,radius-reach))
            paint.append((0,sweep.rotate(-angle,resample=Image.Resampling.BICUBIC),x,y))
    black=Image.new("RGBA",(466,466),'black')
    for y in (222,244):ImageDraw.Draw(black).ellipse((230,y-3,236,y+3),fill='#868686')
    add('background','single_res',1,res_name=resource(black),res_position='0,0')
    for k in range(2):pair(59+k*2,133+k*109,202,45,62,('10','28')[k],'#868686',1,'Regular')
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

def build(g,j):
    name,top,layers,cover,aod=make(g,j)
    (root/(name+'.jpg')).write_bytes(serialize(cover.convert('RGB').resize((144,144),Image.Resampling.LANCZOS),'JPEG'))
    title=name if g<12 else ('Business','Minimal','Classic')[g-12]+f'{j+1:02}'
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
        'preview/icon_small.jpg':thumb,'preview/cover.jpg':thumb,
        'preview/aod.jpg':serialize(aod.convert('RGB'),'JPEG')})
    assert len(result)<2097152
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
    # Ignore all styling, resources, names and the AOD. Count only live coordinates.
    key=tuple(sorted((v.get('value_type'),v.get('res_position',v.get('rotate_rect'))) for v in config.iter('layer')
              if v.get('value_type') and v.get('ambient_mode')=='0'))
    assert key not in layouts
    layouts.add(key)
    if g<12:times.add(tuple(pair for pair in key if pair[0] in ('59','60','61','62')))
    return name+'.hwt',result

layouts=set()
times=set()
for g in range(12,15):
    for j in range(10):plan(g,j)
for group in [12,13,14,*range(12)]:
    payload=archive(dict(build(group,n) for n in range(9 if group<12 else 10)))
    output=root/f'Arc{group+1:02}.xz'
    output.write_bytes(lzma.compress(payload,preset=3))
    assert lzma.decompress(output.read_bytes())==payload
assert len(layouts)==138 and len(times)==108
print("RESULT",len(layouts),"layouts;",len(times),"unique hour/minute positions",sum(p.stat().st_size for p in root.glob('Arc*')))

