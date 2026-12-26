package io.github.asxcro.watcher;

public class PolicyTest {
    public static void main(String[] args) {
        assert Modes.resolve(-1,-1,false,false)==Modes.OFF;
        assert Modes.resolve(-1,-1,true,false)==Modes.TITLE;
        assert Modes.resolve(2,-1,false,false)==Modes.FULL;
        assert Modes.resolve(2,0,true,false)==Modes.OFF;
        assert Modes.resolve(2,1,false,false)==Modes.TITLE;
        assert Modes.resolve(0,2,false,false)==Modes.FULL;
        assert Modes.resolve(2,2,true,true)==Modes.OFF;
        assert Modes.resolve(99,-1,false,false)==Modes.OFF;
        assert CallerText.phone(null).isEmpty();
        assert CallerText.phone("Privatni broj").isEmpty();
        assert CallerText.phone("+385 99 123-4567").equals("+385991234567");
        assert CallerText.clean("  Luka  ").equals("Luka");
        String[] apps = {"org.telegram.messenger", "com.whatsapp"};
        assert !Titles.allowed(apps,"com.whatsapp",false);
        assert Titles.allowed(apps,"com.whatsapp",true);
        assert !Titles.allowed(apps,"com.whatsapp.clone",true);
        assert !Titles.allowed(apps,"org.bank",true);
        assert Titles.clean(" OTP 962104 ") == null;
        assert Titles.clean("OTP １１２２") == null;
        assert Titles.clean("  ") == null;
        assert Titles.clean("  Luka  ").equals("Luka");
        assert Titles.clean("a".repeat(90)).length() == 72;
        assert Titles.clean("a".repeat(71)+"🙂🙂").endsWith("🙂");
    }
}
