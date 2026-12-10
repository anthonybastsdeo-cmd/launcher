package com.aurora.launcher;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.util.LruCache;

/** Original AURA tile treatments using Tabler MIT pictograms (see assets/licenses). */
final class SpectrumIcons {
    private static final int SIDE=144;
    private static final LruCache<String,Bitmap> CACHE=new LruCache<>(80);
    static Drawable forPackage(Context c,String pack,String pkg){
        String role=SpectrumRoles.role(pkg);
        return role==null?null:forRole(c,pack,role);
    }
    static Drawable forRole(Context c,String pack,String role){
        if(!SpectrumRoles.builtin(pack))return null;
        int res=resource(role);
        if(res==0)return null;
        boolean crystal="builtin:crystal27".equals(pack);
        String key=pack+":"+role;
        Bitmap image=CACHE.get(key);
        if(image==null){
            image=Bitmap.createBitmap(SIDE,SIDE,Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(image);
            Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
            int hue=color(role);
            int top=WallpaperTone.mix(hue,0xfff2fbff,crystal?.42f:.25f);
            int bottom=WallpaperTone.mix(hue,0xff071526,crystal?.70f:.23f);
            p.setShader(new LinearGradient(0,0,SIDE,SIDE,new int[]{top,hue,bottom},new float[]{0,.45f,1},Shader.TileMode.CLAMP));
            canvas.drawRect(0,0,SIDE,SIDE,p);
            if(crystal){
                p.setShader(new RadialGradient(30,8,126,new int[]{0x90ffffff,0x25ffffff,0x00ffffff},null,Shader.TileMode.CLAMP));
                canvas.drawRect(0,0,SIDE,SIDE,p);
                p.setShader(new LinearGradient(0,0,144,144,new int[]{0xa7ffffff,0x24ffffff,0x35a4dfff,0x88d1e4ff},new float[]{0,.32f,.72f,1},Shader.TileMode.CLAMP));
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.8f);
                Path rim=new Path();ContinuousShape.build(rim,new RectF(2,2,142,142),38);canvas.drawPath(rim,p);
                p.setStyle(Paint.Style.FILL);
            }
            Drawable glyph=c.getDrawable(res).mutate();
            int inset=crystal?30:31;
            glyph.setBounds(inset,inset,SIDE-inset,SIDE-inset);
            if(crystal){
                canvas.save();canvas.translate(0,2);glyph.setTint(0x80000c22);glyph.draw(canvas);canvas.restore();
            }
            glyph.setTint(0xfff9fbff);glyph.draw(canvas);
            CACHE.put(key,image);
        }
        return new BitmapDrawable(c.getResources(),image);
    }
    static Drawable frameOriginal(Context c,String pack,Drawable source){
        if(source==null||!SpectrumRoles.builtin(pack))return source;
        Bitmap bitmap=Bitmap.createBitmap(SIDE,SIDE,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bitmap);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        boolean crystal="builtin:crystal27".equals(pack);
        p.setShader(new LinearGradient(0,0,144,144,crystal?new int[]{0xff778ca1,0xff2b465d,0xff111c2b}:new int[]{0xff526f8b,0xff29394b},null,Shader.TileMode.CLAMP));
        canvas.drawRect(0,0,144,144,p);
        Rect old=new Rect(source.getBounds());
        int w=Math.max(1,source.getIntrinsicWidth()),h=Math.max(1,source.getIntrinsicHeight());
        float scale=116f/Math.max(w,h);int dw=Math.round(w*scale),dh=Math.round(h*scale);
        source.setBounds((144-dw)/2,(144-dh)/2,(144+dw)/2,(144+dh)/2);
        try{source.draw(canvas);}finally{source.setBounds(old);}
        if(crystal){
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.5f);
            p.setShader(new LinearGradient(0,0,144,144,new int[]{0xafffffff,0x16ffffff,0x60c1efff},null,Shader.TileMode.CLAMP));
            Path rim=new Path();ContinuousShape.build(rim,new RectF(2,2,142,142),38);canvas.drawPath(rim,p);
        }
        return new BitmapDrawable(c.getResources(),bitmap);
    }
    private static int resource(String role){
        switch(role){
            case "phone":return R.drawable.aura_open_phone;
            case "message":return R.drawable.aura_open_message;
            case "camera":return R.drawable.aura_open_camera;
            case "browser":return R.drawable.aura_open_browser;
            case "settings":return R.drawable.aura_open_settings;
            case "calendar":return R.drawable.aura_open_calendar;
            case "clock":return R.drawable.aura_open_clock;
            case "calculator":return R.drawable.aura_open_calculator;
            case "photos":return R.drawable.aura_open_photos;
            case "music":return R.drawable.aura_open_music;
            case "files":return R.drawable.aura_open_files;
            case "mail":return R.drawable.aura_open_mail;
            case "contacts":return R.drawable.aura_open_contacts;
            case "maps":return R.drawable.aura_open_maps;
            case "notes":return R.drawable.aura_open_notes;
            case "store":return R.drawable.aura_open_store;
            case "video":return R.drawable.aura_open_video;
            case "recorder":return R.drawable.aura_open_recorder;
            case "wallet":return R.drawable.aura_open_wallet;
            case "gallery":return R.drawable.aura_open_gallery;
            case "alarm":return R.drawable.aura_open_alarm;
            case "search":return R.drawable.aura_open_search;
            case "book":return R.drawable.aura_open_book;
            case "downloads":return R.drawable.aura_open_downloads;
            case "radio":return R.drawable.aura_open_radio;
            case "translate":return R.drawable.aura_open_translate;
            case "fitness":return R.drawable.aura_open_fitness;
            case "documents":return R.drawable.aura_open_documents;
            case "security":return R.drawable.aura_open_security;
            case "scanner":return R.drawable.aura_open_scanner;
            case "podcasts":return R.drawable.aura_open_podcasts;
            case "robot":return R.drawable.aura_open_robot;
            case "weather":return R.drawable.aura_open_weather;
            case "health":return R.drawable.aura_open_health;
            case "flashlight":return R.drawable.aura_open_flashlight;
            default:return 0;
        }
    }
    private static int color(String role){
        switch(role){
            case "phone":case "message":case "contacts":case "health":case "fitness":return 0xff168e77;
            case "camera":case "settings":case "clock":case "alarm":case "calculator":case "recorder":case "scanner":return 0xff526784;
            case "calendar":case "notes":case "music":case "radio":case "podcasts":return 0xffb94d79;
            case "photos":case "gallery":case "video":case "translate":return 0xff7158ae;
            case "wallet":case "store":case "book":return 0xffb27b3a;
            default:return 0xff267fbd;
        }
    }
}
