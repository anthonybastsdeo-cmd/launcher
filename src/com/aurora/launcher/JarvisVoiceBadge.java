package com.aurora.launcher;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;

final class JarvisVoiceBadge extends LinearLayout {
    private final TextView caption, phrase;
    private final JarvisRobot orb;
    private final boolean animate;
    JarvisVoiceBadge(Context c) {
        super(c);setGravity(Gravity.CENTER);setOrientation(HORIZONTAL);
        animate=android.animation.ValueAnimator.areAnimatorsEnabled()
                &&!c.getSharedPreferences("aurora",0).getBoolean("reduceMotion",false);
        orb=new JarvisRobot(c,animate);
        setBackground(PanelMaterial.surface(c,30));setPadding(dp(5),dp(3),dp(15),dp(3));
        addView(orb,new LayoutParams(dp(47),dp(46)));
        LinearLayout bubble=new LinearLayout(c);bubble.setOrientation(VERTICAL);bubble.setGravity(Gravity.CENTER_VERTICAL);
        caption=text(c,14,0xffedf8ff);phrase=text(c,13,0xffcde1ed);
        phrase.setMaxLines(2);phrase.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bubble.addView(caption);bubble.addView(phrase);addView(bubble);
        caption.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        if(animate){setScaleX(.82f);setScaleY(.90f);setAlpha(0);
            animate().scaleX(1).scaleY(1).alpha(1).setDuration(205)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();}
    }
    boolean retract(Runnable done){
        if(!animate || !isAttachedToWindow())return false;
        animate().scaleX(.84f).scaleY(.9f).alpha(0).setDuration(125).withEndAction(done).start();
        return true;
    }
    void level(float value){orb.microphoneLevel(value);}
    void show(String state,String words,int motion) {
        caption.setText("Jarvis · "+state);phrase.setText(words);phrase.setVisibility(words.isEmpty()?GONE:VISIBLE);orb.state(motion);
    }
    private TextView text(Context c,int size,int color){
        TextView v=new TextView(c);v.setTextColor(color);v.setTextSize(size);v.setGravity(Gravity.CENTER);
        v.setMaxLines(3);v.setMaxWidth(dp(285));v.setTypeface(Typeface.create("sans-serif-medium",0));return v;
    }
    private int dp(int size){return Math.round(size*getResources().getDisplayMetrics().density);}
}
