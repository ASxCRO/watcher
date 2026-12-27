package io.github.asxcro.watcher;

import android.content.res.AssetManager;
import android.graphics.*;
import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Only parses bundled, build-validated faces. Imported files go through the installer. */
final class Simulator {
    private static class Layer {
        int kind,x,y,px,py;
        String[] names;
    }
    private final Map<String,Bitmap> images=new HashMap<>();
    private final List<Layer> layers=new ArrayList<>();
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    final Set<String> fields=new LinkedHashSet<>();
    static int[] coords(String value){
        return Arrays.stream(value.split(",")).mapToInt(Integer::parseInt).toArray();
    }
    static byte[] read(InputStream in)throws IOException{
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        byte[] chunk=new byte[8192];
        for(int n;(n=in.read(chunk))!=-1;)data.write(chunk,0,n);
        return data.toByteArray();
    }
    static Simulator load(AssetManager assets,String id,boolean aod)throws Exception{
        Simulator out=new Simulator();
        try(ZipInputStream zip=new ZipInputStream(assets.open(id+".hwt"))){
            for(ZipEntry e;(e=zip.getNextEntry())!=null;){
                if(!"com.huawei.watchface".equals(e.getName()))continue;
                ZipInputStream inner=new ZipInputStream(new ByteArrayInputStream(read(zip)));
                for(ZipEntry item;(item=inner.getNextEntry())!=null;){
                    String path=item.getName();
                    if(path.endsWith(".png"))out.images.put(path.substring(path.lastIndexOf('/')+1),BitmapFactory.decodeStream(inner));
                    if(!path.endsWith("_config.xml"))continue;
                    XmlPullParser xml=Xml.newPullParser();
                    xml.setInput(new ByteArrayInputStream(read(inner)),"UTF-8");
                    while(xml.next()!=XmlPullParser.END_DOCUMENT){
                        if(xml.getEventType()!=XmlPullParser.START_TAG||!"layer".equals(xml.getName()))continue;
                        if(aod!="1".equals(xml.getAttributeValue(null,"ambient_mode")))continue;
                        Layer l=new Layer();
                        String type=xml.getAttributeValue(null,"value_type");
                        l.kind=type==null?-1:Integer.parseInt(type);
                        String hand=xml.getAttributeValue(null,"res_left");
                        l.names=(hand==null?xml.getAttributeValue(null,"res_name"):hand).split(",");
                        int[] pos=coords(xml.getAttributeValue(null,hand==null?"res_position":"rotate_rect"));
                        l.x=pos[0];l.y=pos[1];
                        if(hand!=null){
                            int[] pivot=coords(xml.getAttributeValue(null,"rotate_point_hand"));
                            l.px=pivot[0];l.py=pivot[1];l.x+=pos[2]/2;l.y+=pos[3]/2;
                        }
                        if(l.kind>=0)out.fields.add(switch(l.kind){
                            case 9 -> "Baterija";case 2 -> "Puls";case 1 -> "Kalorije";case 0 -> "Koraci";
                            case 70,71 -> "Datum";case 63,64,154 -> "Sekunde";default -> "Vrijeme";});
                        out.layers.add(l);
                    }
                }
                inner.close();break;
            }
        }
        if(out.layers.isEmpty())throw new IOException();
        return out;
    }
    void draw(Canvas c,int battery,int steps,int pulse,boolean seconds,boolean hour24){
        Calendar now=Calendar.getInstance();
        int h=now.get(11),m=now.get(12),s=now.get(13),day=now.get(5);
        if(!hour24)h=(h+11)%12+1;
        for(Layer l:layers){
            if(!seconds&&(l.kind==154||l.kind==63||l.kind==64))continue;
            if(l.kind>=150){
                c.save();c.rotate(l.kind==150?h*30+m*.5f:l.kind==153?m*6:s*6,l.x,l.y);
                c.drawBitmap(images.get(l.names[0]),l.x-l.px,l.y-l.py,paint);c.restore();
            }else if(l.kind>=0&&l.kind<10){
                String v=DaySeries.field(l.kind,battery,steps,pulse);
                if(v.isEmpty()){paint.setColor(Color.GRAY);c.drawRect(l.x-7,l.y+12,l.x+7,l.y+14,paint);}
                for(int j=0;j<v.length();j++){
                    Bitmap b=images.get(l.names[v.charAt(j)-48]);
                    c.drawBitmap(b,l.x+(j-v.length()/2f)*b.getWidth(),l.y,paint);
                }
            }else{
                int digit=switch(l.kind){case 59->h/10;case 60->h%10;case 61->m/10;case 62->m%10;
                    case 63->s/10;case 64->s%10;case 70->day/10;case 71->day%10;default->0;};
                c.drawBitmap(images.get(l.names[digit]),l.x,l.y,paint);
            }
        }
    }
}
