package io.github.asxcro.watcher;
import android.app.*;
import android.content.*;
import android.service.notification.*;
import java.util.*;
public final class Privacy {
 static final String[] names={"Google poruke (SMS/RCS)","WhatsApp","WhatsApp Business","Signal","Telegram","Viber","Messenger","Gmail","Outlook","Teams","Google Chat","Discord","Instagram","Slack"};
 static final String[] pkgs={"com.google.android.apps.messaging","com.whatsapp","com.whatsapp.w4b","org.thoughtcrime.securesms","org.telegram.messenger","com.viber.voip","com.facebook.orca","com.google.android.gm","com.microsoft.office.outlook","com.microsoft.teams","com.google.android.apps.dynamite","com.discord","com.instagram.android","com.Slack"};
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("allowed_titles",0);}
 static void choose(Activity a){
 boolean[] checked=new boolean[pkgs.length];
 for(int i=0;i<pkgs.length;i++)checked[i]=prefs(a).getBoolean(pkgs[i],false);
 new AlertDialog.Builder(a).setTitle("Šalji samo naslove").setMultiChoiceItems(names,checked,(d,i,v)->checked[i]=v).setNegativeButton("Odustani",null).setPositiveButton("Spremi",(d,w)->{
 SharedPreferences.Editor e=prefs(a).edit().clear();
 for(int i=0;i<pkgs.length;i++)if(checked[i])e.putBoolean(pkgs[i],true);
 e.apply();if(a instanceof Home)((Home)a).render();}).show();
 }
 public static StatusBarNotification[] empty(NotificationListenerService s){return new StatusBarNotification[0];}
 public static StatusBarNotification titleOnly(Context c,StatusBarNotification s){
 try{
 String p=s.getPackageName();
 boolean self=c.getPackageName().equals(p)&&s.getId()==31;
 if(!self&&(!Titles.allowed(pkgs,p,prefs(c).getBoolean(p,false))))return null;
 if(!s.getUser().equals(android.os.Process.myUserHandle()))return null;
 Notification src=s.getNotification();
 if((src.flags&(Notification.FLAG_GROUP_SUMMARY|Notification.FLAG_ONGOING_EVENT))!=0)return null;
 CharSequence raw=src.extras.getCharSequence(Notification.EXTRA_TITLE);
 if(raw==null)return null;
 String t=Titles.clean(raw);if(t==null)return null;
 Notification n=new Notification.Builder(c,"probe").setSmallIcon(android.R.drawable.ic_dialog_info).setWhen(s.getPostTime()).setContentTitle(t).build();
 return new StatusBarNotification(p,p,s.getId(),null,s.getUid(),0,0,n,s.getUser(),s.getPostTime());
 }catch(RuntimeException ex){return null;}
 }
}
