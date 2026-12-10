package com.aurora.launcher;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;

/** Shared, lightweight dark glass material for the redesigned launcher. */
final class AuraPalette {
    static final int INK=0xfff6f8fb;
    static final int MUTED=0xffb9c3ce;
    static final int ACCENT=0xff81bcff;
    static final int PANEL=0xff15161c;
    static final int SURFACE=0xff23242b;
    static final int OUTLINE=0x29ffffff;

    private AuraPalette(){}

    static GradientDrawable solid(Context context, int color, float radius) {
        GradientDrawable d=new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius*context.getResources().getDisplayMetrics().density);
        return d;
    }

    static GradientDrawable glass(Context context,float radius,int tint,int intensity){
        float density=context.getResources().getDisplayMetrics().density;
        int strength=Math.max(0,Math.min(100,intensity));
        int base=Color.rgb((Color.red(tint)+72)/3,(Color.green(tint)+86)/3,(Color.blue(tint)+108)/3);
        int opacity=78+Math.round(strength*1.65f);
        int top=(opacity<<24)|(base&0xffffff);
        int bottom=(Math.min(255,opacity+12)<<24)|0x202832;
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{top,bottom});
        d.setCornerRadius(radius*density);
        d.setStroke(Math.max(1,Math.round(density*.65f)),0x35ffffff);
        return d;
    }

    static Drawable interactive(Context c,float radius,int tint,int intensity) {
        return new RippleDrawable(ColorStateList.valueOf(0x25ffffff),glass(c,radius,tint,intensity),solid(c,Color.WHITE,radius));
    }

    static Drawable row(Context c, int color,float radius){
        return new RippleDrawable(ColorStateList.valueOf(0x20ffffff),solid(c,color,radius),solid(c,Color.WHITE,radius));
    }
}
