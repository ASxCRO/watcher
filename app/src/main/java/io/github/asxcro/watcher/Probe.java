package io.github.asxcro.watcher;
import android.app.*;
import android.content.*;
import android.os.*;
import android.widget.Toast;
public class Probe extends BroadcastReceiver {
 public void onReceive(Context c,Intent i){
  NotificationManager n=c.getSystemService(NotificationManager.class);
  if(!n.areNotificationsEnabled())return;
  n.createNotificationChannel(new NotificationChannel("probe","Provjera sata",4));
  n.notify(31,new Notification.Builder(c,"probe").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(c.getString(nodomain.freeyourgadget.gadgetbridge.R.string.test_notification)).setContentText("Ako ovo vidiš na satu, obavijesti prolaze.").setTimeoutAfter(60000).setAutoCancel(true).build());
 }
}
