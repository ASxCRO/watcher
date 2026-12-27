package io.github.asxcro.watcher;
import java.util.*;
import java.util.regex.Pattern;

final class Rules {
    static final Pattern MONEY=Pattern.compile("bank|revolut|paypal|erste|zaba|pbz|keks.pay|wise\\.|transferwise|aircash|fintech|coinbase|binance|n26|monzo|wallet|m-token|m.token|kartic|transakc|iban|raspoloživ|stanje računa|uplata|isplata|payment|balance|[€$£]|\\b(?:eur|usd|gbp|hrk)\\b|(?:\\d[ -]?){13,19}",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
    static final Pattern CODE=Pattern.compile("authenticator|autentifik|otp|verification|passcode|lozink|jednokrat|potvrdi prijavu|sigurnosni kod|\\b[0-9]{4,8}\\b",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
    static String mask(String source,String value){
        String all=source+" "+value;
        if(MONEY.matcher(all).find())return "Nova bankovna obavijest";
        if(CODE.matcher(all).find())return "Zaštićena obavijest";
        return null;
    }
    static boolean window(int start,int end,int minute){
        return start==end|| (start<end ? minute>=start&&minute<end : minute>=start||minute<end);
    }
    static int choose(int current,int next){return Math.max(current,next);}
    private static final Map<String,Long> recent=new LinkedHashMap<>();
    static synchronized boolean accept(String pkg,int fingerprint,long now,int seconds){
        String key=pkg+"#"+fingerprint;
        if(now-recent.getOrDefault(key,-1000000L)<2500||now-recent.getOrDefault(pkg,-1000000L)<seconds*1000L)return false;
        while(recent.size()>1022)recent.remove(recent.keySet().iterator().next());
        recent.put(key,now);recent.put(pkg,now);return true;
    }
}
