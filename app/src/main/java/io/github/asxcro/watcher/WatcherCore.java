package io.github.asxcro.watcher;

import android.app.*;
import android.content.*;
import android.os.Build;
import android.companion.*;
import java.util.*;
import nodomain.freeyourgadget.gadgetbridge.GBApplication;
import nodomain.freeyourgadget.gadgetbridge.impl.GBDevice;
import nodomain.freeyourgadget.gadgetbridge.util.CompanionDeviceUtil;
import nodomain.freeyourgadget.gadgetbridge.util.GBPrefs;
import nodomain.freeyourgadget.gadgetbridge.service.DeviceCommunicationService;

public final class WatcherCore {
    static final int REQUEST=4293;
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("watcher_link",0);}
    static String target(Context c){return prefs(c).getString("target","");}
    public static synchronized void log(Context c,String event){
        SharedPreferences p=prefs(c);
        String old=p.getString("events","");
        String line=android.text.format.DateFormat.format("dd.MM. HH:mm:ss",System.currentTimeMillis())+"  "+event;
        String[] rows=(line+"\n"+old).split("\n",61);
        p.edit().putString("events",String.join("\n",Arrays.copyOf(rows,Math.min(rows.length,60)))).apply();
    }
    public static void state(Context c, GBDevice d){
        if(!LinkEngine.offline(d.getState().name()))engine.check(d.getAddress(),d.getState().name(),d.isBusy(),LinkGuard.allowed(c),false,android.os.SystemClock.elapsedRealtime());
        if(!target(c).isEmpty()&&!target(c).equalsIgnoreCase(d.getAddress()))return;
        SharedPreferences p=prefs(c);
        Health.record(c,d);
        String key=d.getState().name();
        if(key.equals(p.getString("last","")))return;
        var edit=p.edit().putString("last",key);
        long now=System.currentTimeMillis(), since=p.getLong("lost",0);
        if(d.isInitialized()){
            log(c,since>0?"Veza obnovljena nakon "+Math.max(0,(now-since)/1000)+" s":"Sat spreman");
            edit.remove("lost").putBoolean("online",true);
        }else{
            if(p.getBoolean("online",false)&&!d.isConnected())edit.putLong("lost",now).putBoolean("online",false);
            log(c,switch(key){
                case "NOT_CONNECTED" -> "Sat odspojen";
                case "WAITING_FOR_RECONNECT","WAITING_FOR_SCAN" -> "Čekam sat";
                case "CONNECTING" -> "Povezivanje";
                case "CONNECTED" -> "Bluetooth povezan";
                case "INITIALIZING" -> "Priprema sata";
                case "AUTHENTICATION_REQUIRED" -> "Potrebna potvrda uparivanja";
                case "AUTHENTICATING" -> "Provjera uparivanja";
                default -> key;
            });
        }
        edit.apply();
    }
    public static void exit(Context c){
        try{
            for(ApplicationExitInfo x:c.getSystemService(ActivityManager.class).getHistoricalProcessExitReasons(c.getPackageName(),0,6)){
                if(!c.getPackageName().equals(x.getProcessName()))continue;
                if(x.getTimestamp()<=prefs(c).getLong("exit",0))return;
                prefs(c).edit().putLong("exit",x.getTimestamp()).remove("last").apply();
                String why=switch(x.getReason()){
                    case ApplicationExitInfo.REASON_LOW_MEMORY -> "nedostatak memorije";
                    case ApplicationExitInfo.REASON_CRASH,ApplicationExitInfo.REASON_CRASH_NATIVE -> "pad aplikacije";
                    case ApplicationExitInfo.REASON_ANR -> "aplikacija nije odgovarala";
                    case ApplicationExitInfo.REASON_USER_REQUESTED -> "zaustavljanje na zahtjev korisnika";
                    case ApplicationExitInfo.REASON_PACKAGE_UPDATED -> "ažuriranje";
                    default -> "Android, oznaka "+x.getReason();
                };
                log(c,"Prethodni izlaz "+android.text.format.DateFormat.format("dd.MM. HH:mm:ss",x.getTimestamp())+" · "+why);
                return;
            }
        }catch(RuntimeException ignored){log(c,"Podaci o izlazu nisu dostupni");}
    }
    static boolean associated(Context c,String mac){
        try{return !mac.isEmpty()&&CompanionDeviceUtil.isCompanionAssociated(c,mac);}
        catch(RuntimeException e){return false;}
    }
    static boolean active(Context c,String mac){
        return mac.equalsIgnoreCase(target(c))&&prefs(c).getBoolean("watch",false)&&associated(c,mac);
    }
    static boolean observe(Context c,String mac,boolean start){
        if(Build.VERSION.SDK_INT<31||!associated(c,mac))return false;
        try{
            if(Build.VERSION.SDK_INT>=36){
                CompanionDeviceManager m=c.getSystemService(CompanionDeviceManager.class);
                for(AssociationInfo a:m.getMyAssociations()){
                    if(!mac.equalsIgnoreCase(String.valueOf(a.getDeviceMacAddress())))continue;
                    var req=new ObservingDevicePresenceRequest.Builder().setAssociationId(a.getId()).build();
                    if(start)m.startObservingDevicePresence(req);else m.stopObservingDevicePresence(req);
                    return true;
                }
                return false;
            }
            return start?CompanionDeviceUtil.StartObserving(c,mac):CompanionDeviceUtil.StopObserving(c,mac);
        }catch(Exception e){return false;}
    }
    public static void refresh(Context c){
        String mac=target(c);
        if(mac.isEmpty())return;
        boolean ok=LinkGuard.allowed(c)&&observe(c,mac,true);
        if(prefs(c).getBoolean("watch",false)!=ok)log(c,ok?"Praćenje uključeno":"Praćenje nedostupno");
        prefs(c).edit().putBoolean("watch",ok).apply();
    }
    static void finishSetup(Home h){
        String mac=prefs(h).getString("pending","");
        if(mac.isEmpty()||h.isFinishing()||h.isDestroyed()||!associated(h,mac))return;
        String old=target(h);
        if(!old.isEmpty()&&!mac.equalsIgnoreCase(old))observe(h,old,false);
        prefs(h).edit().putString("target",mac).remove("pending").remove("last").remove("lost").putBoolean("online",false).apply();
        refresh(h);
        h.info(active(h,mac)?"Android prati sat":"Praćenje nije pokrenuto. Pokušaj ponovno.");
        h.render();
    }
    static void setup(Home h,GBDevice d,boolean ble){
        if(d==null){h.open();return;}
        if(Build.VERSION.SDK_INT<31||CompanionDeviceUtil.getCompanionDeviceManager(h)==null){h.info("Praćenje nije dostupno na ovom uređaju.");return;}
        if(!LinkGuard.allowed(h)){h.info("Odobri pristup uređajima u blizini.");h.details();return;}
        String mac=d.getAddress();
        if(!android.bluetooth.BluetoothAdapter.checkBluetoothAddress(mac)){h.info("Nedostaje Bluetooth adresa sata.");return;}
        if(active(h,mac)){
            new AlertDialog.Builder(h).setTitle("Isključi praćenje sata?").setMessage("Sat ostaje uparen.")
                .setNegativeButton("Odustani",null).setPositiveButton("Isključi",(dialog,id)->{
                    if(!observe(h,mac,false)){h.info("Android nije potvrdio isključivanje.");return;}
                    prefs(h).edit().remove("target").remove("pending").putBoolean("watch",false).apply();
                    log(h,"Praćenje isključeno");h.render();
                }).show();return;
        }
        prefs(h).edit().putString("pending",mac).apply();
        if(associated(h,mac)){finishSetup(h);return;}
        try{
            CompanionDeviceUtil.associateCompanion(h,mac,ble,REQUEST,()->h.runOnUiThread(()->finishSetup(h)),
                error->h.runOnUiThread(()->{
                    if(h.isDestroyed()||h.isFinishing()||!mac.equals(prefs(h).getString("pending","")))return;
                    if(!ble)setup(h,d,true);
                    else h.info("Android nije pronašao sat. Uključi Bluetooth i približi sat.");
                }));
        }catch(RuntimeException e){h.info("Android nije pokrenuo povezivanje.");}
    }
    public static void presence(Context c,String address,boolean near){
        if(!address.equalsIgnoreCase(target(c))){
            if(near)nodomain.freeyourgadget.gadgetbridge.externalevents.BluetoothConnectReceiver.observedDevice(address);
            return;
        }
        log(c,near?"Android je otkrio sat":"Android je prijavio prekid ili izlazak iz dometa");
        if(!near||!LinkGuard.allowed(c)||!LinkGuard.enabled())return;
        try{
            GBPrefs p=GBApplication.getPrefs();
            GBDevice d=GBApplication.app().getDeviceManager().getDeviceByAddress(address);
            if(d==null||d.isConnected()||d.isConnecting()||d.isBusy()||!p.getAutoReconnect(d))return;
            if(!p.getStringSet(GBPrefs.LAST_DEVICE_ADDRESSES,Collections.emptySet()).contains(d.getAddress()))return;
            if(d.getState()!=GBDevice.State.NOT_CONNECTED&&d.getState()!=GBDevice.State.WAITING_FOR_RECONNECT&&d.getState()!=GBDevice.State.WAITING_FOR_SCAN)return;
            log(c,"Obnova nakon otkrivanja sata");
            drive(c,d,true);
        }catch(RuntimeException e){log(c,"Obnova odgođena · "+e.getClass().getSimpleName());}
    }
    private static final LinkEngine engine=new LinkEngine();
    public static void cancel(String id){engine.cancel(id);}
    static LinkEngine.Step snapshot(Context c,GBDevice d){
        return engine.view(d.getAddress(),d.getState().name(),d.isBusy(),LinkGuard.allowed(c)&&bluetooth(),android.os.SystemClock.elapsedRealtime());
    }
    static boolean bluetooth(){
        try{android.bluetooth.BluetoothAdapter a=android.bluetooth.BluetoothAdapter.getDefaultAdapter();return a!=null&&a.isEnabled();}
        catch(SecurityException e){return false;}
    }
    public static synchronized LinkEngine.Step drive(Context c,GBDevice d,boolean manual){
        String id=d.getAddress();
        try{
            android.bluetooth.BluetoothAdapter adapter=android.bluetooth.BluetoothAdapter.getDefaultAdapter();
            boolean allowed=LinkGuard.allowed(c)&&adapter!=null&&adapter.isEnabled()&&d.getDeviceCoordinator().isConnectable();
            LinkEngine.Step step=engine.check(id,d.getState().name(),d.isBusy(),allowed,manual,android.os.SystemClock.elapsedRealtime());
            if(step==LinkEngine.Step.START){
                log(c,manual?"Izravno povezivanje":"Ponovni pokušaj");
                WatchPort.INSTANCE.connect(d);
            }else if(step==LinkEngine.Step.TIMEOUT)log(c,"Veza nije uspostavljena u 90 s");
            return step;
        }catch(RuntimeException e){
            cancel(id);
            log(c,"Povezivanje odbijeno · "+e.getClass().getSimpleName());
            return LinkEngine.Step.BLOCKED;
        }
    }
    static void history(Home h){
        exit(h);
        String header=(DeviceCommunicationService.isRunning(h)?"Usluga radi":"Usluga zaustavljena")+"  ·  "+
            (active(h,target(h))?"Praćenje uključeno":"Bez praćenja");
        new AlertDialog.Builder(h).setTitle("Dijagnostika veze")
            .setMessage(header+"\n\n"+prefs(h).getString("events","Još nema događaja."))
            .setPositiveButton("Zatvori",null).setNeutralButton("Obriši zapis",(dialog,id)->prefs(h).edit().remove("events").apply()).show();
    }
}
