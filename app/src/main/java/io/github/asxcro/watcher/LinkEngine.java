package io.github.asxcro.watcher;

import java.util.HashMap;

/** Time is monotonic. A session is scoped to one saved Bluetooth address. */
public final class LinkEngine {
    public enum Step { START, WAIT, READY, BUSY, AUTH, TIMEOUT, BLOCKED, IDLE }
    public enum State { Disabled, PermissionRequired, BluetoothOff, Disconnected, Discovering,
        Connecting, Authenticating, NegotiatingCapabilities, Synchronizing, Connected,
        Degraded, Recovering, Suspended, Error }
    static final class Session {
        long start,next,phaseStart,epoch;
        State state=State.Disconnected;
        int attempts;
        Session(long now,long generation){ start=next=phaseStart=now; epoch=generation; }
    }
    private final HashMap<String,Session> sessions=new HashMap<>();
    private long sequence;
    public synchronized void cancel(String id){sessions.remove(id);}
    synchronized long epoch(String id){Session s=sessions.get(id);return s==null?-1:s.epoch;}
    synchronized boolean current(String id,long ticket){return ticket>=0&&ticket==epoch(id);}
    public static boolean offline(String phase){
        return "NOT_CONNECTED".equals(phase)||"WAITING_FOR_RECONNECT".equals(phase)||"WAITING_FOR_SCAN".equals(phase);
    }
    static State phase(String status,boolean busy,boolean permission,boolean bt,boolean enabled){
        if(!enabled)return State.Disabled;
        if(!permission)return State.PermissionRequired;
        if(!bt)return State.BluetoothOff;
        if(busy)return State.Suspended;
        return switch(status){
            case "INITIALIZED" -> State.Connected;
            case "WAITING_FOR_SCAN" -> State.Discovering;
            case "WAITING_FOR_RECONNECT" -> State.Recovering;
            case "CONNECTING" -> State.Connecting;
            case "AUTHENTICATING" -> State.Authenticating;
            case "CONNECTED","INITIALIZING" -> State.NegotiatingCapabilities;
            case "AUTHENTICATION_REQUIRED" -> State.Error;
            default -> State.Disconnected;
        };
    }
    static long limit(State state){
        return switch(state){
            case Connecting -> 35000;
            case Authenticating -> 60000;
            case NegotiatingCapabilities -> 45000;
            default -> 90000;
        };
    }
    synchronized Step view(String id,String status,boolean busy,boolean allowed,long now){
        if(!allowed)return Step.BLOCKED;
        if("INITIALIZED".equals(status))return Step.READY;
        if(busy)return Step.BUSY;
        if("AUTHENTICATION_REQUIRED".equals(status))return Step.AUTH;
        Session s=sessions.get(id);
        if(s==null)return offline(status)?Step.IDLE:Step.WAIT;
        return now-s.start>=90000||now-s.phaseStart>=limit(s.state)?Step.TIMEOUT:Step.WAIT;
    }
    public synchronized Step check(String id,String status,boolean busy,boolean allowed,boolean manual,long now){
        Step step=view(id,status,busy,allowed,now);
        if(step!=Step.IDLE&&step!=Step.WAIT&&step!=Step.TIMEOUT){cancel(id);return step;}
        Session s=sessions.get(id);
        if(step==Step.TIMEOUT){
            if(!offline(status))return step;
            cancel(id);
            if(!manual)return step;
            s=null;
        }
        if(s==null){
            if(!manual&&offline(status))return Step.IDLE;
            sessions.put(id,s=new Session(now,++sequence));
        }
        State state=phase(status,busy,allowed,true,true);
        if(s.state!=state){s.state=state;s.phaseStart=now;}
        if(!offline(status))return Step.WAIT;
        if(now<s.next||s.attempts>=3)return Step.WAIT;
        long jitter=Math.floorMod(id.hashCode()*31L+s.epoch,1801);
        s.next=now+(15000L<<s.attempts++)+jitter;
        s.epoch=++sequence;
        return Step.START;
    }
}
