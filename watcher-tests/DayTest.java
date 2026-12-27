package io.github.asxcro.watcher;
public final class DayTest {
    public static void main(String[] args){
        DaySeries d=new DaySeries(100,900);
        d.add(99,200,120);d.add(901,20,60);d.add(101,-1,255);
        assert d.steps()==-1&&d.recent(101)==-1;
        d.add(102,0,45);assert d.steps()==0;
        d.add(600,9999,105);d.add(200,1,72);
        assert d.steps()==10000&&d.recent(900)==105&&d.recent(901)==-1&&d.recent(599)==-1;
        for(int x:new int[]{0,9,99,999,9999,10000,23456,99999})assert DaySeries.field(0,-1,x,-1).equals(""+x);
        for(int x:new int[]{45,72,105,180,220})assert DaySeries.field(2,-1,-1,x).equals(""+x);
        for(int x=0;x<=100;x++)assert DaySeries.field(9,x,-1,-1).equals(""+x);
        assert DaySeries.field(0,1,100000,1).isEmpty();
        assert DaySeries.field(2,1,1,255).isEmpty();
        assert DaySeries.field(9,101,1,1).isEmpty();
        System.out.println("DaySeries passed");
    }
}
