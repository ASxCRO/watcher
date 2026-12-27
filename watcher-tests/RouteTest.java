package io.github.asxcro.watcher;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

public class RouteTest {
    static Route read(String xml)throws Exception{
        return Route.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }
    static String point(String lon,int t,int alt){
        return "<trkpt lat='0' lon='"+lon+"'><ele>"+alt+"</ele><time>2026-01-01T00:00:"+t+"Z</time></trkpt>";
    }
    public static void main(String[] args)throws Exception{
        String a=point("179.9999",10,3),b=point("-179.9999",20,7);
        Route r=read("<gpx><trkseg>"+a+b+point("-177",30,90)+"</trkseg></gpx>");
        assert r.timed&&r.up==4&&r.distance>22&&r.distance<23;
        assert r.points.get(2).split&&r.at(r.points.get(0).time+9999)==0;
        assert r.at(r.points.get(1).time)==1;
        r=read("<gpx>"+b+"<trkpt/>"+a+"</gpx>");
        assert !r.timed&&r.discarded==1&&r.distance==0;
        String p="<Trackpoint><Position><LatitudeDegrees>45</LatitudeDegrees><LongitudeDegrees>16</LongitudeDegrees></Position><HeartRateBpm><Value>124</Value></HeartRateBpm></Trackpoint>";
        r=read("<TrainingCenterDatabase><Track>"+p+p+"</Track></TrainingCenterDatabase>");
        assert !r.timed&&r.hasPulse&&r.points.get(1).pulse==124;
        for(String bad:new String[]{"<!DOCTYPE gpx><gpx>"+a+b+"</gpx>","<gpx>"+a+"</gpx>","<html>"+a+b+"</html>"}){
            try{read(bad);throw new AssertionError();}catch(Exception expected){}
        }
        System.out.println("RouteTest passed");
    }
}
