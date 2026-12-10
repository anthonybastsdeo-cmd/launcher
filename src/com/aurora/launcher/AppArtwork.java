package com.aurora.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import org.json.JSONObject;

/** Per-app palette overrides keep the application's own recognizable artwork. */
final class AppArtwork {
    private static final String KEY="appArtworkFinishes";
    private AppArtwork(){}
    private static String cachedJson;
    private static JSONObject cachedChoices;
    private static final ColorMatrixColorFilter MONO=makeTint(1), AMBER=makeTint(2);
    private static JSONObject choices(Context c){
        try{return new JSONObject(c.getSharedPreferences("aurora",0).getString(KEY,"{}"));}
        catch(org.json.JSONException invalid){return new JSONObject();}
    }
    static synchronized int override(Context c,String component){
        String raw=c.getSharedPreferences("aurora",0).getString(KEY,"{}");
        if(cachedChoices==null||!raw.equals(cachedJson)){
            cachedChoices=choices(c);cachedJson=raw;
        }
        int option=cachedChoices.optInt(component,-1);return option>=0&&option<=4?option:-1;
    }
    static int finish(Context c,int value){
        return value<0?StyleValues.value(c.getSharedPreferences("aurora",0),"iconFinish",0,0,3):value>=3?0:value;
    }
    static ColorMatrixColorFilter tint(int finish){
        return finish==1?MONO:finish==2?AMBER:null;
    }
    private static ColorMatrixColorFilter makeTint(int finish){
        ColorMatrix colors=new ColorMatrix();colors.setSaturation(0);
        if(finish==2){
            ColorMatrix warm=new ColorMatrix();warm.setScale(1.15f,.92f,.69f,1);
            colors.postConcat(warm);
        }
        return new ColorMatrixColorFilter(colors);
    }
    static void choose(Activity host,AppCatalog.Entry entry,Runnable changed){
        String key=entry.component.flattenToString();
        String[] names={"Seguir aparência geral","Cores originais","Monocromático","Âmbar","AURA Clássico 16","AURA Cristal 27"};
        int current=override(host,key)+1;
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle("Aparência de "+entry.label)
                .setSingleChoiceItems(names,current,(d,index)->{
                    JSONObject values=choices(host);
                    try{
                        if(index==0)values.remove(key);else values.put(key,index-1);
                        host.getSharedPreferences("aurora",0).edit().putString(KEY,values.toString()).apply();
                        d.dismiss();changed.run();
                    }catch(org.json.JSONException ignored){}
                }).setNegativeButton("Cancelar",null).create();
        EditMotion.styleDialog(host,dialog);dialog.show();
    }
}
