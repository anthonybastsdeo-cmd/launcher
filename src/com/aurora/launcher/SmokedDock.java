package com.aurora.launcher;

import android.graphics.*;
import android.graphics.drawable.Drawable;

final class SmokedDock extends Drawable {
    private final boolean diagonal;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box=new RectF();
    private final Path outline=new Path(), facet=new Path();
    private Shader glass, rim;
    SmokedDock(boolean diagonal){this.diagonal=diagonal;}
    @Override protected void onBoundsChange(Rect bounds){
        box.set(bounds);box.inset(1,1);
        if(box.isEmpty())return;
        float radius=box.height()*(diagonal?.39f:.5f);
        outline.reset();outline.addRoundRect(box,radius,radius,Path.Direction.CW);
        glass=new LinearGradient(0,box.top,0,box.bottom,new int[]{0xaa7a7c81,0xa92b2d32,0xbf16171a,0xaa36383c},new float[]{0,.19f,.73f,1},Shader.TileMode.CLAMP);
        rim=new LinearGradient(0,box.top,0,box.bottom,new int[]{0xafdadde0,0x36767b83,0x58b5b9c2,0xbfdedee1},new float[]{0,.33f,.79f,1},Shader.TileMode.CLAMP);
        facet.reset();facet.moveTo(box.left,box.top);facet.lineTo(box.right,box.top);facet.lineTo(box.left+box.width()*.28f,box.bottom);facet.lineTo(box.left,box.bottom);facet.close();
    }
    @Override public void draw(Canvas c){
        paint.setStyle(Paint.Style.FILL);paint.setColor(-1);paint.setShader(glass);c.drawPath(outline,paint);
        if(diagonal){c.save();c.clipPath(outline);paint.setShader(null);paint.setColor(0x18ffffff);c.drawPath(facet,paint);c.restore();}
        paint.setColor(-1);paint.setShader(rim);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.6f);c.drawPath(outline,paint);
    }
    @Override public void getOutline(Outline o){o.setRoundRect(getBounds(),box.height()*(diagonal?.39f:.5f));}
    @Override public void setAlpha(int a){}
    @Override public void setColorFilter(ColorFilter f){}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
