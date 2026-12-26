package io.github.asxcro.watcher;

import android.Manifest;
import android.app.Notification;
import android.app.Person;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.provider.ContactsContract.PhoneLookup;
import android.service.notification.StatusBarNotification;
import android.telecom.TelecomManager;
import android.telephony.TelephonyManager;
import java.util.concurrent.Executors;

/** Ephemeral identity for the ringing cellular call only. Never persisted. */
public final class CallerIdentity {
    private static volatile CallerIdentity latest;
    private static final java.util.concurrent.ExecutorService lookup=Executors.newSingleThreadExecutor();
    private final String app;
    private final long at=SystemClock.elapsedRealtime();
    public final String number;
    public volatile String name;
    private CallerIdentity(String source,String title,String phone){
        app=source;name=title;number=phone;
    }
    public static void clear(){ latest=null; }
    public static CallerIdentity current(Context context){
        CallerIdentity v=latest;
        if(v==null||SystemClock.elapsedRealtime()-v.at>8000)return null;
        if(v.app==null){
            if(context.checkSelfPermission(Manifest.permission.READ_CALL_LOG)!=PackageManager.PERMISSION_GRANTED)return null;
        }else if(!Privacy.full(context,v.app))return null;
        return v;
    }
    public static void incoming(Context c,android.content.Intent intent){
        if(c.checkSelfPermission(Manifest.permission.READ_CALL_LOG)!=PackageManager.PERMISSION_GRANTED)return;
        String number=CallerText.phone(intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER));
        if(!number.isEmpty())save(c,new CallerIdentity(null,number,number));
    }
    public static void observe(Context context, StatusBarNotification event){
        try {
            Notification n=event.getNotification();
            if(!Notification.CATEGORY_CALL.equals(n.category)||!Privacy.full(context,event.getPackageName()))return;
            if(context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE)!=PackageManager.PERMISSION_GRANTED)return;
            TelecomManager manager=context.getSystemService(TelecomManager.class);
            if(manager==null||!event.getPackageName().equals(manager.getDefaultDialerPackage()))return;
            if(context.getSystemService(TelephonyManager.class).getCallState()!=TelephonyManager.CALL_STATE_RINGING)return;
            Person who=Build.VERSION.SDK_INT>=31?n.extras.getParcelable("android.callPerson"):null;
            CharSequence title=who==null?null:who.getName();
            if(title==null||title.length()==0)title=n.extras.getCharSequence(Notification.EXTRA_TITLE);
            String display=CallerText.clean(title);
            String number=who!=null&&who.getUri()!=null&&who.getUri().startsWith("tel:")?
                CallerText.phone(Uri.parse(who.getUri()).getSchemeSpecificPart()):"";
            if(number.isEmpty())number=CallerText.phone(display);
            if(display.isEmpty()&&number.isEmpty())return;
            CallerIdentity v=new CallerIdentity(event.getPackageName(),display.isEmpty()?number:display,number);
            CallerIdentity prior=current(context);
            if(prior!=null&&prior.app==null){
                if(!display.isEmpty()&&CallerText.phone(display).isEmpty()&&prior.number.equals(prior.name)&&
                        (number.isEmpty()||number.equals(prior.number)))prior.name=display;
                return;
            }
            save(context,v);
        }catch(RuntimeException ignored){ /* Unsupported dialer or revoked access. */ }
    }
    private static void save(Context context,CallerIdentity v){
            latest=v;
            if(v.number.isEmpty()||context.checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED)return;
            Context app=context.getApplicationContext();
            lookup.execute(()->{
                if(latest!=v)return;
                Uri uri=Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI,Uri.encode(v.number));
                try(Cursor c=app.getContentResolver().query(uri,new String[]{PhoneLookup.DISPLAY_NAME},null,null,null)){
                    if(c!=null&&c.moveToFirst()&&latest==v){
                        String name=CallerText.clean(c.getString(0));
                        if(!name.isEmpty())v.name=name;
                    }
                }catch(RuntimeException ignored){ /* Retain only the dialer's visible label. */ }
            });
    }
}
