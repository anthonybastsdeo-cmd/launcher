package com.aurora.launcher;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.*;

final class JarvisVoiceSetup {
    static final int MIC=184,OVERLAY=185,NOTICES=186;
    private final MainActivity host;
    private int requested;
    private boolean installing;
    JarvisVoiceSetup(MainActivity a){host=a;}
    void show(){
        int saved=host.getSharedPreferences("aurora",0).getInt(JarvisVoiceService.MODE,0);
        String[] choices={"Desativada","Na tela inicial","Na tela inicial e sobre outros apps"};
        new AlertDialog.Builder(host).setTitle("Ativação por “E aí, Jarvis”")
            .setSingleChoiceItems(choices,saved,(d,ix)->{d.dismiss();select(ix);})
            .setNegativeButton("Voltar",null).show();
    }
    private void select(int mode){
        requested=mode;
        if(mode==0){save();return;}
        if(!JarvisVoiceModel.ready(host)){
            new AlertDialog.Builder(host).setTitle("Baixar voz em português?")
                .setMessage("Download único de 32,5 MB. Depois, a chamada e o reconhecimento do pedido funcionam no celular. O microfone fica ativo no modo escolhido enquanto o aparelho estiver desbloqueado.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Baixar", (d,w)->download()).show();return;
        }
        permissions();
    }
    private void download(){
        if(installing)return;installing=true;
        ProgressDialog dialog=new ProgressDialog(host);dialog.setTitle("Português do Jarvis");dialog.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
        dialog.setMax(100);dialog.setCancelable(false);dialog.show();
        Context c=host.getApplicationContext();
        new Thread(()->{
            boolean ok=false;
            try{JarvisVoiceModel.install(c,p->host.runOnUiThread(()->{if(dialog.isShowing())dialog.setProgress(p);}));ok=true;}catch(Exception ignored){}
            final boolean installed=ok;
            host.runOnUiThread(()->{
                installing=false;if(host.isFinishing()||host.isDestroyed())return;
                dialog.dismiss();if(installed)permissions();else note("Download incompleto. Confira a conexão e o espaço livre e tente de novo.");
            });
        },"Jarvis-modelo").start();
    }
    private void permissions(){
        if(host.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            host.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},MIC);return;
        }
        if(requested==2&&!Settings.canDrawOverlays(host)){
            try{host.startActivityForResult(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+host.getPackageName())),OVERLAY);}
            catch(RuntimeException e){note("Sobreposição indisponível. Você pode escolher apenas a tela inicial.");}return;
        }
        if(android.os.Build.VERSION.SDK_INT>=33&&host.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            host.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTICES);return;
        }
        save();
    }
    void returned(int request,boolean granted){
        if(requested==0)return;
        if(request==NOTICES){save();return;}
        if(!granted){note("A permissão solicitada é necessária para esse modo.");return;}
        permissions();
    }
    private void save(){
        host.getSharedPreferences("aurora",0).edit().putInt(JarvisVoiceService.MODE,requested).apply();
        JarvisVoiceService.sync(host);
        note(requested==0?"Escuta desativada.":"Ativado. Feche o painel e diga “E aí, Jarvis”.");
    }
    private void note(String text){Toast.makeText(host,text,Toast.LENGTH_LONG).show();}
}
