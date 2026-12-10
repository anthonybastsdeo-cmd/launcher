package com.aurora.launcher;

import android.app.AlertDialog;
import android.content.Context;
import android.animation.ObjectAnimator;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.TextView;

final class EditMotion {
    static void wiggle(View view,boolean animate){
        if(!animate || !android.animation.ValueAnimator.areAnimatorsEnabled())return;
        ObjectAnimator motion=ObjectAnimator.ofFloat(view,View.ROTATION,-1.6f,1.6f);
        motion.setDuration(145);
        motion.setRepeatMode(ObjectAnimator.REVERSE);
        motion.setRepeatCount(ObjectAnimator.INFINITE);
        view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){motion.start();}
            public void onViewDetachedFromWindow(View v){motion.cancel();v.setRotation(0);}
        });
        if(view.isAttachedToWindow())motion.start();
    }
    static void decorate(FrameLayout tile,boolean animate,Runnable edit){
        decorate(tile,animate,"Opções do atalho",edit);
    }
    static void decorate(FrameLayout tile,boolean animate,String description,Runnable edit){
        Context c=tile.getContext();
        int size=Math.round(27*c.getResources().getDisplayMetrics().density);
        TextView control=new TextView(c);
        control.setText("−");
        control.setGravity(Gravity.CENTER);
        control.setTextSize(20);
        control.setTextColor(0xffedf5ff);
        control.setBackground(Glass.button(c,14,0xff364c67,85));
        control.setContentDescription(description);
        control.setOnClickListener(v->edit.run());
        tile.addView(control,new FrameLayout.LayoutParams(size,size,Gravity.TOP|Gravity.START));
        wiggle(tile,animate);
    }
    static void styleDialog(Context c,AlertDialog dialog){
        Window window=dialog.getWindow();
        if(window!=null){
            window.setBackgroundDrawable(PanelMaterial.surface(c,30));
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(.46f);
            if(android.os.Build.VERSION.SDK_INT>=31 && !GlassAppearance.lowPower(c) && GlassAppearance.mode(c)!=GlassAppearance.OPAQUE){
                android.view.WindowManager wm=c.getSystemService(android.view.WindowManager.class);
                if(wm!=null && wm.isCrossWindowBlurEnabled()){window.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND);android.view.WindowManager.LayoutParams lp=window.getAttributes();lp.setBlurBehindRadius(Math.round(18*c.getResources().getDisplayMetrics().density));window.setAttributes(lp);}
            }
        }
    }
}
