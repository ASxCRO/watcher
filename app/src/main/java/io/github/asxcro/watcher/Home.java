package io.github.asxcro.watcher;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.zip.*;
import nodomain.freeyourgadget.gadgetbridge.GBApplication;
import nodomain.freeyourgadget.gadgetbridge.impl.GBDevice;
import nodomain.freeyourgadget.gadgetbridge.activities.ControlCenterv2;
import nodomain.freeyourgadget.gadgetbridge.activities.install.FileInstallerActivity;
import nodomain.freeyourgadget.gadgetbridge.externalevents.NotificationListener;

public class Home extends Activity {
    static final int INK=0xff0d151e, CARD=0xff192633, MINT=0xffacfaca, CLOUD=0xffb7c8d6;
    static final String[] FACES={"TitaniumMinimal","DigitalPro","SportGT","TacticalOLED"};
    static final String[] LABELS={"Titanium Minimal","Digital Pro","Sport GT","Tactical OLED"};
    int page;
    TextView status;
    final Handler timer=new Handler(Looper.getMainLooper());
    final Runnable tick=new Runnable(){
        public void run(){
            String state="Nema povezanog sata";
            for(GBDevice d:GBApplication.app().getDeviceManager().getDevices()){
                if(!d.isInitialized()) continue;
                int battery=d.getBatteryLevel(0);
                state=d.getAliasOrName()+"  •  Povezan"+(battery>=0 && battery<=100?"  •  "+battery+" %":"");
                break;
            }
            status.setText(state);
            timer.postDelayed(this,3000);
        }
    };
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    GradientDrawable shape(int color,int radius){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;
    }
    LinearLayout group(LinearLayout parent,boolean row){
        LinearLayout l=new LinearLayout(this);l.setOrientation(row?0:1);
        if(parent!=null)parent.addView(l,-1,-2);return l;
    }
    TextView text(LinearLayout parent,String value,int size,int color){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        t.setPadding(0,dp(6),0,dp(6));parent.addView(t,-1,-2);return t;
    }
    void action(LinearLayout p,String label,boolean primary,boolean split,Runnable run){
        Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextSize(14);
        b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(6),dp(10),dp(6),dp(10));
        b.setBackground(shape(primary?MINT:0xff273b4b,18));b.setTextColor(primary?INK:Color.WHITE);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(split?0:-1,-2,split?1:0);
        lp.setMargins(dp(2),dp(6),dp(2),dp(6));p.addView(b,lp);
        b.setOnClickListener(v->{try{run.run();}catch(RuntimeException ex){info("Radnja nije dostupna. Provjeri dozvole u postavkama.");}});
    }
    void info(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    void open(){startActivity(new Intent(this,ControlCenterv2.class));}
    void details(){startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}
    void install(String name){
        File dir=new File(getCacheDir(),"raw");dir.mkdirs();
        File file=new File(dir,name+".hwt");
        try(InputStream in=getAssets().open(file.getName());OutputStream out=new FileOutputStream(file)){
            byte[] buf=new byte[8192];int n;while((n=in.read(buf))>0)out.write(buf,0,n);
        }catch(IOException e){info("Brojčanik se ne može pripremiti.");return;}
        Uri u=androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".screenshot_provider",file);
        startActivity(new Intent(this,FileInstallerActivity.class).setAction(Intent.ACTION_VIEW).setData(u));
    }
    void face(LinearLayout row,int i){
        LinearLayout card=group(null,false);card.setBackground(shape(CARD,24));card.setPadding(dp(8),dp(14),dp(8),dp(6));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(4),dp(5),dp(4),dp(5));row.addView(card,lp);
        try(ZipInputStream zip=new ZipInputStream(getAssets().open(FACES[i]+".hwt"))){
            for(ZipEntry e;(e=zip.getNextEntry())!=null;)if(e.getName().equals("preview/cover.jpg")){
                ImageView img=new ImageView(this);img.setImageBitmap(BitmapFactory.decodeStream(zip));
                img.setContentDescription(LABELS[i]);card.addView(img,-1,dp(132));break;
            }
        }catch(IOException e){text(card,"Pregled nije dostupan",13,CLOUD);}
        text(card,LABELS[i],15,Color.WHITE).setGravity(Gravity.CENTER);
        action(card,"Odaberi",false,false,()->install(FACES[i]));
    }
    void permission(LinearLayout p,String name,String key,int id){
        boolean granted=checkSelfPermission(key)==0;
        action(p,name+(granted?"   ✓":"   +"),false,false,()->{if(granted)details();else requestPermissions(new String[]{key},id);});
    }
    void render(){
        LinearLayout root=group(null,false);root.setBackgroundColor(INK);
        root.setOnApplyWindowInsetsListener((v,in)->{
            android.graphics.Insets a=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(a.left+dp(16),a.top+dp(10),a.right+dp(16),a.bottom+dp(6));return in;
        });
        text(root,"W A T C H E R     /     GT 3 PRO",12,MINT).setLetterSpacing(.08f);
        status=text(root,"Provjeravam vezu…",15,CLOUD);
        ScrollView scroll=new ScrollView(this);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout body=group(null,false);scroll.addView(body);
        if(page==0){
            text(body,"Moj sat",32,Color.WHITE);
            action(body,"Uređaji i povezivanje",true,false,this::open);
            action(body,"Ponovi povezivanje",false,false,()->{
                sendBroadcast(new Intent("io.github.asxcro.watcher.RECONNECT").setPackage(getPackageName()));
                info("Zatražena je obnova veza na čekanju.");
            });
            text(body,"Brojčanici",23,Color.WHITE);text(body,"466 × 466   /   Odaberi dizajn i potvrdi prijenos na povezani sat.",14,CLOUD);
            for(int i=0;i<4;i+=2){LinearLayout row=group(body,true);face(row,i);face(row,i+1);}
        }else if(page==1){
            text(body,"Obavijesti",30,Color.WHITE);
            text(body,"Android može dostaviti pune obavijesti svih aplikacija, uključujući banke. Watcher filtrira lokalno. Na sat šalje samo naslove s odabranih izvora. Naslov može sadržavati privatne podatke.",16,CLOUD);
            int count=0;for(String p:Privacy.pkgs)if(Privacy.prefs(this).getBoolean(p,false))count++;
            action(body,"Odaberi aplikacije  ·  "+count+" / "+Privacy.pkgs.length,true,false,()->Privacy.choose(this));
            ComponentName listener=new ComponentName(this,NotificationListener.class);
            boolean access=getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(listener);
            action(body,access?"Pristup odobren  ·  Upravljaj":"Otvori pristup obavijestima",false,false,()->startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
            text(body,"SMS i RCS koriste obavijesti Google poruka. Naslovi s četiri uzastopne znamenke preskaču se. Sadržaj poruka i privitci se izostavljaju.",14,CLOUD);
            action(body,"Probna obavijest za 10 sekundi",false,false,()->{
                if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0){requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},7);return;}
                timer.postDelayed(()->sendBroadcast(new Intent(this,Probe.class)),10000);info("Zaključaj zaslon za provjeru.");
            });
        }else{
            text(body,"Postavke",30,Color.WHITE);
            text(body,"Stabilnost veze",20,MINT);
            boolean free=getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
            action(body,free?"Baterija bez ograničenja  ✓":"Dopusti rad u pozadini",false,false,()->{if(free)details();else startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,Uri.parse("package:"+getPackageName())));});
            text(body,"Pozivi i kontakti",20,MINT);
            text(body,"Stanje poziva omogućuje signal bez čitanja zapisnika. Za prijenos odabranih kontakata dozvoli čitanje imenika pa otvori Kontakte u postavkama sata.",15,CLOUD);
            permission(body,"Stanje poziva","android.permission.READ_PHONE_STATE",8);
            permission(body,"Čitanje imenika","android.permission.READ_CONTACTS",9);
            action(body,"Postavke uređaja",false,false,this::open);
            action(body,"Dozvole u Androidu",false,false,this::details);
            text(body,"Watcher 1.0   /   AGPLv3\nIzveden iz projekta Gadgetbridge 2026.11.1",13,CLOUD);
        }
        LinearLayout nav=group(root,true);String[] tabs={"Sat","Poruke","Postavke"};
        for(int i=0;i<3;i++){final int target=i;action(nav,tabs[i],page==i,true,()->{page=target;render();});}
        setContentView(root);timer.removeCallbacks(tick);tick.run();
    }
    protected void onCreate(Bundle b){super.onCreate(b);if(b!=null)page=b.getInt("page");}
    protected void onSaveInstanceState(Bundle b){b.putInt("page",page);super.onSaveInstanceState(b);}
    protected void onResume(){super.onResume();render();}
    protected void onPause(){timer.removeCallbacks(tick);super.onPause();}
    protected void onDestroy(){timer.removeCallbacksAndMessages(null);super.onDestroy();}
}
