package com.aurora.launcher;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.PixelFormat;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The user starts this microphone session while AURA is visible. All UI state lives on main. */
public final class JarvisVoiceService extends Service {
    static final String MODE="jarvisVoiceScope";
    static final int OFF=0, HOME=1, EVERYWHERE=2;
    private static final String CHANNEL="jarvis_voice", STOP="jarvis.voice.PAUSE";
    private static final int ID=134;
    private static WeakReference<MainActivity> host=new WeakReference<>(null);
    private static JarvisVoiceService instance;
    private static boolean starting;
    private final Handler main=new Handler(Looper.getMainLooper());
    private static final ExecutorService capture=Executors.newSingleThreadExecutor();
    private final JarvisLocalSpeech transcription=new JarvisLocalSpeech();
    private JarvisVoiceAudio audio;
    private int session,clarifications;
    private JarvisVoiceBadge badge;
    private WindowManager overlayWindow;
    private List<AppCatalog.Entry> matches=Collections.emptyList();
    private String pendingWords="",pendingId="";
    private final Runnable clearBadge=()->{
        hide();pendingId="";pendingWords="";
        getSystemService(NotificationManager.class).cancel(ID+1);
    };
    private final Runnable retryEmpty=()->{hide();matches=Collections.emptyList();if(audio!=null)audio.reset();};
    private final BroadcastReceiver screenEvents=new BroadcastReceiver(){
        public void onReceive(Context c,Intent i){if(Intent.ACTION_SCREEN_OFF.equals(i.getAction()))suspend();else refresh();}
    };
    static void sync(MainActivity a){
        host=new WeakReference<>(a);
        int mode=a.getSharedPreferences("aurora",0).getInt(MODE,OFF);
        if(instance!=null){instance.refresh();return;}
        if(starting||mode==OFF||!a.voiceCanStart()||!JarvisVoiceModel.ready(a)
                ||a.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)return;
        try{starting=true;a.startForegroundService(new Intent(a,JarvisVoiceService.class));}
        catch(RuntimeException denied){starting=false;Toast.makeText(a,"Abra os ajustes de voz para retomar a escuta.",Toast.LENGTH_SHORT).show();}
    }
    static void detached(MainActivity a){
        if(host.get()==a){host.clear();if(instance!=null)instance.refresh();}
    }
    static void accept(MainActivity a,String token){
        JarvisVoiceService s=instance;
        if(s==null||token==null||!token.equals(s.pendingId)||token.isEmpty()||!a.voiceCanStart())return;
        String words=s.pendingWords;s.clearBadge.run();a.openVoiceQuestion(words);
    }
    public IBinder onBind(Intent intent){return null;}
    private SharedPreferences prefs(){return getSharedPreferences("aurora",0);}
    public void onCreate(){
        super.onCreate();instance=this;starting=false;
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Jarvis por voz",NotificationManager.IMPORTANCE_LOW));
        IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);f.addAction(Intent.ACTION_USER_PRESENT);f.addAction(Intent.ACTION_SCREEN_ON);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(screenEvents,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(screenEvents,f);
    }
    public int onStartCommand(Intent i,int flags,int startId){
        try{
            Notification n=notification("Diga “E aí, Jarvis” quando o aparelho estiver desbloqueado.");
            if(Build.VERSION.SDK_INT>=30)startForeground(ID,n,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
            else startForeground(ID,n);
        }catch(RuntimeException denied){disable("O Android não autorizou a escuta.");return START_NOT_STICKY;}
        if(i!=null&&STOP.equals(i.getAction())){disable("Escuta pausada");return START_NOT_STICKY;}
        refresh();return START_NOT_STICKY;
    }
    private Notification notification(String text){
        PendingIntent stop=PendingIntent.getService(this,134,new Intent(this,JarvisVoiceService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE);
        Intent open=new Intent(this,MainActivity.class).addCategory(Intent.CATEGORY_HOME);
        PendingIntent back=PendingIntent.getActivity(this,134,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Jarvis por voz").setContentText(text).setContentIntent(back).setOngoing(true)
            .addAction(new Notification.Action.Builder(null,"Pausar",stop).build()).build();
    }
    private void disable(String reason){prefs().edit().putInt(MODE,OFF).apply();suspend();stopSelf();Toast.makeText(this,reason,Toast.LENGTH_LONG).show();}
    private boolean unlocked(){
        PowerManager p=getSystemService(PowerManager.class);KeyguardManager k=getSystemService(KeyguardManager.class);
        if(!p.isInteractive()||k.isKeyguardLocked())return false;
        MainActivity a=host.get();
        if(getSharedPreferences("aurora_gate",0).getInt("mode",0)!=0)
            return a!=null&&a.voiceGateOpen();
        return true;
    }
    private boolean enabledNow(){
        if(!unlocked()||checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)return false;
        int mode=prefs().getInt(MODE,OFF);MainActivity a=host.get();
        if(a!=null && a.voiceVisible())return mode!=OFF && a.voiceHomeReady();
        return mode==EVERYWHERE && Settings.canDrawOverlays(this);
    }
    private void refresh(){
        int mode=prefs().getInt(MODE,OFF);
        if(mode==OFF){suspend();stopSelf();return;}
        if(mode==EVERYWHERE&&!Settings.canDrawOverlays(this)){disable("Permita a sobreposição para retomar em outros apps.");return;}
        if(!enabledNow()){
            suspend();MainActivity a=host.get();
            if(mode==HOME&&(a==null||!a.voiceVisible()))stopSelf();
            return;
        }
        if(audio!=null)return;
        final int ticket=++session;
        audio=new JarvisVoiceAudio(this,new JarvisVoiceAudio.Events(){
            private void post(Runnable r){main.post(()->{if(ticket==session&&enabledNow())r.run();});}
            public void listening(){post(()->{clarifications=0;main.removeCallbacks(clearBadge);pendingId="";pendingWords="";show("Ouvindo","",1);});}
            public void level(float v){post(()->{if(badge!=null)badge.level(v);});}
            public void partial(String s){post(()->show("Ouvindo",s,1));}
            public void result(String words,byte[] pcm){post(()->{
                show("Entendendo",words,2);
                transcription.decode(JarvisVoiceService.this,pcm,local->{
                    if(ticket==session&&enabledNow())command(local.isEmpty()?words:local);
                });
            });}
            public void timeout(){post(retryEmpty);}
            public void failed(){post(()->disable("O microfone ou o modelo ficou indisponível. Ative a escuta novamente em Voz."));}
        });
        capture.execute(audio);
    }
    private void suspend(){
        ++session;if(audio!=null)audio.stop();audio=null;
        transcription.cancel();main.removeCallbacks(clearBadge);main.removeCallbacks(retryEmpty);
        matches=Collections.emptyList();clearBadge.run();
    }
    private void command(String words){
        String q=VoiceCommandText.request(words);
        if(q.isEmpty()||q.equals("a")||q.equals("e")||q.equals("ai")||q.equals("vis")){
            if(clarifications++>=1){retryEmpty.run();return;}
            show("Ouvindo","Diga seu pedido",1);audio.follow();return;
        }
        if(VoiceCommandText.cancel(q)){retryEmpty.run();return;}
        MainActivity a=host.get();
        if(!matches.isEmpty()){
            ArrayList<String> labels=new ArrayList<>();for(AppCatalog.Entry e:matches)labels.add(e.label);
            List<Integer> ix=JarvisDeviceIntent.match(q,labels);
            int pick=ix.size()==1?ix.get(0):Arrays.asList("primeiro","segundo","terceiro").indexOf(q.replaceFirst("^o ",""));
            if(pick>=0&&pick<matches.size()){AppCatalog.Entry e=matches.get(pick);matches=Collections.emptyList();launchApp(e);return;}
            if(clarifications++>=2){retryEmpty.run();return;}
            show("Qual aplicativo?",android.text.TextUtils.join(" ou ",labels),1);audio.follow();return;
        }
        JarvisDeviceIntent req=JarvisDeviceIntent.read(q);
        if(req!=null&&a!=null&&a.jarvisCanAct()&&(req.action==JarvisDeviceIntent.Action.APP||req.action==JarvisDeviceIntent.Action.ACTIVATE)){
            JarvisDeviceTools.Outcome out=JarvisDeviceTools.evaluate(a,req);
            if(out.choices.size()==1){launchApp(out.choices.get(0));return;}
            if(out.choices.size()>1){
                matches=new ArrayList<>(out.choices.subList(0,Math.min(3,out.choices.size())));
                ArrayList<String> labels=new ArrayList<>();for(AppCatalog.Entry app:matches)labels.add(app.label);
                show("Qual aplicativo?",android.text.TextUtils.join(" ou ",labels),1);audio.follow();return;
            }
            if(out.intent!=null){launch(out.intent,words);return;}
            if(!a.jarvisApps().isEmpty()){feedBack(out.text);return;}
        }
        if(a!=null&&a.voiceHomeReady()){finishIsland();a.openVoiceQuestion(words);return;}
        pendingId=UUID.randomUUID().toString();pendingWords=words;
        launch(new Intent(this,MainActivity.class).addCategory(Intent.CATEGORY_HOME).putExtra("jarvisVoiceToken",pendingId),words);
    }
    private void launchApp(AppCatalog.Entry e){
        launch(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(e.component),e.label);
    }
    private void feedBack(String message){show("Comando",message,0);main.postDelayed(retryEmpty,3500);}
    private void launch(Intent intent,String name){
        if(!enabledNow()){suspend();return;}
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        boolean attempted=false;
        try{
            startActivity(intent);attempted=true;
            MainActivity a=host.get();
            if(a!=null&&a.voiceHomeReady()){finishIsland();if(audio!=null)audio.reset();return;}
        }catch(RuntimeException ignored){}
        // Some Android versions require a user gesture for background launches.
        show("Abrir",name,2);
        if(Build.VERSION.SDK_INT<33||checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED){
            PendingIntent tap=PendingIntent.getActivity(this,135,intent,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            Notification fallback=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_btn_speak_now)
                    .setContentTitle("Jarvis · Abrir").setContentText(name).setContentIntent(tap)
                    .setOnlyAlertOnce(true).setTimeoutAfter(8000).setAutoCancel(true).build();
            getSystemService(NotificationManager.class).notify(ID+1,fallback);
        }
        if(badge!=null)badge.setOnClickListener(v->{if(unlocked())try{startActivity(intent);}catch(RuntimeException ignored){}hide();});
        if(attempted){JarvisVoiceBadge launchBadge=badge;main.postDelayed(()->{if(badge==launchBadge && badge!=null && badge.hasOnClickListeners())hide();},1600);}
        main.postDelayed(clearBadge,8000);if(audio!=null)audio.reset();
    }
    private void show(String state,String text,int motion){
        if(!enabledNow())return;
        if(badge==null){
            MainActivity a=host.get();
            if(a!=null&&a.voiceHomeReady()){
                badge=new JarvisVoiceBadge(a);
                FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
                p.topMargin=dp(8)+a.voiceTopInset();
                ((FrameLayout)a.findViewById(android.R.id.content)).addView(badge,p);
            }else{
                if(!Settings.canDrawOverlays(this))return;
                Context ui=this;
                if(Build.VERSION.SDK_INT>=30){
                    android.view.Display d=getSystemService(android.hardware.display.DisplayManager.class).getDisplay(0);
                    if(d!=null)ui=createDisplayContext(d).createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,null);
                }
                badge=new JarvisVoiceBadge(ui);overlayWindow=ui.getSystemService(WindowManager.class);
                WindowManager.LayoutParams p=new WindowManager.LayoutParams(-2,-2,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
                p.gravity=Gravity.CENTER_HORIZONTAL|Gravity.TOP;p.y=dp(10);
                try{overlayWindow.addView(badge,p);}catch(RuntimeException e){badge=null;overlayWindow=null;return;}
            }
        }
        if(retracting){badge.animate().cancel();badge.setScaleX(1);badge.setScaleY(1);badge.setAlpha(1);retracting=false;}
        badge.setOnClickListener(null);badge.show(state,text,motion);
    }
    private int dp(int x){return Math.round(getResources().getDisplayMetrics().density*x);}
    private boolean retracting;
    private void finishIsland(){
        JarvisVoiceBadge closing=badge;
        if(closing==null)return;
        retracting=true;
        if(!closing.retract(()->{if(retracting && badge==closing)hide();}))hide();
    }
    private void hide(){
        retracting=false;
        if(badge==null)return;
        if(overlayWindow!=null){try{overlayWindow.removeViewImmediate(badge);}catch(RuntimeException ignored){}}
        else if(badge.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)badge.getParent()).removeView(badge);
        badge=null;overlayWindow=null;
    }
    public void onDestroy(){if(instance==this)instance=null;starting=false;suspend();unregisterReceiver(screenEvents);stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
}
