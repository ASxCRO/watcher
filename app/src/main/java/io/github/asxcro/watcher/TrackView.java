package io.github.asxcro.watcher;

import android.app.AlertDialog;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.os.SystemClock;
import java.util.Locale;

/** Local track projection, no basemap. One sample cursor for both views. */
final class TrackView extends View {
    final Home host;
    final Route route;
    final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path track=new Path(),profile=new Path();
    final TextView label,play;
    final SeekBar slider;
    final int last;
    final int[] rates={1,2,5,10};
    int pos,rate;
    long clock,elapsed;
    boolean playing,heart;
    double left,right,bottom,top,scale,min,max;
    float ox,oy;
    static String fmt(String f,Object... values){return String.format(Locale.getDefault(),f,values);}
    TrackView(Home h,Route r,TextView detail,TextView button,SeekBar seek){
        super(h);host=h;route=r;label=detail;play=button;slider=seek;
        last=r.points.size()-1;heart=r.hasPulse;
        for(Route.Point p:r.points){
            left=Math.min(left,p.x);right=Math.max(right,p.x);
            bottom=Math.min(bottom,p.y);top=Math.max(top,p.y);
        }
        seek.setMax(last);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int i,boolean user){if(user){stop();select(i);}}
            public void onStartTrackingTouch(SeekBar s){stop();}
            public void onStopTrackingTouch(SeekBar s){}
        });
        select(0);
    }
    Route.Point point(int i){return route.points.get(i);}
    long duration(){return point(last).time-point(0).time;}
    float x(int i){return ox+(float)(point(i).x*scale);}
    float y(int i){return oy-(float)(point(i).y*scale);}
    float chartX(int i){
        double ratio=route.timed?(point(i).time-point(0).time)/(double)duration():i/(double)last;
        return 12+(float)(ratio*(getWidth()-24));
    }
    double value(Route.Point p){return heart?(p.pulse>0?p.pulse:Double.NaN):p.alt;}
    void build(){
        track.rewind();profile.rewind();
        scale=Math.min((getWidth()-48)/Math.max(1,right-left),(getHeight()*.65-48)/Math.max(1,top-bottom));
        ox=(float)((getWidth()-(right+left)*scale)/2);
        oy=(float)((getHeight()*.65+(top+bottom)*scale)/2);
        min=Double.POSITIVE_INFINITY;max=-min;
        for(Route.Point p:route.points)if(Double.isFinite(value(p))){
            min=Math.min(min,value(p));max=Math.max(max,value(p));
        }
        boolean gap=true;
        for(int i=0;i<=last;i++){
            Route.Point p=point(i);
            if(p.split)track.moveTo(x(i),y(i));else track.lineTo(x(i),y(i));
            double v=value(p);
            if(!Double.isFinite(v)){gap=true;continue;}
            float py=(float)(getHeight()*(.96-.21*(v-min)/Math.max(1,max-min)));
            if(gap||p.split)profile.moveTo(chartX(i),py);else profile.lineTo(chartX(i),py);
            gap=false;
        }
        invalidate();
    }
    protected void onSizeChanged(int w,int h,int oldW,int oldH){build();}
    protected void onDraw(Canvas c){
        ink.setStrokeCap(Paint.Cap.ROUND);ink.setStrokeJoin(Paint.Join.ROUND);
        ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(host.dp(2));ink.setColor(host.LIME);
        c.drawPath(track,ink);
        c.drawCircle(x(0),y(0),host.dp(5),ink);
        ink.setColor(host.WHITE);c.drawRect(x(last)-9,y(last)-9,x(last)+9,y(last)+9,ink);
        if(Double.isFinite(min)){
            ink.setColor(heart?(host.INK==0xffe6eef7?0xffaf2333:0xffff5c62):host.SKY);
            c.drawPath(profile,ink);
            ink.setColor(host.MUTED);ink.setStrokeWidth(2);
            c.drawLine(chartX(pos),getHeight()*.7f,chartX(pos),getHeight(),ink);
        }
        ink.setStyle(Paint.Style.FILL);ink.setColor(host.INK);c.drawCircle(x(pos),y(pos),host.dp(8),ink);
        ink.setColor(host.WHITE);c.drawCircle(x(pos),y(pos),host.dp(5),ink);
    }
    void select(int i){
        pos=i;slider.setProgress(i);
        Route.Point p=point(i);
        long seconds=(p.time-point(0).time)/1000;
        String t=route.timed?fmt("%d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60):fmt("%d / %d",i+1,last+1);
        if(Double.isFinite(p.speed))t+=fmt("    %.1f km/h",p.speed);
        if(p.pulse>0)t+=fmt("    %d /min",p.pulse);
        if(Double.isFinite(p.alt))t+=fmt("    %.0f m",p.alt);
        label.setText(t);setContentDescription("Položaj na ruti   "+t);invalidate();
    }
    public boolean onTouchEvent(MotionEvent e){
        if(e.getY()<getHeight()*.64f&&e.getActionMasked()==MotionEvent.ACTION_DOWN)return false;
        int a=e.getActionMasked();
        getParent().requestDisallowInterceptTouchEvent(a!=MotionEvent.ACTION_UP&&a!=MotionEvent.ACTION_CANCEL);
        stop();
        float t=Math.max(0,Math.min(1,(e.getX()-12)/(getWidth()-24)));
        select(route.timed?route.at(point(0).time+(long)(duration()*(double)t)):Math.round(t*last));
        return true;
    }
    final Runnable tick=new Runnable(){
        public void run(){
            if(!playing||!isShown()){stop();return;}
            long now=SystemClock.elapsedRealtime();
            elapsed+=rates[rate]*(now-clock);clock=now;
            int next=route.at(point(0).time+elapsed);
            if(next!=pos)select(next);
            if(pos==last)stop();else postDelayed(this,80);
        }
    };
    void stop(){playing=false;removeCallbacks(tick);play.setText("Pokreni");}
    void toggle(){
        if(playing){stop();return;}
        if(pos==last)select(0);
        elapsed=point(pos).time-point(0).time;clock=SystemClock.elapsedRealtime();
        playing=true;play.setText("Pauza");tick.run();
    }
    protected void onDetachedFromWindow(){stop();super.onDetachedFromWindow();}
    public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(!focus&&play!=null)stop();}
    static void open(Home h,Route r){
        LinearLayout panel=h.group(null,false);panel.setBackgroundColor(h.INK);
        int pad=h.dp(16);panel.setPadding(pad,pad,pad,pad);
        String summary=fmt("%.2f km",r.distance/1000);
        if(r.hasSlope)summary+=fmt("    +%.0f m    −%.0f m",r.up,r.down);
        h.text(panel,summary,21,h.WHITE);
        h.text(panel,"GPS trag   ·   sjever gore   ·   bez podloge",13,h.MUTED);
        TextView detail=h.label("",14,h.WHITE),button=h.label("Pokreni",16,h.LIME);
        SeekBar seek=new SeekBar(h);seek.setContentDescription("Položaj na ruti");
        TrackView view=new TrackView(h,r,detail,button,seek);
        panel.addView(view,-1,h.dp(300));panel.addView(detail,-1,-2);panel.addView(seek,-1,h.dp(48));
        LinearLayout row=h.group(panel,true);
        if(r.timed){
            h.flex(row,button);button.setMinHeight(h.dp(48));button.setGravity(Gravity.CENTER);h.tap(button,view::toggle);
            TextView speed=h.label("1×",16,h.WHITE);speed.setGravity(Gravity.CENTER);speed.setMinHeight(h.dp(48));
            h.flex(row,speed);h.tap(speed,()->{view.rate=(view.rate+1)%4;speed.setText(view.rates[view.rate]+"×");});
        }else h.text(panel,"Zapis nema potpun vremenski slijed. Povuci klizač za pregled.",14,h.MUTED);
        if(r.hasPulse||r.hasAlt){
            TextView mode=h.label(r.hasPulse?"Puls":"Visina",15,h.WHITE);mode.setGravity(Gravity.CENTER);mode.setMinHeight(h.dp(48));h.flex(row,mode);
            if(r.hasPulse&&r.hasAlt)h.tap(mode,()->{view.heart=!view.heart;mode.setText(view.heart?"Puls":"Visina");view.build();});
        }
        if(r.discarded>0)h.text(panel,"Preskočene točke bez valjanih koordinata   "+r.discarded,13,h.MUTED);
        ScrollView scroll=new ScrollView(h);scroll.addView(panel);
        new AlertDialog.Builder(h).setView(scroll).setNegativeButton("Zatvori",null).show();
    }
}
