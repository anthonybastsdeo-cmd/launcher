package com.aurora.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.PowerManager;

final class GlassAppearance {
    static final int FLUID=0,FROST=1,OPAQUE=2,HUD=3;
    private GlassAppearance(){}
    static int mode(Context context){
        SharedPreferences prefs=context.getSharedPreferences("aurora",0);
        if(prefs.getBoolean("reduceTransparency",false))return OPAQUE;
        return StyleValues.value(prefs,"glassMode",FLUID,FLUID,HUD);
    }
    static boolean lowPower(Context context){
        PowerManager power=context.getSystemService(PowerManager.class);
        return power!=null&&power.isPowerSaveMode();
    }
    static int tone(int mode,int normal){
        return mode==HUD?WallpaperTone.mix(normal,0xff6d4824,.60f):normal;
    }
    static int opaqueColor(int normal){return WallpaperTone.mix(0xff121923,normal,.28f);}
}
