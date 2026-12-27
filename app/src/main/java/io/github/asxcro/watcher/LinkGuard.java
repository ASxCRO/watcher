package io.github.asxcro.watcher;

import android.content.Context;
import android.os.PowerManager;
import android.os.Build;
import androidx.work.*;
import java.util.concurrent.TimeUnit;
import java.util.Collections;
import java.util.Set;
import nodomain.freeyourgadget.gadgetbridge.GBApplication;
import nodomain.freeyourgadget.gadgetbridge.service.DeviceCommunicationService;
import nodomain.freeyourgadget.gadgetbridge.util.GBPrefs;

public final class LinkGuard extends Worker {
    private static final String JOB="watcher-link-check";
    public LinkGuard(Context context, WorkerParameters params){super(context,params);}
    public static boolean allowed(Context c){
        return Build.VERSION.SDK_INT<31 || (c.checkSelfPermission("android.permission.BLUETOOTH_CONNECT")==0
            && c.checkSelfPermission("android.permission.BLUETOOTH_SCAN")==0);
    }
    static boolean enabled(){
        return GBApplication.getPrefs().getBoolean(GBPrefs.AUTO_CONNECT_BLUETOOTH,true);
    }
    static void schedule(Context c){
        WorkManager wm=WorkManager.getInstance(c);
        if(!enabled()){wm.cancelUniqueWork(JOB);return;}
        wm.enqueueUniquePeriodicWork(JOB,ExistingPeriodicWorkPolicy.KEEP,
            new PeriodicWorkRequest.Builder(LinkGuard.class,15,TimeUnit.MINUTES)
            .setInitialDelay(15,TimeUnit.MINUTES).build());
    }
    static void restore(Context c){
        if(!enabled()||!allowed(c)||DeviceCommunicationService.isRunning(c))return;
        GBPrefs prefs=GBApplication.getPrefs();
        Set<String> last=prefs.getStringSet(GBPrefs.LAST_DEVICE_ADDRESSES,Collections.emptySet());
        if(last==null||last.isEmpty())return;
        for(var device:GBApplication.app().getDeviceManager().getDevices()){
            if(last.contains(device.getAddress())&&prefs.getAutoReconnect(device)){
                GBApplication.deviceService().connect();
                return;
            }
        }
    }
    @Override public Result doWork(){
        Context c=getApplicationContext();
        if(Build.VERSION.SDK_INT>=31&&!c.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(c.getPackageName()))
            return Result.success();
        try{restore(c);}
        catch(RuntimeException e){android.util.Log.w("Watcher","Background reconnect deferred",e);}
        return Result.success();
    }
}
