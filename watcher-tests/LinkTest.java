package io.github.asxcro.watcher;
import static io.github.asxcro.watcher.LinkEngine.Step.*;
public class LinkTest {
    static final String OFF="NOT_CONNECTED";
    public static void main(String[] args) {
        LinkEngine e=new LinkEngine();
        assert e.check("a",OFF,false,true,false,0)==IDLE;
        assert e.check("a",OFF,false,true,true,0)==START;
        for(int i=1;i<15000;i++)assert e.check("a",OFF,false,true,true,i)==WAIT;
        assert e.check("b",OFF,false,true,true,123)==START;
        assert e.check("a","WAITING_FOR_RECONNECT",false,true,false,17000)==START;
        assert e.check("a","WAITING_FOR_SCAN",false,true,false,50000)==START;
        assert e.check("a",OFF,false,true,false,80000)==WAIT;
        assert e.check("a",OFF,false,true,false,90000)==TIMEOUT;
        assert e.check("a",OFF,false,true,false,91000)==IDLE;
        assert e.check("b",OFF,false,false,false,20000)==BLOCKED;
        assert e.check("b",OFF,false,true,false,20001)==IDLE;
        for(String state:new String[]{"CONNECTING","CONNECTED","INITIALIZING","AUTHENTICATING"}){
            e.cancel("a");
            assert e.check("a",state,false,true,true,0)==WAIT;
            assert e.check("a",state,false,true,true,30000)==WAIT;
            assert e.check("a",state,false,true,false,90000)==TIMEOUT;
        }
        assert e.check("a","AUTHENTICATION_REQUIRED",false,true,true,0)==AUTH;
        assert e.check("a",OFF,true,true,true,0)==BUSY;
        assert e.check("a",OFF,false,true,true,1)==START;
        assert e.check("a","INITIALIZED",false,true,false,5)==READY;
        assert e.check("a",OFF,false,true,false,30000)==IDLE;
        assert e.check("a",OFF,false,true,true,31000)==START;
        e.cancel("a");
        assert e.check("a",OFF,false,true,false,65000)==IDLE;
        for(int t=0;t<1000;t++){
            LinkEngine test=new LinkEngine();
            int starts=0;
            for(int ms=0;ms<90000;ms+=1+t){
                if(test.check("one",OFF,false,true,ms==0,ms)==START)starts++;
            }
            assert starts==3;
        }
        for(int i=0;i<1000;i++){
            String id="virtual"+i;
            assert e.check(id,OFF,false,true,true,0)==START;
            long old=e.epoch(id);
            assert e.check(id,"AUTHENTICATING",false,true,false,1200)==WAIT;
            assert e.check(id,"AUTHENTICATING",false,true,false,62000)==TIMEOUT;
            e.cancel(id);
            assert !e.current(id,old);
            assert e.check(id,OFF,false,true,true,64000)==START;
            assert e.check(id,"INITIALIZED",false,true,false,65000)==READY;
            assert !e.current(id,old);
        }
        System.out.println("Watcher: connection policy passed");
    }
}
