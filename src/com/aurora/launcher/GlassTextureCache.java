package com.aurora.launcher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import java.util.WeakHashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** A wallpaper is downsampled into a small shared diffuse texture.
 * The bounded cache is used only on a new bitmap or blur setting. */
final class GlassTextureCache {
    private static final int MAX_EDGE=240;
    private static final WeakHashMap<Bitmap,Map<Integer,Bitmap>> CACHE=new WeakHashMap<>();
    private GlassTextureCache(){}

    static Bitmap forWallpaper(Bitmap original,int bucket){
        if(original==null||original.isRecycled()||bucket<=0)return original;
        bucket=Math.max(1,Math.min(6,bucket));
        Map<Integer,Bitmap> versions=CACHE.get(original);
        if(versions==null){
            versions=new LinkedHashMap<Integer,Bitmap>(4,.75f,true){
                @Override protected boolean removeEldestEntry(Map.Entry<Integer,Bitmap> entry){return size()>3;}
            };
            CACHE.put(original,versions);
        }
        Bitmap cached=versions.get(bucket);
        if(cached!=null&&!cached.isRecycled())return cached;
        try{
            float scale=Math.min(1f,MAX_EDGE/(float)Math.max(original.getWidth(),original.getHeight()));
            int w=Math.max(1,Math.round(original.getWidth()*scale)),h=Math.max(1,Math.round(original.getHeight()*scale));
            Bitmap sampled=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            new Canvas(sampled).drawBitmap(original,null,new Rect(0,0,w,h),new Paint(Paint.FILTER_BITMAP_FLAG));
            int[] pixels=new int[w*h],pass=new int[w*h];
            sampled.getPixels(pixels,0,w,0,0,w,h);
            OpticsMath.blur(pixels,pass,w,h,bucket,true);
            OpticsMath.blur(pass,pixels,w,h,bucket,false);
            sampled.setPixels(pixels,0,w,0,0,w,h);
            versions.put(bucket,sampled);
            return sampled;
        }catch(RuntimeException unsupported){return original;}
    }
}
