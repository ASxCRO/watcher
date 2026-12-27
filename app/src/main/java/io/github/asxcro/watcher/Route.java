package io.github.asxcro.watcher;

import java.io.*;
import java.util.ArrayList;
import java.time.Instant;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.*;
import org.xml.sax.helpers.DefaultHandler;

/** Read-only, bounded UTF-8 track import. Coordinates in local tangent metres. */
final class Route extends DefaultHandler {
    static final class Point {
        double lat=Double.NaN,lon=Double.NaN,alt=Double.NaN,x,y,speed=Double.NaN;
        long time=Long.MIN_VALUE;
        boolean split;
        int pulse;
    }
    final ArrayList<Point> points=new ArrayList<>();
    double distance,up,down;
    boolean timed=true,split=true,hasPulse,hasAlt,hasSlope;
    int depth,pointDepth,heartDepth,discarded;
    String pointTag;
    Point item;
    StringBuilder content=new StringBuilder();
    static Route parse(InputStream input)throws Exception{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        byte[] chunk=new byte[8192];
        for(int n;(n=input.read(chunk))!=-1;){
            if(bytes.size()+n>12*1024*1024)throw new IOException();
            bytes.write(chunk,0,n);
        }
        String xml=bytes.toString("UTF-8");
        if(xml.indexOf('\0')!=-1||xml.contains("<!DOCTYPE")||xml.contains("<!ENTITY"))throw new IOException();
        if(xml.startsWith("\ufeff"))xml=xml.substring(1);
        SAXParserFactory factory=SAXParserFactory.newInstance();
        factory.setNamespaceAware(true);
        XMLReader reader=factory.newSAXParser().getXMLReader();
        reader.setEntityResolver((pub,id)->{throw new SAXException();});
        Route r=new Route();
        reader.setContentHandler(r);
        reader.parse(new InputSource(new StringReader(xml)));
        if(r.points.size()<2)throw new IOException();
        return r;
    }
    static double number(String s){
        try{return Double.parseDouble(s);}catch(Exception e){return Double.NaN;}
    }
    public void startElement(String uri,String tag,String q,Attributes attrs)throws SAXException{
        if(++depth>48||Thread.currentThread().isInterrupted())throw new SAXException();
        content.setLength(0);
        if(depth==1&&!tag.equals("gpx")&&!tag.equals("TrainingCenterDatabase"))throw new SAXException();
        if(tag.equals("trkseg")||tag.equals("Track")||tag.equals("rte"))split=true;
        if(tag.equals("HeartRateBpm"))heartDepth=depth;
        if(tag.equals("trkpt")||tag.equals("rtept")||tag.equals("Trackpoint")){
            if(item!=null||points.size()>=100000)throw new SAXException();
            item=new Point();pointTag=tag;pointDepth=depth;
            item.lat=number(attrs.getValue("lat"));item.lon=number(attrs.getValue("lon"));
        }
    }
    public void characters(char[] chars,int from,int count){
        if(item!=null&&content.length()+count<=256)content.append(chars,from,count);
    }
    public void endElement(String uri,String tag,String q)throws SAXException{
        if(item!=null){
            String value=content.toString().trim();
            switch(tag){
                case "LatitudeDegrees" -> item.lat=number(value);
                case "LongitudeDegrees" -> item.lon=number(value);
                case "ele","AltitudeMeters" -> {
                    double alt=number(value);if(alt>=-500&&alt<=10000)item.alt=alt;
                }
                case "time","Time" -> {
                    try{item.time=Instant.parse(value).toEpochMilli();}catch(RuntimeException ignored){}
                }
                case "hr","Value" -> {
                    if(tag.equals("hr")||heartDepth==depth-1){
                        int bpm=(int)number(value);if(bpm>0&&bpm<255)item.pulse=bpm;
                    }
                }
            }
            if(depth==pointDepth&&tag.equals(pointTag)){append(item);item=null;}
        }
        if(heartDepth==depth)heartDepth=0;
        content.setLength(0);depth--;
    }
    void append(Point p){
        if(!(Math.abs(p.lat)<=90&&Math.abs(p.lon)<=180)){discarded++;split=true;return;}
        Point prev=points.isEmpty()?null:points.get(points.size()-1);
        if(p.time==Long.MIN_VALUE)timed=false;
        if(prev!=null){
            double dy=(p.lat-prev.lat)*111195;
            double dx=Math.IEEEremainder(p.lon-prev.lon,360)*111195*Math.cos(Math.toRadians((p.lat+prev.lat)/2));
            double m=Math.hypot(dx,dy);
            p.x=prev.x+dx;p.y=prev.y+dy;
            if(p.time!=Long.MIN_VALUE&&prev.time!=Long.MIN_VALUE){
                double dt=((double)p.time-prev.time)/1000;
                if(dt<=0)timed=false;
                if(dt<=0||dt>120||m/dt>55)split=true;
                if(!split)p.speed=3.6*m/dt;
            }else if(m>1000)split=true;
            if(!split){
                distance+=m;
                if(Double.isFinite(p.alt)&&Double.isFinite(prev.alt)){
                    hasSlope=true;up+=Math.max(0,p.alt-prev.alt);down+=Math.max(0,prev.alt-p.alt);
                }
            }
        }
        hasPulse|=p.pulse>0;hasAlt|=Double.isFinite(p.alt);
        p.split=split;points.add(p);split=false;
    }
    int at(long t){
        int lo=0,hi=points.size()-1;
        while(lo<hi){
            int mid=(lo+hi+1)>>>1;
            if(points.get(mid).time<=t)lo=mid;else hi=mid-1;
        }
        return lo;
    }
}
