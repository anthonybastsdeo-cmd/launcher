package com.aurora.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;
import java.util.Random;

/** A bounded cosmetic rain effect, separate from the weather forecast. */
final class AtmosphereView extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random=new Random(0xA0A);
    private final float[] x=new float[45],y=new float[45],speed=new float[45];
    private int count;
    private boolean active;
    private long last;
    AtmosphereView(Context context){
        super(context);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        paint.setColor(0x507dc7ed);
        paint.setStrokeWidth(Math.max(1,getResources().getDisplayMetrics().density*.65f));
        for(int i=0;i<x.length;i++){x[i]=random.nextFloat();y[i]=random.nextFloat();speed[i]=.24f+random.nextFloat()*.48f;}
        setVisibility(GONE);
    }
    void update(boolean active,int count){
        this.count=Math.max(5,Math.min(x.length,count));
        if(this.active==active)return;
        this.active=active;last=0;
        setVisibility(active?VISIBLE:GONE);
        if(active)invalidate();
    }
    @Override protected void onDraw(Canvas canvas){
        if(!active)return;
        long now=SystemClock.uptimeMillis();
        float dt=last==0?0:Math.min(.08f,(now-last)/1000f);last=now;
        float w=getWidth(),h=getHeight();
        for(int i=0;i<count;i++){
            y[i]+=speed[i]*dt;x[i]-=.065f*dt;
            if(y[i]>1.04f){y[i]=-.04f;x[i]=random.nextFloat();}
            if(x[i]<-.04f)x[i]=1.04f;
            canvas.drawLine(x[i]*w,y[i]*h,(x[i]-.012f)*w,(y[i]+.028f)*h,paint);
        }
        if(isShown()&&hasWindowFocus())postInvalidateDelayed(33);
    }
}
