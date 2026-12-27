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
 public static StatusBarNotification forward(Context c,StatusBarNotification s){return filter(c,s,false);}
 public static StatusBarNotification removed(Context c,StatusBarNotification s){return filter(c,s,true);}
 static StatusBarNotification filter(Context c,StatusBarNotification s,boolean removal){
 try{
 if(s==null||!s.getUser().equals(android.os.Process.myUserHandle()))return null;
 String p=s.getPackageName();
 boolean self=c.getPackageName().equals(p);
 if(self&&s.getId()!=31)return null;
 if(!self&&sources.size()<1000)sources.add(p);
 int level=self?Modes.TITLE:mode(c,p);
 Notification src=s.getNotification();
 if(level==Modes.OFF){if(!removal)Health.count(c,"blocked");return null;}
 if(src.visibility==Notification.VISIBILITY_SECRET||
    (src.flags&Notification.FLAG_LOCAL_ONLY)!=0)return null;
 SharedPreferences prefs=prefs(c);
 StringBuilder data=new StringBuilder();
 for(String key:new String[]{Notification.EXTRA_TITLE,Notification.EXTRA_TEXT,Notification.EXTRA_BIG_TEXT,Notification.EXTRA_SUB_TEXT,Notification.EXTRA_SUMMARY_TEXT,Notification.EXTRA_CONVERSATION_TITLE}){
    CharSequence part=src.extras.getCharSequence(key);
    if(part!=null)data.append(part).append(' ');
 }
 CharSequence[] lines=src.extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
 if(lines!=null)for(CharSequence line:lines)data.append(line).append(' ');
 android.os.Parcelable[] messages=src.extras.getParcelableArray(Notification.EXTRA_MESSAGES);
 if(messages!=null)for(android.os.Parcelable msg:messages)if(msg instanceof android.os.Bundle b)data.append(b.getCharSequence("text")).append(' ');
 String content=data.toString();
 Calendar clock=Calendar.getInstance();
 int minute=clock.get(Calendar.HOUR_OF_DAY)*60+clock.get(Calendar.MINUTE);
 int day=clock.get(Calendar.DAY_OF_WEEK);
 boolean priority=prefs.getBoolean("vip:"+p,false);
 int rule=0;
 for(int i=0;i<4;i++){
    if(!prefs.getBoolean("rule"+i,false))continue;
    int start=prefs.getInt("from"+i,new int[]{480,1380,0,0}[i]);
    int end=prefs.getInt("to"+i,new int[]{960,420,0,0}[i]);
    if(i==0&&(day==1||day==7))continue;
    if(i==2&&!c.getSystemService(KeyguardManager.class).isDeviceLocked())continue;
    if(Rules.window(start,end,minute))rule=Rules.choose(rule,prefs.getInt("effect"+i,i==2?1:2));
 }
 String keyword=prefs.getString("exclude:"+p,"").trim().toLowerCase(Locale.ROOT);
 if(!self&&(rule==3||(rule==2&&!priority)||(!keyword.isEmpty()&&content.toLowerCase(Locale.ROOT).contains(keyword)))){if(!removal)Health.count(c,"blocked");return null;}
 if(!self&&!removal&&!Rules.accept(p,Objects.hash(content,s.getId()),android.os.SystemClock.elapsedRealtime(),prefs.getInt("rate:"+p,0))){Health.count(c,"blocked");return null;}
 String mask=prefs.getBoolean("shield:"+p,true)?Rules.mask(p,content):null;
 if(mask==null&&(rule==1||prefs.getBoolean("app:"+p,false)))mask="Nova obavijest";
 if(mask!=null&&!removal)Health.count(c,"protected");
 if(level==Modes.FULL&&mask==null)return s;
 if((src.flags&(Notification.FLAG_GROUP_SUMMARY|Notification.FLAG_ONGOING_EVENT))!=0)return null;
 CharSequence raw=mask!=null?mask:src.extras.getCharSequence(Notification.EXTRA_TITLE);
 if(raw==null)return null;
 String t=Titles.clean(raw);if(t==null)return null;
 Notification n=new Notification.Builder(c,"probe").setSmallIcon(android.R.drawable.ic_dialog_info).setWhen(s.getPostTime()).setContentTitle(t).build();
 return new StatusBarNotification(p,p,s.getId(),null,s.getUid(),0,0,n,s.getUser(),s.getPostTime());
 }catch(RuntimeException ex){return null;}
 }
}
