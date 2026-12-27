package io.github.asxcro.watcher;
public class ShieldTest {
    public static void main(String[] args){
        assert Rules.mask("com.revolut","Stigla poruka")!=null;
        assert Rules.mask("com.whatsapp","Kod 123456")!=null;
        assert Rules.mask("org.signal","4111 1111 1111 1111")!=null;
        assert Rules.mask("org.signal","Vidimo se") == null;
        assert Rules.choose(1,3)==3 && Rules.choose(3,2)==3;
        for(int i=0;i<1440;i++)assert Rules.window(1380,420,i)==(i>=1380||i<420);
        for(int i=0;i<10000;i++){
            assert Rules.accept("app",i,10000+i,0);
            assert !Rules.accept("app",i,10000+i,0);
        }
        assert !Rules.accept("app",12345,20000,60);
        System.out.println("Shield, conflict ordering, overnight schedules and 10000 duplicate pairs passed");
    }
}
