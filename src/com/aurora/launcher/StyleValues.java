package com.aurora.launcher;

import android.content.SharedPreferences;

final class StyleValues {
    private StyleValues(){}
    static int value(SharedPreferences prefs,String key,int fallback,int min,int max){
        return Math.max(min,Math.min(max,prefs.getInt(key,fallback)));
    }
}
