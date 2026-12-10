package com.aurora.launcher;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** User-started, bounded system overlays. The compositor supplies blur where supported;
 * no screen capture, accessibility service or private system interfaces are needed. */
public final class LivePanels extends Service {
    private static final String STOP = "com.aurora.launcher.STOP_LIVE_PANELS";
    private static final String CHANNEL = "aura_live_panels";
    private static final int NOTIFICATION = 128;
    private static final String BLUR = "livePanelsBlur";
    private static final String AUTO_CLOSE = "liveVolumeAutoClose";
    private static final long VOLUME_TIMEOUT = 4000;
    private static boolean running;

    private final Handler main = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private WindowManager windows;
    private Context ui;
    private AudioManager audio;
    private KeyguardManager keyguard;
    private PowerManager power;
    private View handle;
    private WindowManager.LayoutParams handleParams;
    private Dialog panel;
    private LinearLayout body;
    private boolean volumePanel;
    private boolean expanded;
    private boolean closing;
    private VerticalVolumeSlider verticalSlider;
    private final List<StreamControl> streamControls = new ArrayList<>();
    private Consumer<Boolean> blurListener;
    private boolean receiverRegistered;

    private final Runnable dismissVolume = () -> closePanel(true);
    private final Runnable refreshVolume = new Runnable() {
        @Override public void run() {
            if (panel == null || closing) return;
            if (verticalSlider != null) verticalSlider.sync();
            for (StreamControl control : streamControls) control.sync();
            main.postDelayed(this, 300);
        }
    };
    private final BroadcastReceiver screenEvents = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                closePanel(false);
                removeHandle();
            } else if (Intent.ACTION_USER_PRESENT.equals(intent.getAction()) ||
                    Intent.ACTION_SCREEN_ON.equals(intent.getAction())) {
                if (!isLocked()) attachHandle();
            }
        }
    };

    static void configure(Activity host) {
        SharedPreferences settings = host.getSharedPreferences("aurora", Context.MODE_PRIVATE);
        LinearLayout choices = new LinearLayout(host);
        choices.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * host.getResources().getDisplayMetrics().density);
        choices.setPadding(pad, pad / 2, pad, pad / 2);
        TextView explain = new TextView(host);
        explain.setText("Uma aba lateral abre a central e o volume sobre outros apps. O vidro usa o desfoque do Android, quando disponível. As teclas físicas continuam com o controle nativo.");
        choices.addView(explain);
        CheckBox blur = new CheckBox(host);
        blur.setText("Vidro ao vivo (se o aparelho suportar)");
        blur.setChecked(settings.getBoolean(BLUR, true));
        blur.setOnCheckedChangeListener((button, checked) -> settings.edit().putBoolean(BLUR, checked).apply());
        choices.addView(blur);
        CheckBox autoClose = new CheckBox(host);
        autoClose.setText("Recolher volume após alguns segundos");
        autoClose.setChecked(settings.getBoolean(AUTO_CLOSE, true));
        autoClose.setOnCheckedChangeListener((button, checked) -> settings.edit().putBoolean(AUTO_CLOSE, checked).apply());
        choices.addView(autoClose);
        boolean allowed = Settings.canDrawOverlays(host);
        TextView status = new TextView(host);
        status.setText(running ? "Painéis ativos" : allowed ? "Pronto para ativar" :
                "Conceda a permissão de sobreposição e retorne a esta tela para ativar.");
        choices.addView(status);
        new AlertDialog.Builder(host).setTitle("Painéis flutuantes AURA").setView(choices)
                .setNegativeButton("Voltar", null)
                .setPositiveButton(running ? "Desativar" : allowed ? "Ativar" : "Permitir", (dialog, which) -> {
                    if (running) {
                        host.stopService(new Intent(host, LivePanels.class));
                        return;
                    }
                    if (!Settings.canDrawOverlays(host)) {
                        try {
                            host.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:" + host.getPackageName())));
                        } catch (RuntimeException e) {
                            Toast.makeText(host, "Ajuste de sobreposição indisponível.", Toast.LENGTH_SHORT).show();
                        }
                        return;
                    }
                    try {
                        host.startForegroundService(new Intent(host, LivePanels.class));
                        if (Build.VERSION.SDK_INT >= 33 && host.checkSelfPermission(
                                android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                            host.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 128);
                        }
                    } catch (RuntimeException e) {
                        Toast.makeText(host, "Não foi possível ativar os painéis.", Toast.LENGTH_SHORT).show();
                    }
                }).show();
    }

    @Override public void onCreate() {
        super.onCreate();
        prefs = getSharedPreferences("aurora", MODE_PRIVATE);
        audio = getSystemService(AudioManager.class);
        keyguard = getSystemService(KeyguardManager.class);
        power = getSystemService(PowerManager.class);
        Context windowContext = this;
        if (Build.VERSION.SDK_INT >= 30) {
            android.hardware.display.DisplayManager displays = getSystemService(android.hardware.display.DisplayManager.class);
            android.view.Display display = displays == null ? null : displays.getDisplay(android.view.Display.DEFAULT_DISPLAY);
            if (display != null) {
                windowContext = createDisplayContext(display).createWindowContext(
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null);
            }
        }
        ui = new ContextThemeWrapper(windowContext, R.style.AuraOverlayTheme);
        windows = ui.getSystemService(WindowManager.class);
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenEvents, filter, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(screenEvents, filter);
        receiverRegistered = true;
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL, "Painéis flutuantes", NotificationManager.IMPORTANCE_LOW));
        PendingIntent stop = PendingIntent.getService(this, 0, new Intent(this, LivePanels.class).setAction(STOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_menu_manage)
                .setContentTitle("Painéis AURA ativos")
                .setContentText("Use a aba lateral para controles ou volume.")
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "Desativar", stop).build())
                .build();
        startForeground(NOTIFICATION, notification);
        if (!Settings.canDrawOverlays(this) || windows == null || audio == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        running = true;
        attachHandle();
        return START_NOT_STICKY;
    }

    private boolean isLocked() {
        return (keyguard != null && keyguard.isKeyguardLocked()) || (power != null && !power.isInteractive());
    }

    private boolean canShow() {
        return running && Settings.canDrawOverlays(this) && !isLocked();
    }

    private void attachHandle() {
        if (handle != null || !canShow()) return;
        LinearLayout strip = column();
        strip.setPadding(dp(2), dp(3), dp(2), dp(3));
        strip.setBackground(glass(18, false));
        TextView central = button("≡", () -> open(false));
        central.setTextSize(24);
        central.setContentDescription("Abrir central de controle AURA. Arraste para mover.");
        TextView volume = button("♪", () -> open(true));
        volume.setTextSize(22);
        volume.setContentDescription("Abrir volume AURA. Arraste para mover.");
        strip.addView(central, new LinearLayout.LayoutParams(dp(44), dp(49)));
        strip.addView(volume, new LinearLayout.LayoutParams(dp(44), dp(49)));
        handleParams = new WindowManager.LayoutParams(dp(48), dp(104),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        handleParams.gravity = Gravity.TOP | Gravity.RIGHT;
        handleParams.x = dp(3);
        handleParams.y = clampHandleY(prefs.getInt("liveHandleY", dp(128)));
        bindDrag(central);
        bindDrag(volume);
        try {
            windows.addView(strip, handleParams);
            handle = strip;
        } catch (RuntimeException unavailable) {
            handleParams = null;
            stopSelf();
        }
    }

    private int clampHandleY(int y) {
        int height = ui.getResources().getDisplayMetrics().heightPixels;
        return Math.max(dp(8), Math.min(y, Math.max(dp(8), height - dp(180))));
    }

    private void bindDrag(View button) {
        button.setOnTouchListener(new View.OnTouchListener() {
            float y;
            int initial;
            boolean moving;
            @Override public boolean onTouch(View view, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        y = event.getRawY();
                        initial = handleParams != null ? handleParams.y : dp(128);
                        moving = false;
                        view.setPressed(true);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (handle == null || handleParams == null) return true;
                        float delta = event.getRawY() - y;
                        if (Math.abs(delta) > dp(10)) moving = true;
                        if (moving) {
                            handleParams.y = clampHandleY(initial + Math.round(delta));
                            try { windows.updateViewLayout(handle, handleParams); }
                            catch (RuntimeException unavailable) { stopSelf(); }
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        view.setPressed(false);
                        if (moving && handleParams != null) prefs.edit().putInt("liveHandleY", handleParams.y).apply();
                        else view.performClick();
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        view.setPressed(false);
                        return true;
                    default: return true;
                }
            }
        });
    }

    private void removeHandle() {
        if (handle == null) return;
        View old = handle;
        handle = null;
        handleParams = null;
        try { windows.removeViewImmediate(old); } catch (RuntimeException ignored) { }
    }

    private void open(boolean volume) {
        if (!canShow()) {
            if (!Settings.canDrawOverlays(this)) stopSelf();
            return;
        }
        if (panel != null) return;
        removeHandle();
        volumePanel = volume;
        expanded = false;
        closing = false;
        Dialog dialog = new Dialog(ui, R.style.AuraOverlayTheme);
        panel = dialog;
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(true);
        Window window = dialog.getWindow();
        window.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL);
        window.getDecorView().setPadding(0, 0, 0, 0);
        window.setGravity(Gravity.RIGHT | Gravity.TOP);
        WindowManager.LayoutParams lp = window.getAttributes();
        lp.x = dp(10);
        lp.y = volume ? dp(132) : dp(18);
        lp.windowAnimations = 0;
        window.setAttributes(lp);
        dialog.setOnDismissListener(d -> finishPanel(dialog));
        dialog.setOnKeyListener((d, code, event) -> {
            if (code != android.view.KeyEvent.KEYCODE_BACK) return false;
            if (event.getAction() == android.view.KeyEvent.ACTION_UP) closePanel(true);
            return true;
        });
        try {
            buildPanel();
            dialog.show();
            resizePanel();
            updateBlur();
            if (Build.VERSION.SDK_INT >= 31) {
                blurListener = enabled -> {
                    if (panel == dialog) updateBlur();
                };
                windows.addCrossWindowBlurEnabledListener(getMainExecutor(), blurListener);
            }
            if (animate()) {
                body.setAlpha(0f);
                body.setTranslationX(dp(12));
                body.animate().alpha(1f).translationX(0f).setDuration(190)
                        .setInterpolator(new DecelerateInterpolator(1.7f)).start();
            }
            main.post(refreshVolume);
            scheduleVolumeClose();
        } catch (RuntimeException unavailable) {
            closePanel(false);
            Toast.makeText(this, "Não foi possível abrir o painel.", Toast.LENGTH_SHORT).show();
        }
    }

    private void resizePanel() {
        if (panel == null) return;
        int screenWidth = ui.getResources().getDisplayMetrics().widthPixels;
        int width = volumePanel && !expanded ? dp(112) : Math.min(screenWidth - dp(20), dp(370));
        panel.getWindow().setLayout(Math.max(dp(100), width), WindowManager.LayoutParams.WRAP_CONTENT);
    }

    private void updateBlur() {
        if (panel == null) return;
        boolean live = false;
        if (Build.VERSION.SDK_INT >= 31) {
            live = prefs.getBoolean(BLUR, true) && !GlassAppearance.lowPower(ui)
                    && GlassAppearance.mode(ui) != GlassAppearance.OPAQUE && windows.isCrossWindowBlurEnabled();
        }
        panel.getWindow().setBackgroundDrawable(glass(volumePanel && !expanded ? 30 : 28, live));
        if (Build.VERSION.SDK_INT >= 31) {
            panel.getWindow().setBackgroundBlurRadius(live ? dp(volumePanel ? 17 : 24) : 0);
        }
    }

    private GradientDrawable glass(int radius, boolean live) {
        int[] colors = live ? new int[]{0xb3284057, 0xa81a283b, 0xc2132030}
                : new int[]{0xff344457, 0xff202d3c, 0xff17212e};
        GradientDrawable surface = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        surface.setCornerRadius(dp(radius));
        surface.setStroke(dp(1), 0x7cafd9fa);
        return surface;
    }

    private void buildPanel() {
        streamControls.clear();
        verticalSlider = null;
        body = column();
        body.setPadding(dp(12), dp(12), dp(12), dp(12));
        if (volumePanel && !expanded) {
            TextView title = text("Volume", 14, AuraPalette.MUTED, true);
            title.setGravity(Gravity.CENTER);
            body.addView(title, new LinearLayout.LayoutParams(-1, dp(28)));
            verticalSlider = new VerticalVolumeSlider(ui, audio, this::scheduleVolumeClose);
            body.addView(verticalSlider, new LinearLayout.LayoutParams(-1, dp(190)));
            add(body, button("Mais", () -> {
                expanded = true;
                main.removeCallbacks(dismissVolume);
                buildPanel();
                resizePanel();
                updateBlur();
            }), 7);
            add(body, button("Fechar", () -> closePanel(true)), 5);
        } else if (volumePanel) {
            header("Som e volume");
            add(body, new StreamControl("Mídia", AudioManager.STREAM_MUSIC).view, 8);
            add(body, new StreamControl("Toque", AudioManager.STREAM_RING).view, 8);
            add(body, new StreamControl("Alarme", AudioManager.STREAM_ALARM).view, 8);
            add(body, button("Painel de som do sistema", () -> settings(Settings.ACTION_SOUND_SETTINGS)), 8);
        } else {
            header("Central AURA");
            add(body, text("Conectividade", 13, AuraPalette.MUTED, true), 6);
            pair("Wi-Fi", () -> settings(Build.VERSION.SDK_INT >= 29 ?
                    Settings.Panel.ACTION_INTERNET_CONNECTIVITY : Settings.ACTION_WIFI_SETTINGS),
                    "Bluetooth", () -> settings(Settings.ACTION_BLUETOOTH_SETTINGS));
            pair("Dados móveis", () -> settings(Settings.ACTION_DATA_USAGE_SETTINGS),
                    "Modo avião", () -> settings(Settings.ACTION_AIRPLANE_MODE_SETTINGS));
            add(body, text("Ajustes rápidos", 13, AuraPalette.MUTED, true), 12);
            add(body, brightness(), 6);
            add(body, new StreamControl("Mídia", AudioManager.STREAM_MUSIC).view, 8);
            LinearLayout transport = new LinearLayout(ui);
            for (int code : new int[]{android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS,
                    android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, android.view.KeyEvent.KEYCODE_MEDIA_NEXT}) {
                TextView key = button(code == 88 ? "Anterior" : code == 85 ? "Pausar / tocar" : "Próxima",
                        () -> {
                            audio.dispatchMediaKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, code));
                            audio.dispatchMediaKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, code));
                        });
                LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, dp(44), 1);
                if (transport.getChildCount() > 0) size.leftMargin = dp(5);
                transport.addView(key, size);
            }
            add(body, transport, 8);
            pair("Não perturbe", () -> settings("android.settings.ZEN_MODE_SETTINGS"), "Tela", () -> settings(Settings.ACTION_DISPLAY_SETTINGS));
            pair("Economia", () -> settings(Settings.ACTION_BATTERY_SAVER_SETTINGS), "Som", () -> settings(Settings.ACTION_SOUND_SETTINGS));
            add(body, button("Desativar painéis flutuantes", this::stopSelf), 12);
        }
        ScrollView scroll = new ScrollView(ui);
        scroll.setFillViewport(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(body);
        panel.setContentView(scroll);
    }

    private void header(String title) {
        LinearLayout line = new LinearLayout(ui);
        line.setGravity(Gravity.CENTER_VERTICAL);
        TextView label = text(title, 22, AuraPalette.INK, true);
        line.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
        TextView close = button("×", () -> closePanel(true));
        close.setTextSize(24);
        close.setContentDescription("Fechar painel");
        line.addView(close, new LinearLayout.LayoutParams(dp(48), dp(48)));
        body.addView(line);
    }

    private void pair(String first, Runnable firstAction, String second, Runnable secondAction) {
        LinearLayout row = new LinearLayout(ui);
        row.addView(button(first, firstAction), new LinearLayout.LayoutParams(0, dp(54), 1));
        LinearLayout.LayoutParams right = new LinearLayout.LayoutParams(0, dp(54), 1);
        right.leftMargin = dp(7);
        row.addView(button(second, secondAction), right);
        add(body, row, 7);
    }

    private View brightness() {
        LinearLayout box = column();
        box.setPadding(dp(10), dp(7), dp(10), dp(5));
        box.setBackground(AuraPalette.solid(ui, 0x443c5e7b, 18));
        TextView label = text("Brilho do aparelho", 15, AuraPalette.INK, true);
        box.addView(label);
        if (!Settings.System.canWrite(this)) {
            add(box, button("Permitir ajuste de brilho", () -> {
                try {
                    startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                            Uri.parse("package:" + getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    closePanel(false);
                } catch (RuntimeException unavailable) { settings(Settings.ACTION_DISPLAY_SETTINGS); }
            }), 5);
            return box;
        }
        SeekBar bar = seek(255);
        bar.setContentDescription("Brilho do aparelho");
        bar.setProgress(Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seek, int value, boolean user) {
                if (!user) return;
                try {
                    Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, Math.max(5, value));
                } catch (RuntimeException ignored) { }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { bar.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); }
        });
        box.addView(bar, new LinearLayout.LayoutParams(-1, dp(48)));
        return box;
    }

    private final class StreamControl {
        final LinearLayout view;
        final int stream;
        final SeekBar bar;
        final TextView value;
        boolean dragging;

        StreamControl(String label, int stream) {
            this.stream = stream;
            view = column();
            view.setPadding(dp(10), dp(8), dp(10), dp(4));
            view.setBackground(AuraPalette.solid(ui, 0x443c5e7b, 18));
            LinearLayout heading = new LinearLayout(ui);
            heading.addView(text(label, 15, AuraPalette.INK, true), new LinearLayout.LayoutParams(0, -2, 1));
            value = text("", 13, AuraPalette.ACCENT, true);
            heading.addView(value);
            view.addView(heading);
            bar = seek(Math.max(1, audio.getStreamMaxVolume(stream)));
            if (Build.VERSION.SDK_INT >= 28) bar.setMin(audio.getStreamMinVolume(stream));
            bar.setContentDescription("Volume de " + label);
            view.addView(bar, new LinearLayout.LayoutParams(-1, dp(46)));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar bar, int progress, boolean user) {
                    if (!user) return;
                    try { audio.setStreamVolume(stream, progress, 0); }
                    catch (RuntimeException denied) { }
                    value.setText(Math.round(100f * audio.getStreamVolume(stream) / bar.getMax()) + "%");
                }
                @Override public void onStartTrackingTouch(SeekBar bar) { dragging = true; }
                @Override public void onStopTrackingTouch(SeekBar bar) {
                    dragging = false;
                    sync();
                    bar.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                }
            });
            streamControls.add(this);
            sync();
        }
        void sync() {
            if (dragging) return;
            int current = audio.getStreamVolume(stream);
            if (bar.getProgress() != current) bar.setProgress(current);
            value.setText(Math.round(100f * current / bar.getMax()) + "%");
        }
    }

    private void settings(String action) {
        try {
            startActivity(new Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            closePanel(false);
        } catch (RuntimeException unavailable) {
            Toast.makeText(this, "Ajuste indisponível neste aparelho.", Toast.LENGTH_SHORT).show();
        }
    }

    private void scheduleVolumeClose() {
        main.removeCallbacks(dismissVolume);
        if (panel != null && volumePanel && !expanded && prefs.getBoolean(AUTO_CLOSE, true)
                && (verticalSlider == null || !verticalSlider.dragging())) {
            main.postDelayed(dismissVolume, VOLUME_TIMEOUT);
        }
    }

    private boolean animate() { return !PanelMotion.reduced(ui) && ValueAnimator.areAnimatorsEnabled(); }

    private void closePanel(boolean animated) {
        Dialog old = panel;
        if (old == null) return;
        if (closing && animated) return;
        closing = true;
        main.removeCallbacks(dismissVolume);
        main.removeCallbacks(refreshVolume);
        if (body != null) body.animate().cancel();
        if (animated && body != null && animate() && old.isShowing()) {
            body.animate().alpha(0f).translationX(dp(14)).setDuration(145)
                    .withEndAction(() -> dismissNow(old)).start();
        } else dismissNow(old);
    }

    private void dismissNow(Dialog old) {
        try { old.dismiss(); } catch (RuntimeException ignored) { }
        finishPanel(old);
    }

    private void finishPanel(Dialog old) {
        if (panel != old) return;
        panel = null;
        main.removeCallbacks(dismissVolume);
        main.removeCallbacks(refreshVolume);
        if (Build.VERSION.SDK_INT >= 31 && blurListener != null) {
            try { windows.removeCrossWindowBlurEnabledListener(blurListener); } catch (RuntimeException ignored) { }
        }
        blurListener = null;
        if (body != null) body.animate().cancel();
        body = null;
        verticalSlider = null;
        streamControls.clear();
        closing = false;
        attachHandle();
    }

    @Override public void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        closePanel(false);
        removeHandle();
        attachHandle();
    }

    @Override public void onDestroy() {
        running = false;
        closePanel(false);
        removeHandle();
        main.removeCallbacksAndMessages(null);
        if (receiverRegistered) unregisterReceiver(screenEvents);
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    private SeekBar seek(int max) {
        SeekBar bar = new SeekBar(ui);
        bar.setMax(max);
        bar.setProgressTintList(ColorStateList.valueOf(AuraPalette.ACCENT));
        bar.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(0x66d4e6f9));
        return bar;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(ui);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private TextView text(String text, int sp, int color, boolean bold) {
        TextView view = new TextView(ui);
        view.setText(text);
        view.setTextSize(sp);
        view.setTextColor(color);
        if (bold) view.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        return view;
    }

    private TextView button(String text, Runnable click) {
        TextView view = text(text, 14, AuraPalette.INK, true);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(4), dp(4), dp(4), dp(4));
        view.setMinHeight(dp(44));
        view.setBackground(AuraPalette.row(ui, 0x335a7794, 15));
        view.setFocusable(true);
        view.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            click.run();
        });
        return view;
    }

    private void add(LinearLayout parent, View child, int margin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(margin);
        parent.addView(child, params);
    }

    private int dp(float value) {
        return Math.round(value * ui.getResources().getDisplayMetrics().density);
    }
}
