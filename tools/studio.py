"""Build the Watcher Studio collection from the project's four original HWTs."""
import lzma, tempfile
from pathlib import Path
from io import BytesIO
from hashlib import sha256
from struct import unpack_from, pack
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED
from PIL import Image, ImageDraw
import math, itertools, re

root = Path("app/src/main/assets")
out = Path(tempfile.mkdtemp())
out.mkdir(exist_ok=True)
palette = ["#d0fc55", "#ac9dff", "#ff735c", "#4de1f5", "#ffbe5e","#f4f4f4","#fa72ab","#40e2a2","#fb8731","#438fff"]
bases = ["TitaniumMinimal","DigitalPro","SportGT","TacticalOLED"]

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
    img.save(buf,fmt,quality=55,optimize=True)
    return buf.getvalue()

def style(data, design, color):
    image = Image.open(BytesIO(data)).convert("RGB")
    draw = ImageDraw.Draw(image)
    w,h=image.size
    r=min(w,h)/2
    def point(a,d):
        t=math.radians(a)
        return (round(w/2+math.cos(t)*r*d),round(h/2+math.sin(t)*r*d))
    if design==0:
        for i in range(60):
            draw.line([point(6*i,.952 if i%5==0 else .981),point(6*i,.995)],fill=color,width=max(1,int(r*.012)))
    elif design==1:
        for i in range(12):
            draw.arc((2,2,w-3,h-3),30*i+3,30*i+27,fill=color,width=max(1,int(r*.018)))
    elif design==2:
        for i in range(36):
            x,y=point(i*10,.976)
            a=max(1,int(r*(.018 if i%3==0 else .007)))
            draw.ellipse((x-a,y-a,x+a,y+a),fill=color)
    elif design==3:
        for i in range(4):
            for d in [2,8]:
                draw.arc((d,d,w-d-1,h-d-1),90*i-14,90*i+14,fill=color,width=max(1,int(r*.012)))
    elif design==4:
        for i in range(12):
            draw.polygon([point(i*30-1.6,.994),point(i*30+1.6,.994),point(i*30,.942)],fill=color)
    elif design==5:
        for i in range(48):
            angle=i*7.5
            draw.line([point(angle,.963),point(angle+2,.994)],fill=color,width=max(1,int(r*.012)))
    elif design==6:
        for i in range(4):
            for j in range(-4,5):
                a=i*90+j*3
                draw.line([point(a,.928+abs(j)*.013),point(a,.992)],fill=color,width=max(1,int(r*.015)))
    elif design==7:
        for i in range(12):
            a=i*30
            draw.line([point(a-3,.99),point(a,.954),point(a+3,.99)],fill=color,width=max(1,int(r*.012)))
    return image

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

def compile_face(original,old,new,changes):
    ver,n,table_len,size,res=unpack_from('<HHIII',original)
    assert ver==2 and len(original)==16+n+table_len+size
    head=original[16:16+n]
    def names(title):
        title=title.encode()
        return b''.join(bytes([key,len(title)])+title for key in (18,26))
    assert head.endswith(names(old))
    head=head[:-len(names(old))]+names(new)
    start=16+n+table_len
    payload=bytearray(original[start:start+8])
    table=bytearray()
    for i in range(table_len//8):
        off,length=unpack_from('<II',original,16+n+i*8)
        block=original[start+off:start+off+length]
        if i in changes:
            assert block[:8]==changes[i][:8]
            block=changes[i]
        table.extend(pack('<II',len(payload),len(block)))
        payload.extend(block)
    return pack('<HHIII',ver,len(head),table_len,len(payload),res)+head+table+payload

seen=set()
for k,base in enumerate(bases):
    template=unpack((root/(base+'.hwt')).read_bytes())
    original=unpack(template['com.huawei.watchface'])
    for design,color in itertools.product(range(8),range(10)):
        name=f'W{k+1}{design+1}{color+1}'
        outer=template.copy()
        inner=original.copy()
        xml=outer['description.xml'].replace(base.encode(),name.encode())
        outer['description.xml']=inner['watchface/watch_face_info.xml']=xml
        changes={}
        for i in (0,1):
            key=f'watchface/res/A100_{i+1:03}.png'
            image=style(inner[key],design,palette[color])
            changes[i]=encode(image)
            inner[key]=serialize(image.convert('RGBA'),'PNG')
        outer['preview/cover.jpg']=outer['preview/icon_small.jpg']=serialize(Image.open(BytesIO(inner['watchface/res/A100_001.png'])).convert('RGB'),'JPEG')
        inner['watchface.bin']=compile_face(original['watchface.bin'],base,name,changes)
        outer['com.huawei.watchface']=archive(inner)
        outer['hashCode']=','.join(sha256(outer[q]).hexdigest().upper() for q in ('description.xml','com.huawei.watchface')).encode()
        target=out/(name+'.hwt')
        target.write_bytes(archive(outer))
        check=unpack(target.read_bytes())
        assert unpack(check['com.huawei.watchface'])['watchface.bin']==inner['watchface.bin']
        compiled=inner['watchface.bin']
        _,hs,ts,ds,_=unpack_from('<HHIII',compiled)
        assert len(compiled)==16+hs+ts+ds
        for slot in (0,1):
            offset,length=unpack_from('<II',compiled,16+hs+slot*8)
            start=16+hs+ts+offset
            chunk=compiled[start:start+length]
            magic,width,height=unpack_from('<IHH',chunk)
            assert magic==0x88882345
            cursor=8
            decoded=bytearray()
            while cursor<len(chunk):
                if chunk[cursor:cursor+4]==b'\x89\x67\x45\x23':
                    count=unpack_from('<I',chunk,cursor+8)[0]
                    assert 0<count<=width*height
                    decoded.extend(chunk[cursor+4:cursor+8]*count)
                    cursor+=12
                else:
                    decoded.extend(chunk[cursor:cursor+4])
                    cursor+=4
            src=Image.open(BytesIO(inner[f'watchface/res/A100_{slot+1:03}.png']))
            assert decoded==src.tobytes('raw','BGRA')
        seen.add(sha256(inner['watchface.bin']).digest())
    for design in range(8):
        files={f'W{k+1}{design+1}{i}.hwt': (out/f'W{k+1}{design+1}{i}.hwt').read_bytes() for i in range(1,11)}
        data=archive(files)
        packed=lzma.compress(data,preset=3)
        assert lzma.decompress(packed)==data
        (root/f'W{k+1}{design+1}.xz').write_bytes(packed)
assert len(seen)==320
print("RESULT packed",sum(p.stat().st_size for p in root.glob("W*.xz")))
print('RESULT',len(seen),sum(p.stat().st_size for p in out.glob('*.hwt')))
