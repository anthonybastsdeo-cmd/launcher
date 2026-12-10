package com.aurora.launcher;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.ActivityOptions;
import android.app.AlarmManager;
import android.app.role.RoleManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.ColorMatrix;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import android.app.AlertDialog;
import android.content.ClipData;
import android.view.DragEvent;
import android.view.HapticFeedbackConstants;
import android.view.ViewConfiguration;
import android.graphics.ColorMatrixColorFilter;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public final class MainActivity extends Activity {
    private enum Screen { LOCK, HOME, APPS, SETTINGS, SEARCH, CONTROLS, NOTICES, TODAY }

    private static final int PHOTO_REQUEST = 40;
    private static final int HOME_REQUEST = 41;
    private static final int INK = AuraPalette.INK;
    private static final int ACCENT = AuraPalette.ACCENT;
    private static final int SECONDARY = AuraPalette.MUTED;
    private static final int TINT = 0xff344657;
    private static final Locale PORTUGUESE = Locale.forLanguageTag("pt-BR");

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Runnable pulse = new Runnable() {
        @Override public void run() {
            updateReadouts();
            if(resumed&&hasWindowFocus()&&weather!=null&&screen==Screen.HOME&&!editing)weather.maybeRefresh();
            long interval = screen==Screen.LOCK && preferences.getBoolean("clockSeconds",false) ? 1000 : 60000;
            handler.postDelayed(this, interval - System.currentTimeMillis() % interval);
        }
    };

    private SharedPreferences preferences;
    private AppCatalog catalog;
    private List<AppCatalog.Entry> apps = Collections.emptyList();
    private Screen screen;
    private Screen settingsReturn = Screen.HOME;
    private GestureFrame content;
    private ImageView wallpaper;
    private ImageView spatialForeground;
    private View scrim;
    private Glass.Clock glassClock;
    private Glass.Clock homeClock, priorHomeClock;
    private TextView date;
    private TextView battery;
    private TextView alarm;
    private TextView railTime, railDate, dayNumber, dayName, monthName;
    private TextView previousRailTime, previousRailDate, previousDayNumber, previousDayName, previousMonthName;
    private int tileWidthDp=58;
    private Backdrop backdrop;
    private SpatialScene spatial;
    private AtmosphereView rain;
    private WeatherPanel weather;
    private boolean resumed;
    private boolean foregroundLock;
    private int foregroundChange;
    private static final int FOREGROUND_REQUEST=89;
    private LockStyle lockStyle;
    private HomeApps homeApps;
    private DockApps dockApps;
    private TouchWave wave;
    private boolean editing;
    private ArrayList<Bundle> removedShortcuts = new ArrayList<>();
    private boolean batchEditing;
    private final Set<String> selectedApps=new LinkedHashSet<>();
    private String resizingApp;
    private Screen photoOrigin = Screen.HOME;
    private int strength;
    private boolean reducedMotion;
    private Rect launchOrigin;
    private AppLaunchPortal appPortal;
    private String launchKey;
    private Screen launchScreen;
    private boolean leftAfterLaunch;
    private android.graphics.Bitmap returnIcon;
    private ImageView returning;
    private Gate gate;
    private SystemWidgets widgets;
    private AppMenu menus;
    private boolean locked;
    private boolean waking;
    private int page;
    private int pageCount;
    private ScreenMotion motion;
    private Screen fromScreen;
    private Glass.Clock priorGlassClock;
    private TextView priorDate, priorBattery, priorAlarm;
    private View lastAnchor;
    private JarvisPanel jarvis;
    private JarvisVoiceSetup voiceSetup;
    boolean voiceVisible(){return resumed;}
    boolean voiceGateOpen(){return screen!=Screen.LOCK && jarvisCanAct();}
    boolean voiceCanStart(){return resumed && voiceGateOpen();}
    boolean voiceHomeReady(){return voiceCanStart() && screen==Screen.HOME && jarvis==null && hasWindowFocus() && !editing;}
    int voiceTopInset(){return content==null?0:content.getPaddingTop();}
    void showVoiceSetup(){voiceSetup.show();}
    void openVoiceQuestion(String words){
        if(!voiceCanStart()||words==null||words.isEmpty())return;
        openJarvis();if(jarvis!=null)jarvis.submitVoice(words);
    }
    private void syncVoice(){
        if(preferences==null||screen==null||isDestroyed()||isFinishing())return;
        String token=getIntent().getStringExtra("jarvisVoiceToken");
        if(token!=null && voiceCanStart()){getIntent().removeExtra("jarvisVoiceToken");JarvisVoiceService.accept(this,token);}
        JarvisVoiceService.sync(this);
    }
    private final android.content.BroadcastReceiver powerEvents = new android.content.BroadcastReceiver() {
        @Override public void onReceive(android.content.Context context, Intent event) {
            if (Intent.ACTION_SCREEN_OFF.equals(event.getAction())) {
                waking = true;
                preferences.edit().putBoolean("awaitingWakeUnlock",true).apply();
                locked = gate.enabled();
                if (jarvis != null) jarvis.close();
                gate.cancel();
                if(appPortal!=null)appPortal.reset();
                leftAfterLaunch = false;
                launchOrigin = null;
                returnIcon=null;
                if(returning!=null) {content.getOverlay().remove(returning);returning=null;}
                screen = Screen.LOCK;
                editing = false;
                render();
                recreate(); // Dispose popups and dialogs that belong to the previous session.
            } else if (screen == Screen.LOCK && waking) {
                waking = false;
                revealLock();
            }
        }
    };

    private void revealLock() {
        if (content==null) return;
        View view = content.getChildAt(0);
        if (shouldAnimate() && view != null) {
            view.setAlpha(.65f);
            view.animate().alpha(1).setDuration(250).start();
        }
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = getSharedPreferences("aurora", MODE_PRIVATE);
        voiceSetup=new JarvisVoiceSetup(this);
        if(!preferences.getBoolean("expressiveMotionMigrated",false)){
            SharedPreferences.Editor migration=preferences.edit().putBoolean("expressiveMotionMigrated",true);
            if(preferences.getInt("openMotion",0)==0)migration.putInt("openMotion",5);
            if(preferences.getInt("closeMotion",0)==0)migration.putInt("closeMotion",5);
            migration.apply();
        }
        strength = preferences.getInt("glass", 35);
        gate = new Gate(this);
        widgets = new SystemWidgets(this,preferences);
        menus = new AppMenu(this, preferences);
        homeApps = new HomeApps(this, preferences);
        dockApps = new DockApps(this, preferences);
        lockStyle = new LockStyle(this, preferences);
        QuickPanel.restoreBrightness(this, preferences);
        reducedMotion = preferences.getBoolean("reduceMotion", false);
        catalog = new AppCatalog(this);
        weather=new WeatherPanel(this,preferences,this::render);
        screen = state == null ? initialScreen(getIntent())
                : Screen.valueOf(state.getString("screen", Screen.HOME.name()));
        if (state != null) {
            if (state.containsKey("removedShortcuts")) removedShortcuts = state.getParcelableArrayList("removedShortcuts");
            settingsReturn = Screen.valueOf(state.getString("settingsReturn", Screen.HOME.name()));
            photoOrigin = Screen.valueOf(state.getString("photoOrigin", Screen.HOME.name()));
            editing = state.getBoolean("editing") && screen == Screen.HOME;
            foregroundLock=state.getBoolean("foregroundLock",false);
        }
        locked = gate.enabled();
        if(preferences.getBoolean("awaitingWakeUnlock",false))screen=Screen.LOCK;
        waking = screen == Screen.LOCK;
        if (locked) { screen = Screen.LOCK; editing = false; }
        android.content.IntentFilter filter = new android.content.IntentFilter(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(powerEvents, filter);
        createRoot();
        render();
    }

    private Screen initialScreen(Intent intent) {
        return intent.hasCategory(Intent.CATEGORY_HOME) ? Screen.HOME : Screen.LOCK;
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);handler.post(this::syncVoice);
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            if(!locked && screen!=Screen.LOCK){
                if(appPortal!=null&&appPortal.active()&&appPortal.launched()&&screen!=Screen.HOME){
                    screen=Screen.HOME;editing=false;render();
                }else if(reversePendingLaunch()){
                    // Home cancels an app before the delayed launch.
                }else navigate(Screen.HOME);
            }
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putString("screen", screen.name());
        state.putString("settingsReturn", settingsReturn.name());
        state.putString("photoOrigin", photoOrigin.name());
        state.putBoolean("editing", editing);
        state.putParcelableArrayList("removedShortcuts", removedShortcuts);
        state.putBoolean("foregroundLock",foregroundLock);
        super.onSaveInstanceState(state);
    }

    @Override protected void onStart() {super.onStart(); widgets.listen(true);}
    @Override protected void onStop() {widgets.listen(false); super.onStop();}

    @Override protected void onResume() {
        super.onResume();
        resumed=true;handler.post(this::syncVoice);
        updateSpatial();
        if(weather!=null&&screen==Screen.HOME)weather.maybeRefresh();
        if(preferences.getBoolean("awaitingWakeUnlock",false) && screen!=Screen.LOCK){
            locked=gate.enabled();screen=Screen.LOCK;editing=false;render();
        }
        updateReadouts();
        handler.removeCallbacks(pulse);
        handler.postDelayed(pulse, 1000);
        boolean portalReturn=appPortal!=null&&appPortal.resume(!locked && screen!=Screen.LOCK && shouldAnimate()
                && (!appPortal.launched() || preferences.getInt("closeMotion",5)==5));
        if(portalReturn){
            leftAfterLaunch=false;launchOrigin=null;returnIcon=null;
        }else if(leftAfterLaunch&&!locked){
            animateReturn();
        }
        worker.execute(() -> {
            List<AppCatalog.Entry> loaded = catalog.load();
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                boolean changed = !sameApps(apps, loaded);
                apps = loaded;
                if (changed && (screen == Screen.HOME || screen == Screen.APPS)) {
                    render();
                }
            });
        });
    }

    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);handler.post(this::syncVoice);
        if(spatial!=null&&rain!=null)updateSpatial();
    }

    @Override protected void onPause() {
        resumed=false;syncVoice();updateSpatial();
        handler.removeCallbacks(pulse);
        if (jarvis != null) jarvis.stop();
        if(menus!=null)menus.closeActiveFolder();
        content.cancelHold();
        boolean pendingPortal=appPortal!=null&&appPortal.active();
        boolean portalLaunched=appPortal!=null&&appPortal.pause();
        if(pendingPortal&&!portalLaunched){launchOrigin=null;returnIcon=null;}
        leftAfterLaunch = launchOrigin != null;
        android.os.PowerManager pm=getSystemService(android.os.PowerManager.class);
        if(pm!=null && !pm.isInteractive())preferences.edit().putBoolean("awaitingWakeUnlock",true).apply();
        super.onPause();
    }

    @Override protected void onDestroy() {
        JarvisVoiceService.detached(this);
        handler.removeCallbacksAndMessages(null);
        unregisterReceiver(powerEvents);
        if (jarvis != null) jarvis.close();
        gate.cancel();
        if(spatial!=null)spatial.close();
        if(weather!=null)weather.close();
        if (motion != null) motion.clear();
        if(appPortal!=null)appPortal.reset();
        worker.shutdownNow();
        super.onDestroy();
    }

    private boolean sameApps(List<AppCatalog.Entry> previous, List<AppCatalog.Entry> current) {
        if (previous.size() != current.size()) return false;
        for (int i = 0; i < previous.size(); i++) {
            AppCatalog.Entry old = previous.get(i);
            AppCatalog.Entry next = current.get(i);
            if (!old.component.equals(next.component) || !old.label.equals(next.label)) return false;
        }
        return true;
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        GlassMotion.touch(getWindow().getDecorView(), event);
        return super.dispatchTouchEvent(event);
    }

    private void createRoot() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        if (Build.VERSION.SDK_INT >= 29) {
            getWindow().setStatusBarContrastEnforced(false);
            getWindow().setNavigationBarContrastEnforced(false);
        }
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xff101923);
        wallpaper = new ImageView(this);
        wallpaper.setScaleType(ImageView.ScaleType.CENTER_CROP);
        wallpaper.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(wallpaper, fullFrame());
        LiquidSurface.register(this,wallpaper);
        ImageView foreground=new ImageView(this);
        spatialForeground=foreground;
        foreground.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(foreground,fullFrame());
        spatial=new SpatialScene(this,wallpaper,foreground,preferences,worker,()->invalidateGlass(content));
        scrim = new View(this);
        root.addView(scrim, fullFrame());
        rain=new AtmosphereView(this);root.addView(rain,fullFrame());
        wave = new TouchWave(this);
        root.addView(wave, fullFrame());
        content = new GestureFrame();
        root.addView(content, fullFrame());
        appPortal=new AppLaunchPortal(content);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets safe = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                content.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            } else {
                content.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            }
            return insets;
        });
        setContentView(root);
        backdrop = new Backdrop(this, wallpaper, preferences, worker);
        backdrop.onChanged(()->{if(spatial!=null)spatial.refreshImage();});
    }

    private boolean showsLockWallpaper() {
        return screen == Screen.LOCK || (screen == Screen.SETTINGS && settingsReturn == Screen.LOCK);
    }

    private void render() {
        render(false);
    }

    private void render(boolean retainOutgoing) {
        if (content == null) return;
        handler.post(this::syncVoice);
        if (motion != null) { motion.clear(); motion = null; }
        content.cancelHold();
        if(!editing){removedShortcuts.clear();batchEditing=false;selectedApps.clear();resizingApp=null;}
        if (!retainOutgoing) content.removeAllViews();
        backdrop.show(showsLockWallpaper());
        glassClock = null;
        homeClock = null;
        date = null;
        battery = null;
        alarm = null;
        railTime=railDate=dayNumber=dayName=monthName=null;
        int dim=StyleValues.value(preferences,"wallpaperDim",0,0,60);
        int[] shade={0x25,0x08,0x15,0x59};int[] colors=new int[shade.length];
        for(int i=0;i<shade.length;i++){
            int alpha=Math.round(shade[i]+(255-shade[i])*dim/100f);
            colors[i]=(alpha<<24)|(screen == Screen.APPS ? 0 : 0x08101c);
        }
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,colors));
        View view;
        switch (screen) {
            case LOCK:
                view = createLock();
                break;
            case APPS:
                view = catalog.drawer(apps, () -> navigate(Screen.HOME), this::launchEntry, this::showMenu,menus.library(apps,this::launchEntry,this::render), wallpaper);
                break;
            case CONTROLS:
                view = QuickPanel.panel(this, preferences, () -> {}, this::showWallpaperGallery, () -> navigate(Screen.HOME));
                break;
            case NOTICES:
                view = Notifications.panel(this, () -> navigate(Screen.HOME));
                break;
            case TODAY:
                view=createToday();
                break;
            case SEARCH:
                view = UniversalSearch.panel(this, apps, this::launchEntry, () -> navigate(Screen.HOME));
                break;
            case SETTINGS:
                view = createSettings();
                break;
            default:
                view = createHome();
        }
        content.addView(view, fullFrame());
        updateSpatial();
        updateReadouts();
        if (hasWindowFocus()) {handler.removeCallbacks(pulse);handler.postDelayed(pulse,1000);}

    }

    private void navigate(Screen requested) {
        if(appPortal!=null&&appPortal.active()&&!appPortal.isPaused()&&requested!=screen){
            appPortal.reset();launchOrigin=null;returnIcon=null;
        }
        if (locked && requested != Screen.LOCK) {
            gate.unlock(() -> { locked = false; navigate(requested); });
            return;
        }
        if(motion!=null && !locked && requested!=Screen.LOCK && requested==fromScreen){
            motion.settle(false,motion.velocity);return;
        }
        if (screen == requested) return;
        if(screen==Screen.LOCK && requested!=Screen.LOCK)
            preferences.edit().remove("awaitingWakeUnlock").apply();
        if (requested == Screen.LOCK) locked = gate.enabled();
        if (locked || !shouldAnimate()) { editing = false; screen = requested; render(); focusSearchIfRequested(); return; }
        begin(requested);
        motion.settle(true, 0);
    }

    private void begin(Screen destination) {
        if(appPortal!=null&&appPortal.active()&&!appPortal.isPaused()){appPortal.reset();launchOrigin=null;returnIcon=null;}
        if (motion != null) finishMotion(true);
        View old = content.getChildAt(0);
        fromScreen = screen;
        priorGlassClock=glassClock; priorHomeClock=homeClock; priorDate=date;
        priorBattery=battery; priorAlarm=alarm;
        previousRailTime=railTime;previousRailDate=railDate;previousDayNumber=dayNumber;previousDayName=dayName;previousMonthName=monthName;
        boolean closing = destination == Screen.HOME && screen != Screen.LOCK;
        int direction = destination == Screen.APPS || fromScreen == Screen.LOCK
                || (closing && fromScreen != Screen.APPS && fromScreen != Screen.SETTINGS) ? -1 : 1;
        editing = false;
        screen = destination;
        render(true);
        View fresh = content.getChildAt(content.getChildCount()-1);
        View panel = closing ? old : fresh;
        panel.setPivotX(content.startX > 0 ? content.startX : content.getWidth()/2f);
        panel.setPivotY(content.startY > 0 ? content.startY : content.getHeight()/2f);
        if (closing) old.bringToFront();
        old.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        android.os.PowerManager pm = getSystemService(android.os.PowerManager.class);
        android.app.ActivityManager am = getSystemService(android.app.ActivityManager.class);
        motion = new ScreenMotion(old, fresh, wallpaper, direction, closing,
                !pm.isPowerSaveMode() && !am.isLowRamDevice(), () -> finishMotion(true), () -> finishMotion(false));
    }

    private void finishMotion(boolean complete) {
        ScreenMotion current = motion;
        if (current == null) return;
        motion = null;
        current.clear();
        content.removeView(complete ? current.outgoing : current.incoming);
        if (complete && fromScreen==Screen.LOCK && screen==Screen.HOME)
            preferences.edit().remove("awaitingWakeUnlock").apply();
        if (!complete) {
            screen = fromScreen;
            glassClock=priorGlassClock; homeClock=priorHomeClock; date=priorDate;
            battery=priorBattery; alarm=priorAlarm;
            railTime=previousRailTime;railDate=previousRailDate;dayNumber=previousDayNumber;dayName=previousDayName;monthName=previousMonthName;
            current.outgoing.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            backdrop.show(showsLockWallpaper());
            updateSpatial();
            updateReadouts();
        }
        updateSpatial();
        if(complete)focusSearchIfRequested();
        priorGlassClock=null; priorHomeClock=null; priorDate=null; priorBattery=null; priorAlarm=null;
        previousRailTime=previousRailDate=previousDayNumber=previousDayName=previousMonthName=null;
    }

    void onProtectionChanged() {
        if (screen==Screen.LOCK) locked=gate.enabled();
    }

    private void showMenu(AppCatalog.Entry entry, View anchor) {
        boolean onHome = homeApps.visible(apps).contains(entry);
        menus.show(anchor, entry, () -> launchEntry(entry, anchor), () -> homeApps.edit(entry, apps, this::render),
                onHome ? () -> homeApps.remove(entry, apps, this::render) : null,
                () -> dockApps.pin(entry, this::render), this::openEditor, this::render);
    }

    private View createLock() {
        LinearLayout layout = vertical();
        layout.setPadding(dp(20), dp(8), dp(20), dp(14));
        int clockSlot=StyleValues.value(preferences,"clockPosition",0,0,2);
        layout.setBackground(LockScrim.build(LockScrim.luma(wallpaper,clockSlot),clockSlot));
        LinearLayout status=horizontal();
        status.setGravity(Gravity.CENTER_VERTICAL);
        Glyph lockMark=new Glyph(this,gate.enabled()?"lock":"unlock",INK);
        lockMark.setContentDescription(gate.enabled()?"AURA protegido":"Tela visual do AURA");
        status.addView(lockMark,lineSize(40,44));
        status.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
        TextView customize=text("Editar",14,INK,"sans-serif-medium");
        customize.setGravity(Gravity.CENTER);
        GlassKit.attach(customize,wallpaper,22,GlassKit.LOCK,true);
        action(customize,v->openEditor());
        status.addView(customize,lineSize(72,44));
        layout.addView(status,lineSize(-1,48));

        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        layout.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout stack = vertical();
        int position=StyleValues.value(preferences,"clockPosition",0,0,2);
        stack.setGravity(Gravity.CENTER_HORIZONTAL | (position==0?Gravity.TOP:position==2?Gravity.BOTTOM:Gravity.CENTER_VERTICAL));
        stack.setPadding(0,dp(18),0,dp(18));
        scroll.addView(stack,new android.widget.ScrollView.LayoutParams(-1,-2));

        date=text("",18,INK,"sans-serif-medium");
        date.setGravity(Gravity.CENTER);
        date.setLetterSpacing(.02f);
        date.setAlpha(.92f);
        shadow(date);
        if(lockStyle.showDate()) stack.addView(date,lineSize(-1,38));
        glassClock=new Glass.Clock(this);
        glassClock.tall=!lockStyle.compact();
        glassClock.setStacked(preferences.getBoolean("lockStacked",false));
        glassClock.setStrength(strength);
        glassClock.setBackdrop(wallpaper);
        glassClock.setForegroundScene(spatialForeground, preferences.getBoolean("lockDepthClock",true));
        lockStyle.apply(glassClock);
        int clockHeight=lockStyle.compact()?58:Math.min(420,Math.max(150,Math.round(getResources().getConfiguration().screenHeightDp*.40f)));
        clockHeight=clockHeight*StyleValues.value(preferences,"lockClockScale",100,70,115)/100;
        glassClock.setDisplayScale(StyleValues.value(preferences,"lockClockScale",100,70,115));
        stack.addView(glassClock,lineSize(-1,clockHeight));

        LinearLayout widgets=null;
        if(lockStyle.showWidgets()){
            widgets=horizontal();
            widgets.setPadding(0,dp(12),0,0);
            battery=text("",21,INK,"sans-serif-medium");
            alarm=text("",21,INK,"sans-serif-medium");
            widgets.addView(lockMetric("battery","Bateria",battery,false),new LinearLayout.LayoutParams(0,dp(60),1));
            LinearLayout.LayoutParams second=new LinearLayout.LayoutParams(0,dp(60),1);
            second.leftMargin=dp(10);
            widgets.addView(lockMetric("alarm","Alarme",alarm,true),second);
            if(!preferences.getBoolean("lockWidgetsBottom",true))stack.addView(widgets,lineSize(-1,-2));
        }

        LinearLayout footer=vertical();
        View noticeCards=Notifications.lockCards(this,wallpaper,()->navigate(Screen.NOTICES));
        LinearLayout.LayoutParams cardsSize=lineSize(-1,-2);cardsSize.bottomMargin=dp(14);
        footer.addView(noticeCards,cardsSize);
        if(widgets!=null && widgets.getParent()==null){
            LinearLayout.LayoutParams space=lineSize(-1,-2);space.bottomMargin=dp(14);
            footer.addView(widgets,space);
        }
        LinearLayout shortcuts=horizontal();
        shortcuts.setGravity(Gravity.CENTER_VERTICAL);
        shortcuts.addView(lockShortcut(preferences.getInt("lockLeftShortcut",5)),lineSize(64,64));
        TextView unlock=text(gate.enabled()?gate.unlockLabel():"Deslize ou toque para entrar",15,INK,"sans-serif-medium");
        unlock.setGravity(Gravity.CENTER);
        shadow(unlock);
        action(unlock,v->navigate(Screen.HOME));
        Press.apply(unlock);
        shortcuts.addView(unlock,new LinearLayout.LayoutParams(0,dp(64),1));
        shortcuts.addView(lockShortcut(preferences.getInt("lockRightShortcut",1)),lineSize(64,64));
        footer.addView(shortcuts,lineSize(-1,68));
        View homeBar=new View(this);
        homeBar.setBackground(AuraPalette.solid(this,0xe6ffffff,3));
        LinearLayout.LayoutParams barSize=new LinearLayout.LayoutParams(dp(134),dp(5));
        barSize.gravity=Gravity.CENTER_HORIZONTAL;barSize.topMargin=dp(8);
        footer.addView(homeBar,barSize);
        layout.addView(footer,lineSize(-1,-2));
        return layout;
    }

    private View lockMetric(String icon,String label,TextView value,boolean end){
        LinearLayout item=horizontal();
        item.setGravity(Gravity.CENTER_VERTICAL|(end?Gravity.END:Gravity.START));
        FrameLayout gauge=new FrameLayout(this);
        LockRing ring=new LockRing(this);
        gauge.addView(ring,fullFrame());
        gauge.addView(new Glyph(this,icon,INK),new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.CENTER));
        item.addView(gauge,lineSize(54,54));
        LinearLayout words=vertical();
        words.setPadding(dp(10),0,0,0);
        words.setGravity(Gravity.CENTER_VERTICAL);
        TextView caption=text(label,13,INK,"sans-serif-medium");
        caption.setAlpha(.82f);
        shadow(caption);
        words.addView(caption);
        value.setSingleLine(true);
        value.setEllipsize(TextUtils.TruncateAt.END);
        shadow(value);
        words.addView(value);
        item.addView(words,new LinearLayout.LayoutParams(-2,-2));
        if(icon.equals("battery")){
            value.addTextChangedListener(new android.text.TextWatcher(){
                @Override public void beforeTextChanged(CharSequence t,int a,int b,int c){}
                @Override public void onTextChanged(CharSequence t,int a,int b,int c){}
                @Override public void afterTextChanged(android.text.Editable e){
                    String digits=e.toString().replaceAll("[^0-9]","");
                    if(!digits.isEmpty())ring.progress(Integer.parseInt(digits)/100f);
                }
            });
        }
        return item;
    }

    private View lockShortcut(int type){
        String[] glyphs={"spark","camera","alarm","settings","robot","torch"};
        String[] labels={"Personalizar","Abrir câmera","Abrir alarmes","Central de controle","Jarvis","Lanterna"};
        int choice=Math.max(0,Math.min(labels.length-1,type));
        return roundButton(glyphs[choice],labels[choice],view->{
            if(choice==5){TorchGlyph.toggle(this);return;}
            Runnable action=()->{
                if(!jarvisCanAct())return;
                switch(choice){
                    case 1:launch(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),view);break;
                    case 2:launch(new Intent(AlarmClock.ACTION_SHOW_ALARMS),view);break;
                    case 3:navigate(Screen.CONTROLS);break;
                    case 4:navigate(Screen.HOME);openJarvis();break;
                    default:openEditor();
                }
            };
            if(locked)gate.unlock(()->{locked=false;action.run();});
            else action.run();
        });
    }

    boolean folderProtectionAvailable(){return gate.enabled();}

    void authenticateFolder(Runnable success){
        if(!jarvisCanAct())return;
        if(!gate.enabled()){
            toast("Configure a proteção do AURA em Segurança e desbloqueio.");
            return;
        }
        gate.unlock(()->{if(jarvisCanAct())success.run();});
    }

    void prepareFolder(){
        if(appPortal!=null&&appPortal.active()&&!appPortal.isPaused()){appPortal.reset();launchOrigin=null;returnIcon=null;}
    }

    void folderDepth(float progress){
        if(content==null||content.getChildCount()==0)return;
        View home=content.getChildAt(content.getChildCount()-1);
        home.setScaleX(1-.06f*progress);home.setScaleY(1-.06f*progress);
    }

    private boolean sideDock(){
        android.content.res.Configuration config=getResources().getConfiguration();
        return preferences.getBoolean("sideDock",getResources().getConfiguration().smallestScreenWidthDp >= 600) && config.screenWidthDp>=340 && config.screenHeightDp>=520;
    }

    private View createHome() {
        boolean side=sideDock();
        LinearLayout root=horizontal();
        int margin=StyleValues.value(preferences,"workspaceMargin",12,4,24);
        root.setPadding(dp(margin),dp(8),dp(margin),dp(10));
        LinearLayout layout=vertical();
        root.addView(layout,new LinearLayout.LayoutParams(0,-1,1));
        ScrollView scroll=new EdgeScrollView(this);
        scroll.setFillViewport(false);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        layout.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout body=vertical();
        body.setPadding(dp(3),dp(5),dp(side?8:3),dp(12));
        scroll.addView(body);

        if(preferences.getBoolean("clockWidget",true)){
            boolean stacked=preferences.getBoolean("widgetStack",true);
            View glance=glanceCards();
            if(stacked)glance=new WidgetStack(this,glance,HomeWidgets.week(this,strength),new BatteryCard(this));
            body.addView(glance,lineSize(-1,(shortScreen()?118:138)+(stacked?44:0)));
        }
        if(page==0&&weather.enabled())addHomeWidget(body,weather.card());
        boolean focus=preferences.getBoolean("focusMode",false)&&!editing;

        if (editing) {
            LinearLayout bar = horizontal();
            addEditAction(bar, "+ Apps", () -> homeApps.manage(apps, this::render));
            addEditAction(bar, batchEditing ? "Selecionados "+selectedApps.size() : "Selecionar", () -> {
                batchEditing=!batchEditing;selectedApps.clear();resizingApp=null;render();
            });
            addEditAction(bar, "Concluir", () -> { editing = false; render(); });
            LinearLayout.LayoutParams toolbar = lineSize(-1, -2);
            toolbar.topMargin = dp(9);
            body.addView(bar, toolbar);
            if(batchEditing && !selectedApps.isEmpty()){
                LinearLayout actions=horizontal();
                addEditAction(actions,"Criar pasta",()->createSelectedFolder(null));
                addEditAction(actions,"Mover para outra página",this::moveSelected);
                body.addView(actions,lineSize(-1,-2));
            }
        }

        List<AppCatalog.Entry> favorites = homeApps.visible(apps);
        int columns = Math.max(3,Math.min(5,preferences.getInt("gridColumns",4)));
        int rows=workspaceRows();
        int gap=StyleValues.value(preferences,"workspaceGap",6,2,14);
        int available=getResources().getConfiguration().screenWidthDp-2*margin-(side?76:12);
        int iconScale=StyleValues.value(preferences,"homeIconScale",93,60,100);
        tileWidthDp=Math.max(24,Math.min(86,Math.round(Math.max(28,available/columns-gap-4)*iconScale/100f)));
        int count=focus?Math.min(columns,favorites.size()):favorites.size();
        List<WorkspacePacking.Span> spans=new ArrayList<>();
        for(int i=0;i<count;i++)spans.add(focus?new WorkspacePacking.Span(1,1):homeApps.span(favorites.get(i)));
        List<WorkspacePacking.Cell> placements=WorkspacePacking.pack(spans,columns,rows);
        pageCount=placements.isEmpty()?1:placements.get(placements.size()-1).page+1;
        if(editing && resizingApp!=null)for(WorkspacePacking.Cell cell:placements)
            if(resizingApp.equals(componentKey(favorites.get(cell.index)))){page=cell.page;break;}
        page=Math.max(0,Math.min(page,pageCount-1));
        WorkspaceCanvas canvas=new WorkspaceCanvas(this,columns,dp(tileWidthDp+30+gap),dp(gap),
                editing&&preferences.getBoolean("gridGuides",false));
        for(WorkspacePacking.Cell cell:placements){
            if(cell.page!=page)continue;
            AppCatalog.Entry entry=favorites.get(cell.index);
            View tile=workspaceTile(entry,cell,canvas,columns,rows);
            canvas.addCell(tile,cell);
        }
        LinearLayout.LayoutParams canvasSize=lineSize(-1,-2);
        canvasSize.topMargin=dp(10);
        body.addView(canvas,canvasSize);

        body.addView(menus.folders(apps,this::launchEntry,this::render,editing,tileWidthDp));
        if(!focus && page==0)widgets.show(body,editing,this::render,Math.max(80,available));

        if (pageCount > 1) {
            LinearLayout pager = horizontal();pager.setGravity(Gravity.CENTER);
            int countPages=Math.min(7,pageCount);
            int windowStart=Math.max(0,Math.min(page-3,pageCount-countPages));
            if(pageCount>7)addEditAction(pager,"‹",()->changePage(page-1));
            String[] dots=new String[countPages];
            for(int i=0;i<dots.length;i++)dots[i]=""+(windowStart+i+1);
            GlassSegments rail=new GlassSegments(this,dots,page-windowStart,index->changePage(windowStart+index));
            int width=Math.min(240,Math.max(80,countPages*34));
            pager.addView(rail,lineSize(width,36));
            if(pageCount>7)addEditAction(pager,"›",()->changePage(page+1));
            LinearLayout.LayoutParams pagerSize=lineSize(-1,44);
            layout.addView(pager,pagerSize);
        }
        if (!focus && preferences.getBoolean("batteryWidget",false))addHomeWidget(body,new BatteryCard(this));
        if (!focus && preferences.getBoolean("noteWidget", false)) {
            addHomeWidget(body, HomeWidgets.note(this, preferences, strength, this::render));
        }
        if (!focus && preferences.getBoolean("calendarWidget", false)) {
            addHomeWidget(body, HomeWidgets.calendar(this, strength));
        }

        if (editing && !removedShortcuts.isEmpty()) {
            Bundle last = removedShortcuts.get(removedShortcuts.size()-1);
            LinearLayout undoBar = horizontal();
            undoBar.setGravity(Gravity.CENTER_VERTICAL);
            undoBar.setPadding(dp(14),0,dp(6),0);
            undoBar.setBackground(GlassKit.surface(this,22,GlassKit.MENU));
            TextView message = text(last.getString("label")+" saiu da Home",14,INK,"sans-serif");
            message.setSingleLine(true);
            message.setEllipsize(TextUtils.TruncateAt.END);
            undoBar.addView(message,new LinearLayout.LayoutParams(0,-2,2));
            addEditAction(undoBar,"Desfazer",()->{
                if (apps.isEmpty() || removedShortcuts.isEmpty()) return;
                homeApps.restoreShortcut(removedShortcuts.remove(removedShortcuts.size()-1),apps);
                render();
            });
            layout.addView(undoBar,lineSize(-1,48));
        }
        LinearLayout bottom=horizontal();
        bottom.setGravity(Gravity.CENTER);
        boolean minimalBar=preferences.getBoolean("homeBarMinimal",true)&&!preferences.getBoolean("searchTop",false);
        if(!minimalBar)bottom.addView(homeAction("calendar","Hoje",v->navigate(Screen.TODAY)),new LinearLayout.LayoutParams(0,dp(44),1));
        TextView search=text(minimalBar?"Pesquisar":"Buscar",14,INK,"sans-serif-medium");
        search.setGravity(Gravity.CENTER);
        LinearLayout searchPill=horizontal();searchPill.setGravity(Gravity.CENTER);
        search.setBackground(null);
        search.setPadding(0,0,dp(9),0);
        searchPill.addView(new Glyph(this,"search",INK),lineSize(24,24));
        searchPill.addView(search,lineSize(-2,-1));
        searchPill.setBackground(new DockGlass(this,preferences.getInt("dockStyle",0)==1,wallpaper,preferences.getBoolean("dockDynamic",false)));
        searchPill.setDuplicateParentStateEnabled(minimalBar);
        searchPill.setForeground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x32ffffff),null,
                AuraPalette.solid(this,android.graphics.Color.WHITE,22)));
        searchPill.setContentDescription("Buscar no AURA OS");
        if (!minimalBar) action(searchPill,v->navigate(Screen.SEARCH));
        if(preferences.getBoolean("searchTop",false)){
            LinearLayout.LayoutParams topSearch=lineSize(-1,42);
            topSearch.bottomMargin=dp(8);
            body.addView(searchPill,0,topSearch);
        }else if(minimalBar){
            searchPill.setPadding(dp(14),0,dp(6),0);
            FrameLayout searchTarget=new FrameLayout(this);
            searchTarget.setContentDescription(searchPill.getContentDescription());
            searchPill.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            searchTarget.addView(searchPill,new FrameLayout.LayoutParams(-2,dp(34),Gravity.CENTER));
            action(searchTarget,v->navigate(Screen.SEARCH));
            searchTarget.setOnLongClickListener(v->{homeMenu(v);return true;});
            bottom.addView(searchTarget,new LinearLayout.LayoutParams(-2,dp(48)));
            LinearLayout.LayoutParams jarvisSize=new LinearLayout.LayoutParams(-2,dp(48));
            jarvisSize.setMarginStart(dp(8));
            bottom.addView(homeJarvisPill(),jarvisSize);
        }else bottom.addView(searchPill,new LinearLayout.LayoutParams(0,dp(36),2.5f));
        if(!minimalBar){
            bottom.addView(homeAction("robot","Jarvis",v->openJarvis()),new LinearLayout.LayoutParams(0,dp(44),1));
            bottom.addView(homeAction("apps","Biblioteca",v->navigate(Screen.APPS)),new LinearLayout.LayoutParams(0,dp(44),1));
        }
        View indicator=Notifications.homeIndicator(this,()->navigate(Screen.NOTICES));
        LinearLayout.LayoutParams indicatorSize=lineSize(-2,-2);indicatorSize.gravity=Gravity.CENTER_HORIZONTAL;
        indicatorSize.bottomMargin=dp(4);
        if(preferences.getBoolean("noticesTop",false))layout.addView(indicator,0,indicatorSize);
        else layout.addView(indicator,indicatorSize);
        layout.addView(bottom,lineSize(-1,50));

        if(side){
            ScrollView railScroll=new ScrollView(this);
            railScroll.setVerticalScrollBarEnabled(false);
            railScroll.setFillViewport(false);
            LinearLayout rail=vertical();
            rail.setGravity(Gravity.CENTER_HORIZONTAL);
            railScroll.addView(rail,new ScrollView.LayoutParams(-1,-2));
            LinearLayout.LayoutParams railSize=lineSize(64,-1);
            railSize.leftMargin=dp(3);
            root.addView(railScroll,railSize);
            rail.addView(statusCapsule(),lineSize(-1,144));
            LinearLayout dock=editing?editDock(true):createDock(true);
            LinearLayout.LayoutParams dockSize=lineSize(-1,-2);
            dockSize.topMargin=dp(10);
            rail.addView(dock,dockSize);
            rail.addView(homeAction("settings","Ajustes",v->showSettings()),lineSize(48,48));
            rail.addView(homeAction("message","Avisos",v->navigate(Screen.NOTICES)),lineSize(48,48));
            rail.addView(homeAction("spark","Personalizar",v->openEditor()),lineSize(48,48));
        }else{
            if(!minimalBar)bottom.addView(homeAction("settings","Opções da tela inicial",this::homeOptions),new LinearLayout.LayoutParams(0,dp(48),1));
            LinearLayout dock=editing?editDock(false):createDock(false);
            LinearLayout.LayoutParams size=lineSize(-1,-2);
            size.width=-1;
            int outer=StyleValues.value(preferences,"dockMargin",6,0,22);
            size.setMargins(dp(outer),0,dp(outer),dp(StyleValues.value(preferences,"dockElevation",3,0,24)));
            size.gravity=Gravity.CENTER_HORIZONTAL;layout.addView(dock,size);
        }
        return root;
    }

    /** Direct Jarvis shortcut, visually paired with the minimal Search pill. */
    private View homeJarvisPill(){
        FrameLayout target=new FrameLayout(this);
        target.setContentDescription("Abrir Jarvis");
        LinearLayout pill=horizontal();
        pill.setGravity(Gravity.CENTER);
        pill.setPadding(dp(10),0,dp(12),0);
        pill.setBackground(new DockGlass(this,preferences.getInt("dockStyle",0)==1,wallpaper,preferences.getBoolean("dockDynamic",false)));
        pill.setDuplicateParentStateEnabled(true);
        pill.setForeground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x32ffffff),null,
                AuraPalette.solid(this,android.graphics.Color.WHITE,22)));
        TextView label=text("Jarvis",14,INK,"sans-serif-medium");
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        label.setBackground(null);
        label.setPadding(dp(4),0,0,0);
        pill.addView(new Glyph(this,"robot",INK),lineSize(24,24));
        pill.addView(label,lineSize(-2,-1));
        pill.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        target.addView(pill,new FrameLayout.LayoutParams(-2,dp(34),Gravity.CENTER));
        action(target,v->openJarvis());
        return target;
    }

    /** Atalhos adicionais da barra inferior: segure a pílula Pesquisar. */
    private void homeMenu(View anchor) {
        android.widget.PopupMenu menu = new android.widget.PopupMenu(this, anchor);
        menu.getMenu().add("Biblioteca de apps").setOnMenuItemClickListener(item -> { navigate(Screen.APPS); return true; });
        menu.getMenu().add("Hoje").setOnMenuItemClickListener(item -> { navigate(Screen.TODAY); return true; });
        menu.getMenu().add("Jarvis").setOnMenuItemClickListener(item -> { openJarvis(); return true; });
        menu.getMenu().add("Ajustes").setOnMenuItemClickListener(item -> { showSettings(); return true; });
        menu.getMenu().add("Central de controle").setOnMenuItemClickListener(item -> { showControls(); return true; });
        menu.getMenu().add("Notificações").setOnMenuItemClickListener(item -> { navigate(Screen.NOTICES); return true; });
        menu.getMenu().add("Personalizar").setOnMenuItemClickListener(item -> { openEditor(); return true; });
        menu.show();
    }

    private void homeOptions(View anchor) {
        android.widget.PopupMenu menu = new android.widget.PopupMenu(this, anchor);
        menu.getMenu().add("Ajustes").setOnMenuItemClickListener(item -> { showSettings(); return true; });
        menu.getMenu().add("Central de controle").setOnMenuItemClickListener(item -> { showControls(); return true; });
        menu.getMenu().add("Notificações").setOnMenuItemClickListener(item -> { navigate(Screen.NOTICES); return true; });
        menu.getMenu().add("Personalizar").setOnMenuItemClickListener(item -> { openEditor(); return true; });
        menu.show();
    }

    private void openJarvis(){
        if(jarvisCanAct()&&jarvis==null){jarvis=new JarvisPanel(this,()->{jarvis=null;handler.post(this::syncVoice);});syncVoice();}
    }

    private View homeAction(String glyph,String label,Consumer<View> click){
        FrameLayout frame=new FrameLayout(this);
        frame.setContentDescription(label);
        frame.addView(new Glyph(this,glyph,INK),fullFrame());
        action(frame,click);
        return frame;
    }

    private View glanceCards(){
        LinearLayout row=horizontal();
        LinearLayout clock=vertical();
        clock.setPadding(dp(12),dp(12),dp(12),dp(10));
        clock.setBackground(GlassKit.surface(this,25,GlassKit.TILE));
        TextView clockLabel=text("Hora local",12,INK,"sans-serif-medium");
        clock.addView(clockLabel);
        homeClock=new Glass.Clock(this);
        homeClock.tall=!lockStyle.compact();
        homeClock.setStrength(strength);
        homeClock.setBackdrop(wallpaper);
        lockStyle.apply(homeClock);
        homeClock.align(0);
        clock.addView(homeClock,new LinearLayout.LayoutParams(-1,0,1));
        date=text("",11,SECONDARY,"sans-serif");
        date.setMaxLines(2);clock.addView(date);
        row.addView(clock,new LinearLayout.LayoutParams(0,-1,1));
        LinearLayout calendar=vertical();
        calendar.setPadding(dp(12),dp(12),dp(12),dp(10));
        calendar.setBackground(GlassKit.surface(this,25,GlassKit.TILE));
        dayName=text("",12,0xffff9f9a,"sans-serif-medium");
        calendar.addView(dayName);
        dayNumber=text("",46,INK,"sans-serif-medium");
        dayNumber.setGravity(Gravity.CENTER_VERTICAL);
        calendar.addView(dayNumber,new LinearLayout.LayoutParams(-1,0,1));
        monthName=text("",12,SECONDARY,"sans-serif");
        calendar.addView(monthName);
        LinearLayout.LayoutParams second=new LinearLayout.LayoutParams(0,-1,1);second.leftMargin=dp(9);
        row.addView(calendar,second);
        action(calendar,v->navigate(Screen.TODAY));
        return row;
    }

    private View statusCapsule(){
        LinearLayout status=vertical();
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(4),dp(9),dp(4),dp(7));
        status.setBackground(Glass.button(this,30,TINT,60));
        railTime=text("",17,INK,"sans-serif-medium");
        railDate=text("",10,SECONDARY,"sans-serif-medium");
        battery=text("",12,INK,"sans-serif-medium");
        railTime.setGravity(Gravity.CENTER);railDate.setGravity(Gravity.CENTER);battery.setGravity(Gravity.CENTER);
        status.addView(railTime,lineSize(-1,28));
        status.addView(railDate,lineSize(-1,24));
        FrameLayout symbol=new FrameLayout(this);
        symbol.setBackground(AuraPalette.solid(this,0x26ffffff,18));
        symbol.addView(new Glyph(this,"settings",INK),fullFrame());
        status.addView(symbol,lineSize(36,36));
        status.addView(battery,lineSize(-1,25));
        status.setContentDescription("Hora, data, bateria e central de controles");
        action(status,v->showControls());
        return status;
    }

    private LinearLayout createDock(boolean vertical){
        LinearLayout dock=vertical?vertical():horizontal();
        dock.setGravity(Gravity.CENTER);
        styleDock(dock,vertical);
        addDock(dock,"phone","Telefone",new Intent(Intent.ACTION_DIAL));
        addDock(dock,"message","Mensagens",new Intent(Intent.ACTION_SENDTO,Uri.parse("smsto:")));
        addDock(dock,"camera","Câmera",new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA));
        addDock(dock,"browser","Navegador",Intent.makeMainSelectorActivity(Intent.ACTION_MAIN,Intent.CATEGORY_APP_BROWSER));
        return dock;
    }

    private void styleDock(LinearLayout dock,boolean vertical){
        int horizontal=StyleValues.value(preferences,"dockPaddingX",8,2,20);
        int verticalPadding=StyleValues.value(preferences,"dockPaddingY",12,4,22);
        dock.setPadding(dp(vertical?4:horizontal),dp(vertical?8:verticalPadding),dp(vertical?4:horizontal),dp(vertical?8:verticalPadding));
        boolean crystal=preferences.getInt("dockStyle",0)==1;
        if(preferences.getBoolean("dockGlass",true)){
            dock.setBackground(new DockGlass(this,crystal,wallpaper,preferences.getBoolean("dockDynamic",false)));
        }else dock.setBackground(null);
    }

    private LinearLayout editDock(boolean vertical){
        LinearLayout dock=vertical?vertical():horizontal();
        dock.setGravity(Gravity.CENTER);
        styleDock(dock,vertical);
        String[] glyphs={"camera","apps","calendar","settings"};
        String[] labels={"Papéis","Grade","Widgets","Ajustes"};
        Runnable[] actions={this::showWallpaperGallery,()->openStudio(StudioSettings.Section.WORKSPACE),
                ()->widgets.studioPick(this::render),this::showSettings};
        for(int i=0;i<glyphs.length;i++){
            final int slot=i;
            LinearLayout tool=vertical();
            tool.setGravity(Gravity.CENTER);
            FrameLayout symbol=new FrameLayout(this);
            symbol.addView(new Glyph(this,glyphs[i],INK),fullFrame());
            symbol.setBackground(Glass.surface(this,16,TINT,55));
            tool.addView(symbol,lineSize(40,40));
            TextView label=workspaceLabel(labels[i]);
            label.setTextSize(10);tool.addView(label,lineSize(-1,22));
            tool.setContentDescription(labels[i]);action(tool,v->actions[slot].run());
            dock.addView(tool,vertical?lineSize(-1,64):new LinearLayout.LayoutParams(0,dp(64),1));
        }
        return dock;
    }

    private View createToday(){
        ScrollView scroll=new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body=vertical();body.setPadding(dp(20),dp(14),dp(20),dp(20));
        scroll.addView(body);
        LinearLayout searchBar=horizontal();searchBar.setGravity(Gravity.CENTER_VERTICAL);
        searchBar.setBackground(Glass.button(this,18,TINT,60));
        searchBar.addView(homeAction("back","Voltar",v->navigate(Screen.HOME)),lineSize(48,48));
        TextView search=text("Buscar",16,INK,"sans-serif");
        searchBar.addView(search,new LinearLayout.LayoutParams(0,dp(48),1));
        search.setGravity(Gravity.CENTER_VERTICAL);action(search,v->navigate(Screen.SEARCH));
        body.addView(searchBar,lineSize(-1,48));
        Date now=new Date();
        TextView title=text(new SimpleDateFormat("EEEE, d 'de' MMMM",PORTUGUESE).format(now),29,INK,"sans-serif-medium");
        title.setPadding(0,dp(22),0,dp(16));body.addView(title);
        body.addView(glanceCards(),lineSize(-1,142));
        if(weather.enabled())addHomeWidget(body,weather.card());
        addHomeWidget(body,HomeWidgets.calendar(this,strength));
        if(preferences.getBoolean("todayQuickActions",true))addHomeWidget(body,QuickActions.card(this));
        if(preferences.getBoolean("todayBattery",true))addHomeWidget(body,new BatteryCard(this));
        addHomeWidget(body,HomeWidgets.note(this,preferences,strength,this::render));
        TextView back=text("Voltar à tela inicial",15,INK,"sans-serif-medium");
        back.setGravity(Gravity.CENTER);
        back.setBackground(Glass.button(this,18,TINT,60));
        action(back,v->navigate(Screen.HOME));
        addHomeWidget(body,back);
        back.setMinHeight(dp(48));
        return scroll;
    }

    private void navigateHorizontal(Screen destination,int sign){
        if(locked||!shouldAnimate()){navigate(destination);return;}
        if(screen==destination)return;
        if(appPortal!=null)appPortal.reset();
        launchOrigin=null;returnIcon=null;
        if(motion!=null)finishMotion(true);
        editing=false;screen=destination;render();
        focusSearchIfRequested();
        View next=content.getChildAt(0);
        if(next!=null){
            next.setTranslationX(sign*dp(60));next.setAlpha(.89f);
            next.animate().translationX(0).alpha(1).setDuration(MotionProfile.duration(MainActivity.this,350))
                    .setInterpolator(MotionProfile.spring(MainActivity.this)).start();
        }
    }

    private void focusSearchIfRequested(){
        if(screen!=Screen.SEARCH&&(screen!=Screen.APPS||!preferences.getBoolean("drawerKeyboard",false)))return;
        if(content.getChildCount()==0)return;
        View current=content.getChildAt(content.getChildCount()-1);
        Screen target=screen;
        current.postDelayed(()->{
            if(screen!=target||motion!=null||!current.isAttachedToWindow()||!hasWindowFocus())return;
            if(current instanceof UniversalSearch){((UniversalSearch)current).focusSearch();return;}
            View found=current.findViewWithTag("aura-drawer-search");
            if(found instanceof android.widget.EditText&&found.isShown()){
                found.requestFocus();
                android.view.inputmethod.InputMethodManager manager=getSystemService(android.view.inputmethod.InputMethodManager.class);
                if(manager!=null)manager.showSoftInput(found,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
            }
        },220);
    }

    private void changePage(int target) {
        if (target < 0 || target >= pageCount || target == page) {
            if(target!=page&&preferences.getBoolean("gridHaptics",true))content.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            return;
        }
        if(appPortal!=null&&appPortal.active()){appPortal.reset();launchOrigin=null;returnIcon=null;}
        int sign = Integer.signum(target - page);
        page = target;
        resizingApp=null;render();
        if (shouldAnimate()) {
            View home = content.getChildAt(0);
            home.setTranslationX(sign*dp(48));
            home.setAlpha(.88f);home.animate().translationX(0).alpha(1).setDuration(MotionProfile.duration(MainActivity.this,350)).setInterpolator(MotionProfile.spring(MainActivity.this)).start();
        }
    }

    private View createSettings() {
        return LauncherSettings.create(this, strength, backdrop.themeIndex(showsLockWallpaper()), reducedMotion, isDefaultHome(),
                new LauncherSettings.Actions() {
            @Override public void onClose() { navigate(settingsReturn); }
            @Override public void onGlass(int value) {
                strength = value;
                preferences.edit().putInt("glass", value).apply();
            }
            @Override public void onTheme(int value) {
                if (value == 3) { startPhoto(); return; }
                backdrop.applyTheme(value);
            }
            @Override public void onPickPhoto() { startPhoto(); }
            @Override public void onWallpaperGallery() { showWallpaperGallery(); }
            @Override public void onLayout() { if(!locked)editAppearance(); }
            @Override public void onStudio(StudioSettings.Section section) { openStudio(section); }
            @Override public void onAbout(){
                String version="1.34.0";
                try{version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}
                catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
                new AlertDialog.Builder(MainActivity.this).setTitle("AURA OS "+version)
                        .setMessage("Painéis flutuantes de controle e volume, vidro adaptativo, Dock personalizável e coleção de papéis de parede otimizada.\n\nO AURA roda no Android. As atualizações são instaladas por APK.")
                        .setPositiveButton("Concluir",null).show();
            }
            @Override public void onSetHome() { requestHome(); }
            @Override public void onReduceMotion(boolean reduce) {
                reducedMotion = reduce;
                preferences.edit().putBoolean("reduceMotion", reduce).apply();
            }
        });
    }

    private void openStudio(StudioSettings.Section section){
        if(!jarvisCanAct())return;
        StudioSettings.show(this,section,new StudioSettings.Actions(){
            public void onApply(){
                reducedMotion=preferences.getBoolean("reduceMotion",false);
                strength=preferences.getInt("glass",35);
                render();
            }
            public void onWallpaper(){showWallpaperGallery();}
            public void onForeground(boolean lock){chooseForeground(lock);}
            public void onRemoveForeground(boolean lock){removeForeground(lock);}
            public void onWeather(){weather.configure();}
            public void onDiagnostics(){InterfaceProbe.show(MainActivity.this);}
            public void onIconPacks(){InstalledIconPacks.choose(MainActivity.this,MainActivity.this::render);}
        });
    }

    private void showSettings() {
        settingsReturn = screen;
        navigate(Screen.SETTINGS);
    }

    private boolean isDefaultHome() {
        if (Build.VERSION.SDK_INT >= 29) {
            RoleManager roles = getSystemService(RoleManager.class);
            return roles != null && roles.isRoleHeld(RoleManager.ROLE_HOME);
        }
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        android.content.pm.ResolveInfo resolved = getPackageManager().resolveActivity(home, 0);
        return resolved != null && getPackageName().equals(resolved.activityInfo.packageName);
    }

    private void requestHome() {
        if (isDefaultHome()) return;
        if (Build.VERSION.SDK_INT >= 29) {
            RoleManager roles = getSystemService(RoleManager.class);
            if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME)) {
                try {
                    startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_HOME), HOME_REQUEST);
                    return;
                } catch (ActivityNotFoundException ignored) { }
            }
        }
        try {
            startActivityForResult(new Intent(Settings.ACTION_HOME_SETTINGS), HOME_REQUEST);
        } catch (ActivityNotFoundException missing) {
            toast("Abra as configurações do Android e escolha o app de tela inicial.");
        }
    }

    private void updateSpatial(){
        if(spatial==null||rain==null||screen==null)return;
        boolean scene=screen==Screen.HOME||screen==Screen.LOCK||screen==Screen.TODAY;
        spatial.sync(showsLockWallpaper(),scene,resumed&&hasWindowFocus());
        android.os.PowerManager power=getSystemService(android.os.PowerManager.class);
        rain.update(resumed&&hasWindowFocus()&&scene&&shouldAnimate()&&preferences.getBoolean("rainEnabled",false)
                &&(power==null||!power.isPowerSaveMode()),StyleValues.value(preferences,"rainDensity",25,5,45));
    }

    private void invalidateGlass(View view){
        if(view==null||view.getVisibility()!=View.VISIBLE||!view.isShown())return;
        if(view.getBackground()!=null||view instanceof Glass.Clock)view.invalidate();
        if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++)invalidateGlass(group.getChildAt(i));
        }
    }

    private void chooseForeground(boolean lock){
        if(!jarvisCanAct())return;
        foregroundLock=lock;
        Intent choose=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/png");
        try{startActivityForResult(choose,FOREGROUND_REQUEST);}
        catch(ActivityNotFoundException missing){toast("Seletor de imagens indisponível.");}
    }

    private void saveForeground(Uri source,boolean lock){
        int ticket=++foregroundChange;
        java.io.File target=spatial.file(lock);
        worker.execute(()->{
            java.io.File temporary=null;
            try{
                android.graphics.Bitmap bitmap=PhotoWallpaper.load(getContentResolver(),source);
                if(bitmap==null||!bitmap.hasAlpha())throw new java.io.IOException("PNG sem canal alfa");
                temporary=java.io.File.createTempFile("spatial-",".png",getFilesDir());
                try(java.io.FileOutputStream output=new java.io.FileOutputStream(temporary)){
                    if(!bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,output))throw new java.io.IOException();
                }
                java.io.File finished=temporary;
                runOnUiThread(()->{
                    if(isDestroyed()||ticket!=foregroundChange||locked){finished.delete();return;}
                    try{
                        java.nio.file.Files.move(finished.toPath(),target.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        preferences.edit().putBoolean("spatialEnabled",true).apply();
                        spatial.reload();render();toast("Primeiro plano aplicado.");
                    }catch(java.io.IOException e){finished.delete();toast("Não foi possível salvar a camada.");}
                });
            }catch(java.io.IOException|RuntimeException e){
                if(temporary!=null)temporary.delete();
                runOnUiThread(()->{if(!isDestroyed()&&ticket==foregroundChange)toast("Escolha um PNG transparente válido.");});
            }
        });
    }

    private void removeForeground(boolean lock){
        if(!jarvisCanAct())return;
        new AlertDialog.Builder(this).setTitle("Remover camada do primeiro plano?")
                .setMessage("O papel de parede de fundo será preservado.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Remover",(d,i)->{
                    foregroundChange++;spatial.file(lock).delete();spatial.reload();render();
                }).show();
    }

    private void startPhoto() {
        photoOrigin = showsLockWallpaper() ? Screen.LOCK : Screen.HOME;
        Intent choose = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("image/*");
        try {
            startActivityForResult(choose, PHOTO_REQUEST);
        } catch (ActivityNotFoundException missing) {
            toast("O seletor de fotos está indisponível neste aparelho.");
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if(request==JarvisVoiceSetup.OVERLAY){voiceSetup.returned(request,Settings.canDrawOverlays(this));return;}
        if (widgets.result(request,result,locked,this::render) || gate.result(request, result) || locked) return;
        if ((request==87 || request==88) && result==RESULT_OK && data!=null && data.getData()!=null) {
            Uri uri=data.getData();
            Runnable transfer=()->worker.execute(()->{
                try {
                    if(request==87){try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                        if(out==null)throw new java.io.IOException();LayoutBackup.exportTo(preferences,out);
                    }}else{try(java.io.InputStream in=getContentResolver().openInputStream(uri)){
                        if(in==null)throw new java.io.IOException();LayoutBackup.restore(preferences,in);
                    }}
                    runOnUiThread(()->{if(!isDestroyed()){toast(request==87?"Backup salvo.":"Organização restaurada.");if(request==88)recreate();}});
                }catch(Exception failure){runOnUiThread(()->{if(!isDestroyed())toast("Não foi possível usar este arquivo.");});}
            });
            if(request==87)transfer.run();else new AlertDialog.Builder(this).setTitle("Restaurar organização e aparência?")
                .setMessage("O layout do arquivo substituirá a organização atual da Home.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Restaurar",(d,i)->transfer.run()).show();
            return;
        }
        if(request==FOREGROUND_REQUEST){
            if(result==RESULT_OK&&data!=null&&data.getData()!=null)saveForeground(data.getData(),foregroundLock);
            return;
        }
        if (request==72 && result==RESULT_OK && data!=null && data.getData()!=null) {
            Uri file=data.getData();
            worker.execute(()->importFont(file));
            return;
        }
        if (request == HOME_REQUEST && screen == Screen.SETTINGS) render();
        if (request != PHOTO_REQUEST || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) { }
        chooseSurface("photo:" + uri, photoOrigin == Screen.LOCK);
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(code, permissions, grants);
        if(code==JarvisVoiceSetup.MIC||code==JarvisVoiceSetup.NOTICES){voiceSetup.returned(code,grants.length>0 && grants[0]==android.content.pm.PackageManager.PERMISSION_GRANTED);return;}
        if (code == JarvisPanel.MICROPHONE && jarvis != null)
            jarvis.permission(grants.length > 0 && grants[0] == android.content.pm.PackageManager.PERMISSION_GRANTED);
        if (code==71 && !locked && screen==Screen.SEARCH && content.getChildAt(0) instanceof UniversalSearch)
            ((UniversalSearch)content.getChildAt(0)).refresh();
    }

    private void importFont(Uri source) {
        java.io.File temp=null;
        try(java.io.InputStream in=getContentResolver().openInputStream(source)) {
            if(in==null) throw new java.io.IOException();
            temp=java.io.File.createTempFile("font-",null,getFilesDir());
            try(java.io.OutputStream out=new java.io.FileOutputStream(temp)) {
                int n,total=0; byte[] buf=new byte[8192];
                while((n=in.read(buf))!=-1) {
                    total+=n;if(total>16*1024*1024)throw new java.io.IOException();
                    out.write(buf,0,n);
                }
            }
            if(new Typeface.Builder(temp).build()==null || !temp.renameTo(new java.io.File(getFilesDir(),"clock.typeface")))throw new java.io.IOException();
            preferences.edit().putInt("clockFace",4).apply();
            runOnUiThread(()->{if(!isDestroyed()){render();toast("Fonte aplicada ao relógio.");}});
        } catch(Exception invalid) {
            runOnUiThread(()->{if(!isDestroyed())toast("Escolha uma fonte TTF ou OTF de até 16 MB.");});
        } finally {if(temp!=null && temp.exists())temp.delete();}
    }

    private void showWallpaperGallery() {
        boolean lock = showsLockWallpaper();
        WallpaperGallery.show(this, backdrop.selectedAsset(lock), this::startPhoto,
                filename -> chooseSurface("asset:" + filename, lock));
    }

    private void chooseSurface(String choice, boolean lock) {
        String[] targets = {"Tela inicial", "Tela bloqueada", "As duas telas"};
        new AlertDialog.Builder(this).setTitle("Aplicar papel de parede")
                .setSingleChoiceItems(targets, lock ? 1 : 0, null)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Aplicar", (dialog, button) -> {
                    int scope = ((AlertDialog) dialog).getListView().getCheckedItemPosition();
                    backdrop.apply(choice, scope, () -> {
                        render();
                        toast("Papel de parede aplicado.");
                    });
                }).show();
    }

    boolean jarvisCanAct() {
        android.app.KeyguardManager keyguard = getSystemService(android.app.KeyguardManager.class);
        return !locked && (keyguard == null || !keyguard.isDeviceLocked()) && !isFinishing() && !isDestroyed();
    }

    List<AppCatalog.Entry> jarvisApps() {
        if (!jarvisCanAct()) return Collections.emptyList();
        return new ArrayList<>(apps);
    }

    boolean jarvisOpenApp(AppCatalog.Entry app, View source) {
        if (!jarvisCanAct()) return false;
        boolean found = false;
        for (AppCatalog.Entry current : apps) {
            if (current.component.equals(app.component)) { found=true; break; }
        }
        if (!found) return false;
        return launch(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(app.component),source,()->AppCatalog.recordLaunch(this,app));
    }

    boolean jarvisOpenScreen(Intent intent, View source) {
        return jarvisCanAct() && launch(intent, source);
    }

    private void launchEntry(AppCatalog.Entry entry, View source) {
        launch(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(entry.component),source,()->AppCatalog.recordLaunch(this,entry));
    }

    private void showControls() {
        navigate(Screen.CONTROLS);
    }

    private void openEditor() {
        if (locked) { gate.unlock(() -> { locked = false; navigate(Screen.HOME); openEditor(); }); return; }
        EditSheet sheet = new EditSheet(this, screen == Screen.LOCK ? "Personalizar bloqueio" : "Personalizar início", lastAnchor, !shouldAnimate());
        if (screen == Screen.HOME) {
            sheet.item("apps", "Editar aplicativos", () -> {
                editing = true;
                render();
                content.announceForAccessibility("Modo de edição. Toque para editar ou segure e arraste para mover.");
                if (homeApps.visible(apps).isEmpty()) homeApps.manage(apps, this::render);
            });
            sheet.item("apps", "Galeria de widgets", ()->widgets.studioPick(this::render));
            sheet.item("spark", "Grade, ícones e widgets", this::editAppearance);
        }
        sheet.item("clock", "Relógio e tela bloqueada", () -> {
            lockStyle.edit(wallpaper, lastAnchor, this::render);
        });
        sheet.item("apps","Backup da organização",()->new AlertDialog.Builder(this).setTitle("Backup da organização")
                .setItems(new String[]{"Exportar organização e aparência","Restaurar organização e aparência"},(d,index)->{
                    Intent doc=new Intent(index==0?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE).setType("application/json");
                    if(index==0)doc.putExtra(Intent.EXTRA_TITLE,"AURA-organizacao.json");
                    try{startActivityForResult(doc,index==0?87:88);}catch(ActivityNotFoundException missing){toast("Seletor indisponível.");}
                }).show());
        sheet.item("lock", "Segurança e desbloqueio", gate::settings);
        if (screen == Screen.HOME) sheet.item("lock", "Tela bloqueada", () -> navigate(Screen.LOCK));
        sheet.item("clock","Importar fonte do relógio",()->{
            Intent font=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
            try { startActivityForResult(font,72); } catch(ActivityNotFoundException ignored) {toast("Seletor indisponível.");}
        });
        sheet.item("camera", "Papéis de parede", this::showWallpaperGallery);
        sheet.item("camera","Estúdio espacial",()->openStudio(StudioSettings.Section.SPATIAL));
        sheet.item("settings", "Central de controles", this::showControls);
        sheet.item("spark", "Ajustes do AURA OS", this::showSettings);
        sheet.show();
    }

    private void appearanceChoice(EditSheet sheet,String title,String key,String[] choices) {
        int current=Math.max(0,Math.min(choices.length-1,preferences.getInt(key,0)));
        sheet.item("spark",title+" · "+choices[current],()->new AlertDialog.Builder(this)
                .setTitle(title).setSingleChoiceItems(choices,current,(d,i)->{
                    preferences.edit().putInt(key,i).apply();d.dismiss();render();
                }).setNegativeButton("Cancelar",null).show());
    }

    private void editAppearance() {
        int columns = preferences.getInt("gridColumns", 4);
        EditSheet sheet = new EditSheet(this, "Grade, ícones e widgets");
        sheet.item("apps",preferences.getBoolean("sideDock",getResources().getConfiguration().smallestScreenWidthDp >= 600)?"Dock lateral · alterar":"Dock inferior · alterar",()->{
            preferences.edit().putBoolean("sideDock",!preferences.getBoolean("sideDock",getResources().getConfiguration().smallestScreenWidthDp >= 600)).apply();render();
        });
        appearanceChoice(sheet,"Formato do Dock","dockStyle",new String[]{"Vidro oceano","Cristal fumê"});
        appearanceChoice(sheet,"Formato dos apps","iconShape",new String[]{"Curva contínua AURA","Círculo","Cantos suaves"});
        String[] motions={"Zoom do ícone","Dissolver","Deslizar","Sem animação","Mola (estilo iOS)","Expressive · ícone e janela"};
        appearanceChoice(sheet,"Ao abrir app","openMotion",motions);
        appearanceChoice(sheet,"Ao voltar ao launcher","closeMotion",motions);
        sheet.item("apps", "Grade de " + columns + " colunas", () -> new AlertDialog.Builder(this)
                .setTitle("Colunas de aplicativos")
                .setSingleChoiceItems(new String[]{"3 colunas", "4 colunas", "5 colunas"}, columns - 3,
                        (dialog, index) -> {
                            preferences.edit().putInt("gridColumns", index + 3).apply();
                            dialog.dismiss(); render();
                        }).setNegativeButton("Cancelar", null).show());
        sheet.item("spark","Pacotes de ícones · Clássico 16 e Cristal 27",()->InstalledIconPacks.choose(this,this::render));
        sheet.item("spark", "Aparência dos ícones", () -> new AlertDialog.Builder(this)
                .setTitle("Material dos ícones").setSingleChoiceItems(
                        new String[]{"Original", "Monocromático", "Âmbar", "AURA Glass Icons"},
                        preferences.getInt("iconFinish", 0), (dialog, index) -> {
                            preferences.edit().putInt("iconFinish", index).apply();
                            dialog.dismiss(); render();
                        }).setNegativeButton("Cancelar", null).show());
        sheet.item("apps","Grade avançada e cartões",()->openStudio(StudioSettings.Section.WORKSPACE));
        sheet.item("apps","Personalização do Dock",()->openStudio(StudioSettings.Section.DOCK));
        sheet.item("spark","Qualidade e refração do Liquid Glass",()->openStudio(StudioSettings.Section.GLASS));
        sheet.item("calendar", "Widgets e efeitos", this::editOptions);
        sheet.show();
    }

    private void editOptions() {
        String[] keys = {"showLabels","clockWidget","calendarWidget","noteWidget","touchWave","notificationBadges","widgetStack"};
        String[] labels = {"Nomes dos aplicativos","Relógio e bateria","Calendário do mês","Nota rápida","Ondulação ao tocar","Contadores de notificações","Pilha de widgets na Home"};
        boolean[] values = {true,true,false,false,true,true,true};
        for (int i=0;i<keys.length;i++) values[i] = preferences.getBoolean(keys[i], values[i]);
        new AlertDialog.Builder(this).setTitle("Widgets e efeitos").setMultiChoiceItems(labels,values,
                (dialog, index, enabled) -> values[index] = enabled)
                .setNegativeButton("Cancelar", null).setPositiveButton("Aplicar",(dialog, which) -> {
                    SharedPreferences.Editor edit=preferences.edit();
                    for(int i=0;i<keys.length;i++) edit.putBoolean(keys[i],values[i]);
                    edit.apply(); render();
                }).show();
    }

    private void addHomeWidget(LinearLayout body, View widget) {
        LinearLayout.LayoutParams size=lineSize(-1,-2);
        size.topMargin=dp(13);
        body.addView(widget,size);
    }

    private void addEditAction(LinearLayout bar,String label,Runnable click) {
        TextView button=text(label,14,INK,"sans-serif-medium");
        button.setGravity(Gravity.CENTER);
        button.setBackground(Glass.button(this,18,TINT,60));
        action(button, v -> click.run());
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0,dp(46),1);
        size.setMargins(dp(2),0,dp(2),0);
        bar.addView(button,size);
    }

    private boolean launch(Intent intent,View source){return launch(intent,source,null);}

    private boolean launch(Intent intent, View source,Runnable onLaunched) {
        if(locked){navigate(Screen.HOME);return false;}
        Intent opening=new Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        String identifier=opening.getComponent()==null?null:opening.getComponent().flattenToString();
        if(appPortal!=null&&appPortal.sameOpening(source,identifier))return true;
        leftAfterLaunch=false;
        launchOrigin=null;returnIcon=null;launchScreen=screen;
        String key=identifier;
        launchKey=key;
        int style=preferences.getInt("openMotion",5);
        if(shouldAnimate()&&source!=null&&source.getWidth()>0&&source.getHeight()>0){
            View icon=source;
            if(source instanceof FrameLayout && ((FrameLayout)source).getChildCount()>0 && source.getTag(R.id.launch_anchor)==null){
                View candidate=((FrameLayout)source).getChildAt(0);
                if(candidate.getWidth()>0&&candidate.getHeight()>0)icon=candidate;
            }
            Rect bounds=new Rect();
            if(AppLaunchPortal.screenBounds(icon,bounds)){
                launchOrigin=bounds;
                float scale=Math.min(1f,128f/Math.max(icon.getWidth(),icon.getHeight()));
                try{
                    returnIcon=android.graphics.Bitmap.createBitmap(Math.max(1,Math.round(icon.getWidth()*scale)),
                            Math.max(1,Math.round(icon.getHeight()*scale)),android.graphics.Bitmap.Config.ARGB_8888);
                    android.graphics.Canvas canvas=new android.graphics.Canvas(returnIcon);
                    canvas.scale(scale,scale);icon.draw(canvas);
                }catch(RuntimeException unavailable){returnIcon=null;}
            }
            if(style==5&&launchOrigin!=null&&returnIcon!=null&&appPortal!=null){
                final Rect savedBounds=new Rect(launchOrigin);
                final android.graphics.Bitmap savedIcon=returnIcon;
                final Screen savedScreen=screen;
                if(appPortal.open(icon,key,savedBounds,savedIcon,preferences.getInt("iconShape",0),()->{
                    if(!jarvisCanAct()||screen!=savedScreen){
                        launchOrigin=null;returnIcon=null;return false;
                    }
                    launchOrigin=new Rect(savedBounds);returnIcon=savedIcon;launchScreen=savedScreen;launchKey=key;
                    Bundle options=ActivityOptions.makeCustomAnimation(this,R.anim.expressive_handoff,R.anim.expressive_hold).toBundle();
                    return startApp(opening,options,onLaunched);
                }))return true;
            }
            if(appPortal!=null)appPortal.reset();
            Bundle options=(style==0||style==5)?ActivityOptions.makeScaleUpAnimation(
                    source,0,0,source.getWidth(),source.getHeight()).toBundle():
                    ActivityOptions.makeCustomAnimation(this,
                            style==1?android.R.anim.fade_in:style==2?R.anim.aura_slide:style==4?R.anim.aura_spring_in:0,
                            style==3?0:style==4?R.anim.aura_spring_out:android.R.anim.fade_out).toBundle();
            return startApp(opening,options,onLaunched);
        }
        if(appPortal!=null)appPortal.reset();
        return startApp(opening,null,onLaunched);
    }

    private boolean startApp(Intent intent,Bundle options,Runnable onLaunched){
        try{
            if(options==null)startActivity(intent);
            else startActivity(intent,options);
            if(onLaunched!=null)onLaunched.run();
            return true;
        }catch(ActivityNotFoundException|SecurityException unavailable){
            launchOrigin=null;returnIcon=null;
            toast("Nenhum app disponível para abrir esse atalho.");
            return false;
        }
    }

    private void animateReturn() {
        leftAfterLaunch = false;
        Rect origin = launchOrigin;
        launchOrigin = null;
        int style=preferences.getInt("closeMotion",5);
        if (origin == null || !shouldAnimate() || style==3){returnIcon=null;return;}
        if(style==5&&appPortal!=null&&appPortal.returnFrom(origin,returnIcon,launchKey,preferences.getInt("iconShape",0))){returnIcon=null;return;}
        if(style!=0&&style!=5){
            View home=content.getChildAt(0);returnIcon=null;
            if(home!=null && style==4){
                home.setPivotX(home.getWidth()/2f);home.setPivotY(home.getHeight()/2f);
                home.setScaleX(.92f);home.setScaleY(.92f);home.setAlpha(.6f);
                home.animate().scaleX(1).scaleY(1).alpha(1).setDuration(520).setInterpolator(MotionProfile.spring(MainActivity.this)).start();
            } else if(home!=null){home.setAlpha(style==1?.35f:.8f);home.setTranslationY(style==2?dp(38):0);
                home.animate().alpha(1).translationY(0).setDuration(270).setInterpolator(new DecelerateInterpolator()).start();}
            return;
        }
        View child = content.getChildAt(0);
        if (child == null) return;
        if (!child.isLaidOut()) {
            child.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override public void onLayoutChange(View view, int left, int top, int right, int bottom,
                        int oldLeft, int oldTop, int oldRight, int oldBottom) {
                    view.removeOnLayoutChangeListener(this);
                    if (content.getChildAt(0) == child) settleAtOrigin(child, origin);
                }
            });
            return;
        }
        settleAtOrigin(child, origin);
    }

    private boolean currentIconVisible(Rect origin) {return origin.width()>0 && origin.height()>0 && screen==launchScreen && screen!=Screen.LOCK;}

    private void settleAtOrigin(View child, Rect origin) {
        int[] location = new int[2];
        child.getLocationOnScreen(location);
        if (returnIcon!=null && !locked && currentIconVisible(origin)) {
            ImageView ghost=new ImageView(this);
            ghost.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            ghost.setScaleType(ImageView.ScaleType.FIT_CENTER);
            ghost.setImageBitmap(returnIcon);
            int[] rootPos=new int[2];content.getLocationOnScreen(rootPos);
            ghost.layout(origin.left-rootPos[0],origin.top-rootPos[1],origin.right-rootPos[0],origin.bottom-rootPos[1]);
            if(returning!=null)content.getOverlay().remove(returning);
            content.getOverlay().add(ghost);returning=ghost;
            ghost.setTranslationX((content.getWidth()/2f-origin.exactCenterX())*.36f);
            ghost.setTranslationY((content.getHeight()/2f-origin.exactCenterY())*.36f);
            ghost.setScaleX(1.7f);ghost.setScaleY(1.7f);
            ghost.animate().scaleX(1).scaleY(1).translationX(0).translationY(0).setDuration(520)
                    .setInterpolator(MotionProfile.spring(MainActivity.this))
                    .withEndAction(()->{content.getOverlay().remove(ghost);if(returning==ghost)returning=null;}).start();
        }
        returnIcon=null;
        child.setPivotX(origin.exactCenterX() - location[0]);
        child.setPivotY(origin.exactCenterY() - location[1]);
        child.setScaleX(1.055f);
        child.setScaleY(1.055f);
        child.setAlpha(.82f);
        child.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(480)
                .setInterpolator(MotionProfile.spring(MainActivity.this)).start();
    }

    private void updateReadouts() {
        Date now = new Date();
        String time = DateFormat.getTimeFormat(this).format(now);
        if (glassClock != null) {
            String pattern=(preferences.getBoolean("clock24",true)?"HH:mm":"hh:mm")+
                    (preferences.getBoolean("clockSeconds",false)?":ss":"");
            glassClock.setTime(new SimpleDateFormat(pattern,PORTUGUESE).format(now));
        }
        if (homeClock != null) homeClock.setTime(new SimpleDateFormat(preferences.getBoolean("clock24",true)?"HH:mm":"hh:mm",PORTUGUESE).format(now));
        if (date != null) {
            String formatted = new SimpleDateFormat(screen==Screen.LOCK&&preferences.getBoolean("lockShortDate",true)?"EEE, d MMM":"EEEE, d 'de' MMMM", PORTUGUESE).format(now);
            date.setText(Character.toUpperCase(formatted.charAt(0)) + formatted.substring(1));
        }
        if (railTime!=null)railTime.setText(new SimpleDateFormat(preferences.getBoolean("clock24",true)?"HH:mm":"hh:mm",PORTUGUESE).format(now));
        if (railDate!=null)railDate.setText(new SimpleDateFormat("d MMM",PORTUGUESE).format(now));
        if (dayNumber!=null)dayNumber.setText(new SimpleDateFormat("d",PORTUGUESE).format(now));
        if (dayName!=null)dayName.setText(new SimpleDateFormat("EEEE",PORTUGUESE).format(now).toUpperCase(PORTUGUESE));
        if (monthName!=null)monthName.setText(new SimpleDateFormat("MMMM",PORTUGUESE).format(now));
        if (battery != null) {
            BatteryManager power = getSystemService(BatteryManager.class);
            int level = power == null ? -1 : power.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            battery.setText(level >= 0 && level <= 100 ? level + "%" : "—");
        }
        if (alarm != null) {
            AlarmManager clock = getSystemService(AlarmManager.class);
            AlarmManager.AlarmClockInfo next = clock == null ? null : clock.getNextAlarmClock();
            alarm.setText(next == null ? "Sem alarme" : DateFormat.getTimeFormat(this).format(new Date(next.getTriggerTime())));
        }
    }

    private boolean reversePendingLaunch() {
        if(appPortal==null || !appPortal.cancelOpening())return false;
        launchOrigin=null;
        returnIcon=null;
        leftAfterLaunch=false;
        return true;
    }

    @Override public void onBackPressed() {
        if(reversePendingLaunch())return;
        if(motion!=null&&!locked&&fromScreen!=Screen.LOCK&&screen!=Screen.LOCK){motion.reverse();return;}
        if(resizingApp!=null&&editing){resizingApp=null;render();return;}
        if (editing) { editing = false; render(); }
        else if (screen == Screen.SETTINGS) navigate(settingsReturn);
        else if (screen != Screen.HOME) navigate(Screen.HOME);
        else if (!isDefaultHome()) super.onBackPressed();
    }

    private boolean shouldAnimate() {
        return !reducedMotion && ValueAnimator.areAnimatorsEnabled();
    }

    private boolean shortScreen() {
        return getResources().getConfiguration().screenHeightDp < 665;
    }

    private View widget(String glyph, String label, TextView value, Consumer<View> click) {
        LinearLayout cell = horizontal();
        cell.setGravity(Gravity.CENTER);
        cell.setPadding(dp(6), 0, dp(6), 0);
        LiquidSurface.attach(cell, wallpaper, 26, TINT, strength, click != null);
        Glyph symbol = new Glyph(this, glyph, INK);
        symbol.setContentDescription(label);
        cell.addView(symbol, lineSize(24,24));
        value.setPadding(dp(6), 0, 0, 0);
        value.setTextSize(16);
        value.setSingleLine(true);
        value.setEllipsize(TextUtils.TruncateAt.END);
        cell.addView(value);
        if (click != null) {action(cell, click);Press.apply(cell);}
        return cell;
    }

    private LinearLayout.LayoutParams weightedWidget(boolean second) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(46), 1);
        if (second) params.leftMargin = dp(9);
        return params;
    }

    private void addDock(LinearLayout dock, String glyph, String label, Intent intent) {
        boolean vertical=dock.getOrientation()==LinearLayout.VERTICAL;
        boolean labels=preferences.getBoolean("dockLabels",false);
        int edge=vertical?44:StyleValues.value(preferences,"dockIconSize",64,38,76);
        int height=edge+6+(labels?20:0);
        LinearLayout.LayoutParams size = vertical?lineSize(-1,height):new LinearLayout.LayoutParams(0,dp(height),1);
        size.setMargins(dp(2),vertical?dp(2):0,dp(2),vertical?dp(2):0);
        int slot = dock.getChildCount();
        AppCatalog.Entry chosen = dockApps.resolve(slot, apps);
        FrameLayout item = new FrameLayout(this){
            @Override protected void onMeasure(int w,int h){
                if(getChildCount()>0){
                    View icon=getChildAt(0);
                    FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)icon.getLayoutParams();
                    int side=Math.max(1,Math.min(dp(edge),MeasureSpec.getSize(w)-dp(2)));
                    lp.width=side;lp.height=side;
                }
                super.onMeasure(w,h);
            }
        };
        item.setContentDescription(chosen==null?label:homeApps.label(chosen));
        action(item,view->{
            if(editing)dockApps.edit(slot,apps,this::render);
            else if(chosen!=null)launchEntry(chosen,view);
            else launch(intent,view);
        });
        String badgePackage=chosen==null?null:chosen.component.getPackageName();
        android.graphics.drawable.Drawable artwork=chosen==null?null:chosen.newIcon(this);
        if(artwork==null){
            android.content.pm.ResolveInfo match=getPackageManager().resolveActivity(intent,android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            if(match!=null && !"android".equals(match.activityInfo.packageName)){
                android.content.ComponentName component=new android.content.ComponentName(match.activityInfo.packageName,match.activityInfo.name);
                android.graphics.drawable.Drawable packed=InstalledIconPacks.forComponent(this,component);
                artwork=IconShape.render(this,packed==null?match.loadIcon(getPackageManager()):packed);
                if(badgePackage==null)badgePackage=match.activityInfo.packageName;
            }
        }
        View face;
        String pack=InstalledIconPacks.selected(this);
        if(chosen==null && SpectrumRoles.builtin(pack)){
            android.graphics.drawable.Drawable built=SpectrumIcons.forRole(this,pack,glyph);
            if(built!=null)artwork=IconShape.render(this,built);
        }else if(chosen==null && preferences.getInt("iconFinish",0)==3){
            artwork=IconShape.render(this,GlassIcons.forRole(this,glyph));
        }
        if(artwork!=null){
            ImageView icon=new ImageView(this);
            icon.setImageDrawable(artwork);if(chosen==null)iconMaterial(icon);face=icon;
        }else face=new Glyph(this,glyph,INK);
        IconShape.apply(face,preferences.getInt("iconShape",0));
        if(artwork==null)face.setBackground(Glass.surface(this,15,TINT,60));
        if(chosen!=null)face.setTag(R.id.launch_anchor,chosen.component.flattenToString());
        FrameLayout.LayoutParams faceSize=new FrameLayout.LayoutParams(dp(edge),dp(edge),labels?Gravity.TOP|Gravity.CENTER_HORIZONTAL:Gravity.CENTER);
        if(labels)faceSize.topMargin=dp(2);
        item.addView(face,faceSize);
        if(labels){
            TextView name=workspaceLabel(chosen==null?label:homeApps.label(chosen));
            name.setTextSize(10);
            item.addView(name,new FrameLayout.LayoutParams(-1,dp(20),Gravity.BOTTOM));
        }
        if(badgePackage!=null){
            View badge=Notifications.badge(this,badgePackage);
            item.addView(badge,new FrameLayout.LayoutParams(-2,dp(18),Gravity.TOP|Gravity.END));
        }
        item.setOnLongClickListener(v -> { dockApps.edit(slot, apps, this::render); return true; });
        if(shouldAnimate()&&!editing)Press.apply(item);
        if(editing) EditMotion.decorate(item,shouldAnimate(),()->dockApps.edit(slot,apps,this::render));
        dock.addView(item, size);
    }

    private void iconMaterial(ImageView icon) {
        icon.setColorFilter(AppArtwork.tint(StyleValues.value(preferences,"iconFinish",0,0,3)));
    }

    private int workspaceRows(){
        return StyleValues.value(preferences,"gridRows",shortScreen()||sideDock()?2:3,2,5);
    }

    private String componentKey(AppCatalog.Entry entry){return entry.component.flattenToString();}

    private View workspaceTile(AppCatalog.Entry entry,WorkspacePacking.Cell span,WorkspaceCanvas canvas,int columns,int rows){
        String key=componentKey(entry);
        String title=homeApps.label(entry);
        boolean single=span.width==1&&span.height==1;
        boolean chosen=selectedApps.contains(key);
        FrameLayout host=new FrameLayout(this);
        host.setClipChildren(false);host.setClipToPadding(false);
        host.setContentDescription(title+(chosen?", selecionado":""));
        FrameLayout anchor=new FrameLayout(this);
        anchor.setTag(R.id.launch_anchor,key);
        ImageView artwork=new ImageView(this);
        artwork.setImageDrawable(entry.newIcon(this));
        artwork.setScaleType(ImageView.ScaleType.FIT_CENTER);
        artwork.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if(single){
            LinearLayout layout=vertical();layout.setGravity(Gravity.CENTER);
            host.addView(layout,fullFrame());
            // The cell is measured by WorkspaceCanvas; this square never exceeds its width.
            FrameLayout square=new FrameLayout(this){
                @Override protected void onMeasure(int w,int h){
                    int side=Math.max(1,Math.min(dp(tileWidthDp),Math.min(MeasureSpec.getSize(w),MeasureSpec.getMode(h)==MeasureSpec.UNSPECIFIED?dp(tileWidthDp):MeasureSpec.getSize(h))));
                    super.onMeasure(MeasureSpec.makeMeasureSpec(side,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(side,MeasureSpec.EXACTLY));
                }
            };
            layout.setClipChildren(false);layout.setClipToPadding(false);
            square.setClipChildren(false);square.setClipToPadding(false);
            layout.addView(square,new LinearLayout.LayoutParams(-1,dp(tileWidthDp)));
            square.addView(anchor,fullFrame());
            anchor.addView(artwork,fullFrame());
            if(editing||preferences.getBoolean("showLabels",true)){
                TextView label=workspaceLabel(title);label.setGravity(Gravity.CENTER);
                label.setTextSize(12);shadow(label);
                layout.addView(label,lineSize(-1,26));
            }
        }else{
            host.addView(anchor,fullFrame());
            anchor.setBackground(new TileSurface(this,22,TINT,strength,GlassKit.CONTROL));
            LinearLayout card=span.width>span.height?horizontal():vertical();
            card.setGravity(Gravity.CENTER);
            card.setPadding(dp(8),dp(8),dp(8),dp(8));
            anchor.addView(card,fullFrame());
            int edge=Math.min(76,Math.max(34,tileWidthDp));
            card.addView(artwork,lineSize(edge,edge));
            TextView name=workspaceLabel(title);name.setTextSize(14);name.setMaxLines(2);
            name.setSingleLine(false);name.setGravity(Gravity.CENTER);
            if(span.width>span.height){
                name.setPadding(dp(7),0,dp(3),0);card.addView(name,new LinearLayout.LayoutParams(0,-2,1));
            }else{
                name.setPadding(0,dp(8),0,0);card.addView(name,lineSize(-1,-2));
            }
        }
        FrameLayout.LayoutParams badgeSize=new FrameLayout.LayoutParams(-2,dp(18),Gravity.TOP|Gravity.END);
        badgeSize.setMargins(0,dp(1),dp(2),0);
        if(!editing)anchor.addView(Notifications.badge(this,entry.component.getPackageName()),badgeSize);

        action(host, v -> {
            if(editing){
                if(batchEditing){toggleSelected(key,v);return;}
                editWorkspaceTile(entry,columns,rows);
            }else launchEntry(entry,anchor);
        });
        host.setOnLongClickListener(v->{
            if(!editing){editing=true;render();return true;}
            if(resizingApp!=null)return false;
            List<AppCatalog.Entry> group=chosen&&batchEditing?selectedEntries():java.util.Collections.singletonList(entry);
            if(group.isEmpty())return false;
            return v.startDragAndDrop(ClipData.newPlainText("AURA",""),new View.DragShadowBuilder(anchor),new WorkspaceDrag(group),0);
        });
        if(editing) {
            host.setOnDragListener((v,event)->dropWorkspace(v,event,entry));
            if (resizingApp == null) host.setOnTouchListener(new View.OnTouchListener() {
                float downX, downY;
                boolean attempted;
                final int slop = ViewConfiguration.get(MainActivity.this).getScaledTouchSlop();
                public boolean onTouch(View v, MotionEvent e) {
                    switch (e.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN:
                            downX=e.getX(); downY=e.getY(); attempted=false;
                            v.getParent().requestDisallowInterceptTouchEvent(true);
                            break;
                        case MotionEvent.ACTION_MOVE:
                            if (!attempted && Math.hypot(e.getX()-downX,e.getY()-downY)>slop) {
                                attempted=true;
                                v.cancelLongPress();
                                v.setPressed(false);
                                v.performLongClick();
                            }
                            return attempted;
                        case MotionEvent.ACTION_UP:
                        case MotionEvent.ACTION_CANCEL:
                            v.getParent().requestDisallowInterceptTouchEvent(false);
                            return attempted;
                    }
                    return false;
                }
            });
        }
        if(editing&&batchEditing){
            if(chosen) {
                android.graphics.drawable.GradientDrawable ring=AuraPalette.solid(this,0x1536bdf3,18);
                ring.setStroke(dp(2),ACCENT);host.setBackground(ring);
            }
            TextView check=text(chosen?"✓":"○",17,chosen?0xff153950:INK,"sans-serif-medium");
            check.setGravity(Gravity.CENTER);
            check.setBackground(AuraPalette.solid(this,chosen?ACCENT:0x80546577,13));
            host.addView(check,new FrameLayout.LayoutParams(dp(25),dp(25),Gravity.TOP|Gravity.END));
            check.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        } else if(editing && key.equals(resizingApp)){
            ResizeHandles.install(host,anchor,canvas,span,columns,rows,
                    (w,h)->homeApps.resize(entry,w,h,this::render),()->pickSpan(entry,columns,rows));
        }else if(editing){
            EditMotion.decorate(anchor,shouldAnimate(),"Remover "+title+" da tela inicial",()->{
                Bundle removed = homeApps.takeShortcut(entry,apps);
                if (removed != null) {
                    removedShortcuts.add(removed);
                    render();
                    content.announceForAccessibility(title+" removido da tela inicial. Desfazer disponível.");
                }
            });
        }else if(shouldAnimate())Press.apply(host);
        return host;
    }

    private TextView workspaceLabel(String title){
        TextView label=text(title,12,INK,"sans-serif-medium");
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return label;
    }

    private void editWorkspaceTile(AppCatalog.Entry entry,int columns,int rows){
        EditSheet sheet=new EditSheet(this,homeApps.label(entry));
        sheet.item("apps","Menu do aplicativo",()->showMenu(entry,lastAnchor));
        sheet.item("apps","Redimensionar no espaço",()->{
            resizingApp=componentKey(entry);batchEditing=false;selectedApps.clear();render();
            toast("Arraste um dos quatro cantos ou toque para escolher o tamanho.");
        });
        sheet.item("spark","Escolher tamanho",()->pickSpan(entry,columns,rows));
        if(resizingApp!=null)sheet.item("apps","Encerrar redimensionamento",()->{resizingApp=null;render();});
        sheet.item("settings","Opções do atalho",()->homeApps.edit(entry,apps,this::render));
        sheet.item("spark","Aparência deste ícone",()->AppArtwork.choose(this,entry,this::render));
        sheet.show();
    }

    private void pickSpan(AppCatalog.Entry entry,int columns,int rows){
        List<String> labels=new ArrayList<>();
        List<WorkspacePacking.Span> sizes=new ArrayList<>();
        for(int h=1;h<=Math.min(rows,3);h++)
            for(int w=1;w<=Math.min(columns,4);w++){
                sizes.add(new WorkspacePacking.Span(w,h));labels.add(w+" × "+h);
            }
        new AlertDialog.Builder(this).setTitle("Tamanho de "+homeApps.label(entry))
                .setItems(labels.toArray(new String[0]),(d,i)->{
                    WorkspacePacking.Span span=sizes.get(i);
                    homeApps.resize(entry,span.width,span.height,this::render);
                }).setNegativeButton("Cancelar",null).show();
    }

    private void toggleSelected(String key,View view){
        if(!selectedApps.remove(key))selectedApps.add(key);
        if(preferences.getBoolean("gridHaptics",true))view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        render();
    }

    private List<AppCatalog.Entry> selectedEntries(){
        List<AppCatalog.Entry> entries=new ArrayList<>();
        for(AppCatalog.Entry entry:homeApps.visible(apps))
            if(selectedApps.contains(componentKey(entry)))entries.add(entry);
        return entries;
    }

    private void createSelectedFolder(AppCatalog.Entry extra){
        List<AppCatalog.Entry> group=selectedEntries();
        if(extra!=null&&!group.contains(extra))group.add(extra);
        menus.createFolder(group,()->{selectedApps.clear();batchEditing=false;render();});
    }

    private void moveSelected(){
        List<AppCatalog.Entry> candidates=new ArrayList<>();
        for(AppCatalog.Entry entry:homeApps.visible(apps))if(!selectedApps.contains(componentKey(entry)))candidates.add(entry);
        if(candidates.isEmpty()){toast("Desmarque pelo menos um app para usá-lo como destino.");return;}
        String[] names=new String[candidates.size()];
        for(int i=0;i<candidates.size();i++)names[i]="Antes de "+homeApps.label(candidates.get(i));
        new AlertDialog.Builder(this).setTitle("Mover aplicativos juntos")
                .setItems(names,(d,i)->homeApps.moveGroup(selectedApps,candidates.get(i),apps,this::render))
                .setNegativeButton("Cancelar",null).show();
    }

    private boolean dropWorkspace(View view,DragEvent event,AppCatalog.Entry target){
        if(!(event.getLocalState() instanceof WorkspaceDrag))return false;
        WorkspaceDrag drag=(WorkspaceDrag)event.getLocalState();
        switch(event.getAction()){
            case DragEvent.ACTION_DRAG_ENTERED:view.setAlpha(.6f);break;
            case DragEvent.ACTION_DRAG_EXITED:
            case DragEvent.ACTION_DRAG_ENDED:view.setAlpha(1);break;
            case DragEvent.ACTION_DROP:
                view.setAlpha(1);
                if(!drag.contains(target)){
                    if(preferences.getBoolean("gridHaptics",true))view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    new AlertDialog.Builder(this).setTitle(drag.entries.size()>1?"Organizar grupo":"Organizar aplicativo")
                            .setItems(new String[]{"Mover na grade","Criar pasta com o destino"},(d,i)->{
                                if(i==0){
                                    if(drag.entries.size()==1)homeApps.move(drag.entries.get(0),target,apps,this::render);
                                    else homeApps.moveGroup(drag.keys(),target,apps,this::render);
                                }else{
                                    List<AppCatalog.Entry> members=new ArrayList<>(drag.entries);members.add(target);
                                    menus.createFolder(members,()->{batchEditing=false;selectedApps.clear();render();});
                                }
                            }).setNegativeButton("Cancelar",null).show();
                }
                break;
            default:break;
        }
        return true;
    }

    private FrameLayout roundButton(String icon, String label, Consumer<View> click) {
        FrameLayout button = new FrameLayout(this);
        button.setContentDescription(label);
        LiquidSurface.attach(button, wallpaper, 32, TINT, strength, true, GlassKit.LOCK);
        GlassKit.lift(button, GlassKit.LOCK);
        if (icon.equals("torch")) button.addView(new TorchGlyph(this, INK), new FrameLayout.LayoutParams(dp(26), dp(32), Gravity.CENTER));
        else button.addView(new Glyph(this, icon, INK), fullFrame());
        action(button, click);
        Press.apply(button);
        return button;
    }

    private void action(View view, Consumer<View> click) {
        view.setFocusable(true);
        view.setOnClickListener(v -> { lastAnchor = v; click.accept(v); });
        view.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Button");
            }
        });
    }

    private void shadow(TextView view) {
        view.setShadowLayer(dp(3), 0, dp(1), 0xc50b1119);
    }

    private TextView text(String value, float size, int color, String font) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextColor(color);
        AuraTypography.apply(view,size,font.contains("medium")||font.contains("bold"));
        view.setTypeface(Typeface.create(font, Typeface.NORMAL));
        return view;
    }

    private LinearLayout vertical() {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    private LinearLayout horizontal() {
        return new LinearLayout(this);
    }

    private LinearLayout.LayoutParams lineSize(int width, int height) {
        return new LinearLayout.LayoutParams(width < 0 ? width : dp(width), height < 0 ? height : dp(height));
    }

    private FrameLayout.LayoutParams fullFrame() {
        return new FrameLayout.LayoutParams(-1, -1);
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private Screen gestureDestination(int choice){
        switch(choice){
            case 0:return Screen.APPS;
            case 1:return Screen.SEARCH;
            case 3:return Screen.CONTROLS;
            case 4:return Screen.NOTICES;
            default:return null;
        }
    }

    private final class GestureFrame extends FrameLayout {
        private float startX;
        private float startY;
        private boolean held;
        private final int slop = ViewConfiguration.get(MainActivity.this).getScaledTouchSlop();
        private final Runnable hold = () -> {
            if (!hasWindowFocus() || (screen != Screen.HOME && screen != Screen.LOCK)) return;
            held = true;
            long now = android.os.SystemClock.uptimeMillis();
            MotionEvent cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, startX, startY, 0);
            super.dispatchTouchEvent(cancel);
            cancel.recycle();
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            openEditor();
        };

        void cancelHold() { removeCallbacks(hold); }

        private boolean nativeHoldAt(View view, float x, float y) {
            if (view.getVisibility() != View.VISIBLE) return false;
            Rect area = new Rect();
            if (!view.getGlobalVisibleRect(area) || !area.contains((int)x,(int)y)) return false;
            if (view != this && view.isLongClickable()) return true;
            if (view instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) view;
                for (int i = group.getChildCount() - 1; i >= 0; i--)
                    if (nativeHoldAt(group.getChildAt(i),x,y)) return true;
            }
            return false;
        }

        private boolean segmentAt(View view,float x,float y){
            Rect area=new Rect();
            if(view.getVisibility()!=View.VISIBLE||!AppLaunchPortal.screenBounds(view,area)||!area.contains((int)x,(int)y))return false;
            if(view instanceof GlassSegments || view instanceof WidgetStack)return true;
            if(view instanceof ViewGroup){
                ViewGroup group=(ViewGroup)view;
                for(int i=group.getChildCount()-1;i>=0;i--)if(segmentAt(group.getChildAt(i),x,y))return true;
            }
            return false;
        }

        private boolean interactiveAt(View view,float x,float y){
            if(view.getVisibility()!=View.VISIBLE)return false;
            Rect area=new Rect();
            if(!view.getGlobalVisibleRect(area)||!area.contains((int)x,(int)y))return false;
            if(view!=this && !(view instanceof ScrollView) && (view.isClickable()||view.isLongClickable()))return true;
            if(view instanceof ViewGroup){
                ViewGroup group=(ViewGroup)view;
                for(int i=group.getChildCount()-1;i>=0;i--)if(interactiveAt(group.getChildAt(i),x,y))return true;
            }
            return false;
        }

        private android.view.VelocityTracker tracker;
        private boolean dragging, unlockDrag, horizontal;
        private float offset;
        private boolean interrupted;
        private boolean pendingJarvis,emptyDown,childControl;
        private long lastEmptyTap;
        private float lastEmptyX,lastEmptyY;
        private float pinchSpan;
        private int dragDirection;

        GestureFrame() { super(MainActivity.this); }

        private boolean scrolls(View v, int direction, float x, float y) {
            Rect bounds = new Rect();
            if (!v.getGlobalVisibleRect(bounds) || !bounds.contains((int)x,(int)y)) return false;
            if (v.canScrollVertically(direction)) return true;
            if (v instanceof ViewGroup) {
                ViewGroup group = (ViewGroup)v;
                for (int i=0; i<group.getChildCount(); i++)
                    if (scrolls(group.getChildAt(i),direction,x,y)) return true;
            }
            return false;
        }

        private void cancelChildren(MotionEvent e) {
            MotionEvent cancel = MotionEvent.obtain(e);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel);
            cancel.recycle();
        }

        @Override public boolean dispatchTouchEvent(MotionEvent e) {
            int action = e.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN)childControl=segmentAt(this,e.getRawX(),e.getRawY());
            if(childControl){
                boolean handled=super.dispatchTouchEvent(e);
                if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)childControl=false;
                return handled;
            }
            if (action == MotionEvent.ACTION_DOWN) {
                if (tracker != null) tracker.recycle();
                tracker = android.view.VelocityTracker.obtain();
                held = dragging = unlockDrag = horizontal = pendingJarvis = false;
                emptyDown=screen==Screen.HOME&&!editing&&!interactiveAt(this,e.getRawX(),e.getRawY());
                pinchSpan = 0; offset = 0; interrupted=false;
                startX=e.getX(); startY=e.getY();
                cancelHold();
                if (motion != null) {
                    motion.stop();
                    interrupted=true;
                    dragging = true;
                    offset = motion.position;
                    dragDirection = motion.direction;
                } else if (screen == Screen.HOME || screen == Screen.LOCK) {
                    if (shouldAnimate() && preferences.getBoolean("touchWave",true)) wave.emit(startX,startY);
                    if (!nativeHoldAt(this,e.getRawX(),e.getRawY())) {
                        lastAnchor = null;
                        postDelayed(hold,ViewConfiguration.getLongPressTimeout());
                    }
                }
            }
            if (tracker != null) tracker.addMovement(e);
            float dx = e.getX()-startX, dy = e.getY()-startY;
            if (action != MotionEvent.ACTION_DOWN && (action != MotionEvent.ACTION_MOVE
                    || Math.abs(dx)>slop || Math.abs(dy)>slop)) cancelHold();
            if (!dragging && screen == Screen.HOME && e.getPointerCount() == 2 && !held && preferences.getBoolean("gesturePinch",true)) {
                float span=(float)Math.hypot(e.getX(1)-e.getX(0), e.getY(1)-e.getY(0));
                if (action == MotionEvent.ACTION_POINTER_DOWN) pinchSpan=span;
                if (pinchSpan>0 && span < pinchSpan-dp(18)) {
                    cancelChildren(e); held=true; editing=true; render(); return true;
                }
            }
            if (held) return true;
            if (!dragging && action == MotionEvent.ACTION_MOVE && !editing) {
                if ((screen == Screen.HOME || screen==Screen.TODAY || (screen==Screen.APPS&&startX<dp(34)&&dx>0)) && Math.abs(dx)>dp(30) && Math.abs(dx)>Math.abs(dy)*1.6) {
                    if (!horizontal) cancelChildren(e);
                    horizontal=true;
                } else if (!horizontal && Math.abs(dy)>slop*2 && Math.abs(dy)>Math.abs(dx)*1.45) {
                    int sign = dy>0 ? 1 : -1;
                    boolean edge = startY<getHeight()*.18 || startY>getHeight()*.82;
                    boolean consumes = getChildCount()>0 && scrolls(getChildAt(0),-sign,e.getRawX(),e.getRawY()-dy);
                    Screen next = null;
                    if (!consumes || edge) {
                        if (screen==Screen.HOME) {
                            int choice=sign<0?preferences.getInt("gestureUp",0):
                                    startX<getWidth()*.30?4:startX>getWidth()*.70?3:preferences.getInt("gestureDown",1);
                            pendingJarvis=choice==2;
                            next=gestureDestination(choice);
                        }
                        else if (screen==Screen.LOCK && sign<0) next=Screen.HOME;
                        else if ((screen==Screen.APPS || screen==Screen.SETTINGS) && sign>0) next=Screen.HOME;
                        else if ((screen==Screen.SEARCH || screen==Screen.CONTROLS || screen==Screen.NOTICES) && sign<0) next=Screen.HOME;
                    }
                    if (next!=null||pendingJarvis) {
                        cancelChildren(e); dragging=true; dragDirection=sign;
                        unlockDrag=pendingJarvis || locked || !shouldAnimate();
                        if (!unlockDrag) begin(next);
                        pendingDestination=next;
                    }
                }
            }
            if (horizontal) {
                View pageView=getChildCount()==0?null:getChildAt(getChildCount()-1);
                if(action==MotionEvent.ACTION_MOVE&&pageView!=null&&shouldAnimate()&&preferences.getBoolean("elasticScroll",true)){
                    pageView.animate().cancel();ViewSpring.cancel(pageView);
                    pageView.setTranslationX(OpticsMath.resistance(dx*.45f,dp(92)));
                }
                if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
                    if(pageView!=null){
                        pageView.animate().cancel();ViewSpring.cancel(pageView);
                        if(shouldAnimate()){
                            if(pageView.getTranslationX()!=0){
                                float releaseX=0;
                                if(tracker!=null&&action==MotionEvent.ACTION_UP){tracker.computeCurrentVelocity(1000);releaseX=tracker.getXVelocity()*.45f;}
                                ViewSpring.translationX(pageView,0,releaseX);
                            }
                        }
                        else pageView.setTranslationX(0);
                    }
                }
                if (action==MotionEvent.ACTION_UP && Math.abs(dx)>dp(45)){
                    if(screen==Screen.TODAY && dx<0)navigateHorizontal(Screen.HOME,1);
                    else if(screen==Screen.HOME && dx>0 && page==0)navigateHorizontal(Screen.TODAY,-1);
                    else if(screen==Screen.HOME&&dx<0&&page>=pageCount-1)navigateHorizontal(Screen.APPS,1);
                    else if(screen==Screen.HOME)changePage(page+(dx<0?1:-1));
                    else if(screen==Screen.APPS&&dx>0)navigateHorizontal(Screen.HOME,-1);
                }
                return true;
            }
            if (dragging) {
                float travel=Math.max(dp(150),getHeight()*.56f);
                float position=offset+dy*dragDirection/travel;
                if (motion!=null && action==MotionEvent.ACTION_MOVE) motion.draw(position);
                if (action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL) {
                    float speed=0;
                    if (tracker!=null) { tracker.computeCurrentVelocity(1000); speed=tracker.getYVelocity()*dragDirection/travel; }
                    boolean commit= action==MotionEvent.ACTION_UP && FlowMath.completeGesture(position,speed);
                    if(interrupted && motion!=null && Math.abs(dy)<slop && action==MotionEvent.ACTION_UP) {
                        commit=motion.target==1;speed=motion.velocity;
                    }
                    dragging=false;
                    if (motion!=null) motion.settle(commit,speed);
                    else if (commit && unlockDrag) {
                        if(pendingJarvis)openJarvis();
                        else if(pendingDestination!=null)navigate(pendingDestination);
                    }
                    pendingJarvis=false;
                    pendingDestination=null;
                }
                return true;
            }
            if(action==MotionEvent.ACTION_UP && emptyDown && screen==Screen.HOME&&!editing
                    && preferences.getBoolean("gestureDouble",false) && Math.abs(dx)<slop&&Math.abs(dy)<slop){
                long now=e.getEventTime();
                if(now-lastEmptyTap<=ViewConfiguration.getDoubleTapTimeout()
                        && Math.hypot(startX-lastEmptyX,startY-lastEmptyY)<dp(38)){
                    lastEmptyTap=0;
                    cancelChildren(e);
                    navigate(Screen.LOCK);
                    return true;
                }
                lastEmptyTap=now;lastEmptyX=startX;lastEmptyY=startY;
            }else if(action==MotionEvent.ACTION_UP)lastEmptyTap=0;
            return super.dispatchTouchEvent(e) || screen==Screen.HOME || screen==Screen.LOCK;
        }
        private Screen pendingDestination;
    }
}
