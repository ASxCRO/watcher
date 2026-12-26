package io.github.asxcro.watcher;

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
import nodomain.freeyourgadget.gadgetbridge.activities.ControlCenterv2;
import nodomain.freeyourgadget.gadgetbridge.activities.install.FileInstallerActivity;
import nodomain.freeyourgadget.gadgetbridge.externalevents.NotificationListener;

public class Home extends androidx.activity.ComponentActivity {
    final int[] offsets=new int[4];
    boolean transition;
    final androidx.activity.OnBackPressedCallback back=new androidx.activity.OnBackPressedCallback(false){
        @Override public void handleOnBackPressed(){ go(0); }
    };
    void rememberOffset(){if(scroll!=null)offsets[page]=scroll.getScrollY();}
    void restoreOffset(){
        ScrollView current=scroll;int position=offsets[page];
        current.post(()->current.scrollTo(0,position));
    }
    static final int INK=0xff0a0c11, CARD=0xff191c24, LIME=0xffd0fc55, SKY=0xffb5adff,
            WHITE=0xfff5f6fb, MUTED=0xffafb4c3;
    static final String[] FACES={"TitaniumMinimal","DigitalPro","SportGT","TacticalOLED"};
    static final String[] LABELS={"Titanium Minimal","Digital Pro","Sport GT","Tactical OLED"};
    static final String[] TABS={"Sat","Studio","Poruke","Sustav"};
    final Bitmap[] covers=new Bitmap[4];
    int page,faceIndex;
    TextView status,model,charge;
    ScrollView scroll;
    final Handler timer=new Handler(Looper.getMainLooper());
    final Runnable tick=new Runnable(){
        public void run(){
            GBDevice device=null;
            for(GBDevice d:GBApplication.app().getDeviceManager().getDevices()){
                if(d.isInitialized()){device=d;break;}
            }
            boolean online=device!=null;
            status.setText(online?"●  Povezano":"○  Bez veze");
            status.setTextColor(online?LIME:SKY);
            if(page==0){
                model.setText(online?device.getAliasOrName():"Moj sat");
                int level=online?device.getBatteryLevel(0):-1;
                charge.setText(!online?"Poveži sat za prikaz baterije":level<0||level>100?"Čekam podatke o bateriji":"Baterija sata   /   "+level+" %");
            }
            timer.postDelayed(this,3000);
        }
    };
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    GradientDrawable shape(int color,int radius){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;
    }
    void tap(View view,Runnable task){
        view.setForeground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x33aaaaaa),null,shape(WHITE,20)));
        view.setOnClickListener(v->{try{task.run();}catch(RuntimeException e){info("Radnja nije dostupna. Provjeri dopuštenja.");}});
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
    Bitmap cover(int index){
        if(covers[index]!=null)return covers[index];
        try(ZipInputStream zip=new ZipInputStream(getAssets().open(FACES[index]+".hwt"))){
            for(ZipEntry e;(e=zip.getNextEntry())!=null;)if(e.getName().equals("preview/cover.jpg")){
                covers[index]=BitmapFactory.decodeStream(zip);break;
            }
        }catch(IOException ignored){}
        return covers[index];
    }
    class Dial extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        final Bitmap image;
        Dial(int index){super(Home.this);image=cover(index);setContentDescription("Pregled: "+LABELS[index]);}
        void disc(Canvas c,int r,int color){paint.setColor(color);c.drawCircle(0,0,r,paint);}
        protected void onDraw(Canvas c){
            float scale=Math.min(getWidth()/320f,getHeight()/266f);
            c.translate(getWidth()/2f,getHeight()/2f);c.scale(scale,scale);
            paint.setShader(new RadialGradient(0,0,158,new int[]{0xff514987,0xff292745,INK},null,Shader.TileMode.CLAMP));
            c.drawCircle(0,0,158,paint);paint.setShader(null);
            for(int i=0;i<120;i++){
                paint.setColor(i%10==0?LIME:0xff63637a);
                c.drawCircle(0,-128,i%10==0?1.8f:.8f,paint);c.rotate(3);
            }
            paint.setColor(0xff818491);
            c.drawRoundRect(103,-52,116,-32,4,4,paint);
            c.drawRoundRect(103,32,113,51,3,3,paint);
            paint.setShader(new SweepGradient(0,0,new int[]{0xff515560,0xffe6e8ed,0xff676b74,0xff252630,0xffbfc2c9,0xfff6f7fb,0xff515560},null));
            c.drawCircle(0,0,114,paint);paint.setShader(null);
            disc(c,108,0xff15161a);
            for(int i=0;i<60;i++){
                paint.setColor(i%5==0?WHITE:0xff70707c);
                c.drawLine(0,-106,0,i%5==0?-100:-104,paint);c.rotate(6);
            }
            disc(c,98,Color.BLACK);
            if(image!=null){
                c.save();Path circle=new Path();circle.addCircle(0,0,97,Path.Direction.CW);c.clipPath(circle);
                c.drawBitmap(image,null,new RectF(-97,-97,97,97),paint);c.restore();
            }else{
                paint.setColor(WHITE);paint.setTextSize(15);paint.setTextAlign(Paint.Align.CENTER);c.drawText("Bez pregleda",0,4,paint);
            }
        }
    }
    class Glyph extends View {
        final int type;
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Glyph(int i){super(Home.this);type=i;p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.8f);
            p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setColor(i==page?LIME:MUTED);}
        protected void onDraw(Canvas c){
            c.scale(getWidth()/24f,getHeight()/24f);
            if(type==0){c.drawCircle(12,12,7,p);c.drawLine(9,2,15,2,p);c.drawLine(9,22,15,22,p);c.drawLine(12,12,15,9,p);}
            if(type==1)for(int x:new int[]{3,14})for(int y:new int[]{3,14})c.drawRoundRect(x,y,x+7,y+7,2,2,p);
            if(type==2){c.drawRoundRect(3,4,21,18,6,6,p);c.drawLine(9,18,6,21,p);c.drawLine(8,11,16,11,p);}
            if(type==3)for(int y:new int[]{7,17}){int x=y==7?8:16;c.drawLine(3,y,x-3,y,p);c.drawCircle(x,y,3,p);c.drawLine(x+3,y,21,y,p);}
        }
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

    void go(int target){if(page==target){scroll.smoothScrollTo(0,0);return;}rememberOffset();page=target;transition=true;render();}
    void render(){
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
        scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout body=group(null,false);scroll.addView(body);gap(body,12);
        if(page==0){
            model=text(body,"Moj sat",32,WHITE);
            charge=text(body,"",14,MUTED);
            Dial hero=new Dial(faceIndex);body.addView(hero,-1,dp(247));tap(hero,()->go(1));
            TextView preview=text(body,"Pregled   /   "+LABELS[faceIndex]+"   ›",14,SKY);
            preview.setGravity(Gravity.CENTER);preview.setMinHeight(dp(48));tap(preview,()->go(1));
            action(body,"Uređaji i povezivanje   ↗",true,this::open);
            action(body,"Ponovi povezivanje",false,()->{
                sendBroadcast(new Intent("io.github.asxcro.watcher.RECONNECT").setPackage(getPackageName()));
                info("Zatražena je obnova veza na čekanju.");
            });
            section(body,"BRZI PRISTUP");
            action(body,"Studio brojčanika   /   04",false,()->go(1));
            action(body,"Obavijesti i aplikacije",false,()->go(2));
            action(body,"Pozivi, kontakti i baterija",false,()->go(3));
        }else if(page==1){
            section(body,"STUDIO     /     0"+(faceIndex+1)+"   OD   04");
            text(body,LABELS[faceIndex],30,WHITE);
            body.addView(new Dial(faceIndex),-1,dp(226));
            LinearLayout strip=group(body,true);
            for(int i=0;i<4;i++){
                final int choice=i;ImageView item=new ImageView(this);
                item.setContentDescription(LABELS[i]);item.setSelected(i==faceIndex);
                item.setImageBitmap(cover(i));item.setScaleType(ImageView.ScaleType.FIT_CENTER);
                GradientDrawable bg=shape(CARD,16);if(i==faceIndex)bg.setStroke(dp(2),LIME);
                item.setBackground(bg);item.setPadding(dp(7),dp(7),dp(7),dp(7));
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(72),1);
                lp.setMargins(dp(3),dp(4),dp(3),dp(4));strip.addView(item,lp);
                tap(item,()->{rememberOffset();transition=true;faceIndex=choice;getSharedPreferences("studio",0).edit().putInt("preview",choice).apply();render();});
            }
            action(body,"Prenesi na sat   ↗",true,()->install(FACES[faceIndex]));
            text(body,"466 × 466   /   HWT   /   GT 3 PRO",13,SKY);
            text(body,"Odabir mijenja samo pregled. Za instalaciju poveži sat i potvrdi prijenos u sljedećem koraku.",15,MUTED);
        }else if(page==2){
            text(body,"Obavijesti",32,WHITE);
            ComponentName listener=new ComponentName(this,NotificationListener.class);
            boolean access=getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(listener);
            text(body,"Android može dostaviti pune obavijesti svih aplikacija, uključujući banke. Watcher na sat šalje samo naslove odabranih izvora. Naslov može sadržavati privatne podatke.",15,MUTED);
            action(body,access?"Pristup odobren   /   Upravljaj":"Odobri pristup obavijestima",!access,()->startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
            action(body,"Probna obavijest za 10 sekundi",false,()->{
                if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0){requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},7);return;}
                timer.postDelayed(()->sendBroadcast(new Intent(this,Probe.class)),10000);info("Zaključaj zaslon za provjeru.");
            });
            section(body,"IZVORI   /   SAMO NASLOVI");
            text(body,"SMS i RCS koriste Google poruke. Filtriraju se naslovi s četiri uzastopne znamenke.",14,MUTED);
            for(int i=0;i<Privacy.pkgs.length;i++){
                String key=Privacy.pkgs[i];
                Switch sw=new Switch(this);sw.setText(Privacy.names[i]);sw.setTextSize(15);sw.setTextColor(WHITE);
                sw.setBackground(shape(CARD,15));sw.setMinHeight(dp(54));sw.setPadding(dp(15),dp(8),dp(15),dp(8));
                sw.setChecked(Privacy.prefs(this).getBoolean(key,false));
                sw.setThumbTintList(new android.content.res.ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{LIME,MUTED}));
                sw.setTrackTintList(android.content.res.ColorStateList.valueOf(0xff505665));
                sw.setOnCheckedChangeListener((v,on)->Privacy.prefs(this).edit().putBoolean(key,on).apply());
                gap(body,5);body.addView(sw,-1,-2);
            }
        }else{
            text(body,"Sustav",32,WHITE);
            section(body,"VEZA I BATERIJA");
            boolean free=getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
            action(body,free?"Baterija bez ograničenja  ✓":"Dopusti rad u pozadini",!free,()->{if(free)details();else startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,Uri.parse("package:"+getPackageName())));});
            action(body,"Postavke uređaja   ↗",false,this::open);
            section(body,"POZIVI I KONTAKTI");
            text(body,"Stanje poziva omogućuje signal bez čitanja zapisnika. Za prijenos odabranih kontakata dopusti čitanje imenika pa otvori Kontakte u postavkama sata.",15,MUTED);
            permission(body,"Stanje poziva","android.permission.READ_PHONE_STATE",8);
            permission(body,"Čitanje imenika","android.permission.READ_CONTACTS",9);
            action(body,"Dopuštenja u Androidu",false,this::details);
            section(body,"WATCHER   /   1.0.2");
            text(body,"AGPLv3   ·   Gadgetbridge 2026.11.1",13,MUTED);
        }
        gap(body,24);
        LinearLayout nav=group(null,!wide);nav.setBackground(shape(CARD,24));
        if(wide){
            LinearLayout.LayoutParams rail=new LinearLayout.LayoutParams(dp(96),-1);
            rail.setMarginEnd(dp(18));shell.addView(nav,0,rail);
        }else shell.addView(nav,-1,-2);
        for(int i=0;i<TABS.length;i++){
            int target=i;LinearLayout cell=group(null,false);cell.setGravity(Gravity.CENTER);
            cell.setPadding(0,dp(10),0,dp(9));cell.setSelected(page==i);
            cell.addView(new Glyph(i),dp(24),dp(24));gap(cell,4);
            cell.addView(label(TABS[i],12,i==page?LIME:MUTED));
            cell.setContentDescription(TABS[i]);cell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            if(i==page)cell.setBackground(shape(0xff30372a,22));
            if(wide)nav.addView(cell,new LinearLayout.LayoutParams(-1,0,1));else flex(nav,cell);
            tap(cell,()->go(target));
        }
        setContentView(shell);restoreOffset();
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
        super.onCreate(b);
        getOnBackPressedDispatcher().addCallback(this,back);
        if(b!=null){page=b.getInt("page");int[] saved=b.getIntArray("offsets");if(saved!=null)System.arraycopy(saved,0,offsets,0,4);}
        faceIndex=getSharedPreferences("studio",0).getInt("preview",0);
    }
    protected void onSaveInstanceState(Bundle b){rememberOffset();b.putIntArray("offsets",offsets);b.putInt("page",page);super.onSaveInstanceState(b);}
    protected void onResume(){super.onResume();render();}
    protected void onPause(){rememberOffset();timer.removeCallbacks(tick);super.onPause();}
    protected void onDestroy(){timer.removeCallbacksAndMessages(null);super.onDestroy();}
}
