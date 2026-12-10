package com.aurora.launcher;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewOutlineProvider;

final class IconShape {
    static int selected(Context context) {
        return context.getSharedPreferences("aurora",0).getInt("iconShape",0);
    }

    static int curvature(Context context) {
        return StyleValues.value(context.getSharedPreferences("aurora",0),"iconCurvature",27,18,38);
    }

    static float radiusRatio(Context context,int style) {
        return style==1?.5f:style==2?.09f:curvature(context)/100f;
    }

    static void path(Path path,RectF bounds,float radius,int style){
        path.reset();
        if(style==0)ContinuousShape.build(path,bounds,radius);
        else path.addRoundRect(bounds,radius,radius,Path.Direction.CW);
    }

    static void apply(View view,int style) {
        // The image owns the mask; an opaque rectangular background is never needed.
        view.setBackground(null);
        view.setOutlineProvider(new ViewOutlineProvider(){
            @Override public void getOutline(View v, Outline outline){
                int w=v.getWidth(),h=v.getHeight();
                if(w<=0||h<=0)return;
                float radius=Math.min(w,h)*radiusRatio(v.getContext(),style);
                if(style==0&&android.os.Build.VERSION.SDK_INT>=33){
                    Path shape=new Path();
                    path(shape,new RectF(0,0,w,h),radius,style);
                    outline.setPath(shape);
                } else outline.setRoundRect(0,0,w,h,radius);
            }
        });
        view.setClipToOutline(style!=0||android.os.Build.VERSION.SDK_INT>=33);
    }

    static Drawable render(Context context,Drawable source) {
        if(source==null)return null;
        int style=selected(context);
        int side=144;
        Bitmap bitmap=Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bitmap);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        Path mask=new Path();
        float radius=side*radiusRatio(context,style);
        path(mask,new RectF(0,0,side,side),radius,style);

        if(source instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable adaptive=(AdaptiveIconDrawable)source;
            // The 72dp viewport is centered in the 108dp adaptive-icon layers.
            int inset=side/4;
            drawLayer(canvas,adaptive.getBackground(),-inset,-inset,side+inset,side+inset);
            drawLayer(canvas,adaptive.getForeground(),-inset,-inset,side+inset,side+inset);
        } else {

            int w=Math.max(1,source.getIntrinsicWidth()),h=Math.max(1,source.getIntrinsicHeight());
            float scale=side/(float)Math.max(w,h);
            int fitW=Math.round(w*scale),fitH=Math.round(h*scale);
            drawLayer(canvas,source,(side-fitW)/2,(side-fitH)/2,(side+fitW)/2,(side+fitH)/2);
        }
        if (!(source instanceof AdaptiveIconDrawable)) {
            // Android icon packs can deliver a small glyph centered in transparent padding.
            int[] pixels=new int[side*side];
            bitmap.getPixels(pixels,0,side,0,0,side,side);
            Rect art=new Rect(side,side,0,0);
            for(int y=0;y<side;y++)for(int x=0;x<side;x++){
                if((pixels[y*side+x]>>>24)>0){
                    art.left=Math.min(art.left,x);art.right=Math.max(art.right,x+1);
                    art.top=Math.min(art.top,y);art.bottom=Math.max(art.bottom,y+1);
                }
            }
            int extent=Math.max(art.width(),art.height());
            if(extent>0 && extent<side-2){
                Bitmap filled=Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888);
                Canvas scaled=new Canvas(filled);
                float factor=side/(float)extent;
                float w=art.width()*factor,h=art.height()*factor;
                scaled.drawBitmap(bitmap,art,new RectF((side-w)/2,(side-h)/2,(side+w)/2,(side+h)/2),paint);
                bitmap.recycle();
                bitmap=filled;
                canvas=scaled;
            }
        }
        paint.setColor(Color.WHITE);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        // Draw a full-sized alpha mask, so pixels outside the rounded path are cleared.
        Bitmap alpha=Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888);
        Canvas alphaCanvas=new Canvas(alpha);
        Paint maskPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
        maskPaint.setColor(Color.WHITE);
        alphaCanvas.drawPath(mask,maskPaint);
        canvas.drawBitmap(alpha,0,0,paint);

        alpha.recycle();
        return new BitmapDrawable(context.getResources(),bitmap);
    }

    private static void drawLayer(Canvas canvas, Drawable layer,int left,int top,int right,int bottom){
        if(layer==null)return;
        Rect previous=new Rect(layer.getBounds());
        try {
            layer.setBounds(left,top,right,bottom);
            layer.draw(canvas);
        } finally {
            layer.setBounds(previous);
        }
    }
}
