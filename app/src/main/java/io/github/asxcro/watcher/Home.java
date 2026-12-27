package io.github.asxcro.watcher;

import nodomain.freeyourgadget.gadgetbridge.devices.DeviceCoordinator;
import nodomain.freeyourgadget.gadgetbridge.database.DBHandler;
import nodomain.freeyourgadget.gadgetbridge.model.RecordedDataTypes;
import nodomain.freeyourgadget.gadgetbridge.activities.charts.ActivityChartsActivity;
import nodomain.freeyourgadget.gadgetbridge.activities.workouts.WorkoutListActivity;
import nodomain.freeyourgadget.gadgetbridge.activities.workouts.statistics.WorkoutStatisticsActivity;
import nodomain.freeyourgadget.gadgetbridge.activities.maps.MapsSettingsActivity;
import nodomain.freeyourgadget.gadgetbridge.activities.appmanager.AppManagerActivity;
import nodomain.freeyourgadget.gadgetbridge.activities.devicesettings.DeviceSettingsActivity;
import nodomain.freeyourgadget.gadgetbridge.activities.ConfigureContacts;
import nodomain.freeyourgadget.gadgetbridge.activities.ConfigureAlarms;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.zip.*;
import nodomain.freeyourgadget.gadgetbridge.GBApplication;
import nodomain.freeyourgadget.gadgetbridge.impl.GBDevice;
import nodomain.freeyourgadget.gadgetbridge.activities.install.FileInstallerActivity;
import nodomain.freeyourgadget.gadgetbridge.externalevents.NotificationListener;

public class Home extends androidx.activity.ComponentActivity {
    final int[] offsets=new int[6];
    boolean transition;
    final androidx.activity.OnBackPressedCallback back=new androidx.activity.OnBackPressedCallback(false){
        @Override public void handleOnBackPressed(){ go(0); }
    };
    void rememberOffset(){if(scroll!=null)offsets[page]=scroll.getScrollY();}
    void restoreOffset(){
        ScrollView current=scroll;int position=offsets[page];
        current.post(()->current.scrollTo(0,position));
    }
    int INK=0xff090a0b,CARD=0xff1a1d20,LIME=0xffd4f65a,SKY=0xffa9adb1,WHITE=0xfff3f4f5,MUTED=0xffa2a8ae;
    static final String[] FACES={"W301","W302","W303","W304","W305","W306","W307","W308","W309","W310","W311","W312","W313","W314","W315","W316","W317","W318","W319","W320","W321","W322","W323","W324"};
    static final String[] TITLES={"Titanium Minimal","Silver Horizon","Carbon Precision","Midnight Steel","Apex Runner","Endurance","Velocity","Summit","Grid","Pulse","Mono","Terminal","Black Ops","Ranger","Expedition","Night Vision","Heritage","Executive","Metropolitan","Chronograph","Orbit","Eclipse","Liquid Time","Solar"};
    static final String[] TABS={"Sat","Brojčanici","Poruke","Sustav","Uvidi","Automatizacije"};
    int page;
    TextView status,model,charge;
    ScrollView scroll;
    final Handler timer=new Handler(Looper.getMainLooper());
    TextView connectButton;
    String expired="";
    final androidx.activity.result.ActivityResultLauncher<String[]> nearby=registerForActivityResult(
        new androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions(),result->{
            if(LinkGuard.allowed(this))connectSelected();else info("Dopusti uređaje u blizini u postavkama Watchera.");
        });
    void connectSelected(){
        GBDevice d=watch();
        if(d==null){discover();return;}
        if(!LinkGuard.allowed(this)){
            nearby.launch(new String[]{"android.permission.BLUETOOTH_SCAN","android.permission.BLUETOOTH_CONNECT"});return;
        }
        android.bluetooth.BluetoothAdapter a=android.bluetooth.BluetoothAdapter.getDefaultAdapter();
        if(a==null||!a.isEnabled()){startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));return;}
        if(d.isInitialized()){devices();return;}
        if(expired.equals(d.getAddress())&&!LinkEngine.offline(d.getState().name())){
            new AlertDialog.Builder(this).setTitle("Veza je zastala")
              .setMessage("Prekinuti zastali pokušaj i ponovno povezati sat?")
              .setNegativeButton("Odustani",null).setPositiveButton("Ponovi",(dialog,id)->{
                if(d.isBusy()||d.isInitialized())return;
                WatcherCore.cancel(d.getAddress());
                WatchPort.INSTANCE.disconnect(d);
                timer.postDelayed(()->{
                    GBDevice current=watch();
                    if(!isDestroyed()&&current!=null&&current.getAddress().equals(d.getAddress())&&LinkEngine.offline(current.getState().name())){
                        expired="";WatcherCore.drive(this,current,true);
                    }
                },2500);
              }).show();return;
        }
        expired="";
        LinkEngine.Step result=WatcherCore.drive(this,d,true);
        if(result==LinkEngine.Step.AUTH)info("Potvrdi uparivanje na satu.");
        if(result==LinkEngine.Step.BUSY)info("Pričekaj završetak prijenosa.");
        if(result==LinkEngine.Step.BLOCKED)info("Povezivanje nije pokrenuto. Provjeri dijagnostiku.");
        timer.removeCallbacks(tick);tick.run();
    }
    void discover(){
        startActivity(new Intent(this,nodomain.freeyourgadget.gadgetbridge.activities.discovery.DiscoveryActivityV2.class));
    }
    void devices(){
        java.util.ArrayList<GBDevice> list=new java.util.ArrayList<>(GBApplication.app().getDeviceManager().getDevices());
        String[] names=new String[list.size()+1];
        for(int i=0;i<list.size();i++)names[i]=list.get(i).getAliasOrName();
        names[list.size()]="+   Dodaj sat";
        new AlertDialog.Builder(this).setTitle("Moji satovi").setItems(names,(dialog,n)->{
            if(n==list.size()){discover();return;}
            GBDevice selected=list.get(n);
            getSharedPreferences("studio",0).edit().putString("watch",selected.getAddress()).apply();
            render();
            if(!selected.isInitialized())connectSelected();
        }).setNegativeButton("Zatvori",null).show();
    }
    final Runnable tick=new Runnable(){
        public void run(){
            GBDevice d=watch();
            int previousBattery=levelDial;boolean previousOnline=onlineDial;
            boolean online=d!=null&&d.isInitialized();onlineDial=online;levelDial=online?d.getBatteryLevel(0):-1;if(levelDial>100)levelDial=-1;
            if(currentDial!=null){currentDial.refresh(d);if(previousBattery!=levelDial||previousOnline!=onlineDial)currentDial.invalidate();}
            String phase=d==null?"":d.getState().name();
            LinkEngine.Step step=d==null?LinkEngine.Step.IDLE:WatcherCore.snapshot(Home.this,d);
            if(step==LinkEngine.Step.TIMEOUT)expired=d.getAddress();
            if(online)expired="";
            boolean timeout=d!=null&&expired.equals(d.getAddress());
            boolean waiting=step==LinkEngine.Step.START||step==LinkEngine.Step.WAIT;
            String detail=switch(phase){
                case "AUTHENTICATING" -> "Provjera autentičnosti";
                case "AUTHENTICATION_REQUIRED" -> "Potvrdi uparivanje na satu";
                case "CONNECTED","INITIALIZING" -> "Priprema sata";
                case "CONNECTING" -> "Uspostava Bluetooth veze";
                default -> waiting?"Čekam odgovor sata":"Sat je izvan veze";
            };
            status.setText(online?"●  Povezano":waiting&&!timeout?"◌  Spajanje":"○  Bez veze");
            status.setTextColor(online?0xff47e6a1:SKY);
            if(page==0){
                model.setText(d==null?"Dodaj sat":d.getAliasOrName());
                int level=online?d.getBatteryLevel(0):-1;
                charge.setText(online?(level<0||level>100?"Čekam podatke o bateriji":"Baterija   "+level+" %"):
                    d==null?"Prvo uparivanje":timeout?"Veza je zastala · pokušaj ponovno":
                    step==LinkEngine.Step.BLOCKED?(!LinkGuard.allowed(Home.this)?"Odobri uređaje u blizini":"Provjeri Bluetooth"):detail);
                connectButton.setText(d==null?"Dodaj sat":online?"Moji satovi":timeout?"Ponovi povezivanje":waiting?"Povezivanje…":"Poveži sat");
                connectButton.setEnabled(!waiting||timeout);
                connectButton.setAlpha(connectButton.isEnabled()?1f:.65f);
            }
            timer.postDelayed(this,waiting?1000:3000);
        }
    };
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    GradientDrawable shape(int color,int radius){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;
    }
    void tap(View view,Runnable task){
        view.setForeground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x33aaaaaa),null,shape(WHITE,20)));
        view.setOnClickListener(v->{try{v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);task.run();}catch(RuntimeException e){info("Radnja nije dostupna. Provjeri dopuštenja.");}});
    }
    LinearLayout group(LinearLayout parent,boolean row){
        LinearLayout l=new LinearLayout(this);l.setOrientation(row?0:1);
        if(row)l.setGravity(Gravity.CENTER_VERTICAL);
        if(parent!=null)parent.addView(l,-1,-2);return l;
    }
    void flex(LinearLayout p,View v){p.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    void gap(LinearLayout p,int height){p.addView(new Space(this),-1,dp(height));}
    TextView label(String value,int size,int color){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        t.setTypeface(Typeface.create(size>=22?"sans-serif-medium":"sans-serif",0));
        if(size>=22)t.setAccessibilityHeading(true);
        t.setLetterSpacing(size>=22?-.035f:0);t.setLineSpacing(0,1.08f);return t;
    }
    TextView text(LinearLayout p,String value,int size,int color){
        TextView t=label(value,size,color);t.setPadding(0,dp(5),0,dp(5));p.addView(t,-1,-2);return t;
    }
    void section(LinearLayout p,String s){
        gap(p,15);TextView t=text(p,s,12,SKY);t.setLetterSpacing(.15f);gap(p,4);
    }
    void action(LinearLayout p,String name,boolean primary,Runnable task){
        TextView t=label(name,16,primary?INK:WHITE);
        t.setTypeface(Typeface.create("sans-serif-medium",0));
        t.setGravity(Gravity.CENTER);t.setMinHeight(dp(54));t.setPadding(dp(12),dp(10),dp(12),dp(10));
        t.setBackground(shape(primary?LIME:CARD,primary?28:17));
        t.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            public void onInitializeAccessibilityNodeInfo(View v,android.view.accessibility.AccessibilityNodeInfo n){
                super.onInitializeAccessibilityNodeInfo(v,n);n.setClassName(Button.class.getName());
            }
        });
        gap(p,8);p.addView(t,-1,-2);tap(t,task);
    }
    class Dial extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        Simulator sim;
        float zoom=1f,down;
        boolean scaling,failed;
        final boolean ambient=page==1&&aod;
        final String selected=faceName();
        final ScaleGestureDetector pinch=new ScaleGestureDetector(Home.this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScale(ScaleGestureDetector d){
                scaling=true;zoom=Math.max(1f,Math.min(2.6f,zoom*d.getScaleFactor()));invalidate();return true;
            }
        });
        Dial(){
            super(Home.this);currentDial=this;setContentDescription("Simulacija "+dialTitle());
            setOnLongClickListener(v->{editSimulation();return true;});
            worker.execute(()->{
                try{
                    Simulator ready=Simulator.load(getAssets(),selected,ambient);
                    post(()->{if(!isDestroyed()){sim=ready;invalidate();}});
                }catch(Exception e){post(()->{failed=true;invalidate();});}
            });
        }
        @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused)invalidate();}
        final Runnable repaint=()->invalidate();
        final Twin twin=new Twin();
        DaySeries series;
        String source="";
        long refreshAt;
        boolean busy;
        TextView caption;
        PulsePlot plot;
        android.animation.ValueAnimator drift;
        final GestureDetector gestures=new GestureDetector(Home.this,new GestureDetector.SimpleOnGestureListener(){
            public boolean onDown(MotionEvent e){
                if(drift!=null)drift.cancel();
                scaling=false;return true;
            }
            public boolean onDoubleTap(MotionEvent e){
                zoom=1;twin.rotate(0,0);invalidate();return true;
            }
            public boolean onSingleTapConfirmed(MotionEvent e){
                if(isAttachedToWindow()&&!scaling){
                    if(e.getX()>getWidth()*.82f&&Math.abs(twin.yaw)<15)go(3);
                    else performClick();
                }
                return true;
            }
            public void onLongPress(MotionEvent e){if(!scaling&&isAttachedToWindow())performLongClick();}
            public boolean onScroll(MotionEvent a,MotionEvent b,float dx,float dy){
                if(!scaling){twin.rotate(twin.yaw-dx/dp(1)*.86f,twin.pitch+dy/dp(1)*.55f);invalidate();}
                return true;
            }
            public boolean onFling(MotionEvent a,MotionEvent b,float vx,float vy){
                if(scaling)return false;
                float angle=twin.yaw;
                drift=android.animation.ValueAnimator.ofFloat(angle,angle+Math.max(-80,Math.min(80,vx/dp(1)*.055f)));
                drift.setDuration(330);drift.setInterpolator(new android.view.animation.DecelerateInterpolator());
                drift.addUpdateListener(v->{twin.rotate((float)v.getAnimatedValue(),twin.pitch);invalidate();});
                drift.start();return true;
            }
        });
        @Override public boolean onTouchEvent(MotionEvent e){
            int action=e.getActionMasked();
            getParent().requestDisallowInterceptTouchEvent(action!=MotionEvent.ACTION_UP&&action!=MotionEvent.ACTION_CANCEL);
            pinch.onTouchEvent(e);gestures.onTouchEvent(e);return true;
        }
        @Override protected void onDetachedFromWindow(){
            if(drift!=null)drift.cancel();
            removeCallbacks(repaint);super.onDetachedFromWindow();
        }
        void refresh(GBDevice device){
            String key=device==null?"":device.getAddress();
            if(!key.equals(source)){
                series=null;source=key;refreshAt=0;
                if(caption!=null)caption.setText("");
                if(plot!=null)plot.bind(null);
                invalidate();
            }
            if(device==null||busy||SystemClock.elapsedRealtime()<refreshAt||worker.isShutdown())return;
            busy=true;refreshAt=SystemClock.elapsedRealtime()+60000;
            worker.execute(()->{
                long now=System.currentTimeMillis()/1000;
                java.util.Calendar day=java.util.Calendar.getInstance();
                day.set(11,0);day.set(12,0);day.set(13,0);day.set(14,0);
                DaySeries result=new DaySeries(day.getTimeInMillis()/1000,now);
                try(DBHandler db=GBApplication.acquireDbReadOnly()){
                    var provider=device.getDeviceCoordinator().getSampleProvider(device,db.getDaoSession());
                    for(var sample:provider.getAllActivitySamples((int)result.start,(int)now))
                        result.add(sample.getTimestamp(),sample.getSteps(),sample.getHeartRate());
                }catch(Exception unavailable){
                    runOnUiThread(()->busy=false);return;
                }
                runOnUiThread(()->{
                    busy=false;
                    if(!isAttachedToWindow()||!key.equals(source))return;
                    series=result;invalidate();
                    if(caption!=null){
                        String summary=result.steps()<0?"":"Koraci   "+result.steps()+"   ·   "+when(result.stepTime*1000);
                        if(!result.heart.isEmpty())summary+=(summary.isEmpty()?"":"\n")+"Zadnji puls   "+result.heart.lastEntry().getValue()+" /min   ·   "+when(result.heart.lastKey()*1000);
                        caption.setText(summary.isEmpty()?"":summary+"\n"+device.getAliasOrName());
                        plot.bind(result);
                    }
                });
            });
        }
        protected void onDraw(Canvas c){
            float scale=Math.min(getWidth()/300f,getHeight()/340f)*zoom;
            c.translate(getWidth()/2f,getHeight()/2f);c.scale(scale,scale);
            twin.draw(c,onlineDial,levelDial,()->{
                if(sim!=null){
                    long now=System.currentTimeMillis()/1000;
                    boolean today=series!=null&&android.text.format.DateUtils.isToday(series.start*1000L);
                    sim.draw(c,levelDial,today?series.steps():-1,today?series.recent(now):-1,
                        getSharedPreferences("simulation",0).getBoolean(selected,true),android.text.format.DateFormat.is24HourFormat(Home.this));
                }else{
                    paint.setColor(Color.WHITE);paint.setTextSize(25);paint.setTextAlign(Paint.Align.CENTER);c.drawText(failed?"Bez pregleda":"…",233,240,paint);
                }
            });
            removeCallbacks(repaint);
            if(sim!=null&&isShown()&&hasWindowFocus()&&twin.f>0)
                postDelayed(repaint,(sim.fields.contains("Sekunde")?1000:60000)-System.currentTimeMillis()%(sim.fields.contains("Sekunde")?1000:60000));
        }
    }
    Dial currentDial;
    final class PulsePlot extends View {
        DaySeries data;
        Long cursor;
        final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        int low,high;
        PulsePlot(){super(Home.this);bind(null);}
        void bind(DaySeries d){
            data=d;cursor=null;
            setVisibility(d==null||d.heart.size()<2?GONE:VISIBLE);
            if(getVisibility()==VISIBLE){
                low=java.util.Collections.min(d.heart.values());high=java.util.Collections.max(d.heart.values());
                setContentDescription("Današnji puls od "+low+" do "+high+" otkucaja u minuti");
            }
            invalidate();
        }
        public boolean onTouchEvent(MotionEvent event){
            if(data==null||data.heart.isEmpty())return false;
            long time=data.start+(long)((data.end-data.start)*(event.getX()/getWidth()));
            Long l=data.heart.floorKey(time),r=data.heart.ceilingKey(time);
            cursor=l==null?r:r==null||time-l<=r-time?l:r;invalidate();return true;
        }
        protected void onDraw(Canvas c){
            if(data==null)return;
            pen.setTextSize(13*getResources().getDisplayMetrics().scaledDensity);
            pen.setColor(WHITE);
            c.drawText(cursor==null?"Puls   "+low+" – "+high+" /min":when(cursor*1000)+"    "+data.heart.get(cursor)+" /min",0,pen.getTextSize(),pen);
            float prevX=0,prevY=0;long prev=-1;
            pen.setStrokeWidth(dp(2));
            for(var point:data.heart.entrySet()){
                long t=point.getKey();
                float x=(t-data.start)*(getWidth()-4f)/Math.max(1,data.end-data.start)+2;
                float y=getHeight()-4-(point.getValue()-low)*(getHeight()-pen.getTextSize()-dp(16))/Math.max(1,high-low);
                pen.setColor(INK==0xffe6eef7?0xffaf2333:0xffff5c62);
                if(prev>=0&&t-prev<=300)c.drawLine(prevX,prevY,x,y,pen);
                c.drawPoint(x,y,pen);
                if(cursor!=null&&t==cursor){pen.setColor(WHITE);c.drawCircle(x,y,dp(4),pen);}
                prevX=x;prevY=y;prev=t;
            }
        }
    }
    boolean onlineDial;int levelDial=-1;
    void editSimulation(){
        SharedPreferences p=getSharedPreferences("simulation",0);
        String id=faceName();
        new AlertDialog.Builder(this).setTitle("Simulacija na telefonu")
            .setNeutralButton("Sljedeći favorit",(d,i)->nextFavorite(1))
            .setMessage("Prikaz sekundi vrijedi samo za brojčanike sa sekundama. HWT ostaje nepromijenjen.")
            .setPositiveButton(p.getBoolean(id,true)?"Sakrij sekunde":"Prikaži sekunde",(d,i)->{p.edit().putBoolean(id,!p.getBoolean(id,true)).apply();render();})
            .setNegativeButton("Zatvori",null).show();
    }
    void nextFavorite(int dir){
        SharedPreferences p=getSharedPreferences("studio",0);
        for(int j=1;j<=24;j++){
            int n=Math.floorMod(arcGroup*4+arcItem+j*dir,24);
            if(p.getBoolean("v3fav_"+n/4+"_"+n%4,false)){chooseArc(n/4,n%4);return;}
        }
        info("Označi omiljene brojčanike zvjezdicom.");
    }
    boolean aod;
    int period=1;
    final String[] themes={"Titanium","Midnight","Arctic","Forest","Carbon","Pure AMOLED","Dynamic Material You","Prema sustavu"};
    void theme(){
        int v=getSharedPreferences("style",0).getInt("theme",0);
        if(v==7)v=(getResources().getConfiguration().uiMode&48)==16?2:0;
        if(v<0||v>6)v=0;
        int[] bases={0xff090a0b,0xff081023,0xffe6eef7,0xff071611,0xff151515,0xff000000,0xff090a0b};
        int[] accents={0xffd4f65a,0xff91bcff,0xff185484,0xff79ecac,0xffffae63,0xfff3f4f5,0xffd4f65a};
        INK=bases[v];LIME=accents[v];
        if(v==6&&Build.VERSION.SDK_INT>=31){INK=getColor(android.R.color.system_neutral1_900);LIME=getColor(android.R.color.system_accent1_200);}
        int accent=getSharedPreferences("style",0).getInt("accent",0);
        if(accent>0&&accent<=4)LIME=(v==2?new int[]{0,0xff3d5300,0xff155373,0xff7c3509,0xff105744}:new int[]{0,0xffd4f65a,0xff84d9ff,0xffffb577,0xff53d6a0})[accent];
        if(v==2){WHITE=0xff121923;CARD=0xffd0dbe6;MUTED=0xff455365;SKY=0xff265a7a;}

    }
    void chooseTheme(){
        SharedPreferences p=getSharedPreferences("style",0);
        new AlertDialog.Builder(this).setTitle("Izgled").setNeutralButton("Naglasak",(dialog,which)->new AlertDialog.Builder(this).setTitle("Boja naglaska").setItems(new String[]{"Iz teme","Limeta","Led","Bakar","Menta"},(choice,index)->{p.edit().putInt("accent",index).apply();recreate();}).show()).setSingleChoiceItems(themes,p.getInt("theme",0),(d,n)->{
            p.edit().putInt("theme",n).apply();d.dismiss();recreate();
        }).show();
    }
    void setupGuide(){
        new AlertDialog.Builder(this).setTitle("Dobro došli u Watcher")
            .setMessage("Your watch. Your rules.\n\n1   Odaberi sat i dopusti Bluetooth.\n2   Uključi praćenje i provjeri bateriju.\n3   Odaberi aplikacije za obavijesti.\n4   Odaberi brojčanik.\n\nZaštita kodova i financijskih podataka uključena je prema zadanim postavkama.")
            .setPositiveButton("Odaberi sat",(d,n)->devices()).setNegativeButton("Kasnije",null).show();
    }
    void ready(LinearLayout body){
        boolean access=getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(new ComponentName(this,NotificationListener.class));
        boolean battery=getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
        GBDevice d=watch();
        action(body,"Vodič za postavljanje",false,this::setupGuide);
        section(body,"SPREMNOST");
        text(body,(LinkGuard.allowed(this)&&WatcherCore.bluetooth()?"✓ Bluetooth":"– Bluetooth")+"     "+(d!=null&&d.isInitialized()?"✓ Sat":"– Sat")+"\n"+(access?"✓ Obavijesti":"– Obavijesti")+"     "+(battery?"✓ Pozadina":"– Pozadina"),15,WHITE);
        if(!battery&&Build.MANUFACTURER.equalsIgnoreCase("motorola"))
            text(body,"Motorola · U postavkama baterije za Watcher dopusti rad u pozadini bez ograničenja.",14,MUTED);
        action(body,"Obavijesti i privatnost",false,()->go(2));
        action(body,"Izgled",false,this::chooseTheme);
        if(d==null||!d.isInitialized())return;
        if(WatchPort.INSTANCE.liftSupport(d)==WatchPort.DeviceCapabilities.Supported)
            action(body,"Paljenje podizanjem zapešća",false,()->new AlertDialog.Builder(this)
                .setTitle("Podizanje zapešća").setItems(new String[]{"Uključi","Isključi"},(dialog,n)->{
                    try{WatchPort.INSTANCE.lift(d,n==0);info("Zahtjev poslan. Provjeri zaslon sata.");}
                    catch(RuntimeException e){info("Sat nije dostupan.");}
                }).show());
        if(d.getDeviceCoordinator().supportsFindDevice(d))
            action(body,"Pronađi sat",false,()->{
                WatchPort.INSTANCE.find(d,true);
                new AlertDialog.Builder(this).setTitle("Traženje sata").setPositiveButton("Zaustavi",null)
                  .setOnDismissListener(dialog->{try{WatchPort.INSTANCE.find(d,false);}catch(RuntimeException ignored){}}).show();
            });
    }
    void sourceOptions(String pkg){
        SharedPreferences p=Privacy.prefs(this);
        String[] keys={"shield:","vip:","app:","rate:"};
        boolean[] flags={p.getBoolean(keys[0]+pkg,true),p.getBoolean(keys[1]+pkg,false),p.getBoolean(keys[2]+pkg,false),p.getInt(keys[3]+pkg,0)>0};
        EditText exclude=new EditText(this);exclude.setHint("Blokiraj ako sadrži…");exclude.setSingleLine();exclude.setText(p.getString("exclude:"+pkg,""));
        new AlertDialog.Builder(this).setTitle("Pravila aplikacije").setView(exclude)
          .setMultiChoiceItems(new String[]{"Zaštiti financije i kodove","Prioritetna aplikacija","Samo naziv aplikacije","Najviše jednom u minuti"},flags,(d,n,v)->flags[n]=v)
          .setPositiveButton("Spremi",(d,n)->{
              var edit=p.edit();
              for(int i=0;i<3;i++)edit.putBoolean(keys[i]+pkg,flags[i]);
              edit.putInt("rate:"+pkg,flags[3]?60:0).putString("exclude:"+pkg,exclude.getText().toString()).apply();
          }).setNegativeButton("Odustani",null).show();
    }
    String timeLabel(int t){return String.format(java.util.Locale.ROOT,"%02d:%02d",t/60,t%60);}
    void rules(LinearLayout p){
        text(p,"Automatizacije",29,WHITE);
        action(p,"Obavijesti po aplikaciji",false,()->go(2));
        section(p,"KADA STIGNE OBAVIJEST");
        SharedPreferences prefs=Privacy.prefs(this);
        String[] titles={"Posao · pon–pet","Noć","Zaključan telefon","Trening"};
        String[] actions={"Sakrij sadržaj","Samo prioritetne","Utišaj sve"};
        for(int n=0;n<4;n++){
            int i=n;
            boolean enabled=prefs.getBoolean("rule"+i,false);
            int from=prefs.getInt("from"+i,new int[]{480,1380,0,0}[i]),to=prefs.getInt("to"+i,new int[]{960,420,0,0}[i]);
            int effect=prefs.getInt("effect"+i,i==2?1:2);
            action(p,(enabled?"✓   ":"")+titles[i],enabled,()->{
                LinearLayout form=group(null,false);form.setPadding(dp(20),dp(12),dp(20),dp(12));
                CheckBox check=new CheckBox(this);check.setText("Aktivno");check.setChecked(enabled);form.addView(check);
                int[] values={from,to};
                for(int j=0;j<2;j++){
                    int slot=j;String title=j==0?"Od   ":"Do   ";
                    Button b=new Button(this);b.setText(title+timeLabel(values[j]));form.addView(b,-1,-2);
                    b.setOnClickListener(v->new TimePickerDialog(this,(view,h,m)->{
                        values[slot]=h*60+m;b.setText(title+timeLabel(values[slot]));
                    },values[slot]/60,values[slot]%60,true).show());
                }
                Spinner choice=new Spinner(this);choice.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,actions));choice.setSelection(effect-1);form.addView(choice,-1,dp(54));
                new AlertDialog.Builder(this).setTitle(titles[i]).setView(form).setPositiveButton("Spremi",(d,k)->{
                    prefs.edit().putBoolean("rule"+i,check.isChecked()).putInt("from"+i,values[0]).putInt("to"+i,values[1]).putInt("effect"+i,choice.getSelectedItemPosition()+1).apply();
                    render();
                }).setNeutralButton("Provjeri vrijeme",(d,k)->{
                    java.util.Calendar now=java.util.Calendar.getInstance();
                    info(Rules.window(values[0],values[1],now.get(11)*60+now.get(12))?"Unutar razdoblja":"Izvan razdoblja");
                }).show();
            });
            text(p,(from==to?"Cijeli dan":timeLabel(from)+" – "+timeLabel(to))+"    ·    "+actions[effect-1],14,MUTED);
        }
        text(p,"Kod preklapanja prednost ima utišavanje, zatim prioritetne aplikacije, pa skrivanje sadržaja.",14,MUTED);
    }
    void insights(LinearLayout p){
        text(p,"Uvidi",30,WHITE);
        LinearLayout row=group(p,true);
        for(int n:new int[]{1,7,30,90}){
            TextView t=label(n==1?"24 h":n+" d",15,period==n?INK:WHITE);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(48));t.setBackground(shape(period==n?LIME:CARD,20));flex(row,t);tap(t,()->{period=n;render();});
        }
        section(p,"VEZA   /   MJERENI INTERVALI");
        TextView stats=text(p,Health.summary(this,watch(),period),17,WHITE);stats.setTypeface(Typeface.MONOSPACE);
        action(p,"Dnevnik veze",false,()->WatcherCore.history(this));
        action(p,"Otvori rutu   ·   GPX / TCX",false,()->importTrack.launch(new String[]{"*/*"}));
        section(p,"OBAVIJESTI   /   UTC DANI");
        text(p,"Predano usluzi   "+Health.total(this,"sent",period)+"\nBlokirano   "+Health.total(this,"blocked",period)+"\nZaštićeno   "+Health.total(this,"protected",period),16,WHITE);
        action(p,"Obriši mjerenja",false,()->new AlertDialog.Builder(this).setMessage("Obrisati lokalne statistike veze i obavijesti?").setPositiveButton("Obriši",(d,n)->{Health.p(this).edit().clear().apply();render();}).setNegativeButton("Odustani",null).show());
        gap(p,16);data(p);
    }
    class Glyph extends View {
        final int type;
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Glyph(int i){super(Home.this);type=i;p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.8f);
            p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setColor(i==page?LIME:MUTED);}
        protected void onDraw(Canvas c){
            c.translate(getPaddingLeft(),getPaddingTop());c.scale((getWidth()-2*getPaddingLeft())/24f,(getHeight()-2*getPaddingTop())/24f);
            if(type==0){c.drawCircle(12,12,7,p);c.drawLine(9,2,15,2,p);c.drawLine(9,22,15,22,p);c.drawLine(12,12,15,9,p);}
            if(type==1)for(int x:new int[]{3,14})for(int y:new int[]{3,14})c.drawRoundRect(x,y,x+7,y+7,2,2,p);
            if(type==5){c.drawLine(4,17,19,6,p);c.drawCircle(5,17,3,p);c.drawCircle(19,6,3,p);}
            if(type==2){c.drawRoundRect(3,4,21,18,6,6,p);c.drawLine(9,18,6,21,p);c.drawLine(8,11,16,11,p);}
            if(type==4){c.drawLine(4,19,4,12,p);c.drawLine(12,19,12,4,p);c.drawLine(20,19,20,8,p);}
            if(type==3)for(int y:new int[]{7,17}){int x=y==7?8:16;c.drawLine(3,y,x-3,y,p);c.drawCircle(x,y,3,p);c.drawLine(x+3,y,21,y,p);}
        }
    }
    void info(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    void open(){devices();}
    void details(){startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}
    boolean preparing;
    void install(String name){
        if(preparing)return;
        preparing=true;
        worker.execute(()->prepare(name));
    }
    void prepare(String name){
        File dir=new File(getCacheDir(),"raw");dir.mkdirs();
        File file=new File(dir,new File(name).getName()+".hwt");
        try(InputStream in=getAssets().open(name+".hwt");OutputStream out=new FileOutputStream(file)){
            byte[] buf=new byte[8192];int n;while((n=in.read(buf))>0)out.write(buf,0,n);
        }catch(IOException e){runOnUiThread(()->{preparing=false;info("Brojčanik se ne može pripremiti.");});return;}
        runOnUiThread(()->{
            preparing=false;
            if(isDestroyed()||isFinishing()||!hasWindowFocus())return;
            try{
                Uri u=androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".screenshot_provider",file);
                startActivity(new Intent(this,FileInstallerActivity.class).setAction(Intent.ACTION_VIEW).setData(u));
            }catch(RuntimeException e){info("Otvaranje nije uspjelo.");}
        });
    }

    GBDevice watch(){
        String chosen=getSharedPreferences("studio",0).getString("watch",WatcherCore.target(this));
        GBDevice saved=null;
        for(GBDevice d:GBApplication.app().getDeviceManager().getDevices()){
            if(d.getAddress().equalsIgnoreCase(chosen))return d;
            if(saved==null||(!saved.isInitialized()&&d.isInitialized()))saved=d;
        }
        return saved;
    }
    void launch(Class<?> type,GBDevice d){
        startActivity(new Intent(this,type).putExtra(GBDevice.EXTRA_DEVICE,d));
    }
    void data(LinearLayout p){
        text(p,"Aktivnost",32,WHITE);
        GBDevice d=watch();
        if(d==null){
            text(p,"Dodaj sat za sinkronizaciju mjerenja i treninga.",16,MUTED);
            action(p,"Poveži sat",true,this::connectSelected);
        }else{
            DeviceCoordinator c=d.getDeviceCoordinator();
            text(p,d.getAliasOrName(),15,SKY);
            if(d.isInitialized()&&c.supportsDataFetching(d)){
                action(p,"Sinkroniziraj podatke",true,()->{
                    WatchPort.INSTANCE.sync(d);
                    info("Sinkronizacija je zatražena. Nakon prijenosa osvježi pregled.");
                });
            }else action(p,"Uređaji i povezivanje",true,this::open);
            section(p,"ZADNJA MJERENJA");
            TextView snapshot=text(p,"Učitavam lokalne podatke…",15,WHITE);
            snapshot.setBackground(shape(CARD,20));snapshot.setPadding(dp(18),dp(15),dp(18),dp(15));
            snapshot.setLineSpacing(dp(2),1.1f);
            readSamples(d,snapshot);
            action(p,"Osvježi pregled",false,()->readSamples(d,snapshot));
            if(c.supportsActivityTracking(d)||c.supportsCharts(d))
                action(p,"Grafikoni i spavanje   ↗",false,()->launch(ActivityChartsActivity.class,d));
            section(p,"TRENINZI I RUTE");
            if(c.supportsRecordedActivities(d)){
                action(p,"Treninzi i GPS tragovi   ↗",false,()->launch(WorkoutListActivity.class,d));
                action(p,"Statistika treninga   ↗",false,()->launch(WorkoutStatisticsActivity.class,d));
            }
            text(p,"Za pregled rute otvori trening s GPS zapisom. Podloge se učitavaju iz lokalnih datoteka .map.",14,MUTED);
        }
        action(p,"Izvanmrežne karte   ↗",false,()->startActivity(new Intent(this,MapsSettingsActivity.class)));
        if(d==null)return;
        DeviceCoordinator c=d.getDeviceCoordinator();
        section(p,"FUNKCIJE UPRAVLJAČKOG PROGRAMA");
        java.util.ArrayList<String> features=new java.util.ArrayList<>();
        if(c.supportsActivityTracking(d))features.add("Aktivnost");
        if(c.supportsActiveCalories(d))features.add("Kalorije");
        if(c.supportsActivityDistance(d))features.add("Udaljenost");
        if(c.supportsHeartRateMeasurement(d))features.add("Puls");
        if(c.supportsSpo2(d))features.add("SpO₂");
        if(c.supportsStressMeasurement(d))features.add("Stres");
        if(c.supportsTemperatureMeasurement(d))features.add("Temperatura");
        if(c.supportsHrvMeasurement(d))features.add("HRV");
        if(c.supportsSleepMeasurement(d))features.add("San");
        if(c.supportsRemSleep(d))features.add("REM");
        if(c.supportsSleepScore(d))features.add("Ocjena sna");
        if(c.supportsVO2Max(d))features.add("VO₂ max");
        if(c.supportsNavigation(d))features.add("Navigacija");
        if(c.supportsGpsSharing(d))features.add("Dijeljenje GPS-a");
        if(c.supportsMusicInfo(d))features.add("Glazba");
        if(c.supportsFindDevice(d))features.add("Traženje sata");
        if(c.supportsCalendarEvents(d))features.add("Kalendar");
        if(c.supportsPhoneCalls(d))features.add("Pozivi");
        text(p,String.join("   ·   ",features),15,WHITE);
        text(p,"Dostupnost mjerenja ovisi o postavkama sata i firmwareu. Prikazani su spremljeni podaci.",14,MUTED);
        action(p,"Sve postavke sata   ↗",false,()->DeviceSettingsActivity.start(this,d));
    }
    final java.util.concurrent.ExecutorService worker=java.util.concurrent.Executors.newSingleThreadExecutor();
    String when(long ms){return new java.text.SimpleDateFormat("dd.MM. HH:mm",java.util.Locale.getDefault()).format(new java.util.Date(ms));}
    void readSamples(GBDevice d,TextView target){
        worker.execute(()->{
            StringBuilder rows=new StringBuilder();
            try(DBHandler db=GBApplication.acquireDbReadOnly()){
                DeviceCoordinator c=d.getDeviceCoordinator();
                var session=db.getDaoSession();
                try{
                    int now=(int)(System.currentTimeMillis()/1000);
                    java.util.Calendar day=java.util.Calendar.getInstance();
                    day.set(java.util.Calendar.HOUR_OF_DAY,0);day.set(java.util.Calendar.MINUTE,0);day.set(java.util.Calendar.SECOND,0);
                    int start=(int)(day.getTimeInMillis()/1000);
                    int steps=0,pulse=0,time=0;
                    boolean hasSteps=false;
                    for(var a:c.getSampleProvider(d,session).getAllActivitySamples(now-86400,now)){
                        if(a.getTimestamp()>=start&&a.getSteps()>=0){steps+=a.getSteps();hasSteps=true;}
                        if(a.getTimestamp()>time&&a.getHeartRate()>0&&a.getHeartRate()<255){pulse=a.getHeartRate();time=a.getTimestamp();}
                    }
                    if(hasSteps)rows.append("Koraci danas    ").append(steps).append("\n");
                    if(time>0)rows.append("Puls    ").append(pulse).append(" /min   ·   ").append(when(time*1000L)).append("\n");
                }catch(RuntimeException ignored){}
                try{
                    var x=c.getSpo2SampleProvider(d,session).getLatestSample();
                    if(x!=null&&x.getSpo2()>0&&x.getSpo2()<=100)rows.append("SpO₂    ").append(x.getSpo2()).append(" %   ·   ").append(when(x.getTimestamp())).append("\n");
                }catch(RuntimeException ignored){}
                try{
                    var x=c.getStressSampleProvider(d,session).getLatestSample();
                    if(x!=null&&x.getStress()>=0&&x.getStress()<=100)rows.append("Stres    ").append(x.getStress()).append("   ·   ").append(when(x.getTimestamp())).append("\n");
                }catch(RuntimeException ignored){}
                try{
                    var x=c.getTemperatureSampleProvider(d,session).getLatestSample();
                    if(x!=null&&Float.isFinite(x.getTemperature())&&x.getTemperature()>0)rows.append("Temperatura    ").append(String.format(java.util.Locale.getDefault(),"%.1f °C",x.getTemperature())).append("   ·   ").append(when(x.getTimestamp())).append("\n");
                }catch(RuntimeException ignored){}
                try{
                    var x=c.getHrvValueSampleProvider(d,session).getLatestSample();
                    if(x!=null&&x.getValue()>0)rows.append("HRV    ").append(x.getValue()).append(" ms   ·   ").append(when(x.getTimestamp())).append("\n");
                }catch(RuntimeException ignored){}
            }catch(Exception e){rows.append("Lokalni podaci trenutačno nisu dostupni.");}
            String result=rows.length()==0?"Nema spremljenih mjerenja. Pokreni sinkronizaciju.":rows.toString().trim();
            runOnUiThread(()->{if(!isDestroyed())target.setText(result);});
        });
    }
    int arcGroup,arcItem;
    static final String[] SERIES={"Titanium","Performance","Digital","Tactical","Classic","Experimental"};
    String arcId(int i){return FACES[arcGroup*4+i];}
    String dialTitle(){return TITLES[arcGroup*4+arcItem];}
    String faceName(){return arcId(arcItem);}
    void chooseArc(int g,int i){
        rememberOffset();transition=true;arcGroup=g;arcItem=i;
        getSharedPreferences("studio",0).edit().putInt("collectionV3",g).putInt("dialV3",i).apply();
        render();
    }
    void collections(LinearLayout p){
        LinearLayout row=group(p,true);
        for(int i=0;i<6;i++){
            if(i==3)row=group(p,true);
            int g=i;
            boolean selected=g==arcGroup;
            TextView t=label(SERIES[g],13,selected?INK:WHITE);
            t.setBackground(shape(selected?LIME:CARD,18));t.setGravity(Gravity.CENTER);t.setSelected(selected);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1);lp.setMargins(dp(2),0,dp(2),0);
            row.addView(t,lp);tap(t,()->chooseArc(g,0));
        }
    }
    final androidx.activity.result.ActivityResultLauncher<String> saveDraft=registerForActivityResult(
        new androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"),uri->{
            if(uri==null)return;
            String draft=getSharedPreferences("project",0).getString("canvas","");
            worker.execute(()->{
                try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                    if(out==null||draft.isEmpty())throw new IOException();
                    out.write(draft.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }catch(Exception e){runOnUiThread(()->info("Izvoz nije uspio."));return;}
                runOnUiThread(()->info("Nacrt je izvezen."));
            });
        });
    final androidx.activity.result.ActivityResultLauncher<String[]> importTrack=registerForActivityResult(
        new androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),uri->{
            if(uri==null)return;
            info("Učitavam GPS zapis…");
            worker.execute(()->{
                try(InputStream in=getContentResolver().openInputStream(uri)){
                    Route route=Route.parse(in);
                    runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()&&getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED))TrackView.open(this,route);});
                }catch(Exception e){runOnUiThread(()->{if(!isDestroyed())info("Provjeri GPX ili TCX. Potrebne su dvije točke, do 12 MB i 100 000 točaka.");});}
            });
        });
    void gallery(LinearLayout p){
        SharedPreferences store=getSharedPreferences("studio",0);
        String key="v3fav_"+arcGroup+"_"+arcItem;
        LinearLayout heading=group(p,true);
        flex(heading,label(dialTitle(),25,WHITE));
        TextView star=label(store.getBoolean(key,false)?"★":"☆",30,LIME);
        star.setContentDescription("Promijeni omiljene");star.setGravity(Gravity.CENTER);
        heading.addView(star,dp(52),dp(52));tap(star,()->{
            boolean value=!store.getBoolean(key,false);
            store.edit().putBoolean(key,value).apply();star.setText(value?"★":"☆");
        });
        Dial preview=new Dial();p.addView(preview,-1,dp(242));tap(preview,this::editSimulation);
        text(p,"GT 3 Pro   ·   466 × 466   ·   Simulacija",14,MUTED);
        action(p, aod?"Prikaži dnevni način":"Prikaži AOD",false,()->{aod=!aod;render();});
        action(p,"Prenesi na sat   ↗",true,()->install(faceName()));
        action(p,"Uredi vlastiti nacrt",false,()->new StudioCanvas(this).open());
        int columns=4;
        for(int r=0;r<1;r++){
            LinearLayout row=group(p,true);
            for(int c=0;c<columns;c++){
                int n=r*columns+c;
                ImageView item=new ImageView(this);
                try(java.io.InputStream in=getAssets().open(arcId(n)+".jpg")){
                    item.setImageBitmap(BitmapFactory.decodeStream(in));
                }catch(IOException ignored){item.setImageResource(android.R.drawable.ic_dialog_alert);}
                item.setContentDescription(arcId(n));item.setSelected(n==arcItem);
                item.setScaleType(ImageView.ScaleType.FIT_CENTER);
                GradientDrawable bg=shape(CARD,14);if(n==arcItem)bg.setStroke(dp(2),LIME);
                item.setBackground(bg);item.setPadding(dp(4),dp(4),dp(4),dp(4));
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(94),1);
                lp.setMargins(dp(2),dp(3),dp(2),dp(3));row.addView(item,lp);
                tap(item,()->chooseArc(arcGroup,n));
            }
        }
        action(p,"★   Omiljeni rasporedi",false,()->{
            java.util.ArrayList<String> names=new java.util.ArrayList<>();
            java.util.ArrayList<int[]> ids=new java.util.ArrayList<>();
            for(int g=0;g<SERIES.length;g++)for(int n=0;n<4;n++){
                if(store.getBoolean("v3fav_"+g+"_"+n,false)){names.add(TITLES[g*4+n]);ids.add(new int[]{g,n});}
            }
            if(ids.isEmpty()){info("Dodirni zvjezdicu kraj naziva brojčanika.");return;}
            new AlertDialog.Builder(this).setTitle("Omiljeni").setItems(names.toArray(new String[0]),(dialog,i)->chooseArc(ids.get(i)[0],ids.get(i)[1])).show();
        });
        manageFaces(p);
    }
    void manageFaces(LinearLayout p){
        GBDevice d=watch();
        if(d!=null&&d.getDeviceCoordinator().supportsWatchfaceManagement(d))
            action(p,"Brojčanici na satu   ↗",false,()->launch(AppManagerActivity.class,d));
        action(p,"Otvori drugi HWT   +",false,()->pick.launch(new String[]{"*/*"}));
    }
    final androidx.activity.result.ActivityResultLauncher<String[]> pick=registerForActivityResult(
        new androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),uri->{
            if(uri==null)return;
            try(android.database.Cursor cursor=getContentResolver().query(uri,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){
                if(cursor==null||!cursor.moveToFirst()||cursor.getString(0)==null||!cursor.getString(0).toLowerCase(java.util.Locale.ROOT).endsWith(".hwt")){
                    info("Odaberi datoteku s nastavkom .hwt.");return;
                }
                startActivity(new Intent(this,FileInstallerActivity.class).setAction(Intent.ACTION_VIEW).setData(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
            }catch(RuntimeException e){info("Ne mogu otvoriti brojčanik.");}
        });
    private static final String[] MODES={"Isključeno","Samo naslov","Puni sadržaj"};
    private void confirmContent(String scope,Runnable yes){
        new AlertDialog.Builder(this).setTitle("Puni sadržaj na satu?")
            .setMessage(scope+"\n\nNa satu se mogu vidjeti privatne poruke, bankovne obavijesti i podaci o pozivima. Watcher ne može vratiti sadržaj koji Android ili aplikacija sakriju.")
            .setNegativeButton("Odustani",null).setPositiveButton("Omogući",(d,w)->yes.run()).show();
    }
    void notificationAccess(){
        nodomain.freeyourgadget.gadgetbridge.util.PermissionsUtils.openNotificationAccess(this);
    }
    final androidx.activity.result.ActivityResultLauncher<String[]> grants=registerForActivityResult(
        new androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions(),results->{
            rememberOffset();render();
            if(results.containsValue(false))info("Neka dopuštenja nisu odobrena. Možeš ih promijeniti u Sustavu.");
        });
    void setup(){
        String[] permissions={"android.permission.READ_PHONE_STATE","android.permission.READ_CONTACTS","android.permission.POST_NOTIFICATIONS"};
        String[] labels={"Telefon za stanje poziva","Kontakti za odabir i prijenos","Obavijesti Watchera i test"};
        java.util.ArrayList<String> keys=new java.util.ArrayList<>(),names=new java.util.ArrayList<>();
        for(int i=0;i<permissions.length;i++){
            if(i==2&&Build.VERSION.SDK_INT<33)continue;
            if(checkSelfPermission(permissions[i])!=0){keys.add(permissions[i]);names.add(labels[i]);}
        }
        if(keys.isEmpty()){info("Telefon, kontakti i obavijesti Watchera već su odobreni.");return;}
        boolean[] chosen=new boolean[keys.size()];java.util.Arrays.fill(chosen,true);
        new AlertDialog.Builder(this).setTitle("Odaberi dopuštenja")
            .setMultiChoiceItems(names.toArray(new String[0]),chosen,(d,i,v)->chosen[i]=v)
            .setNegativeButton("Odustani",null).setPositiveButton("Nastavi",(d,w)->{
                java.util.ArrayList<String> selected=new java.util.ArrayList<>();
                for(int i=0;i<chosen.length;i++)if(chosen[i])selected.add(keys.get(i));
                if(!selected.isEmpty())grants.launch(selected.toArray(new String[0]));
            }).show();
    }
    void exceptions(){
        SharedPreferences prefs=Privacy.prefs(this);
        java.util.Map<String,String> apps=new java.util.HashMap<>();
        for(String key:Privacy.sources)apps.put(key,key);
        for(String key:prefs.getAll().keySet())if(key.startsWith("mode:"))apps.put(key.substring(5),key.substring(5));
        for(int i=0;i<Privacy.pkgs.length;i++)if(prefs.getBoolean(Privacy.pkgs[i],false))apps.put(Privacy.pkgs[i],Privacy.names[i]);
        android.content.pm.PackageManager pm=getPackageManager();
        for(android.content.pm.ResolveInfo a:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
            apps.put(a.activityInfo.packageName,a.loadLabel(pm).toString());
        }
        apps.remove(getPackageName());
        java.util.ArrayList<String> ordered=new java.util.ArrayList<>(apps.keySet());
        ordered.sort((a,b)->apps.get(a).compareToIgnoreCase(apps.get(b)));
        LinearLayout panel=group(null,false);panel.setPadding(dp(16),dp(10),dp(16),0);
        EditText search=new EditText(this);search.setHint("Naziv ili paket aplikacije");search.setSingleLine(true);panel.addView(search,-1,-2);
        ListView list=new ListView(this);panel.addView(list,-1,dp(360));
        java.util.ArrayList<String> shown=new java.util.ArrayList<>();
        ArrayAdapter<String> rows=new ArrayAdapter<>(this,android.R.layout.simple_list_item_2,android.R.id.text1,shown){
            @Override public View getView(int pos,View recycled,ViewGroup parent){
                View v=super.getView(pos,recycled,parent);
                String key=shown.get(pos);
                TextView name=v.findViewById(android.R.id.text1),mode=v.findViewById(android.R.id.text2);
                name.setText(apps.get(key));name.setTextColor(WHITE);
                int choice=Modes.resolve(prefs.getInt("default_mode",-1),prefs.getInt("mode:"+key,-1),prefs.getBoolean(key,false),false);
                mode.setText(MODES[choice]+(prefs.contains("mode:"+key)?"   ·   iznimka":""));mode.setTextColor(choice==0?MUTED:LIME);
                return v;
            }
        };
        list.setAdapter(rows);
        Runnable filter=()->{
            String q=search.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
            shown.clear();
            for(String key:ordered)if((apps.get(key)+" "+key).toLowerCase(java.util.Locale.ROOT).contains(q))shown.add(key);
            rows.notifyDataSetChanged();
        };
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){filter.run();}
            public void afterTextChanged(android.text.Editable e){}
        });
        filter.run();
        list.setOnItemClickListener((v,item,pos,id)->{
            String key=shown.get(pos);
            new AlertDialog.Builder(this).setTitle(apps.get(key)+"\n"+key)
                .setSingleChoiceItems(new String[]{"Prema glavnoj postavci","Isključeno","Samo naslov","Puni sadržaj"},prefs.getInt("mode:"+key,-1)+1,(dialog,i)->{
                    dialog.dismiss();
                    Runnable save=()->{
                        if(i==0)prefs.edit().remove("mode:"+key).apply();else prefs.edit().putInt("mode:"+key,i-1).apply();
                        rows.notifyDataSetChanged();
                    };
                    if(i==3)confirmContent(apps.get(key),save);else save.run();
                }).setNeutralButton("Privatnost i prioritet", (dialog,n)->sourceOptions(key)).show();
        });
        new AlertDialog.Builder(this).setTitle("Aplikacije   /   "+ordered.size()).setView(panel)
            .setPositiveButton("Gotovo",null).setOnDismissListener(d->{rememberOffset();render();}).show();
    }
    void messages(LinearLayout body){
        SharedPreferences prefs=Privacy.prefs(this);
        int mode=prefs.getInt("default_mode",-1);
        boolean paused=prefs.getBoolean("paused",false);
        boolean access=getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(new ComponentName(this,NotificationListener.class));
        text(body,"Obavijesti",32,WHITE);
        text(body,paused?"Prosljeđivanje pauzirano":access?"Pristup odobren":"Potreban je pristup obavijestima",15,access&&!paused?LIME:SKY);
        if(!access){
            text(body,"Na popisu pristupa obavijestima odaberi Watcher u osobnom profilu. Time dopuštaš čitanje obavijesti svih aplikacija tog profila. Na sat se šalje samo ono što odabereš.",15,MUTED);
            action(body,"Odobri pristup obavijestima",true,this::notificationAccess);
        }
        
        text(body,mode<0?"Dosadašnji odabir izvora":MODES[mode],23,WHITE);
        action(body,"Sve aplikacije · puni sadržaj",access&&mode!=2,()->confirmContent("Vrijedi za postojeće i buduće aplikacije, osim iznimaka.",()->{
            prefs.edit().putInt("default_mode",2).putBoolean("paused",false).apply();render();
        }));
        action(body,"Samo naslovi",false,()->{prefs.edit().putInt("default_mode",1).apply();render();});
        action(body,"Samo odabrane aplikacije",false,()->{prefs.edit().putInt("default_mode",0).apply();render();exceptions();});
        int count=0;for(String key:prefs.getAll().keySet())if(key.startsWith("mode:"))count++;
        action(body,"Aplikacije i iznimke   /   "+count,false,this::exceptions);
        action(body,paused?"Nastavi prosljeđivanje":"Pauziraj sve obavijesti",false,()->{prefs.edit().putBoolean("paused",!paused).apply();render();});
        Switch screen=new Switch(this);screen.setText("Šalji i dok je zaslon uključen");screen.setTextColor(WHITE);screen.setMinHeight(dp(56));
        screen.setChecked(prefs.getBoolean("awake",true));screen.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean("awake",on).apply());body.addView(screen,-1,-2);
        section(body,"POZIVI I KONTAKTI");
        boolean calls=checkSelfPermission("android.permission.READ_PHONE_STATE")==0;
        boolean contacts=checkSelfPermission("android.permission.READ_CONTACTS")==0;
        text(body,"Telefon   "+(calls?"✓":"—")+"     Kontakti   "+(contacts?"✓":"—"),16,WHITE);
        action(body,"Postavi dopuštenja",false,this::setup);
        GBDevice d=watch();
        if(contacts&&d!=null&&d.getDeviceCoordinator().getContactsSlotCount(d)>0)
            action(body,"Odaberi kontakte za sat",false,()->launch(ConfigureContacts.class,d));
        if(access)action(body,"Upravljaj pristupom",false,this::notificationAccess);
        action(body,"Probna obavijest za 10 sekundi",false,()->{
            if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0){requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},7);return;}
            timer.postDelayed(()->sendBroadcast(new Intent(this,Probe.class)),10000);info("Provjeri sat za 10 sekundi.");
        });
    }
    void go(int target){if(page==target){scroll.smoothScrollTo(0,0);return;}rememberOffset();page=target;transition=true;render();}
    void render(){
        currentDial=null;
        back.setEnabled(page!=0);
        boolean wide=getResources().getConfiguration().screenWidthDp>=600;
        LinearLayout shell=group(null,wide);shell.setBackgroundColor(INK);
        LinearLayout root=group(null,false);
        shell.addView(root,new LinearLayout.LayoutParams(wide?0:-1,wide?-1:0,1));
        shell.setOnApplyWindowInsetsListener((v,in)->{
            android.graphics.Insets a=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            int margin=Math.max(dp(14),(v.getWidth()-dp(wide?870:580))/2);
            v.setPadding(a.left+margin,a.top+dp(8),a.right+margin,a.bottom+dp(5));return in;
        });
        LinearLayout top=group(root,true);
        ImageView logo=new ImageView(this);
        logo.setImageResource(nodomain.freeyourgadget.gadgetbridge.R.drawable.watcher_icon);
        top.addView(logo,dp(43),dp(43));
        TextView word=label("WATCHER",16,WHITE);word.setAutoSizeTextTypeUniformWithConfiguration(10,16,1,android.util.TypedValue.COMPLEX_UNIT_SP);word.setMaxLines(1);word.setTypeface(Typeface.DEFAULT_BOLD);word.setLetterSpacing(.12f);flex(top,word);
        status=label("…",13,SKY);status.setBackground(shape(CARD,20));status.setPadding(dp(12),dp(8),dp(12),dp(8));top.addView(status);
        Glyph settings=new Glyph(3);settings.setContentDescription("Postavke");settings.setPadding(dp(10),dp(10),dp(10),dp(10));top.addView(settings,dp(48),dp(48));tap(settings,()->go(3));
        scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout body=group(null,false);scroll.addView(body);gap(body,12);
        if(page==0){
            text(body,new java.text.SimpleDateFormat("EEEE, d. MMMM",java.util.Locale.forLanguageTag("hr-HR")).format(new java.util.Date()),14,MUTED);
            model=text(body,"Moj sat",23,WHITE);
            charge=text(body,"",14,MUTED);
            Dial hero=new Dial();body.addView(hero,-1,dp(294));tap(hero,()->go(1));
            TextView preview=text(body,"Simulacija   ·   "+dialTitle()+"   ›",14,SKY);
            preview.setGravity(Gravity.CENTER);preview.setMinHeight(dp(48));tap(preview,()->go(1));
            action(body,"Poveži sat",true,this::connectSelected);
            connectButton=(TextView)body.getChildAt(body.getChildCount()-1);
            LinearLayout links=group(body,true);
            for(String title:new String[]{"Uređaji","Dijagnostika","Brojčanici"}){
                TextView link=label(title,14,SKY);link.setGravity(Gravity.CENTER);link.setMinHeight(dp(54));flex(links,link);
                tap(link,()->{if(title.equals("Uređaji"))devices();else if(title.equals("Dijagnostika"))WatcherCore.history(this);else go(1);});
            }
            hero.caption=text(body,"",14,MUTED);hero.caption.setFontFeatureSettings("tnum");
            hero.plot=new PulsePlot();body.addView(hero.plot,-1,dp(108));
            section(body,"IZ STUDIJA");
            LinearLayout picks=group(body,true);
            for(int g:new int[]{0,2,4,5}){
                LinearLayout tile=group(null,false);flex(picks,tile);
                ImageView img=new ImageView(this);
                try(InputStream in=getAssets().open(FACES[g*4]+".jpg")){img.setImageBitmap(BitmapFactory.decodeStream(in));}catch(IOException ignored){}
                tile.addView(img,-1,dp(80));text(tile,TITLES[g*4],12,WHITE).setGravity(Gravity.CENTER);
                tap(tile,()->{chooseArc(g,0);go(1);});
            }
        }else if(page==1){
            collections(body);
            gallery(body);
        }else if(page==5){rules(body);
        }else if(page==4){insights(body);
        }else if(page==2){
            messages(body);
        }else{
            text(body,"Sustav",32,WHITE);ready(body);
            section(body,"VEZA I BATERIJA");
            GBDevice companion=watch();
            boolean tracking=companion!=null&&WatcherCore.active(this,companion.getAddress());
            action(body,tracking?"Android prati sat   ✓":"Uključi praćenje sata",!tracking,()->WatcherCore.setup(this,companion,false));
            action(body,"Dijagnostika veze",false,()->WatcherCore.history(this));
            boolean keep=LinkGuard.enabled();
            action(body,keep?"Automatska obnova veze   ✓":"Uključi automatsku obnovu",!keep,()->{
                GBApplication.getPrefs().getPreferences().edit()
                    .putBoolean(nodomain.freeyourgadget.gadgetbridge.util.GBPrefs.AUTO_CONNECT_BLUETOOTH,!keep).apply();
                LinkGuard.schedule(this);
                if(!keep)LinkGuard.restore(this);
                render();
            });
            boolean free=getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
            action(body,free?"Baterija bez ograničenja  ✓":"Dopusti rad u pozadini",!free,()->{if(free)details();else startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,Uri.parse("package:"+getPackageName())));});
            action(body,"Moji satovi",false,this::devices);
            section(body,"POZIVI I KONTAKTI");
            permission(body,"Stanje poziva","android.permission.READ_PHONE_STATE",8);
            permission(body,"Kontakti","android.permission.READ_CONTACTS",9);
            boolean logAllowed=checkSelfPermission(android.Manifest.permission.READ_CALL_LOG)==0;
            action(body,logAllowed?"Zapisnik poziva  ✓":"Prikaži tko zove",false,()->{
                if(logAllowed){details();return;}
                new AlertDialog.Builder(this).setTitle("Identifikacija pozivatelja")
                    .setMessage("Android za dolazni broj može tražiti pristup zapisniku poziva. Watcher koristi broj samo za traženje imena u kontaktima. Ne učitava povijest poziva.")
                    .setPositiveButton("Zatraži pristup",(dialog,id)->grants.launch(new String[]{android.Manifest.permission.READ_CALL_LOG}))
                    .setNegativeButton("Odustani",null).show();
            });
            action(body,"Dopuštenja u Androidu",false,this::details);
            GBDevice d=watch();
            if(d!=null){
                DeviceCoordinator c=d.getDeviceCoordinator();
                if(c.getContactsSlotCount(d)>0)action(body,"Kontakti na satu",false,()->launch(ConfigureContacts.class,d));
                if(c.getAlarmSlotCount(d)>0)action(body,"Alarmi",false,()->launch(ConfigureAlarms.class,d));
                action(body,"Sve postavke sata",false,()->DeviceSettingsActivity.start(this,d));
            }
            section(body,"WATCHER   /   3.0.2");
            text(body,"Watcher 3.0.2   ·   AGPLv3   ·   Gadgetbridge",13,MUTED);
        }
        text(body,"Your watch. Your rules.",13,MUTED).setGravity(Gravity.CENTER);gap(body,24);
        LinearLayout nav=group(null,!wide);nav.setBackground(shape(CARD,24));
        if(wide){
            LinearLayout.LayoutParams rail=new LinearLayout.LayoutParams(dp(96),-1);
            rail.setMarginEnd(dp(18));shell.addView(nav,0,rail);
        }else shell.addView(nav,-1,-2);
        for(int i:new int[]{0,1,5,4}){
            int target=i;LinearLayout cell=group(null,false);cell.setGravity(Gravity.CENTER);
            cell.setPadding(0,dp(8),0,dp(8));cell.setSelected(page==i);
            LinearLayout.LayoutParams iconBox=new LinearLayout.LayoutParams(dp(24),dp(24));iconBox.gravity=Gravity.CENTER_HORIZONTAL;
            cell.addView(new Glyph(i),iconBox);gap(cell,3);
            TextView caption=label(TABS[i],12,i==page?LIME:MUTED);
            caption.setGravity(Gravity.CENTER);caption.setMaxLines(1);caption.setAutoSizeTextTypeUniformWithConfiguration(9,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            cell.addView(caption,-1,dp(20));
            cell.setContentDescription(TABS[i]);cell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            if(i==page)cell.setBackground(shape(INK==0xffe6eef7?0xffbecfdf:0xff272c24,16));
            if(wide)nav.addView(cell,new LinearLayout.LayoutParams(-1,0,1));else nav.addView(cell,new LinearLayout.LayoutParams(0,dp(64),1));
            tap(cell,()->go(target));
        }
        setContentView(shell);
        shell.post(()->{
            if(!shell.isAttachedToWindow()||isDestroyed())return;
            WindowInsetsController bars=shell.getWindowInsetsController();
            if(bars==null)return;
            int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            bars.setSystemBarsAppearance(INK==0xffe6eef7?mask:0,mask);
        });
        restoreOffset();
        if(transition && android.animation.ValueAnimator.areAnimatorsEnabled()){
            body.setAlpha(.45f);body.setTranslationY(dp(8));body.animate().translationY(0).alpha(1).setDuration(185).start();
        }
        transition=false;timer.removeCallbacks(tick);tick.run();
    }
    void permission(LinearLayout p,String name,String key,int id){
        boolean granted=checkSelfPermission(key)==0;
        action(p,name+(granted?"   ✓":"   +"),false,()->{if(granted)details();else requestPermissions(new String[]{key},id);});
    }
    protected void onCreate(Bundle b){
        super.onCreate(b);theme();
        if(b==null&&!getSharedPreferences("style",0).getBoolean("introduced",false)){
            getSharedPreferences("style",0).edit().putBoolean("introduced",true).apply();
            if(watch()==null)setupGuide();
        }
        getWindow().setDecorFitsSystemWindows(false);
        LinkGuard.schedule(this);
        getOnBackPressedDispatcher().addCallback(this,back);
        if(b!=null){page=b.getInt("page");int[] saved=b.getIntArray("offsets");if(saved!=null)System.arraycopy(saved,0,offsets,0,Math.min(saved.length,offsets.length));}
        arcGroup=getSharedPreferences("studio",0).getInt("collectionV3",0);
        arcItem=getSharedPreferences("studio",0).getInt("dialV3",0);
    }
    protected void onSaveInstanceState(Bundle b){rememberOffset();b.putIntArray("offsets",offsets);b.putInt("page",page);super.onSaveInstanceState(b);}
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==WatcherCore.REQUEST&&result==RESULT_OK)WatcherCore.finishSetup(this);
    }
    protected void onResume(){
        super.onResume();
        WatcherCore.refresh(this);
        try{LinkGuard.restore(this);}catch(RuntimeException e){WatcherCore.log(this,"Obnova nije dostupna");}
        render();
    }
    protected void onPause(){rememberOffset();timer.removeCallbacks(tick);super.onPause();}
    protected void onDestroy(){worker.shutdownNow();timer.removeCallbacksAndMessages(null);super.onDestroy();}
}

