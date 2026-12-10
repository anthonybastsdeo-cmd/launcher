package com.aurora.launcher;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import java.util.Locale;

final class GlassIcons {
    static Drawable forEntry(Context context,String packageName){
        if(context.getSharedPreferences("aurora",0).getInt("iconFinish",0)!=3)return null;
        String p=packageName.toLowerCase(Locale.ROOT);
        String role=null;
        if(p.contains("dialer")||p.endsWith(".contacts"))role="phone";
        else if(p.contains("messaging")||p.endsWith(".mms"))role="message";
        else if(p.contains("camera"))role="camera";
        else if(p.contains("chrome")||p.contains("browser")||p.contains("firefox"))role="browser";
        else if(p.equals("com.android.settings"))role="settings";
        else if(p.contains("calendar"))role="calendar";
        else if(p.contains("clock"))role="clock";
        else if(p.contains("calculator"))role="calculator";
        else if(p.contains("gallery")||p.contains("photos"))role="photos";
        else if(p.contains("music"))role="music";
        else if(p.contains("files")||p.contains("myfiles"))role="files";
        return role==null?null:forRole(context,role);
    }
    static Drawable forRole(Context c,String role){
        int color;
        switch(role){
            case "phone":case "message":color=0xff15987e;break;
            case "camera":case "settings":case "clock":color=0xff54647f;break;
            case "calendar":case "music":color=0xffc75c77;break;
            case "photos":color=0xff9678be;break;
            default:color=0xff246da8;
        }
        Bitmap bitmap=Bitmap.createBitmap(144,144,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bitmap);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new LinearGradient(0,0,144,144,new int[]{0xffd3edff,color,0xff13243c},new float[]{0,.36f,1},Shader.TileMode.CLAMP));
        canvas.drawRoundRect(1,1,143,143,32,32,paint);
        paint.setShader(null);paint.setColor(0x45ffffff);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2);
        canvas.drawRoundRect(5,5,139,139,29,29,paint);
        if(role.equals("calculator")||role.equals("photos")||role.equals("music")||role.equals("files")){
            paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(64);
            String mark=role.equals("calculator")?"±":role.equals("photos")?"✿":role.equals("music")?"♫":"▰";
            canvas.drawText(mark,72,94,paint);
        }else{
            Glyph glyph=new Glyph(c,role,Color.WHITE);
            int side=Math.round(24*c.getResources().getDisplayMetrics().density);
            glyph.layout(0,0,side,side);
            canvas.save();canvas.translate(36,36);canvas.scale(72f/side,72f/side);glyph.draw(canvas);canvas.restore();
        }
        return new BitmapDrawable(c.getResources(),bitmap);
    }
}
