package io.github.asxcro.watcher;
import android.app.*;
import android.content.*;
import android.service.notification.*;
import java.util.*;
public final class Privacy {
 static final String[] names={"Google poruke (SMS/RCS)","WhatsApp","WhatsApp Business","Signal","Telegram","Viber","Messenger","Gmail","Outlook","Teams","Google Chat","Discord","Instagram","Slack"};
 static final String[] pkgs={"com.google.android.apps.messaging","com.whatsapp","com.whatsapp.w4b","org.thoughtcrime.securesms","org.telegram.messenger","com.viber.voip","com.facebook.orca","com.google.android.gm","com.microsoft.office.outlook","com.microsoft.teams","com.google.android.apps.dynamite","com.discord","com.instagram.android","com.Slack"};
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("allowed_titles",0);}
 static final Set<String> sources=java.util.concurrent.ConcurrentHashMap.newKeySet();
 static int mode(Context c,String pkg){
    SharedPreferences p=prefs(c);
    return Modes.resolve(p.getInt("default_mode",-1),p.getInt("mode:"+pkg,-1),
        Titles.allowed(pkgs,pkg,p.getBoolean(pkg,false)),p.getBoolean("paused",false));
 }
 public static boolean whenAwake(Context c,boolean fallback){return prefs(c).getBoolean("awake",true);}
 public static boolean full(Context c,String pkg){return mode(c,pkg)==Modes.FULL;}
 public static StatusBarNotification[] empty(NotificationListenerService s){return new StatusBarNotification[0];}
 public static StatusBarNotification forward(Context c,StatusBarNotification s){
 try{
 if(s==null||!s.getUser().equals(android.os.Process.myUserHandle()))return null;
 String p=s.getPackageName();
 boolean self=c.getPackageName().equals(p);
 if(self&&s.getId()!=31)return null;
 if(!self&&sources.size()<1000)sources.add(p);
 int level=self?Modes.TITLE:mode(c,p);
 Notification src=s.getNotification();
 if(level==Modes.OFF||src.visibility==Notification.VISIBILITY_SECRET||
    (src.flags&Notification.FLAG_LOCAL_ONLY)!=0)return null;
 if(level==Modes.FULL)return s;
 if((src.flags&(Notification.FLAG_GROUP_SUMMARY|Notification.FLAG_ONGOING_EVENT))!=0)return null;
 CharSequence raw=src.extras.getCharSequence(Notification.EXTRA_TITLE);
 if(raw==null)return null;
 String t=Titles.clean(raw);if(t==null)return null;
 Notification n=new Notification.Builder(c,"probe").setSmallIcon(android.R.drawable.ic_dialog_info).setWhen(s.getPostTime()).setContentTitle(t).build();
 return new StatusBarNotification(p,p,s.getId(),null,s.getUid(),0,0,n,s.getUser(),s.getPostTime());
 }catch(RuntimeException ex){return null;}
 }
}
