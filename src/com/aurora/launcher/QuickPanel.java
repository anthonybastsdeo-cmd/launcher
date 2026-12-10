package com.aurora.launcher;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

final class QuickPanel {
    private static final int INK = AuraPalette.INK;
    private static final int MUTED = AuraPalette.MUTED;
    private static final int COPPER = AuraPalette.ACCENT;
    private static final int GLASS = 0xff344657;
    private static final String FOCUS = "focusMode";
    private static final String BRIGHTNESS = "launcherBrightness";

    private final Activity activity;
    private final SharedPreferences prefs;
    private final Runnable changed;
    private final Runnable editWallpaper;
    private final Dialog dialog;
    private final Runnable closePanel;
    private ScrollView surface;
    private boolean dismissing;

    private QuickPanel(Activity activity, SharedPreferences prefs, Runnable changed, Runnable editWallpaper, Runnable closePanel) {
        this.activity = activity;
        this.prefs = prefs;
        this.changed = changed;
        this.editWallpaper = editWallpaper;
        this.closePanel = closePanel;
        dialog = closePanel == null ? new Dialog(activity) : null;
    }

    static void show(Activity activity, SharedPreferences prefs, Runnable changed, Runnable editWallpaper) {
        if (!activity.isFinishing() && !activity.isDestroyed()) {
            new QuickPanel(activity, prefs, changed, editWallpaper, null).open();
        }
    }

    static View panel(Activity activity, SharedPreferences prefs, Runnable changed,
                      Runnable editWallpaper, Runnable close) {
        return new QuickPanel(activity, prefs, changed, editWallpaper, close).createContent();
    }

    static void restoreBrightness(Activity activity, SharedPreferences prefs) {
        setBrightness(activity.getWindow(), prefs.getInt(BRIGHTNESS, -1));
    }

    private static void setBrightness(Window window, int percent) {
        if (window == null) return;
        WindowManager.LayoutParams params = window.getAttributes();
        params.screenBrightness = percent < 1 ? WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                : Math.max(.03f, Math.min(100, percent) / 100f);
        window.setAttributes(params);
    }

    private ScrollView createContent() {
        LinearLayout card = column();
        card.setPadding(dp(18), dp(13), dp(18), dp(14));
        card.setBackground(PanelMaterial.surface(activity,32));

        LinearLayout header = row();
        header.addView(text("Central de controles", 22, INK, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        TextView close = text("Fechar", 14, COPPER, true);
        close.setGravity(Gravity.CENTER);
        close.setBackground(Glass.button(activity, 20, GLASS, 40));
        close.setOnClickListener(v -> close());
        header.addView(close, new LinearLayout.LayoutParams(dp(68), dp(48)));
        card.addView(header);

        LinearLayout top=row();
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(connectivityGroup(),new LinearLayout.LayoutParams(0,dp(148),1));
        LinearLayout quickBubbles=column();
        LinearLayout q1=row(),q2=row();
        addCell(q1,bubble("display",0xffffd59a,"Tela",64,()->openSettings(Settings.ACTION_DISPLAY_SETTINGS)),64);
        addCell(q1,bubble("display",0xffff9eb5,"Rotação",64,()->openSettings(Settings.ACTION_DISPLAY_SETTINGS)),64);
        addCell(q2,bubble("torch",0xfffff0a0,"Lanterna",64,()->TorchGlyph.toggle(activity)),64);
        addCell(q2,bubble("display",0xff9ee6c1,"Economia de bateria",64,()->openSettings(Settings.ACTION_BATTERY_SAVER_SETTINGS)),64);
        quickBubbles.addView(q1,new LinearLayout.LayoutParams(-1,0,1));
        quickBubbles.addView(q2,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout.LayoutParams quickSize=new LinearLayout.LayoutParams(0,dp(148),1);
        quickSize.leftMargin=dp(10);
        top.addView(quickBubbles,quickSize);
        add(card,top,12);

        LinearLayout middle=row();
        LinearLayout left=column();
        View focus=focusControl();
        focus.setBackground(GlassKit.surface(activity,24,GlassKit.CONTROL));
        focus.setMinimumHeight(dp(72));
        left.addView(focus,new LinearLayout.LayoutParams(-1,dp(72)));
        LinearLayout leftBubbles=row();
        addCell(leftBubbles,bubble("sound",0xffffc39a,"Som",64,()->openSettings(Settings.ACTION_SOUND_SETTINGS)),64);
        addCell(leftBubbles,bubble("sound",0xffc3b5ff,"Não perturbe",64,()->openSettings("android.settings.ZEN_MODE_SETTINGS",Settings.ACTION_SOUND_SETTINGS)),64);
        LinearLayout.LayoutParams bubblesSize=new LinearLayout.LayoutParams(-1,dp(72));
        bubblesSize.topMargin=dp(10);
        left.addView(leftBubbles,bubblesSize);
        middle.addView(left,new LinearLayout.LayoutParams(0,dp(154),1));
        LinearLayout sliders=row();
        sliders.setGravity(Gravity.CENTER);
        sliders.addView(brightnessPill(),new LinearLayout.LayoutParams(0,dp(154),1));
        LinearLayout.LayoutParams volumeSize=new LinearLayout.LayoutParams(0,dp(154),1);
        volumeSize.leftMargin=dp(14);
        sliders.addView(volumePill(),volumeSize);
        LinearLayout.LayoutParams slidersSize=new LinearLayout.LayoutParams(0,dp(154),1);
        slidersSize.leftMargin=dp(10);
        sliders.setPadding(dp(8),0,dp(8),0);
        middle.addView(sliders,slidersSize);
        add(card,middle,12);

        LinearLayout media=column();
        media.setPadding(dp(14),dp(12),dp(14),dp(12));
        media.setBackground(GlassKit.surface(activity,24,GlassKit.CONTROL));
        media.addView(text("Mídia",14,MUTED,true));
        add(media,transport(),8);
        add(card,media,12);

        TextView wallpaper = text("Escolher papel de parede", 15, COPPER, true);
        wallpaper.setGravity(Gravity.CENTER);
        wallpaper.setMinHeight(dp(50));
        wallpaper.setBackground(Glass.button(activity, 19, GLASS, 40));
        wallpaper.setOnClickListener(v -> {
            close();
            editWallpaper.run();
        });
        add(card, wallpaper, 9);

        ScrollView scroll = dialog == null ? new ScrollView(activity) : new DragScroll();
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(card);
        scroll.setPadding(dp(9), dp(3), dp(9), dp(9));
        surface = scroll;
        return scroll;
    }

    private void open() {
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(createContent());
        dialog.setCanceledOnTouchOutside(true);
        Window window = dialog.getWindow();
        if (window == null) return;
        window.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        WindowManager.LayoutParams windowParams = window.getAttributes();
        windowParams.dimAmount = .46f;
        window.setAttributes(windowParams);
        int width = Math.min(dp(530), activity.getWindow().getDecorView().getWidth());
        if (width < dp(180)) width = activity.getResources().getDisplayMetrics().widthPixels;
        window.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        setBrightness(window, prefs.getInt(BRIGHTNESS, -1));
        dialog.show();
        if (motion()) {
            surface.setTranslationY(-dp(54));
            surface.setScaleX(.96f);
            surface.setAlpha(.3f);
            surface.animate().translationY(0f).scaleX(1f).alpha(1f).setDuration(240)
                    .setInterpolator(new DecelerateInterpolator(1.7f)).start();
        }
    }

    private boolean motion() {
        return !prefs.getBoolean("reduceMotion", false) && ValueAnimator.areAnimatorsEnabled();
    }

    private void close() {
        if (dismissing) return;
        dismissing = true;
        surface.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        if (dialog == null) {
            closePanel.run();
        } else if (motion()) {
            surface.animate().translationY(-surface.getHeight()).alpha(.2f).setDuration(180)
                    .setInterpolator(new DecelerateInterpolator()).withEndAction(dialog::dismiss).start();
        } else {
            dialog.dismiss();
        }
    }

    /** Direct gesture tracking for callers presenting this panel in a separate window. */
    private final class DragScroll extends ScrollView {
        private float downX, downY;
        private boolean eligible, dragging;
        private final int slop = ViewConfiguration.get(activity).getScaledTouchSlop();
        DragScroll() { super(activity); }

        @Override public boolean dispatchTouchEvent(MotionEvent event) {
            if (dismissing) return true;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getRawX();
                    downY = event.getRawY();
                    dragging = false;
                    eligible = event.getY() < dp(68) || !canScrollVertically(1);
                    break;
                case MotionEvent.ACTION_MOVE:
                    float rise = downY - event.getRawY();
                    if (eligible && !dragging && rise > slop && rise > Math.abs(event.getRawX()-downX) * 1.3f) {
                        dragging = true;
                        MotionEvent stop = MotionEvent.obtain(event);
                        stop.setAction(MotionEvent.ACTION_CANCEL);
                        super.dispatchTouchEvent(stop);
                        stop.recycle();
                        animate().cancel();
                    }
                    if (dragging) {
                        if (motion()) setTranslationY(-Math.max(0, rise));
                        return true;
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (dragging) {
                        dragging = false;
                        if (event.getActionMasked() == MotionEvent.ACTION_UP && downY-event.getRawY() > dp(53)) {
                            close();
                        } else {
                            animate().translationY(0).setDuration(motion() ? 140 : 0).start();
                        }
                        return true;
                    }
                    break;
            }
            return super.dispatchTouchEvent(event);
        }
    }

    private void addCell(LinearLayout parent, View bubble, int sizeDp) {
        android.widget.FrameLayout cell = new android.widget.FrameLayout(activity);
        cell.addView(bubble, new android.widget.FrameLayout.LayoutParams(dp(sizeDp), dp(sizeDp), Gravity.CENTER));
        parent.addView(cell, new LinearLayout.LayoutParams(0, -1, 1));
    }

    /** Bolha de vidro redonda com a cor do controle refratada por dentro. */
    private View bubble(String symbol, int color, String description, int sizeDp, Runnable action) {
        android.widget.FrameLayout disc = new android.widget.FrameLayout(activity);
        GradientDrawable tint = new GradientDrawable();
        tint.setShape(GradientDrawable.OVAL);
        tint.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        tint.setGradientRadius(dp(sizeDp) * .62f);
        tint.setGradientCenter(.3f, .22f);
        tint.setColors(new int[]{(color & 0xffffff) | 0x99000000, (color & 0xffffff) | 0x14000000});
        tint.setStroke(dp(1), 0x59ffffff);
        disc.setBackground(new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{
                Glass.surface(activity, sizeDp / 2f, GLASS, 44, GlassKit.CONTROL), tint}));
        View glyph = symbol.equals("torch") ? new TorchGlyph(activity, INK) : new Symbol(symbol, INK);
        disc.addView(glyph, new android.widget.FrameLayout.LayoutParams(dp(26), dp(30), Gravity.CENTER));
        disc.setContentDescription(description);
        disc.setFocusable(true);
        disc.setOnClickListener(v -> action.run());
        Press.apply(disc);
        return disc;
    }

    private View connectivityGroup() {
        LinearLayout group = column();
        group.setPadding(dp(8), dp(8), dp(8), dp(8));
        group.setBackground(GlassKit.surface(activity,24,GlassKit.CONTROL));
        LinearLayout first = row(), second = row();
        addCell(first, bubble("plane", 0xffff8fa0, "Modo avião", 58, () -> openSettings(Settings.ACTION_AIRPLANE_MODE_SETTINGS)), 58);
        addCell(first, bubble("signal", 0xff99e6c1, "Dados móveis", 58, () -> openSettings(Settings.ACTION_DATA_USAGE_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS)), 58);
        addCell(second, bubble("wifi", 0xff85ddff, "Wi-Fi", 58, () -> openSettings(Build.VERSION.SDK_INT >= 29 ? Settings.Panel.ACTION_INTERNET_CONNECTIVITY : Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_WIFI_SETTINGS)), 58);
        addCell(second, bubble("bluetooth", 0xffb7aeff, "Bluetooth", 58, () -> openSettings(Settings.ACTION_BLUETOOTH_SETTINGS)), 58);
        group.addView(first, new LinearLayout.LayoutParams(-1, 0, 1));
        group.addView(second, new LinearLayout.LayoutParams(-1, 0, 1));
        return group;
    }

    private View brightnessPill() {
        int current = Math.max(0, Math.min(100, prefs.getInt(BRIGHTNESS, -1)));
        PillSlider pill = new PillSlider(activity, 100, current, 0);
        pill.setContentDescription("Brilho do AURA OS. No mínimo, usa o brilho do sistema.");
        pill.listener((value, user) -> {
            int percent = value == 0 ? -1 : value;
            setBrightness(activity.getWindow(), percent);
            if (dialog != null) setBrightness(dialog.getWindow(), percent);
            prefs.edit().putInt(BRIGHTNESS, percent).apply();
        });
        return pill;
    }

    private View volumePill() {
        android.media.AudioManager audio = activity.getSystemService(android.media.AudioManager.class);
        int stream = android.media.AudioManager.STREAM_MUSIC;
        PillSlider pill = new PillSlider(activity, audio.getStreamMaxVolume(stream), audio.getStreamVolume(stream), 1);
        pill.setEnabled(!audio.isVolumeFixed());
        pill.setContentDescription("Volume de mídia");
        pill.listener((value, user) -> {
            try { audio.setStreamVolume(stream, value, 0); }
            catch (SecurityException denied) { pill.set(audio.getStreamVolume(stream)); }
        });
        return pill;
    }

    private void addTile(LinearLayout parent, String title, String symbol, int color, Runnable action) {
        LinearLayout tile = column();
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setPadding(dp(8), dp(10), dp(8), dp(9));
        tile.setBackground(AuraPalette.row(activity,0x0dffffff,20));
        android.widget.FrameLayout disc = new android.widget.FrameLayout(activity);
        GradientDrawable fill = new GradientDrawable();
        fill.setShape(GradientDrawable.OVAL);
        fill.setColor(0x36ffffff);
        fill.setStroke(dp(1),0x18ffffff);
        disc.setBackground(fill);
        disc.addView(new Symbol(symbol, INK),
                new android.widget.FrameLayout.LayoutParams(dp(26), dp(30), Gravity.CENTER));
        tile.addView(disc, new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView label = text(title, 12, INK, true);
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams labelSize = new LinearLayout.LayoutParams(-1, -2);
        labelSize.topMargin = dp(6);
        tile.addView(label, labelSize);
        tile.setContentDescription("Abrir ajustes de " + title);
        tile.setFocusable(true);
        tile.setOnClickListener(v -> action.run());
        Press.apply(tile);
        Press.apply(tile);
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, -2, 1);
        if (parent.getChildCount() > 0) size.leftMargin = dp(8);
        tile.setMinimumHeight(dp(88));
        parent.addView(tile, size);
    }

    private void openSettings(String... preferred) {
        for (String action : preferred) {
            if (start(action)) return;
        }
        if (!start(Settings.ACTION_SETTINGS)) {
            Toast.makeText(activity, "Os ajustes estão indisponíveis neste aparelho.", Toast.LENGTH_SHORT).show();
        }
    }

    private boolean start(String action) {
        try {
            activity.startActivity(new Intent(action));
            close();
            return true;
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            return false;
        }
    }

    private View focusControl() {
        LinearLayout container = row();
        container.setPadding(dp(14), dp(7), dp(11), dp(7));
        container.setBackground(Glass.surface(activity, 19, GLASS, 40));
        LinearLayout copy = column();
        copy.addView(text("Modo foco", 16, INK, true));
        copy.addView(text("Simplifica a tela inicial do AURA OS", 13, MUTED, false));
        container.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        Switch focus = new Switch(activity);
        focus.setShowText(false);
        focus.setMinHeight(dp(48));
        focus.setContentDescription("Modo foco do AURA OS");
        focus.setChecked(prefs.getBoolean(FOCUS, false));
        focus.setOnCheckedChangeListener((switchView, checked) -> {
            switchView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            prefs.edit().putBoolean(FOCUS, checked).apply();
            changed.run();
        });
        container.addView(focus);
        container.setOnClickListener(v -> focus.toggle());
        return container;
    }

    private View brightnessControl() {
        LinearLayout container = column();
        container.setPadding(dp(14), dp(10), dp(14), dp(3));
        container.setBackground(Glass.surface(activity, 19, GLASS, 40));
        LinearLayout header = row();
        header.addView(text("Brilho do AURA OS", 16, INK, true), new LinearLayout.LayoutParams(0, -2, 1));
        int current = Math.max(0, Math.min(100, prefs.getInt(BRIGHTNESS, -1)));
        TextView reading = text(brightnessLabel(current), 13, COPPER, true);
        header.addView(reading);
        container.addView(header);
        SeekBar seek = new SeekBar(activity);
        seek.setMax(100);
        seek.setProgress(current);
        seek.setProgressTintList(ColorStateList.valueOf(COPPER));
        seek.setThumbTintList(ColorStateList.valueOf(INK));
        seek.setContentDescription("Brilho do AURA OS. No mínimo, usar o brilho do sistema.");
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean user) {
                if (!user) return;
                int value = progress == 0 ? -1 : progress;
                setBrightness(activity.getWindow(), value);
                if (dialog != null) setBrightness(dialog.getWindow(), value);
                prefs.edit().putInt(BRIGHTNESS, value).apply();
                reading.setText(brightnessLabel(progress));
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        container.addView(seek, new LinearLayout.LayoutParams(-1, dp(48)));
        return container;
    }

    private View transport() {
        LinearLayout box=row();
        android.media.AudioManager audio=activity.getSystemService(android.media.AudioManager.class);
        for(int code:new int[]{88,85,87}) {
            String label=code==88?"Anterior":code==85?"Tocar / pausar":"Próxima";
            TextView button=text(code==88?"◀◀":code==85?"▷ Ⅱ":"▶▶",15,INK,true);
            button.setGravity(Gravity.CENTER);button.setContentDescription(label);
            button.setBackground(Glass.button(activity,18,GLASS,48));
            button.setOnClickListener(v->{
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                audio.dispatchMediaKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN,code));
                audio.dispatchMediaKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_UP,code));
            });
            box.addView(button,new LinearLayout.LayoutParams(0,dp(48),1));
        }
        return box;
    }

    private View volumeControl() {
        android.media.AudioManager audio=activity.getSystemService(android.media.AudioManager.class);
        LinearLayout box=column();
        box.setPadding(dp(14),dp(10),dp(14),0);
        box.setBackground(Glass.surface(activity,19,GLASS,40));
        box.addView(text("Volume de mídia",16,INK,true));
        SeekBar slider=new SeekBar(activity);
        int stream=android.media.AudioManager.STREAM_MUSIC;
        slider.setMax(audio.getStreamMaxVolume(stream)); slider.setProgress(audio.getStreamVolume(stream));
        slider.setEnabled(!audio.isVolumeFixed());
        slider.setContentDescription("Volume de mídia");
        slider.setProgressTintList(ColorStateList.valueOf(COPPER));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar,int value,boolean user) {
                if(user) try { audio.setStreamVolume(stream,value,0); }
                catch(SecurityException denied){bar.setProgress(audio.getStreamVolume(stream));}
            }
            public void onStartTrackingTouch(SeekBar bar) {}
            public void onStopTrackingTouch(SeekBar bar) {bar.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);}
        });
        box.addView(slider,new LinearLayout.LayoutParams(-1,dp(48)));
        return box;
    }

    private String brightnessLabel(int percent) {
        return percent == 0 ? "Sistema" : percent + "%";
    }

    private final class Symbol extends View {
        private final String symbol;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        Symbol(String symbol, int color) {
            super(activity);
            this.symbol = symbol;
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.8f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(Canvas canvas) {
            int saved = canvas.save();
            float side = Math.min(getWidth(), getHeight());
            canvas.translate((getWidth() - side) / 2f, (getHeight() - side) / 2f);
            canvas.scale(side / 24f, side / 24f);
            path.rewind();
            switch (symbol) {
                case "signal":
                    for(int i=0;i<4;i++)canvas.drawLine(4+5*i,19,4+5*i,17-i*4,paint);
                    break;
                case "plane":
                    path.moveTo(12,2);path.lineTo(13,10);path.lineTo(21,15);path.lineTo(21,17);path.lineTo(13,14);path.lineTo(13,20);path.lineTo(15,22);path.lineTo(9,22);path.lineTo(11,20);path.lineTo(11,14);path.lineTo(3,17);path.lineTo(3,15);path.lineTo(11,10);path.close();canvas.drawPath(path,paint);break;
                case "wifi":
                    canvas.drawArc(-1, 4, 25, 30, 227, 86, false, paint);
                    canvas.drawArc(3, 9, 21, 27, 226, 88, false, paint);
                    canvas.drawArc(7.5f, 14, 16.5f, 23, 225, 90, false, paint);
                    canvas.drawPoint(12, 19.5f, paint);
                    break;
                case "bluetooth":
                    path.moveTo(6, 7); path.lineTo(17.5f, 16.5f); path.lineTo(11.5f, 22);
                    path.lineTo(11.5f, 2); path.lineTo(17.5f, 7.5f); path.lineTo(6, 17);
                    canvas.drawPath(path, paint);
                    break;
                case "sound":
                    path.moveTo(3, 9); path.lineTo(7, 9); path.lineTo(12, 5); path.lineTo(12, 19);
                    path.lineTo(7, 15); path.lineTo(3, 15); path.close();
                    canvas.drawPath(path, paint);
                    canvas.drawArc(8, 6, 19, 18, -45, 90, false, paint);
                    canvas.drawArc(6, 3, 23, 21, -47, 94, false, paint);
                    break;
                default:
                    canvas.drawRoundRect(2, 4, 22, 17, 3, 3, paint);
                    canvas.drawLine(12, 17, 12, 21, paint);
                    canvas.drawLine(8, 21, 16, 21, paint);
            }
            canvas.restoreToCount(saved);
        }
    }

    private LinearLayout column() {
        LinearLayout view = new LinearLayout(activity);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    private LinearLayout row() {
        LinearLayout view = new LinearLayout(activity);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    private void add(LinearLayout parent, View child, int margin) {
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, -2);
        size.topMargin = dp(margin);
        parent.addView(child, size);
    }

    private TextView text(String label, int sp, int color, boolean medium) {
        TextView view = new TextView(activity);
        view.setText(label);
        view.setTextSize(sp);
        view.setTextColor(color);
        view.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return view;
    }

    private int dp(float val) {
        return Math.round(activity.getResources().getDisplayMetrics().density * val);
    }
}
