package io.github.asxcro.watcher;
import android.content.*;
import java.util.*;
import nodomain.freeyourgadget.gadgetbridge.impl.GBDevice;

public final class Health {
    static SharedPreferences p(Context c){return c.getSharedPreferences("measurements3",0);}
    static String key(GBDevice d){return "events"+d.getAddress();}
    public static synchronized void record(Context c,GBDevice d){
        if(d==null)return;
        long now=System.currentTimeMillis();
        int status=d.isInitialized()?1:0;
        int level=status==1?d.getBatteryLevel(0):-1;
        if(level>100||level<0)level=-1;
        String old=p(c).getString(key(d),"");
        String[] list=old.split(";",-1);
        String value=","+status+","+level;
        if(!old.isEmpty()&&list[list.length-1].endsWith(value)&&now-Long.parseLong(list[list.length-1].split(",")[0])<300000)return;
        if(list.length>4096)old=old.substring(old.indexOf(';')+1);
        p(c).edit().putString(key(d),(old.isEmpty()?"":old+";")+now+value).apply();
    }
    public static synchronized void count(Context c,String type){
        String key=type+System.currentTimeMillis()/86400000;
        p(c).edit().putInt(key,p(c).getInt(key,0)+1).apply();
    }
    static int total(Context c,String type,int days){
        int sum=0;
        for(int i=0;i<days;i++)sum+=p(c).getInt(type+(System.currentTimeMillis()/86400000-i),0);
        return sum;
    }
    static String summary(Context c,GBDevice d,int days){
        if(d==null)return "Nema odabranog sata";
        long start=System.currentTimeMillis()-days*86400000L,prev=0,up=0,down=0,lost=0,longest=0,sum=0;
        int last=-1,breaks=0,n=0,level=-1,drop=0;
        for(String row:p(c).getString(key(d),"").split(";")){
            if(row.isEmpty())continue;
            String[] v=row.split(",");
            long time=Long.parseLong(v[0]);if(time<start)continue;
            int state=Integer.parseInt(v[1]),battery=Integer.parseInt(v[2]);
            long gap=time-prev;
            if(gap>0&&gap<=900000&&last>=0){
                if(last==1)up+=gap;else down+=gap;
                if(last==1&&state==0){breaks++;lost=time;}
                if(state==1&&lost>0){n++;sum+=time-lost;longest=Math.max(longest,time-lost);lost=0;}
                if(battery>=0&&level>=battery)drop+=level-battery;
            }else lost=0;
            level=battery;prev=time;last=state;
        }
        return (up+down<60000?"Nedovoljno mjerenja":String.format(Locale.ROOT,"%.1f %%   ·   %d min praćenja\n%d prekida   ·   %d min bez veze",100d*up/(up+down),(up+down)/60000,breaks,down/60000))+
            (n==0?"":"\nProsjek oporavka "+sum/n/1000+" s   ·   najdulje "+longest/1000+" s")+
            (drop>0?"\nZabilježeni pad baterije "+drop+" p. b.":"");
    }
}
