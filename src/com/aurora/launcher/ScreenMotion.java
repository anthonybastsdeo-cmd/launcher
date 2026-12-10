package com.aurora.launcher;

import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Build;
import android.view.Choreographer;
import android.view.View;

/** One spring drives geometry, opacity and depth, including while the finger changes direction. */
final class ScreenMotion implements Choreographer.FrameCallback {
    final View outgoing, incoming;
    final int direction;
    final boolean closing;
    final Runnable commit, revert;
    private final View wallpaper;
    private final boolean blur;
    float position, velocity, target;
    private long lastFrame,firstFrame;
    private final FlowMath.State state=new FlowMath.State();
    private int blurStep = -1;
    private final java.util.List<View> cascade=new java.util.ArrayList<>(8);
    private final float spacing,stiffness,damping;

    ScreenMotion(View from, View to, View backdrop, int direction, boolean closing,
                 boolean blur, Runnable commit, Runnable revert) {
        outgoing = from;
        incoming = to;
        wallpaper = backdrop;
        this.direction = direction;
        this.closing = closing;
        this.blur = blur && Build.VERSION.SDK_INT >= 31;
        this.commit = commit;
        this.revert = revert;
        spacing=to.getResources().getDisplayMetrics().density*12;
        android.content.SharedPreferences prefs=to.getContext().getSharedPreferences("aurora",0);
        int profile=MotionProfile.get(to.getContext());
        stiffness=270*FlowMath.stiffness(profile)*StyleValues.value(prefs,"springStiffness",100,65,145)/100f;
        damping=2*FlowMath.dampingRatio(profile)*(float)Math.sqrt(stiffness)*StyleValues.value(prefs,"springDamping",100,80,125)/100f;
        draw(0);
    }

    void draw(float progress) {
        position = Math.max(-.12f, Math.min(1.12f, progress));
        float p = Math.max(0, Math.min(1, position));
        View panel = closing ? outgoing : incoming;
        View base = closing ? incoming : outgoing;
        float amount = closing ? 1-p : p;
        float visual=FlowMath.clamp(position,-.025f,1.025f);
        float travel = closing ? visual : 1-visual;
        float height = Math.max(1, wallpaper.getHeight());
        panel.setTranslationY((closing ? 1 : -1) * direction * height * .75f * travel);
        panel.setScaleX(.91f + .09f * amount);
        panel.setScaleY(.91f + .09f * amount);
        panel.setAlpha(FlowMath.smooth(Math.min(1, amount*2)));
        base.setScaleX(1-.055f*amount);
        base.setScaleY(1-.055f*amount);
        base.setAlpha(1-FlowMath.smooth(amount));
        wallpaper.setScaleX(1+.04f*(float)Math.sin(Math.PI*amount));
        wallpaper.setScaleY(1+.04f*(float)Math.sin(Math.PI*amount));
        if (cascade.isEmpty() && panel.isLaidOut()) selectItems(panel);
        for(int i=0;i<cascade.size();i++){
            View item=cascade.get(i);
            float lag=.035f*i;
            float phase=Math.max(0,Math.min(1,(amount-lag)/(1-lag)));
            float remaining=(1-phase)*(1-phase);
            item.setTranslationY(spacing*remaining);
            item.setAlpha(1-remaining);
        }
        int step = Math.round(amount * 4);
        if (blur && step != blurStep) {
            blurStep = step;
            base.setRenderEffect(step == 0 ? null : RenderEffect.createBlurEffect(step*2, step*2, Shader.TileMode.CLAMP));
        }
    }

    private void selectItems(View v) {
        if(cascade.size()>=8 || v.getVisibility()!=View.VISIBLE)return;
        if(v.isClickable() && v.getWidth()>0){cascade.add(v);return;}
        if(v instanceof android.view.ViewGroup){
            android.view.ViewGroup group=(android.view.ViewGroup)v;
            for(int i=0;i<group.getChildCount() && cascade.size()<8;i++)selectItems(group.getChildAt(i));
        }
    }

    void stop() {
        Choreographer.getInstance().removeFrameCallback(this);
        lastFrame = firstFrame = 0;
    }

    void reverse(){settle(target!=1,velocity);}

    void settle(boolean complete, float speed) {
        stop();
        target = complete ? 1 : 0;
        velocity = Math.max(-6, Math.min(6, speed));
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override public void doFrame(long now) {
        if(firstFrame==0)firstFrame=now;
        float dt=lastFrame==0?1f/120:Math.max(0,(now-lastFrame)*1e-9f);
        lastFrame=now;
        state.x=position;state.v=velocity;state.step(target,dt,stiffness,damping);
        position=state.x;velocity=state.v;
        draw(position);
        if ((Math.abs(position-target)<.001f && Math.abs(velocity)<.035f)||(now-firstFrame)*1e-9f>1.3f) {
            draw(target);velocity=0;(target==1?commit:revert).run();
        }else Choreographer.getInstance().postFrameCallback(this);
    }

    void clear() {
        stop();
        for(View item:cascade){item.setAlpha(1);item.setTranslationY(0);}
        for (View v : new View[]{outgoing, incoming, wallpaper}) {
            v.setAlpha(1); v.setScaleX(1); v.setScaleY(1); v.setTranslationY(0);
            if (blur) v.setRenderEffect(null);
        }
    }
}
