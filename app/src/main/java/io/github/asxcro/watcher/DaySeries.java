package io.github.asxcro.watcher;

import java.util.TreeMap;

/** One device, one local day. Times in epoch seconds. */
final class DaySeries {
    final long start,end;
    final TreeMap<Long,Integer> heart=new TreeMap<>();
    private long steps=-1;
    long stepTime;
    DaySeries(long start,long end){this.start=start;this.end=end;}
    void add(long t,int count,int bpm){
        if(t<start||t>end)return;
        if(count>=0){steps=Math.max(0,steps)+count;stepTime=Math.max(t,stepTime);}
        if(bpm>0&&bpm<255)heart.put(t,bpm);
    }
    int steps(){return steps<=Integer.MAX_VALUE?(int)steps:-1;}
    int recent(long now){
        if(heart.isEmpty())return -1;
        long age=now-heart.lastKey();
        return age>=0&&age<=300?heart.lastEntry().getValue():-1;
    }
    static String field(int kind,int battery,int steps,int pulse){
        int n=switch(kind){case 0->steps;case 2->pulse;case 9->battery;default->-1;};
        int limit=switch(kind){case 0->99999;case 2->254;case 9->100;default->-1;};
        return n<(kind==2?1:0)||n>limit?"":Integer.toString(n);
    }
}
