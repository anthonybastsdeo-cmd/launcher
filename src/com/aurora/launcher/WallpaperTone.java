package com.aurora.launcher;

import android.graphics.Bitmap;
import android.graphics.Color;
import java.util.WeakHashMap;

/** Small cached luminance map. No screenshots of apps or network requests. */
final class WallpaperTone {
    private static final int SIZE=8;
    private static final WeakHashMap<Bitmap,WallpaperTone> CACHE=new WeakHashMap<>();
    private final int[] pixels=new int[SIZE*SIZE];
    final int accent;
    private WallpaperTone(Bitmap bitmap){
        long red=0,green=0,blue=0,weight=0;
        for(int y=0;y<SIZE;y++)for(int x=0;x<SIZE;x++){
            int color=0xff203448;
            try{
                color=bitmap.getPixel(Math.min(bitmap.getWidth()-1,(2*x+1)*bitmap.getWidth()/(2*SIZE)),
                        Math.min(bitmap.getHeight()-1,(2*y+1)*bitmap.getHeight()/(2*SIZE)));
            }catch(RuntimeException unavailable){}
            pixels[y*SIZE+x]=color;
            int r=Color.red(color),g=Color.green(color),b=Color.blue(color);
            int w=12+Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b));
            red+=r*w;green+=g*w;blue+=b*w;weight+=w;
        }
        accent=Color.rgb((int)(red/weight),(int)(green/weight),(int)(blue/weight));
    }
    static WallpaperTone of(Bitmap bitmap){
        WallpaperTone tone=CACHE.get(bitmap);
        if(tone==null){tone=new WallpaperTone(bitmap);CACHE.put(bitmap,tone);}
        return tone;
    }
    int at(float x,float y){
        int col=Math.max(0,Math.min(SIZE-1,(int)(x*SIZE))),row=Math.max(0,Math.min(SIZE-1,(int)(y*SIZE)));
        return pixels[row*SIZE+col];
    }
    static float luminance(int color){
        return (.2126f*Color.red(color)+.7152f*Color.green(color)+.0722f*Color.blue(color))/255f;
    }
    static int mix(int a,int b,float amount){
        return Color.rgb(Math.round(Color.red(a)+(Color.red(b)-Color.red(a))*amount),
                Math.round(Color.green(a)+(Color.green(b)-Color.green(a))*amount),
                Math.round(Color.blue(a)+(Color.blue(b)-Color.blue(a))*amount));
    }
}
