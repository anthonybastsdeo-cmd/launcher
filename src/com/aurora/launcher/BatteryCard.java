package com.aurora.launcher;
import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.os.BatteryManager;
import android.view.*;
import android.widget.*;

/** Estado da bateria do celular, legível de relance: anel, porcentagem grande e carregamento com raio. Sem permissão. */
final class BatteryCard extends LinearLayout {
    private final Activity activity;
    private final TextView value,status;
    private final Ring ring;
    private boolean registered;
    private final BroadcastReceiver listener=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent data){update(data);}
    };

    BatteryCard(Activity a){
        super(a);activity=a;
        setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);
        int d=dp(16);setPadding(d,dp(12),d,dp(12));
        setBackground(PanelMaterial.surface(a,26));
        ring=new Ring(a);
        addView(ring,new LayoutParams(dp(72),dp(72)));
        LinearLayout words=new LinearLayout(a);
        words.setOrientation(VERTICAL);
        words.setPadding(dp(16),0,0,0);
        TextView title=new TextView(a);title.setText("Bateria do celular");title.setTextSize(13);title.setTextColor(AuraPalette.MUTED);
        words.addView(title);
        value=new TextView(a);value.setText("—");value.setTextSize(36);value.setTextColor(AuraPalette.INK);
        value.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
        value.setIncludeFontPadding(false);
        words.addView(value);
        status=new TextView(a);status.setTextSize(14);status.setTextColor(AuraPalette.MUTED);
        words.addView(status);
        addView(words,new LayoutParams(0,-2,1));
    }

    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        try{
            IntentFilter filter=new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent data=android.os.Build.VERSION.SDK_INT>=33?activity.registerReceiver(listener,filter,Context.RECEIVER_NOT_EXPORTED):activity.registerReceiver(listener,filter);
            registered=true;update(data);
        }catch(RuntimeException denied){update(null);}
    }

    @Override protected void onDetachedFromWindow(){
        if(registered){try{activity.unregisterReceiver(listener);}catch(IllegalArgumentException ignored){}registered=false;}
        super.onDetachedFromWindow();
    }

    private void update(Intent data){
        if(data==null)return;
        int level=data.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=data.getIntExtra(BatteryManager.EXTRA_SCALE,-1);
        if(level<0||scale<=0)return;
        int percentage=Math.max(0,Math.min(100,Math.round(level*100f/scale)));
        int state=data.getIntExtra(BatteryManager.EXTRA_STATUS,-1);
        boolean full=state==BatteryManager.BATTERY_STATUS_FULL;
        boolean charging=state==BatteryManager.BATTERY_STATUS_CHARGING||full;
        int color=BatteryState.color(percentage,charging);
        value.setText(percentage+"%");
        status.setText(BatteryState.text(percentage,charging,full));
        status.setTextColor(color);
        ring.set(percentage,color,charging);
        setContentDescription("Bateria do celular "+percentage+" por cento, "+BatteryState.text(percentage,charging,full).toLowerCase());
    }

    private int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}

    private final class Ring extends View{
        private int percent=-1,color=0xfff2f6ff;private boolean charging;
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF box=new RectF();
        private final Path bolt=new Path();
        Ring(Context c){super(c);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        void set(int percent,int color,boolean charging){
            if(percent==this.percent&&color==this.color&&charging==this.charging)return;
            this.percent=percent;this.color=color;this.charging=charging;invalidate();
        }
        @Override protected void onDraw(Canvas c){
            float stroke=dp(7),inset=stroke/2f+1f;
            box.set(inset,inset,getWidth()-inset,getHeight()-inset);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(stroke);paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(0x33ffffff);c.drawArc(box,0,360,false,paint);
            if(percent>0){paint.setColor(color);c.drawArc(box,-90,360f*percent/100f,false,paint);}
            if(charging){
                float cx=getWidth()/2f,cy=getHeight()/2f,u=getWidth()*.2f;
                bolt.reset();
                bolt.moveTo(cx+u*.2f,cy-u*1.2f);bolt.lineTo(cx-u*.7f,cy+u*.15f);bolt.lineTo(cx-u*.05f,cy+u*.15f);
                bolt.lineTo(cx-u*.2f,cy+u*1.2f);bolt.lineTo(cx+u*.7f,cy-u*.15f);bolt.lineTo(cx+u*.05f,cy-u*.15f);bolt.close();
                paint.setStyle(Paint.Style.FILL);paint.setColor(color);c.drawPath(bolt,paint);
            }
        }
    }
}
