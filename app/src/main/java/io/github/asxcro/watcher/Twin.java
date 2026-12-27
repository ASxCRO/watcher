package io.github.asxcro.watcher;

import android.graphics.*;
import java.util.*;

final class Twin {
    // Orthographic projection. Model coordinates in tenths of a half millimetre.
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Matrix plane=new Matrix();
    final float[] matrix=new float[9];
    final Path glass=new Path();
    final Shader metal=new SweepGradient(0,0,new int[]{0xff575a5c,0xffd5d7d6,0xff808386,0xff383a3c,0xffb3b5b4,0xfff8f9fa,0xff575a5c},null);

    final Shader reflection=new LinearGradient(-80,-85,65,58,0x24ffffff,0x00ffffff,Shader.TileMode.CLAMP);
    final ArrayList<Facet> facets=new ArrayList<>();
    float yaw,pitch;
    float a,b,d,e,f;
    boolean dirty=true;
    static final class Facet {
        final float[] xyz;
        final Path path=new Path();
        float depth;
        int color;
        Facet(float... vertices){xyz=vertices;}
    }
    Twin(){
        glass.addCircle(0,0,99,Path.Direction.CW);
        for(int i=0;i<80;i++){
            double t=i*Math.PI/40,u=(i+1)*Math.PI/40;
            float x=(float)Math.cos(t)*113,y=(float)Math.sin(t)*113;
            float X=(float)Math.cos(u)*113,Y=(float)Math.sin(u)*113;
            facets.add(new Facet(x,y,-19,X,Y,-19,X,Y,20,x,y,20));
        }
        for(int side:new int[]{-1,1}){
            for(int j=0;j<4;j++){
                float y=side*(101+j*17),lo=-9-j*4;
                for(int k=-1;k<=1;k++){
                    float x=k*38;
                    box(x-18,y-8,lo-8,x+18,y+8,lo+8);
                }
            }
            for(int k:new int[]{-1,1})box(k*61-8,side*96-19,-12,k*61+8,side*96+19,13);
        }
        box(99,33,-7,119,57,7);
        for(int i=0;i<32;i++){
            double t=i*Math.PI/16,u=(i+1)*Math.PI/16;
            float y=-43+14*(float)Math.cos(t),z=14*(float)Math.sin(t);
            float Y=-43+14*(float)Math.cos(u),Z=14*(float)Math.sin(u);
            facets.add(new Facet(98,y,z,124,y,z,124,Y,Z,98,Y,Z));
            facets.add(new Facet(124,-43,0,124,y,z,124,Y,Z));
        }
    }
    void box(float x,float y,float z,float X,float Y,float Z){
        for(float t:new float[]{z,Z})facets.add(new Facet(x,y,t,X,y,t,X,Y,t,x,Y,t));
        for(float t:new float[]{x,X})facets.add(new Facet(t,y,z,t,Y,z,t,Y,Z,t,y,Z));
        for(float t:new float[]{y,Y})facets.add(new Facet(x,t,z,X,t,z,X,t,Z,x,t,Z));
    }
    void rotate(float horizontal,float vertical){
        yaw=horizontal;pitch=Math.max(-48,Math.min(48,vertical));dirty=true;
    }
    void project(){
        a=(float)Math.cos(Math.toRadians(yaw));b=(float)Math.sin(Math.toRadians(yaw));
        d=(float)Math.cos(Math.toRadians(pitch));e=(float)Math.sin(Math.toRadians(pitch));f=a*d;
        for(Facet q:facets){
            q.path.rewind();q.depth=0;
            float[] v=q.xyz;
            for(int i=0;i<v.length;i+=3){
                float x=v[i],y=v[i+1],z=v[i+2],h=a*z-b*x;
                float px=a*x+b*z,py=d*y-e*h;
                if(i==0)q.path.moveTo(px,py);else q.path.lineTo(px,py);
                q.depth+=h*d+e*y;
            }
            q.path.close();q.depth*=3f/v.length;
            float x=v[3]-v[0],y=v[4]-v[1],z=v[5]-v[2];
            float X=v[6]-v[0],Y=v[7]-v[1],Z=v[8]-v[2];
            float nx=y*Z-z*Y,ny=z*X-x*Z,nz=x*Y-y*X;
            float h=a*nz-b*nx;
            double n=Math.sqrt(nx*nx+ny*ny+nz*nz);
            double light=Math.abs((-.42*(a*nx+b*nz)-.52*(d*ny-e*h)+.74*(d*h+e*ny))/n);
            int tint=Math.min(245,(int)(49+111*light+87*Math.pow(light,18)));
            q.color=Color.rgb(tint-3,tint,tint+3);
        }
        facets.sort((x,y)->Float.compare(x.depth,y.depth));dirty=false;
    }
    void draw(Canvas c,boolean online,int battery,Runnable face){
        if(dirty)project();
        for(Facet q:facets){p.setColor(q.color);c.drawPath(q.path,p);}
        if(Math.abs(f)<.02f)return;
        float z=f>0?20:-19;
        matrix[0]=a;matrix[1]=0;matrix[2]=b*z;
        matrix[3]=b*e;matrix[4]=d;matrix[5]=-e*a*z;matrix[8]=1;
        plane.setValues(matrix);c.save();c.concat(plane);
        p.setShader(metal);c.drawCircle(0,0,113,p);p.setShader(null);
        p.setColor(0xff111315);c.drawCircle(0,0,107,p);
        if(f>0){
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);
            p.setColor(online?0xff53d6a0:0xffffb547);
            if(battery>=0)c.drawArc(-103,-103,103,103,-90,battery*3.6f,false,p);
            else c.drawPoint(0,-103,p);
            p.setStyle(Paint.Style.FILL);p.setColor(Color.BLACK);c.drawCircle(0,0,100,p);
            c.save();c.clipPath(glass);c.translate(-99,-99);c.scale(198f/466,198f/466);
            face.run();c.restore();
            p.setShader(reflection);c.drawCircle(0,0,99,p);p.setShader(null);
        }else{
            p.setShader(metal);c.drawCircle(0,0,64,p);p.setShader(null);
            p.setColor(0xff07080a);c.drawCircle(0,0,60,p);
            for(int i=0;i<8;i++){
                p.setColor(0xff34383a);c.drawRoundRect(-6,27,6,43,4,4,p);
                p.setColor(0xff182322);c.drawCircle(0,35,5,p);c.rotate(45);
            }
            p.setColor(0xff34383a);c.drawCircle(0,0,15,p);
        }
        c.restore();
    }
}
