package io.github.asxcro.watcher;

public class PolicyTest {
    public static void main(String[] args) {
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
