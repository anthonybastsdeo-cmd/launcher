package com.aurora.launcher;
import android.content.Context;
import android.graphics.drawable.Drawable;
/** Shared high-contrast material for menus and overlays, independent of wallpaper.
 * All actual controls are native Android Views. */
final class PanelMaterial {
    private PanelMaterial(){}
    static Drawable group(Context c,int radius){return surface(c,radius);}
    static Drawable action(Context c,int radius){
        android.graphics.drawable.GradientDrawable layer=new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{0x26e5faff,0x0bd9edff,0x16b8c8eb});
        float density=c.getResources().getDisplayMetrics().density;
        layer.setCornerRadius(radius*density);
        layer.setStroke(Math.max(1,Math.round(.5f*density)),0x24dcefff);
        return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x30ffffff),layer,AuraPalette.solid(c,0xffffffff,radius));
    }
    static Drawable field(Context c,int radius){
        android.graphics.drawable.GradientDrawable d=AuraPalette.solid(c,0xff202b39,radius);
        if(GlassAppearance.mode(c)!=GlassAppearance.OPAQUE){
            d.setColor(0xb81a2532);
            d.setStroke(Math.max(1,Math.round(c.getResources().getDisplayMetrics().density*.6f)),0x529caec2);
        }
        return d;
    }
    static void switchStyle(android.widget.Switch v){
        int[][] states={{android.R.attr.state_checked},{}};
        v.setThumbTintList(new android.content.res.ColorStateList(states,new int[]{0xfff5fbff,0xffd0dce7}));
        v.setTrackTintList(new android.content.res.ColorStateList(states,new int[]{0xff438bcd,0xff536274}));
        v.setSplitTrack(false);
    }
    static Drawable surface(Context c,int radius){
        int style=StyleValues.value(c.getSharedPreferences("aurora",0),"panelStyle",0,0,2);
        if(style==1)return AuraPalette.solid(c,0xff232730,radius);
        if(GlassAppearance.mode(c)==GlassAppearance.OPAQUE)return AuraPalette.solid(c,style==2?0xff20364b:0xff242b35,radius);
        if(style==2)return Glass.surface(c,radius,0xff234b70,70,GlassKit.MENU);
        return Glass.surface(c,radius,GlassKit.tone(GlassKit.MENU),GlassKit.strength(GlassKit.MENU),GlassKit.MENU);
    }
}
