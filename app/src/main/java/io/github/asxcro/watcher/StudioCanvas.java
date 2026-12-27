package io.github.asxcro.watcher;

import android.app.AlertDialog;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.ArrayDeque;
import java.util.ArrayList;
import org.json.*;

/** One autosaved neutral project. Preview fixtures never enter telemetry. */
final class StudioCanvas extends View {
    final Home host;
    final ArrayDeque<String> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    final ArrayList<Layer> layers=new ArrayList<>();
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final String[] types={"Vrijeme","Datum","Puls","Koraci","Baterija"};
    final int[] colors={0xfff3f4f5,0xffd4f65a,0xffff5c62,0xff56c9e9,0xffffb547};
    int active=-1,mode;
    boolean grid=true,model;
    final Twin twin=new Twin();
    float dx,dy;
    String before;
    TextView selection;
    static final class Layer {
        int type,x,y,size,color,angle,font;
        boolean locked;
        Layer(int type){this.type=type;x=y=233;size=type==0?92:40;}
        Layer(JSONArray a)throws JSONException{
            type=a.getInt(0);x=a.getInt(1);y=a.getInt(2);size=a.getInt(3);
            color=a.getInt(4);angle=a.getInt(5);font=a.getInt(6);locked=a.getBoolean(7);
        }
        JSONArray save(){return new JSONArray().put(type).put(x).put(y).put(size).put(color).put(angle).put(font).put(locked);}
    }
    StudioCanvas(Home h){
        super(h);host=h;twin.rotate(24,-12);
        restore(h.getSharedPreferences("project",0).getString("canvas",""));
        if(layers.isEmpty()){layers.add(new Layer(0));active=0;}
    }
    String json(){
        JSONArray data=new JSONArray();
        for(Layer l:layers)data.put(l.save());
        return "{\"version\":1,\"diameter\":466,\"layers\":"+data+"}";
    }
    void restore(String data){
        try{
            JSONArray list=new JSONObject(data).getJSONArray("layers");
            layers.clear();
            for(int i=0;i<list.length();i++)layers.add(new Layer(list.getJSONArray(i)));
            active=layers.size()-1;
        }catch(JSONException bad){layers.clear();active=-1;}
    }
    void update(){
        host.getSharedPreferences("project",0).edit().putString("canvas",json()).apply();
        Layer l=active<0?null:layers.get(active);
        selection.setText(l==null?"Dodaj sloj":types[l.type]+"   "+l.x+", "+l.y+"   ·   "+l.size+" px   ·   "+l.angle+"°"+(l.locked?"   Zaključano":""));
        setContentDescription("Nacrt brojčanika. "+selection.getText());invalidate();
    }
    void record(String old){
        if(!old.equals(json())){undo.push(old);if(undo.size()>60)undo.removeLast();redo.clear();}
        update();
    }
    void travel(ArrayDeque<String> from,ArrayDeque<String> to){
        if(from.isEmpty()){host.info("Nema više promjena.");return;}
        to.push(json());restore(from.pop());update();
    }
    String sample(int type){
        if(mode==2)return "–";
        if(type<2)return new java.text.SimpleDateFormat(type==0?"HH:mm":"dd.MM.",java.util.Locale.getDefault()).format(new java.util.Date());
        return switch(type){case 2->mode==1?"220":"72";case 3->mode==1?"99999":"8432";default->mode==1?"100%":"86%";};
    }
    void style(Layer l){
        p.setTextAlign(Paint.Align.CENTER);p.setTextSize(l.size);
        p.setTypeface(Typeface.create(new String[]{"sans-serif-medium","monospace","serif"}[l.font],Typeface.NORMAL));
    }
    float scale(){return Math.min(getWidth(),getHeight())/480f;}
    void face(Canvas c){
        p.setColor(Color.BLACK);c.drawCircle(233,233,233,p);
        if(grid&&!model){
            p.setColor(0xff303336);p.setStrokeWidth(1);
            for(int i=-200;i<=200;i+=25){
                float half=(float)Math.sqrt(233*233-i*i);
                c.drawLine(233+i,233-half,233+i,233+half,p);c.drawLine(233-half,233+i,233+half,233+i,p);
            }
            p.setStyle(Paint.Style.STROKE);c.drawCircle(233,233,221,p);p.setStyle(Paint.Style.FILL);
        }
        for(Layer l:layers){
            c.save();c.rotate(l.angle,l.x,l.y);style(l);
            String s=sample(l.type);float w=p.measureText(s)/2;
            p.setColor(colors[l.color]);c.drawText(s,l.x,l.y-(p.ascent()+p.descent())/2,p);
            if(!model&&active>=0&&layers.get(active)==l){
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);
                p.setColor(Math.hypot(l.x-233,l.y-233)+Math.hypot(w,l.size*.55)>233?0xffff5c62:0xffa9adb1);
                c.drawRect(l.x-w-4,l.y-l.size*.55f,l.x+w+4,l.y+l.size*.55f,p);p.setStyle(Paint.Style.FILL);
            }
            c.restore();
        }
    }
    protected void onDraw(Canvas c){
        c.translate(getWidth()/2f,getHeight()/2f);
        if(model){float k=Math.min(getWidth(),getHeight())/340f;c.scale(k,k);twin.draw(c,false,-1,()->face(c));}
        else {c.scale(scale(),scale());c.translate(-233,-233);face(c);}
        removeCallbacks(redraw);if(hasWindowFocus())postDelayed(redraw,60000-System.currentTimeMillis()%60000);
    }
    final Runnable redraw=this::invalidate;
    protected void onDetachedFromWindow(){removeCallbacks(redraw);super.onDetachedFromWindow();}
    static int snap(float v){return Math.abs(v-233)<7?233:Math.max(0,Math.min(466,Math.round(v)));}
    public boolean onTouchEvent(MotionEvent e){
        float x=(e.getX()-getWidth()/2f)/scale()+233,y=(e.getY()-getHeight()/2f)/scale()+233;
        int a=e.getActionMasked();
        getParent().requestDisallowInterceptTouchEvent(a!=1&&a!=3);
        if(a==0){
            before=json();dx=x;dy=y;
            if(!model)for(int j=layers.size()-1;j>=0;j--){
                Layer l=layers.get(j);style(l);
                double t=Math.toRadians(l.angle),u=x-l.x,v=y-l.y;
                if(Math.abs(u*Math.cos(t)+v*Math.sin(t))<=p.measureText(sample(l.type))/2+9&&Math.abs(v*Math.cos(t)-u*Math.sin(t))<=l.size*.6+6){
                    active=j;dx=(float)u;dy=(float)v;update();return true;
                }
            }
            if(!model)before=null;
        }else if(a==2&&before!=null){
            if(model){twin.rotate(twin.yaw+(x-dx)*.6f,twin.pitch-(y-dy)*.4f);dx=x;dy=y;}
            else if(active>=0&&!layers.get(active).locked){Layer l=layers.get(active);l.x=snap(x-dx);l.y=snap(y-dy);}
            invalidate();
        }else if((a==1||a==3)&&before!=null){record(before);before=null;}
        return true;
    }
    void controls(LinearLayout panel,String[] names,java.util.function.IntConsumer click){
        LinearLayout row=host.group(panel,true);
        for(int i=0;i<names.length;i++){
            int index=i;
            TextView b=host.label(names[i],14,host.WHITE);b.setGravity(Gravity.CENTER);b.setMinHeight(host.dp(48));
            host.flex(row,b);host.tap(b,()->click.accept(index));
        }
    }
    void open(){
        LinearLayout panel=host.group(null,false);panel.setBackgroundColor(host.INK);
        int pad=host.dp(12);panel.setPadding(pad,pad,pad,pad);
        host.text(panel,"Nacrt   /   466 × 466",20,host.WHITE);
        TextView state=host.text(panel,"Simulacija   ·   ogledni podaci",14,host.MUTED);
        panel.addView(this,-1,host.dp(265));selection=host.text(panel,"",14,host.SKY);update();
        controls(panel,new String[]{"Dodaj","Slojevi","Uredi"},i->{
            if(i==0){
                if(layers.size()>=32){host.info("Najviše 32 sloja.");return;}
                new AlertDialog.Builder(host).setItems(types,(d,t)->{String old=json();layers.add(new Layer(t));active=layers.size()-1;model=false;record(old);}).show();
            }else if(layers.isEmpty())host.info("Prvo dodaj sloj.");
            else if(i==1){
                String[] list=new String[layers.size()];for(int j=0;j<list.length;j++)list[j]=(j+1)+"   "+types[layers.get(j).type];
                new AlertDialog.Builder(host).setItems(list,(d,t)->{active=t;update();}).show();
            }else edit();
        });
        controls(panel,new String[]{"Poništi","Ponovi","Mreža"},i->{if(i==0)travel(undo,redo);else if(i==1)travel(redo,undo);else{model=false;grid=!grid;invalidate();}});
        controls(panel,new String[]{"Vrijednosti","2D / 3D","Izvezi JSON"},i->{
            if(i==0){mode=(mode+1)%3;state.setText("Simulacija   ·   "+new String[]{"ogledni podaci","maksimum","bez podataka"}[mode]);}
            if(i==1)model=!model;
            if(i==2)host.saveDraft.launch("Watcher.json");
            invalidate();
        });
        host.text(panel,"Automatsko spremanje na telefonu. Nacrt se ne prenosi na sat.",13,host.MUTED);
        ScrollView scroll=new ScrollView(host);scroll.addView(panel);
        new AlertDialog.Builder(host).setView(scroll).setNegativeButton("Zatvori",null).show();
    }
    void edit(){
        Layer l=layers.get(active);
        new AlertDialog.Builder(host).setItems(new String[]{l.locked?"Otključaj":"Zaključaj","Boja","Font","Povećaj","Smanji","Zakreni 15°","Centriraj","Na vrh","Dupliciraj","Ukloni"},(d,t)->{
            if(l.locked&&t!=0){host.info("Sloj je zaključan.");return;}
            String old=json();
            switch(t){
                case 0->l.locked=!l.locked;
                case 1->l.color=(l.color+1)%colors.length;
                case 2->l.font=(l.font+1)%3;
                case 3->l.size=Math.min(150,l.size+6);
                case 4->l.size=Math.max(14,l.size-6);
                case 5->l.angle=(l.angle+15)%360;
                case 6->l.x=l.y=233;
                case 7->{layers.remove(active);layers.add(l);active=layers.size()-1;}
                case 8->{if(layers.size()>=32){host.info("Najviše 32 sloja.");return;}
                    try{Layer copy=new Layer(l.save());copy.y=snap(copy.y+32);layers.add(copy);active=layers.size()-1;}catch(JSONException e){host.info("Kopiranje nije uspjelo.");}}
                case 9->{layers.remove(active);active=layers.size()-1;}
            }
            record(old);
        }).show();
    }
}
