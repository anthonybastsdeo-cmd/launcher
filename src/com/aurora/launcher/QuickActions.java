package com.aurora.launcher;
import android.app.Activity;
import android.app.DownloadManager;
import android.content.Intent;
import android.provider.AlarmClock;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.*;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/** AURA quick actions use documented Android intents; no automatic device changes. */
final class QuickActions {
    static final class Action {
        final String label,role,terms;
        final Intent intent;
        Action(String l,String r,String t,Intent i){label=l;role=r;terms=t;intent=i;}
        boolean matches(String q){
            return !q.isEmpty()&&(AppCatalog.normalize(label+" "+terms).contains(q));
        }
    }
    static List<Action> actions(){
        List<Action> a=new ArrayList<>();
        a.add(new Action("Temporizadores","clock","timer contagem",new Intent(AlarmClock.ACTION_SHOW_TIMERS)));
        a.add(new Action("Alarmes","alarm","despertador relogio",new Intent(AlarmClock.ACTION_SHOW_ALARMS)));
        a.add(new Action("Calculadora","calculator","contas matematica",Intent.makeMainSelectorActivity(Intent.ACTION_MAIN,Intent.CATEGORY_APP_CALCULATOR)));
        a.add(new Action("Câmera","camera","foto fotografia",new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)));
        a.add(new Action("Downloads","downloads","arquivos baixados",new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)));
        a.add(new Action("Bateria","health","energia economia carga",new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)));
        return a;
    }
    static void open(Activity a,Action action,View source){
        if(a instanceof MainActivity){
            if(!((MainActivity)a).jarvisCanAct())return;
            ((MainActivity)a).jarvisOpenScreen(new Intent(action.intent),source);
        }
    }
    static View card(Activity activity){
        LinearLayout body=new LinearLayout(activity);body.setOrientation(LinearLayout.VERTICAL);
        int d=Math.round(activity.getResources().getDisplayMetrics().density*8);
        body.setPadding(d*2,d*2,d*2,d);
        body.setBackground(PanelMaterial.surface(activity,27));
        TextView title=new TextView(activity);title.setText("Atalhos rápidos");title.setTextColor(AuraPalette.INK);title.setTextSize(17);
        body.addView(title);
        List<Action> actions=actions();
        for(int i=0;i<actions.size();i+=3){
            LinearLayout row=new LinearLayout(activity);
            for(int j=i;j<Math.min(i+3,actions.size());j++){
                Action action=actions.get(j);
                LinearLayout cell=new LinearLayout(activity);cell.setOrientation(LinearLayout.VERTICAL);cell.setGravity(Gravity.CENTER);
                cell.setPadding(d,d,d,d);cell.setMinimumHeight(d*10);
                ImageView icon=new ImageView(activity);
                android.graphics.drawable.Drawable image=SpectrumIcons.forRole(activity,"builtin:crystal27",action.role);
                icon.setImageDrawable(IconShape.render(activity,image));cell.addView(icon,new LinearLayout.LayoutParams(d*4,d*4));
                TextView name=new TextView(activity);name.setText(action.label);name.setTextColor(AuraPalette.INK);name.setTextSize(12);name.setGravity(Gravity.CENTER);
                cell.addView(name,new LinearLayout.LayoutParams(-1,-2));
                cell.setBackground(Glass.button(activity,18,0xff2e485e,52));cell.setFocusable(true);cell.setContentDescription(action.label);
                cell.setOnClickListener(v->open(activity,action,v));Press.apply(cell);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);lp.setMargins(d/3,d,d/3,0);row.addView(cell,lp);
            }
            body.addView(row,new LinearLayout.LayoutParams(-1,-2));
        }
        return body;
    }
}
