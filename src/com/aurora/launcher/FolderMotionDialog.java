package com.aurora.launcher;

import android.view.Choreographer;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;

/** Folder geometry and 350/300ms motion adapted from OpenLiquidLauncher v1.16.0 (Apache-2.0). */
final class FolderMotionDialog extends Dialog {
    private final Activity activity;
    private final FrameLayout overlay;
    private final View panel;
    private final Rect origin=new Rect();
    private final boolean animate,grow;
    private final int[] position=new int[2];
    private final PortalPhysics physics=new PortalPhysics();
    private final Choreographer.FrameCallback frame=this::nextFrame;
    private boolean animating;
    private float target;
    private long firstFrame,lastFrame;
    private Runnable completion;
    private float progress;
    private float fromX,fromY,scaleX=.94f,scaleY=.94f;
    private boolean ready,finished,closing;

    FolderMotionDialog(Activity activity,View anchor,View panel){
        super(activity);
        this.activity=activity;this.panel=panel;
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        if(anchor!=null)AppLaunchPortal.screenBounds(anchor,origin);
        android.content.SharedPreferences prefs=activity.getSharedPreferences("aurora",0);
        animate=ValueAnimator.areAnimatorsEnabled()&&!prefs.getBoolean("reduceMotion",false);
        grow=animate&&!origin.isEmpty();
        overlay=new FrameLayout(activity);
        overlay.setClipChildren(false);
        overlay.setOnClickListener(v->dismiss());
        panel.setClickable(true);
        int width=Math.min(dp(380),Math.max(dp(140),activity.getResources().getDisplayMetrics().widthPixels-dp(32)));
        overlay.addView(panel,new FrameLayout.LayoutParams(width,-2,Gravity.CENTER));
        panel.setAlpha(0);
        setContentView(overlay);
        setCancelable(true);
        setCanceledOnTouchOutside(false);
    }

    @Override public boolean dispatchTouchEvent(android.view.MotionEvent event) {
        GlassMotion.touch(getWindow().getDecorView(), event);
        return super.dispatchTouchEvent(event);
    }

    void showMotion(){
        if(activity instanceof MainActivity)((MainActivity)activity).prepareFolder();
        Window window=getWindow();
        if(window!=null){
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setWindowAnimations(0);
        }
        show();
        if(window!=null)window.setLayout(-1,-1);
        overlay.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener(){
            @Override public boolean onPreDraw(){
                overlay.getViewTreeObserver().removeOnPreDrawListener(this);
                if(finished||closing)return true;
                panel.getLocationOnScreen(position);
                if(grow&&panel.getWidth()>0&&panel.getHeight()>0){
                    fromX=origin.exactCenterX()-(position[0]+panel.getWidth()*.5f);
                    fromY=origin.exactCenterY()-(position[1]+panel.getHeight()*.5f);
                    scaleX=PortalPhysics.clamp(origin.width()/(float)panel.getWidth(),.05f,1);
                    scaleY=PortalPhysics.clamp(origin.height()/(float)panel.getHeight(),.05f,1);
                }
                panel.setPivotX(panel.getWidth()*.5f);panel.setPivotY(panel.getHeight()*.5f);
                ready=true;physics.progress=0;physics.velocity=0;draw(0);move(1,null);
                return true;
            }
        });
    }

    private void draw(float p){
        p=PortalPhysics.clamp(p,0,1);progress=p;
        overlay.setBackgroundColor(Color.argb(Math.round(86*p),0,0,0));
        panel.setScaleX(PortalPhysics.mix(scaleX,1,p));panel.setScaleY(PortalPhysics.mix(scaleY,1,p));
        panel.setTranslationX(fromX*(1-p));panel.setTranslationY(fromY*(1-p));
        panel.setAlpha(grow?Math.min(1,p*2.5f):p);
        if(grow&&activity instanceof MainActivity)((MainActivity)activity).folderDepth(p);
    }

    private void move(float next,Runnable after){
        stopFrames();
        if(!animate||!ready){draw(next);if(after!=null)after.run();return;}
        android.content.SharedPreferences prefs=activity.getSharedPreferences("aurora",0);
        physics.profile(MotionProfile.get(activity));
        physics.tune(prefs.getInt("springStiffness",100),prefs.getInt("springDamping",100));
        physics.progress=progress;
        target=next;completion=after;
        physics.turnToward(next==1);
        firstFrame=lastFrame=0;animating=true;
        Choreographer.getInstance().postFrameCallback(frame);
    }

    private void nextFrame(long time){
        if(!animating||finished)return;
        if(firstFrame==0)firstFrame=time;
        float dt=lastFrame==0?1f/120:Math.min(.045f,Math.max(0,(time-lastFrame)*1e-9f));
        lastFrame=time;
        float speed=StyleValues.value(activity.getSharedPreferences("aurora",0),"folderMotionSpeed",100,70,140)/100f;
        physics.step(target,dt*speed,target==1);
        draw(physics.progress);
        boolean end=physics.settled(target)||(target==1&&physics.progress>=1)
                ||(time-firstFrame)*1e-9f>physics.deadline(target==1)/speed;
        if(end){
            Runnable after=completion;
            stopFrames();physics.progress=target;physics.velocity=0;draw(target);
            if(after!=null)after.run();
        }else Choreographer.getInstance().postFrameCallback(frame);
    }

    private void stopFrames(){
        animating=false;completion=null;
        Choreographer.getInstance().removeFrameCallback(frame);
    }

    @Override public void dismiss(){closeThen(null);}

    void closeThen(Runnable after){
        if(finished||closing)return;
        closing=true;
        move(0,()->{
            finished=true;
            FolderMotionDialog.super.dismiss();
            if(after!=null&&!activity.isFinishing()&&!activity.isDestroyed())after.run();
        });
    }

    void forceDismiss(){
        stopFrames();
        finished=true;closing=true;
        if(isShowing())super.dismiss();
        if(activity instanceof MainActivity)((MainActivity)activity).folderDepth(0);
    }

    @Override public void onBackPressed(){dismiss();}

    @Override protected void onStop(){
        stopFrames();
        if(activity instanceof MainActivity)((MainActivity)activity).folderDepth(0);
        finished=true;
        super.onStop();
    }

    private int dp(float n){return Math.round(n*activity.getResources().getDisplayMetrics().density);}
}
