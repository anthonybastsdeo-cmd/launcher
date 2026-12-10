package com.aurora.launcher;

/** Original bounded optical and gesture math, independent of the Android renderer. */
final class OpticsMath {
    private OpticsMath(){}
    static float clamp(float x,float low,float high){
        if(!Float.isFinite(x))return low;
        return Math.max(low,Math.min(high,x));
    }
    /** C2 taper. Both slope and curvature vanish at the saturated ends. */
    static float smoother(float x){
        float t=clamp(x,0,1);
        return t*t*t*(10+t*(-15+6*t));
    }
    /** Compress travel outside the control without moving its hit region. */
    static float resistance(float distance,float range){
        if(!Float.isFinite(distance)||!Float.isFinite(range)||range<=0)return 0;
        return Math.copySign(range*Math.abs(distance)/(range+Math.abs(distance)),distance);
    }
    /** Four independent color channels are averaged by the two separable passes. */
    static void blur(int[] input,int[] output,int width,int height,int radius,boolean horizontal){
        if(radius<=0){System.arraycopy(input,0,output,0,width*height);return;}
        int length=horizontal?width:height;
        int lines=horizontal?height:width;
        int count=radius*2+1;
        for(int line=0;line<lines;line++){
            int a=0,r=0,g=0,b=0;
            for(int offset=-radius;offset<=radius;offset++){
                int v=input[index(line,Math.max(0,Math.min(length-1,offset)),width,horizontal)];
                a+=v>>>24;r+=(v>>>16)&255;g+=(v>>>8)&255;b+=v&255;
            }
            for(int x=0;x<length;x++){
                output[index(line,x,width,horizontal)]=(a/count)<<24|(r/count)<<16|(g/count)<<8|b/count;
                int remove=input[index(line,Math.max(0,x-radius),width,horizontal)];
                int add=input[index(line,Math.min(length-1,x+radius+1),width,horizontal)];
                a+=(add>>>24)-(remove>>>24);r+=((add>>>16)&255)-((remove>>>16)&255);
                g+=((add>>>8)&255)-((remove>>>8)&255);b+=(add&255)-(remove&255);
            }
        }
    }
    private static int index(int line,int position,int width,boolean horizontal){
        return horizontal?line*width+position:position*width+line;
    }
}
