package com.aurora.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ActivityManager;
import android.os.PowerManager;
import android.view.Choreographer;
import android.widget.TextView;

final class InterfaceProbe implements Choreographer.FrameCallback {
    private final TextView result;
    private long first,last,worst;
    private int frames;
    private boolean active=true;
    private InterfaceProbe(TextView result){this.result=result;}

    static void show(Activity activity){
        String device=activity.getResources().getConfiguration().screenWidthDp+" × "
                +activity.getResources().getConfiguration().screenHeightDp+" dp · "
                +activity.getResources().getDisplayMetrics().densityDpi+" dpi";
        ActivityManager am=activity.getSystemService(ActivityManager.class);
        PowerManager pm=activity.getSystemService(PowerManager.class);
        TextView text=new TextView(activity);
        text.setPadding(34,20,34,20);
        text.setTextColor(AuraPalette.INK);text.setTextSize(16);
        text.setText(device+"\n\nMemória reduzida: "+(am!=null&&am.isLowRamDevice()?"sim":"não")
                +"\nEconomia de energia: "+(pm!=null&&pm.isPowerSaveMode()?"sim":"não")
                +"\n\nMedindo os intervalos da interface…");
        InterfaceProbe probe=new InterfaceProbe(text);
        AlertDialog dialog=new AlertDialog.Builder(activity).setTitle("Diagnóstico do AURA")
                .setView(text).setPositiveButton("Concluir",null).create();
        dialog.setOnDismissListener(d->probe.stop());
        EditMotion.styleDialog(activity,dialog);
        dialog.show();
        Choreographer.getInstance().postFrameCallback(probe);
    }
    @Override public void doFrame(long now){
        if(!active)return;
        if(first==0)first=now;
        if(last!=0){frames++;worst=Math.max(worst,now-last);}
        last=now;
        if(now-first>=2_000_000_000L){
            float cadence=frames*1_000_000_000f/(now-first);
            result.append(String.format(java.util.Locale.forLanguageTag("pt-BR"),
                    "\n\nCadência estimada: %.1f callbacks/s\nMaior intervalo: %.1f ms\nMedição de 2 s desta janela.",cadence,worst/1_000_000f));
            active=false;
        }else Choreographer.getInstance().postFrameCallback(this);
    }
    private void stop(){
        active=false;Choreographer.getInstance().removeFrameCallback(this);
    }
}
