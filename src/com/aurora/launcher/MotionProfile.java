package com.aurora.launcher;
import android.content.Context;
final class MotionProfile {
    static int get(Context c){return StyleValues.value(c.getSharedPreferences("aurora",0),"motionProfile",1,0,2);}
    static long duration(Context c,long ms){return Math.round(ms*FlowMath.duration(get(c)));}
    static Spring spring(Context c){int p=get(c);return p==0?new Spring(5.7f,8.4f):p==2?new Spring(9f,4f):new Spring(7f,8f);}
}
