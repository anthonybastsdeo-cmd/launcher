package com.aurora.launcher;

import android.content.Context;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.IntConsumer;

/** A fixed touch rail whose glass selection moves continuously with the finger.
 * Releasing outside restores the committed selection. Text buttons also work
 * with keyboard and accessibility activation. */
final class GlassSegments extends FrameLayout {
    private final View indicator;
    private final LinearLayout row;
    private final TextView[] labels;
    /** Mola do indicador: ao soltar, continua com a velocidade do dedo e pode ser redirecionada sem salto. */
    private final SpringRunner glide=new SpringRunner(new SpringRunner.Listener(){
        @Override public void onFrame(float x){indicator.setTranslationX(x*glideUnit);}
        @Override public void onEnd(){}
    });
    private float glideUnit=1f,fingerVelocity;
    private long fingerTime;
    private final IntConsumer callback;
    private final int slop;
    private final float density;
    private int selected,pointer=-1;
    private float originX,originY;
    private boolean dragging;

    GlassSegments(Context context,String[] values,int selection,IntConsumer callback){
        super(context);
        this.callback=callback;
        density=getResources().getDisplayMetrics().density;
        slop=ViewConfiguration.get(context).getScaledTouchSlop();
        labels=new TextView[values.length];
        setBackground(Glass.surface(context,24,0xff263b51,74));
        indicator=new View(context);
        indicator.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        indicator.setBackground(new TileSurface(context,19,0xff85cbe1,80));
        addView(indicator,new FrameLayout.LayoutParams(0,0,Gravity.TOP|Gravity.LEFT));
        row=new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        addView(row,new FrameLayout.LayoutParams(-1,-1));
        for(int i=0;i<values.length;i++){
            final int index=i;
            TextView label=new TextView(context);
            label.setGravity(Gravity.CENTER);label.setTextSize(13);
            label.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            label.setText(values[i]);label.setSingleLine(true);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            label.setFocusable(true);
            label.setOnClickListener(v->commit(index));
            labels[i]=label;
            row.addView(label,new LinearLayout.LayoutParams(0,-1,1));
        }
        setSelection(selection,false);
    }

    @Override protected void onSizeChanged(int width,int height,int oldWidth,int oldHeight){
        super.onSizeChanged(width,height,oldWidth,oldHeight);
        FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)indicator.getLayoutParams();
        lp.width=Math.max(0,Math.round(width/(float)labels.length)-dp(8));lp.height=Math.max(0,height-dp(8));
        lp.topMargin=dp(4);lp.leftMargin=dp(4);
        indicator.setLayoutParams(lp);
        moveIndicator(selected,false);
    }
    void setSelection(int selection,boolean animate){
        selected=Math.max(0,Math.min(labels.length-1,selection));
        for(int i=0;i<labels.length;i++){
            labels[i].setSelected(i==selected);labels[i].setTextColor(i==selected?0xffe9f9ff:AuraPalette.MUTED);
        }
        moveIndicator(selected,animate);
    }
    private void commit(int index){
        int previous=selected;
        setSelection(index,true);
        if(previous!=selected){
            if(getContext().getSharedPreferences("aurora",0).getBoolean("gridHaptics",true))
                performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            callback.accept(selected);
        }
    }
    private void moveIndicator(float position,boolean animate){
        float target=position*getWidth()/Math.max(1,labels.length);
        indicator.animate().cancel();
        if(animate&&!PanelMotion.reduced(getContext())&&android.animation.ValueAnimator.areAnimatorsEnabled()){
            glideUnit=Math.max(1f,getWidth()/(float)Math.max(1,labels.length));
            SpringTrack track=glide.track;
            if(!glide.running()){
                // Parte da posição real e da velocidade do dedo (se o último movimento é recente).
                boolean fresh=SystemClock.uptimeMillis()-fingerTime<80;
                track.set(indicator.getTranslationX()/glideUnit,fresh?SpringTrack.clamp(fingerVelocity,-6000f,6000f)/glideUnit:0f);
            }
            Spring spring=MotionProfile.spring(getContext());
            track.fromResponse(spring.decay(),spring.turns(),MotionProfile.duration(getContext(),260)/1000f);
            track.stopAtTarget=false;
            glide.maxSeconds(.9f);
            glide.start(target/glideUnit);
            fingerTime=0;
        }else{
            glide.stop();
            long now=SystemClock.uptimeMillis();
            if(fingerTime!=0&&now>fingerTime){
                float instant=(target-indicator.getTranslationX())/(now-fingerTime)*1000f;
                fingerVelocity=fingerVelocity*.5f+instant*.5f;
            }else fingerVelocity=0f;
            fingerTime=now;
            indicator.setTranslationX(target);
        }
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        switch(event.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                if(!isEnabled())return super.dispatchTouchEvent(event);
                pointer=event.getPointerId(0);originX=event.getX();originY=event.getY();dragging=false;
                moveIndicator(OpticsMath.clamp(originX*labels.length/Math.max(1,getWidth())-.5f,0,labels.length-1),false);
                return true;
            case MotionEvent.ACTION_MOVE:{
                int index=event.findPointerIndex(pointer);
                if(index<0)return true;
                float x=event.getX(index),y=event.getY(index);
                if(Math.abs(x-originX)>slop&&Math.abs(x-originX)>Math.abs(y-originY)){
                    dragging=true;getParent().requestDisallowInterceptTouchEvent(true);
                }
                if(dragging)moveIndicator(OpticsMath.clamp(x*labels.length/Math.max(1,getWidth())-.5f,0,labels.length-1),false);
                return true;
            }
            case MotionEvent.ACTION_UP:{
                float x=event.getX(),y=event.getY();
                boolean accepted=pointer>=0&&x>=0&&x<getWidth()&&y>=0&&y<=getHeight()
                        &&(dragging||Math.abs(y-originY)<=slop);
                pointer=-1;dragging=false;getParent().requestDisallowInterceptTouchEvent(false);
                if(accepted)commit(Math.min(labels.length-1,(int)(x*labels.length/Math.max(1,getWidth()))));
                else setSelection(selected,true);
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_POINTER_UP:
                pointer=-1;dragging=false;getParent().requestDisallowInterceptTouchEvent(false);
                setSelection(selected,true);return true;
            default:return true;
        }
    }
    @Override protected void onDetachedFromWindow(){glide.stop();indicator.animate().cancel();super.onDetachedFromWindow();}
    private int dp(float d){return Math.round(d*density);}
}
