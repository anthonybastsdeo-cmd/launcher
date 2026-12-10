package com.aurora.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.graphics.drawable.Drawable;
import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

final class InstalledIconPacks {
    private static String loadedPackage="";
    private static Resources resources;
    private static final Map<ComponentName,String> mapping=new HashMap<>();
    private static final String[] ACTIONS={"org.adw.launcher.THEMES","com.novalauncher.THEME","com.anddoes.launcher.THEME","com.teslacoilsw.launcher.THEME"};

    static String selected(Context context){return context.getSharedPreferences("aurora",0).getString("iconPackPackage","");}
    static void choose(Activity activity,Runnable changed){
        SharedPreferences prefs=activity.getSharedPreferences("aurora",0);
        PackageManager packages=activity.getPackageManager();
        Map<String,String> packs=new LinkedHashMap<>();
        packs.put("","Padrão do AURA");
        packs.put("builtin:classic16","AURA Clássico 16 · colorido");
        packs.put("builtin:crystal27","AURA Cristal 27 · vidro");
        for(String action:ACTIONS){
            List<ResolveInfo> resolved=packages.queryIntentActivities(new Intent(action),0);
            for(ResolveInfo item:resolved)if(item.activityInfo!=null){
                String name=item.activityInfo.packageName;
                packs.putIfAbsent(name,item.loadLabel(packages).toString());
            }
        }
        List<String> ids=new ArrayList<>(packs.keySet());
        String[] names=packs.values().toArray(new String[0]);
        android.widget.LinearLayout list=new android.widget.LinearLayout(activity);
        list.setOrientation(android.widget.LinearLayout.VERTICAL);
        int d=Math.round(activity.getResources().getDisplayMetrics().density*12);
        list.setPadding(d,d,d,d);
        AlertDialog dialog=new AlertDialog.Builder(activity).setTitle("Pacotes de ícones")
                .setView(new android.widget.ScrollView(activity){{addView(list);}})
                .setNegativeButton("Cancelar",null).create();
        for(int i=0;i<ids.size();i++){
            String id=ids.get(i);
            android.widget.LinearLayout card=new android.widget.LinearLayout(activity);
            card.setOrientation(android.widget.LinearLayout.VERTICAL);card.setPadding(d,d,d,d);
            card.setBackground(Glass.button(activity,20,0xff365674,selected(activity).equals(id)?94:60));
            android.widget.TextView title=new android.widget.TextView(activity);
            title.setText(names[i]+(selected(activity).equals(id)?"  • Ativo":""));
            title.setTextColor(AuraPalette.INK);title.setTextSize(15);card.addView(title);
            if(SpectrumRoles.builtin(id)){
                android.widget.LinearLayout preview=new android.widget.LinearLayout(activity);
                preview.setPadding(0,d,0,0);
                for(String role:new String[]{"phone","camera","music","files"}){
                    android.widget.ImageView icon=new android.widget.ImageView(activity);
                    icon.setImageDrawable(IconShape.render(activity,SpectrumIcons.forRole(activity,id,role)));
                    icon.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
                    android.widget.LinearLayout.LayoutParams lp=new android.widget.LinearLayout.LayoutParams(0,d*5,1);lp.setMargins(d/4,0,d/4,0);
                    preview.addView(icon,lp);
                }
                card.addView(preview);
            }
            card.setFocusable(true);card.setContentDescription(title.getText());
            card.setOnClickListener(v->{
                prefs.edit().putString("iconPackPackage",id).apply();
                reset();dialog.dismiss();changed.run();
            });
            android.widget.LinearLayout.LayoutParams lp=new android.widget.LinearLayout.LayoutParams(-1,-2);lp.topMargin=d/2;
            list.addView(card,lp);
        }
        EditMotion.styleDialog(activity,dialog);dialog.show();
    }

    static Drawable forComponent(Context context,ComponentName component){
        String chosen=selected(context);
        if(chosen.isEmpty())return null;
        if(SpectrumRoles.builtin(chosen))return SpectrumIcons.forPackage(context,chosen,component.getPackageName());
        if(!chosen.equals(loadedPackage))load(context,chosen);
        if(resources==null)return null;
        String name=mapping.get(component);
        if(name==null)return null;
        try{
            int id=resources.getIdentifier(name,"drawable",chosen);
            if(id==0)id=resources.getIdentifier(name,"mipmap",chosen);
            return id==0?null:resources.getDrawable(id,null);
        }catch(RuntimeException unavailable){return null;}
    }
    static void reset(){loadedPackage="";resources=null;mapping.clear();}
    private static void load(Context context,String name){
        reset();loadedPackage=name;
        try{
            resources=context.getPackageManager().getResourcesForApplication(name);
            int id=resources.getIdentifier("appfilter","xml",name);
            if(id!=0){
                try(XmlResourceParser parser=resources.getXml(id)){parse(parser);}
            }else{
                try(InputStream in=resources.getAssets().open("appfilter.xml")){
                    XmlPullParser parser=Xml.newPullParser();
                    parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL,false);
                    parser.setInput(in,"UTF-8");parse(parser);
                }
            }
        }catch(Exception unavailable){resources=null;mapping.clear();}
    }
    private static void parse(XmlPullParser parser)throws Exception{
        int events=0;
        while(parser.next()!=XmlPullParser.END_DOCUMENT&&events++<160_000&&mapping.size()<20_000){
            if(parser.getEventType()!=XmlPullParser.START_TAG||!"item".equals(parser.getName()))continue;
            String component=parser.getAttributeValue(null,"component");
            String drawable=parser.getAttributeValue(null,"drawable");
            if(component==null||drawable==null||drawable.length()>120)continue;
            if(component.startsWith("ComponentInfo{")&&component.endsWith("}"))
                component=component.substring(14,component.length()-1);
            ComponentName key=ComponentName.unflattenFromString(component);
            if(key!=null)mapping.put(key,drawable);
        }
    }
}
