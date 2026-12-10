package com.aurora.launcher;

import android.app.Activity;
import android.appwidget.*;
import android.content.*;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;
import java.util.LinkedHashSet;
import java.util.Set;

/** Widget IDs belong to the system host. Commit an ID only after binding and configuration. */
final class SystemWidgets {
    private static final int PICK=85, CONFIG=86, BIND=90;
    private final Activity activity;
    private final SharedPreferences prefs;
    private final AppWidgetHost host;
    private final AppWidgetManager manager;

    SystemWidgets(Activity activity, SharedPreferences prefs) {
        this.activity=activity; this.prefs=prefs;
        host=new AppWidgetHost(activity,1307);
        manager=AppWidgetManager.getInstance(activity);
    }

    void listen(boolean on) {
        try { if(on)host.startListening(); else host.stopListening(); }
        catch(RuntimeException unavailable) { /* Some restricted profiles disable hosts. */ }
    }

    void pick() {
        discardPending();
        int id=host.allocateAppWidgetId();
        prefs.edit().putInt("widgetPending",id).apply();
        Intent intent=new Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id);
        try {activity.startActivityForResult(intent,PICK);}
        catch(ActivityNotFoundException | SecurityException missing) {discardPending();message("O seletor de widgets está indisponível.");}
    }

    /** The actual provider preview images are loaded through Android's widget API. */
    void studioPick(Runnable changed){
        java.util.List<AppWidgetProviderInfo> providers=new java.util.ArrayList<>();
        try {providers.addAll(manager.getInstalledProviders());}
        catch(RuntimeException unavailable){pick();return;}
        if(providers.isEmpty()){pick();return;}
        android.content.pm.PackageManager packages=activity.getPackageManager();
        providers.sort(java.util.Comparator.comparing(info->info.loadLabel(packages),String.CASE_INSENSITIVE_ORDER));
        String[] labels=new String[providers.size()];
        for(int i=0;i<labels.length;i++)labels[i]=providers.get(i).loadLabel(packages);
        int density=activity.getResources().getDisplayMetrics().densityDpi;
        LinearLayout body=new LinearLayout(activity);body.setOrientation(LinearLayout.VERTICAL);
        int padding=dp(14);body.setPadding(padding,dp(10),padding,padding);
        android.widget.Spinner spinner=new android.widget.Spinner(activity);
        spinner.setAdapter(new android.widget.ArrayAdapter<>(activity,android.R.layout.simple_spinner_dropdown_item,labels));
        spinner.setContentDescription("Selecionar widget");
        android.widget.ImageView preview=new android.widget.ImageView(activity);preview.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        preview.setBackground(new TileSurface(activity,20,0xff2a415a,65));
        preview.setPadding(dp(10),dp(10),dp(10),dp(10));preview.setContentDescription("Prévia do widget");
        android.widget.TextView detail=new android.widget.TextView(activity);detail.setTextColor(AuraPalette.MUTED);
        detail.setTextSize(13);detail.setPadding(0,dp(10),0,0);
        if(activity.getResources().getConfiguration().screenWidthDp>=600){
            LinearLayout split=new LinearLayout(activity);
            LinearLayout choices=new LinearLayout(activity);choices.setOrientation(LinearLayout.VERTICAL);
            choices.addView(spinner,new LinearLayout.LayoutParams(-1,dp(52)));choices.addView(detail);
            split.addView(choices,new LinearLayout.LayoutParams(0,-2,1));
            split.addView(preview,new LinearLayout.LayoutParams(0,dp(200),1));body.addView(split);
        }else{
            body.addView(spinner,new LinearLayout.LayoutParams(-1,dp(52)));
            body.addView(preview,new LinearLayout.LayoutParams(-1,dp(170)));body.addView(detail);
        }
        spinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(android.widget.AdapterView<?> parent,View view,int index,long id){
                AppWidgetProviderInfo info=providers.get(index);
                android.graphics.drawable.Drawable image=null;
                try{image=info.loadPreviewImage(activity,density);}
                catch(RuntimeException unavailable){}
                boolean realPreview=image!=null;
                if(image==null)try{image=info.loadIcon(activity,density);}catch(RuntimeException ignored){}
                preview.setImageDrawable(image);
                detail.setText((realPreview?"Prévia fornecida pelo aplicativo":"Prévia indisponível · ícone do aplicativo")
                        +"\nTamanho mínimo: "+Math.round(info.minWidth/activity.getResources().getDisplayMetrics().density)
                        +" × "+Math.round(info.minHeight/activity.getResources().getDisplayMetrics().density)+" dp");
            }
            public void onNothingSelected(android.widget.AdapterView<?> parent){}
        });
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(activity).setTitle("Galeria de widgets")
                .setView(body).setNegativeButton("Cancelar",null).setNeutralButton("Seletor Android",(d,i)->pick())
                .setPositiveButton("Adicionar",(d,i)->bindProvider(providers.get(spinner.getSelectedItemPosition()),changed)).create();
        EditMotion.styleDialog(activity,dialog);dialog.show();
    }
    private void bindProvider(AppWidgetProviderInfo info,Runnable changed){
        discardPending();
        int id;
        try{id=host.allocateAppWidgetId();}catch(RuntimeException e){message("Widget indisponível.");return;}
        prefs.edit().putInt("widgetPending",id).apply();
        try{
            if(manager.bindAppWidgetIdIfAllowed(id,info.getProfile(),info.provider,null)){
                result(BIND,Activity.RESULT_OK,false,changed);
                return;
            }
            Intent request=new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER,info.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE,info.getProfile());
            activity.startActivityForResult(request,BIND);
        }catch(RuntimeException failure){discardPending();message("Não foi possível adicionar o widget.");}
    }
    private int dp(float v){return Math.round(v*activity.getResources().getDisplayMetrics().density);}

    boolean result(int code,int status,boolean locked,Runnable changed) {
        if(code!=PICK && code!=CONFIG && code!=BIND)return false;
        int id=prefs.getInt("widgetPending",-1);
        if(id<0)return true;
        if(locked || status!=Activity.RESULT_OK) {discardPending();return true;}
        AppWidgetProviderInfo info=manager.getAppWidgetInfo(id);
        if(info==null){discardPending();return true;}
        if((code==PICK||code==BIND) && info.configure!=null){
            try {host.startAppWidgetConfigureActivityForResult(activity,id,0,CONFIG,null);return true;}
            catch(ActivityNotFoundException | SecurityException missing){discardPending();message("Configuração indisponível.");return true;}
        }
        Set<String> ids=ids(); ids.add(String.valueOf(id));
        prefs.edit().putStringSet("widgetIds",ids).remove("widgetPending").apply();
        changed.run();return true;
    }

    private void discardPending() {
        int id=prefs.getInt("widgetPending",-1);
        if(id>=0){host.deleteAppWidgetId(id);prefs.edit().remove("widgetPending").apply();}
    }

    private Set<String> ids(){return new LinkedHashSet<>(prefs.getStringSet("widgetIds",java.util.Collections.emptySet()));}

    void show(LinearLayout parent, boolean editing,Runnable changed,int availableWidth) {
        for(String key:ids()){
            int id=Integer.parseInt(key);
            AppWidgetProviderInfo info=manager.getAppWidgetInfo(id);
            if(info==null)continue;
            int width=Math.max(80,availableWidth);
            float density=activity.getResources().getDisplayMetrics().density;
            int height=prefs.getInt("widgetHeight"+id,Math.min(320,Math.max(64,(int)(info.minHeight/density))));
            AppWidgetHostView widget=host.createView(activity,id,info);
            widget.updateAppWidgetSize(null,width,height,width,height);
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,Math.round(height*density));
            size.topMargin=Math.round(10*density);
            if(prefs.getBoolean("widgetNoMargin"+id,false))widget.setPadding(0,0,0,0);
            parent.addView(widget,size);
            if(editing) {
                android.widget.Button edit=new android.widget.Button(activity);
                edit.setText("Editar "+info.loadLabel(activity.getPackageManager()));
                edit.setOnClickListener(v->new android.app.AlertDialog.Builder(activity).setTitle("Widget")
                        .setItems(new String[]{"Compacto","Médio","Grande",prefs.getBoolean("widgetNoMargin"+id,false)?"Restaurar margens":"Sem margens","Remover da Home"},(d,i)->{
                            if(i==4){Set<String> ids=ids();ids.remove(key);prefs.edit().putStringSet("widgetIds",ids).remove("widgetHeight"+id).remove("widgetNoMargin"+id).apply();host.deleteAppWidgetId(id);}
                            else if(i==3)prefs.edit().putBoolean("widgetNoMargin"+id,!prefs.getBoolean("widgetNoMargin"+id,false)).apply();
                            else prefs.edit().putInt("widgetHeight"+id,new int[]{80,152,240}[i]).apply();
                            changed.run();
                        }).show());
                parent.addView(edit);
            }
        }
    }
    private void message(String text){Toast.makeText(activity,text,Toast.LENGTH_SHORT).show();}
}
