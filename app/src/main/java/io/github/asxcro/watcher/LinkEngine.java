package io.github.asxcro.watcher;

import java.util.HashMap;

/** One bounded connection session per address. All times are elapsed milliseconds. */
public final class LinkEngine {
    public enum Step { START, WAIT, READY, BUSY, AUTH, TIMEOUT, BLOCKED, IDLE }
    private static final class Session {
        long start, next;
        int attempts;
        Session(long now){ start=next=now; }
    }
    private final HashMap<String,Session> sessions=new HashMap<>();
    public synchronized void cancel(String id){sessions.remove(id);}
    public static boolean offline(String phase){
        return "NOT_CONNECTED".equals(phase)||"WAITING_FOR_RECONNECT".equals(phase)||"WAITING_FOR_SCAN".equals(phase);
    }
    public synchronized Step check(String id,String phase,boolean busy,boolean allowed,boolean manual,long now){
        if("INITIALIZED".equals(phase)){cancel(id);return Step.READY;}
        if(!allowed){cancel(id);return Step.BLOCKED;}
        if(busy){cancel(id);return Step.BUSY;}
        if("AUTHENTICATION_REQUIRED".equals(phase)){cancel(id);return Step.AUTH;}
        Session s=sessions.get(id);
        if(s!=null && now-s.start>=90000){
            cancel(id);
            if(!manual||!offline(phase))return Step.TIMEOUT;
            s=null;
        }
        if(s==null){
            if(!manual&&offline(phase))return Step.IDLE;
            sessions.put(id,s=new Session(now));
        }
        if(!offline(phase)){
            s.next=Math.max(s.next,now+3000);
            return Step.WAIT;
        }
        if(now<s.next||s.attempts>=3)return Step.WAIT;
        s.next=now+(s.attempts==0?15000:30000);
        s.attempts++;
        return Step.START;
    }
}
