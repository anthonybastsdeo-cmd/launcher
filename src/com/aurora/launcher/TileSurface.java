package com.aurora.launcher;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Match a card's full geometry without relying on View outline clipping. */
final class TileSurface extends Drawable implements Drawable.Callback {
    private final Drawable glass;
    private final Path shape=new Path();
    private final RectF box=new RectF();
    private final float radius;
    TileSurface(Context context,int corner,int tint,int strength){
        this(context,corner,tint,strength,0);
    }
    TileSurface(Context context,int corner,int tint,int strength,int profile){
        radius=corner*context.getResources().getDisplayMetrics().density;
        glass=Glass.surface(context,corner,tint,strength,profile);
        glass.setCallback(this);
    }
    @Override public void invalidateDrawable(Drawable d){invalidateSelf();}
    @Override public void scheduleDrawable(Drawable d,Runnable r,long when){scheduleSelf(r,when);}
    @Override public void unscheduleDrawable(Drawable d,Runnable r){unscheduleSelf(r);}
    @Override protected void onBoundsChange(Rect bounds){
        box.set(bounds);ContinuousShape.build(shape,box,radius);glass.setBounds(bounds);
    }
    @Override public void draw(Canvas canvas){
        if(box.isEmpty())return;
        int save=canvas.save();canvas.clipPath(shape);glass.draw(canvas);canvas.restoreToCount(save);
    }
    @Override public void setAlpha(int alpha){glass.setAlpha(alpha);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter filter){glass.setColorFilter(filter);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
