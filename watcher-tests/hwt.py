"""Checks the Watcher HWHD09 subset. Does not certify Huawei firmware."""
from io import BytesIO
from hashlib import sha256
from zipfile import ZipFile
from xml.etree import ElementTree as ET
from PIL import Image,ImageChops
from itertools import combinations
from datetime import datetime

VALUES={0:[0,9,99,999,9999,10000,23456,99999],2:[45,72,105,180,220],9:[0,1,9,10,99,100]}
COUNTS={59:3,60:10,61:6,62:10,63:6,64:10,70:4,71:10}
def check(ok,*reason):
    if not ok: raise ValueError(reason)
def read(data):
    with ZipFile(BytesIO(data)) as z:
        check(len(z.namelist())==len(set(z.namelist())),'duplicate')
        return {k:z.read(k) for k in z.namelist()}
def validate(doc,assets):
    masks={'0':[],'1':[]}
    def image(n):
        im=Image.open(BytesIO(assets['watchface/res/'+n]))
        check(im.format=='PNG' and max(im.size)<=466,n)
        return im.convert('RGBA').getchannel('A')
    for l in doc.iter('layer'):
        kind=l.attrib['draw_type']
        mode=l.attrib['ambient_mode']
        t=int(l.get('value_type','-1'))
        if kind=='hand_res':
            check(t in (150,153,154),'hand',t)
            im=image(l.attrib['res_left'])
            px,py=map(int,l.attrib['rotate_point_hand'].split(','))
            check(0<=px<=im.width and 0<=py<=im.height,'pivot')
            continue
        x,y=map(int,l.attrib['res_position'].split(','))
        names=l.attrib['res_name'].split(',')
        imgs=[image(n) for n in names]
        w,h=imgs[0].size
        check(all(a.size==(w,h) for a in imgs),'misaligned',t)
        if kind=='single_res':
            check((x,y,w,h)==(0,0,466,466) and len(names)==1,'background')
            continue
        mask=Image.new('L',(466,466))
        def place(a,left):
            check(0<=left<=466-w and 0<=y<=466-h,'bounds',t,left,y,w,h)
            mask.paste(255,(left,y,left+w,y+h),a.point(lambda i:255 if i else 0))
        if kind=='combined_res':
            check(t in VALUES and len(set(names))==len(names)==10 and l.get('res_align')=='center','widget',t)
            for attr in ['res_invalid','res_default']:
                a=image(l.attrib[attr])
                check(a.size==(w,h) and a.getbbox(),'invalid',t)
                place(a,x-w//2)
            for v in VALUES[t]:
                s=str(v)
                for j,d in enumerate(s):place(imgs[int(d)],x-len(s)*w//2+j*w)
        else:
            check(kind=='selected_res' and t in COUNTS and len(imgs)==COUNTS[t],'digits',t,len(imgs))
            for a in imgs:place(a,x)
            for hour,minute in [(0,0),(9,5),(12,0),(23,59)]:
                for fmt in ['%H%M%S%d','%I%M%S%d']:
                    value=datetime(2026,1,31,hour,minute,59).strftime(fmt)
                    check(imgs[int(value[list(COUNTS).index(t)])].getbbox(),'empty',t)
        check(mask.getbbox(),'empty layer',t)
        x0,y0,x1,y1=mask.getbbox()
        for row in range(y0,y1):
            box=mask.crop((x0,row,x1,row+1)).getbbox()
            if box:
                check(max(abs(x0+box[0]-233),abs(x0+box[2]-233))**2+(row-233)**2<=233**2,'circle',t,row)
        masks[mode].append((t,mask))
    for group in masks.values():
        for (t,a),(u,b) in combinations(group,2):
            check(not ImageChops.multiply(a,b).getbbox(),'collision',t,u)
def fields(buf):
    # Independent decoder for varints and nested messages in this subset.
    it=iter(buf)
    def integer(first):
        value=first&127
        shift=7
        while first&128:
            check(shift<64,'varint')
            first=next(it)
            value|=(first&127)<<shift
            shift+=7
        return value
    out={}
    for first in it:
        tag=integer(first)
        check(tag>>3 and (tag&7) in (0,2),'wire')
        n=integer(next(it))
        if tag&7:
            check(n<=len(buf),'size')
            n=bytes(next(it) for _ in range(n))
        out.setdefault(tag>>3,[]).append(n)
    return out

def bindings(blob,doc):
    length=int.from_bytes(blob[2:4],'little')
    header=fields(blob[16:16+length])
    actual=[]
    for element in header[1]:
        el=fields(element)
        if el[1]!=[3]:continue
        check(5 not in el,'ungrouped widget')
        for idx,raw in enumerate(el[8]):
            slot=fields(raw)
            check(slot[1]==[idx] and len(slot[6])==1,'slot')
            layer=fields(slot[6][0])
            check(layer[2]==[3],'draw type')
            data=fields(layer[6][0])
            typ=data[5][0]
            check(slot[8]==[{0:10,2:11,9:17}[typ]],'source')
            check(data[4]==[1] and data[13]==[0],'position')
            pos=fields(data[3][0])
            actual.append((typ,(pos[1][0],pos[2][0]),data[1],data[2]))
    expected=[]
    for l in doc.iter('layer'):
        if l.get('draw_type')=='combined_res':
            refs=lambda key:[x[5:8].encode() for x in l.get(key).split(',')]
            expected.append((int(l.get('value_type')),tuple(map(int,l.get('res_position').split(','))),refs('res_name'),refs('res_default')))
    check(actual==expected,'binary sources',actual,expected)
    return {entry[0] for entry in actual}
sources=set()
with ZipFile('Studio-HWT.zip') as archive:
    check(len(set(archive.namelist()))==24,'collection')
    for face in archive.namelist():
        print('Checking',face,flush=True)
        pkg=read(archive.read(face))
        desc,body=pkg['description.xml'],pkg['com.huawei.watchface']
        check(ET.fromstring(desc).findtext('screen')=='HWHD09','screen')
        check(pkg['hashCode'].decode()==','.join(sha256(d).hexdigest().upper() for d in (desc,body)),'digest')
        inner=read(body)
        check(inner['watchface/watch_face_info.xml']==desc,'metadata')
        xml=inner['watchface/watch_face_config.xml']
        validate(ET.fromstring(xml),inner)
        sources.update(bindings(inner['watchface.bin'],ET.fromstring(xml)))
        for key,value in [('res_name','missing.png'),('res_position','999,999'),('value_type','999')]:
            doc=ET.fromstring(xml)
            next(l for l in doc.iter('layer') if l.get('draw_type')=='selected_res').set(key,value)
            try:validate(doc,inner)
            except (KeyError,ValueError):continue
            raise AssertionError(key)
check(sources=={0,2,9},'missing source')
print('Verified 24 packages and 72 malformed variants')
