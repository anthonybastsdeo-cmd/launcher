package com.aurora.launcher;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.BitmapDrawable;
import android.widget.ImageView;

/** A wallpaper lens with a clear center and a directional light around its lip. */
final class DockGlass extends Drawable implements Drawable.Callback {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final RectF edge = new RectF();
    private final Path clip=new Path();
    private final boolean crystal;
    private final Drawable backing;
    private final ImageView wallpaper;
    private final boolean dynamic;
    private final int mode,rimStrength,lightAngle;
    private final float cornerFraction;
    private Bitmap paletteBitmap;
    private Shader body, rim, reflection;
    private float radius, density;
    private int alpha=255;

    DockGlass(android.content.Context context, boolean crystal, ImageView wallpaper, boolean dynamic) {
        this.crystal=crystal;
        backing=GlassKit.surface(context,44,GlassKit.DOCK);
        this.wallpaper=wallpaper;this.dynamic=dynamic;
        density=context.getResources().getDisplayMetrics().density;
        mode=GlassAppearance.mode(context);
        int curvature=StyleValues.value(context.getSharedPreferences("aurora",0),"dockCurvature",46,26,50);
        cornerFraction=mode==GlassAppearance.HUD?.17f:mode==GlassAppearance.FROST?Math.min(.34f,curvature/100f):curvature/100f;
        rimStrength=StyleValues.value(context.getSharedPreferences("aurora",0),"glassReflection",65,0,100);
        lightAngle=StyleValues.value(context.getSharedPreferences("aurora",0),"glassLightAngle",135,0,360);
        ((LiquidSurface)backing).dockShape(cornerFraction);
        backing.setCallback(this);
    }
    @Override public void invalidateDrawable(Drawable d){invalidateSelf();}
    @Override public void scheduleDrawable(Drawable d,Runnable r,long time){scheduleSelf(r,time);}
    @Override public void unscheduleDrawable(Drawable d,Runnable r){unscheduleSelf(r);}

    @Override protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        box.set(bounds);
        box.inset(density*.5f,density*.5f);
        radius=Math.min(box.width(),box.height())*cornerFraction;
        if(box.isEmpty())return;
        backing.setBounds(bounds);
        clip.reset();
        clip.addRoundRect(box,radius,radius,Path.Direction.CW);
        updateColors();
        reflection=new LinearGradient(box.left,box.top,box.left,box.bottom,
                new int[]{0x63f1ffff,0x09e1ffff,0x00ffffff,0x00ffffff,0x26cdd3ff},
                new float[]{0,.09f,.23f,.83f,1},Shader.TileMode.CLAMP);
    }

    private void updateColors(){
        int tint=0xff365d64;
        int accent=0xff80f5eb;
        if(mode==GlassAppearance.HUD){tint=0xff4b3320;accent=0xfff0ab60;}
        paletteBitmap=dynamic&&wallpaper!=null&&wallpaper.getDrawable() instanceof BitmapDrawable
                ?((BitmapDrawable)wallpaper.getDrawable()).getBitmap():null;
        if(paletteBitmap!=null&&!paletteBitmap.isRecycled()){
            int color=WallpaperTone.of(paletteBitmap).accent;
            tint=WallpaperTone.mix(tint,color,.58f);
            accent=WallpaperTone.mix(accent,WallpaperTone.mix(color,Color.WHITE,.38f),.6f);
        }
        if(mode==GlassAppearance.HUD)accent=WallpaperTone.mix(accent,0xffffb16a,.55f);
        body=new LinearGradient(box.left,box.top,box.left,box.bottom,
                crystal ? new int[]{0x3c525966,0x31151a21,0x39171c22,0x43545d68}
                        : new int[]{0x38000000|(tint&0xffffff),0x0c081623,0x15081925,0x3834455c},
                new float[]{0,.23f,.77f,1},Shader.TileMode.CLAMP);
        float theta=(float)Math.toRadians(lightAngle),distance=Math.max(box.width(),box.height())*.55f;
        float x=(float)Math.cos(theta)*distance,y=(float)Math.sin(theta)*distance;
        rim=new LinearGradient(box.centerX()+x,box.centerY()-y,box.centerX()-x,box.centerY()+y,
                crystal ? new int[]{0xd0e7ecf1,0x327e8994,0x4c6a7480,0xa0b6c1cc}
                        : new int[]{0xe0000000|(accent&0xffffff),0x587bb4bc,0x425a8aab,0xbfa7a6df},
                new float[]{0,.29f,.70f,1},Shader.TileMode.CLAMP);
    }

    @Override public void draw(Canvas canvas) {
        if(box.isEmpty())return;
        if(dynamic&&wallpaper!=null){
            Bitmap current=wallpaper.getDrawable() instanceof BitmapDrawable?((BitmapDrawable)wallpaper.getDrawable()).getBitmap():null;
            if(current!=paletteBitmap)updateColors();
        }
        canvas.save();
        canvas.clipPath(clip);
        if(mode==GlassAppearance.OPAQUE) {
            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(GlassAppearance.opaqueColor(GlassKit.tone(GlassKit.DOCK)));
            paint.setAlpha(alpha);
            canvas.drawRoundRect(box,radius,radius,paint);
            canvas.restore();
            return;
        }
        backing.draw(canvas);
        ((LiquidSurface)backing).orientHighlight(rim);
        paint.setColor(Color.WHITE);
        paint.setAlpha(alpha);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(body);
        canvas.drawRoundRect(box,radius,radius,paint);
        if(mode!=GlassAppearance.FROST && rimStrength>0){
            paint.setShader(reflection);
            paint.setAlpha(Math.round(alpha*rimStrength/100f));
            canvas.drawRoundRect(box,radius,radius,paint);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setShader(rim);
        float inset=.75f*density;
        edge.set(box);edge.inset(inset,inset);
        paint.setAlpha(Math.round(alpha*rimStrength/100f*(mode==GlassAppearance.FROST?.55f:1f)));
        paint.setStrokeWidth(.85f*density);
        if(!edge.isEmpty())canvas.drawRoundRect(edge,Math.max(0,radius-inset),Math.max(0,radius-inset),paint);
        canvas.restore();
    }

    @Override public void setAlpha(int alpha){this.alpha=alpha;backing.setAlpha(alpha);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
