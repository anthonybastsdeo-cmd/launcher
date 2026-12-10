package com.aurora.launcher;

import android.app.Activity;
import android.app.AlarmManager;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.BatteryManager;
import android.os.Build;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

final class LockStyle {
    private static final String KEY_TONE = "lockTone";
    private static final String KEY_COMPACT = "lockCompact";
    private static final String KEY_DATE = "lockDate";
    private static final String KEY_WIDGETS = "lockWidgets";
    private static final int INK = AuraPalette.INK;
    private static final int ACCENT = AuraPalette.ACCENT;
    private static final int TINT = 0xff344657;
    private static final Locale PORTUGUESE = Locale.forLanguageTag("pt-BR");
    private static final String[] TONE_LABELS = {"Cristal", "Âmbar", "Lavanda", "Gelo"};
    private static final int[] TONES = {
            Glass.Clock.CRYSTAL_TONE, 0xffffb880, 0xffd3bdff, 0xffa1e0f2
    };

    private final Activity activity;
    private final SharedPreferences preferences;
    private static final int[] CLOCK_WEIGHTS = {300, 400, 500, 600, 700, 900};
    private static final int[] SLIM_WEIGHTS = {200, 245, 285, 325, 365, 445};
    private final Typeface[][] numeralFaces = new Typeface[2][CLOCK_WEIGHTS.length];
    private PanelMotion dialog;

    LockStyle(Activity activity, SharedPreferences preferences) {
        this.activity = activity;
        this.preferences = preferences;
    }

    boolean compact() {
        return preferences.getBoolean(KEY_COMPACT, false);
    }

    boolean showDate() {
        return preferences.getBoolean(KEY_DATE, true);
    }

    boolean showWidgets() {
        return preferences.getBoolean(KEY_WIDGETS, true);
    }

    private int toneIndex() {
        int index = preferences.getInt(KEY_TONE, 0);
        return index >= 0 && index < TONES.length ? index : 0;
    }

    void apply(Glass.Clock clock) {
        clock.setTone(TONES[toneIndex()]);
        clock.setClockMaterial(StyleValues.value(preferences,"lockClockMaterial",0,0,2));
        clock.setCompact(compact());
        clock.align(StyleValues.value(preferences,"clockAlignment",1,0,2));
        int index=StyleValues.value(preferences,"clockFace",5,0,6);
        clock.setTallStretch(stretchFor(index));
        clock.typeface(face(index,StyleValues.value(preferences,"clockWeight",4,0,5)));
    }

    /** Quanto os números do relógio alto são esticados na vertical em cada fonte. */
    private static float stretchFor(int index) {
        return index == 3 ? 3.2f : index == 5 ? 1.42f : index == 6 ? 2.05f : 1.85f;
    }

    private static final String[] FACES={"Sem serifa","Serifada","Monoespaçada","Condensada","Importada","Arredondada · estilo iPhone","Alta e fina · estilo OPPO"};
    private static final String[] WEIGHTS={"Leve","Regular","Médio","Semibold","Bold","Black"};
    private Typeface face(int index,int weight) {
        if (index == 5 || index == 6) {
            int style = index - 5;
            if (numeralFaces[style][weight] == null) {
                int axis = index == 5 ? CLOCK_WEIGHTS[weight] : SLIM_WEIGHTS[weight];
                numeralFaces[style][weight] = new Typeface.Builder(activity.getAssets(), "fonts/nunito-clock.ttf")
                        .setFontVariationSettings("'wght' " + axis).build();
            }
            if (numeralFaces[style][weight] != null) return numeralFaces[style][weight];
        }
        String[] families={"sans-serif","serif","monospace","sans-serif-condensed","sans-serif","sans-serif","sans-serif-light"};
        Typeface base=Typeface.create(families[index],Typeface.NORMAL);
        if(index==4) {
            java.io.File file=new java.io.File(activity.getFilesDir(),"clock.typeface");
            if(file.isFile()) try { base=Typeface.createFromFile(file); } catch(RuntimeException unavailable) { }
        }
        return Build.VERSION.SDK_INT>=28 ? Typeface.create(base,CLOCK_WEIGHTS[weight],false)
                : Typeface.create(base,weight>=3?Typeface.BOLD:Typeface.NORMAL);
    }

    void edit(Runnable changed) {
        edit(null, changed);
    }

    void edit(ImageView wallpaper, Runnable changed) {
        edit(wallpaper, null, changed);
    }

    void edit(ImageView wallpaper, View anchor, Runnable changed) {
        if (activity.isFinishing() || activity.isDestroyed() || dialog != null) return;
        dialog = new PanelMotion(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        Editor editor = new Editor(wallpaper);
        PanelMotion active = dialog;
        active.setContentView(editor.build(active, anchor, changed));
        active.setOnDismissListener(dismissed -> dialog = null);
        Window window = active.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setDimAmount(.66f);
        Configuration screen = activity.getResources().getConfiguration();
        int availableWidth = screen.screenWidthDp > 0 ? screen.screenWidthDp : 360;
        int availableHeight = screen.screenHeightDp > 0 ? screen.screenHeightDp : 640;
        window.setLayout(
                dp(Math.min(456, Math.max(1, availableWidth - 24))),
                dp(Math.min(720, Math.max(1, availableHeight - 24))));
        active.show();
    }

    private final class Editor {
        private final Preview preview;
        private final LinearLayout[] tiles = new LinearLayout[TONES.length];
        private int tone = toneIndex();
        private int position=StyleValues.value(preferences,"clockPosition",0,0,2), alignment=StyleValues.value(preferences,"clockAlignment",1,0,2);
        private int family=StyleValues.value(preferences,"clockFace",5,0,6), weight=StyleValues.value(preferences,"clockWeight",4,0,5);
        private boolean seconds=preferences.getBoolean("clockSeconds",false), full=preferences.getBoolean("clock24",true);
        private int material=StyleValues.value(preferences,"lockClockMaterial",0,0,2);
        private boolean compactClock = compact();
        private int scale=StyleValues.value(preferences,"lockClockScale",100,70,115);
        private boolean stacked=preferences.getBoolean("lockStacked",false);
        private boolean dateVisible = showDate();
        private boolean widgetsVisible = showWidgets();

        Editor(ImageView wallpaper) {
            preview = new Preview(wallpaper);
        }

        View build(PanelMotion active, View anchor, Runnable changed) {
            LinearLayout sheet = column();
            sheet.setBackground(GlassKit.surface(activity, 34, GlassKit.MENU));
            sheet.setClipToOutline(true);
            if (Build.VERSION.SDK_INT >= 28) sheet.setAccessibilityPaneTitle("Personalizar bloqueio");

            View grip = PanelMotion.grip(activity, 0xff9ba7b5);
            sheet.addView(grip, new LinearLayout.LayoutParams(-1, dp(32)));
            LinearLayout top = column();
            top.setPadding(dp(18), 0, dp(18), dp(6));
            TextView heading = text("Personalizar bloqueio", 24, INK, true);
            if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
            top.addView(heading);
            int screenHeight = activity.getResources().getConfiguration().screenHeightDp;
            int previewHeight = Math.max(200, Math.min(290, (screenHeight > 0 ? screenHeight : 640) * 34 / 100));
            add(top, preview.frame, dp(previewHeight), 10);
            add(top, text("Toque em uma opção e a prévia muda na hora. Aplicar salva; Cancelar descarta.", 12, AuraPalette.MUTED, false), -2, 8);
            sheet.addView(top, new LinearLayout.LayoutParams(-1, -2));
            ScrollView scroll = new ScrollView(activity);
            scroll.setFillViewport(true);
            sheet.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

            LinearLayout options = column();
            options.setPadding(dp(18), 0, dp(18), dp(4));
            scroll.addView(options, new ScrollView.LayoutParams(-1, -2));
            add(options, text("Cor do relógio", 16, INK, true), -2, 6);
            add(options, tones(0), -2, 8);
            add(options, tones(2), -2, 6);
            TextView sizeLabel=text("Tamanho do relógio",16,INK,true);
            add(options,sizeLabel,-2,10);
            android.widget.NumberPicker wheel=new android.widget.NumberPicker(activity);
            wheel.setMinValue(70);wheel.setMaxValue(115);wheel.setWrapSelectorWheel(false);
            wheel.setFormatter(value->value+"%");wheel.setValue(scale);
            wheel.setContentDescription("Tamanho do relógio em porcentagem");
            wheel.setDescendantFocusability(android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            if(Build.VERSION.SDK_INT>=29)wheel.setTextColor(INK);
            wheel.setBackground(PanelMaterial.group(activity,22));
            wheel.setOnValueChangedListener((picker,old,current)->{scale=current;updatePreview();});
            add(options,wheel,dp(108),6);
            add(options,text("Acabamento do relógio",16,INK,true),-2,12);
            add(options,new GlassSegments(activity,new String[]{"Cristal","Cor sólida","Contorno"},material,i->{material=i;updatePreview();}),dp(48),6);

            String[] positions={"Topo","Centro","Parte inferior"}, aligns={"Esquerda","Centro","Direita"};
            TextView posButton=button("Posição · "+positions[position],false);
            posButton.setOnClickListener(v->new android.app.AlertDialog.Builder(activity).setTitle("Posição do relógio")
                    .setItems(positions,(d,i)->{position=i;updatePreview();posButton.setText("Posição · "+positions[i]);}).show());
            add(options,posButton,-2,8);
            TextView alignButton=button("Alinhamento · "+aligns[alignment],false);
            alignButton.setOnClickListener(v->new android.app.AlertDialog.Builder(activity).setTitle("Alinhamento do relógio")
                    .setItems(aligns,(d,i)->{alignment=i;updatePreview();alignButton.setText("Alinhamento · "+aligns[i]);}).show());
            add(options,alignButton,-2,8);
            TextView familyButton=button("Fonte · "+FACES[family],false);
            familyButton.setOnClickListener(v->new android.app.AlertDialog.Builder(activity).setTitle("Fonte dos números")
                    .setItems(FACES,(dialog,index)->{family=index;familyButton.setText("Fonte · "+FACES[index]);updatePreview();}).show());
            add(options,familyButton,-2,8);
            TextView weightButton=button("Peso · "+WEIGHTS[weight],false);
            weightButton.setOnClickListener(v->new android.app.AlertDialog.Builder(activity).setTitle("Peso dos números")
                    .setItems(WEIGHTS,(dialog,index)->{weight=index;weightButton.setText("Peso · "+WEIGHTS[index]);updatePreview();}).show());
            add(options,weightButton,-2,6);
            Switch stackedOption=toggle("Relógio em duas linhas",stacked);
            stackedOption.setOnCheckedChangeListener((v,on)->{stacked=on;updatePreview();});options.addView(stackedOption);
            Switch showSeconds=toggle("Mostrar segundos",seconds);
            showSeconds.setOnCheckedChangeListener((v,on)->{seconds=on;updatePreview();});options.addView(showSeconds);
            Switch timeFormat=toggle("Formato de 24 horas",full);
            timeFormat.setOnCheckedChangeListener((v,on)->{full=on;updatePreview();});options.addView(timeFormat);
            Switch compactOption = toggle("Relógio compacto", compactClock);
            compactOption.setOnCheckedChangeListener((button, checked) -> {
                compactClock = checked;
                updatePreview();
            });
            add(options, compactOption, -2, 8);

            Switch dateOption = toggle("Mostrar data", dateVisible);
            dateOption.setOnCheckedChangeListener((button, checked) -> {
                dateVisible = checked;
                updatePreview();
            });
            options.addView(dateOption);

            Switch widgetsOption = toggle("Mostrar widgets", widgetsVisible);
            widgetsOption.setOnCheckedChangeListener((button, checked) -> {
                widgetsVisible = checked;
                updatePreview();
            });
            options.addView(widgetsOption);

            View line = new View(activity);
            line.setBackgroundColor(0x26b9dfff);
            sheet.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
            LinearLayout actions = row();
            actions.setPadding(dp(18), dp(10), dp(18), dp(14));
            sheet.addView(actions);

            TextView cancel = button("Cancelar", false);
            cancel.setOnClickListener(view -> active.dismiss());
            actions.addView(cancel, new LinearLayout.LayoutParams(0, -2, 1));

            TextView apply = button("Aplicar", true);
            apply.setOnClickListener(view -> {
                preferences.edit()
                        .putInt("lockClockScale",scale).putInt("lockClockMaterial",material).putInt(KEY_TONE, tone).putInt("clockFace",family).putInt("clockWeight",weight)
                        .putInt("clockPosition",position).putInt("clockAlignment",alignment)
                        .putBoolean("clockSeconds",seconds).putBoolean("clock24",full)
                        .putBoolean("lockStacked",stacked)
                        .putBoolean(KEY_COMPACT, compactClock)
                        .putBoolean(KEY_DATE, dateVisible)
                        .putBoolean(KEY_WIDGETS, widgetsVisible)
                        .apply();
                active.dismissAfter(changed);
            });
            LinearLayout.LayoutParams applySize = new LinearLayout.LayoutParams(0, -2, 1);
            applySize.setMarginStart(dp(8));
            actions.addView(apply, applySize);

            active.setMotion(sheet, anchor, options, grip,
                    preferences.getBoolean("reduceMotion", false), false);
            selectTone(tone);
            return sheet;
        }

        private LinearLayout tones(int first) {
            LinearLayout tonesRow = row();
            for (int index = first; index < first + 2; index++) {
                LinearLayout tile = row();
                tiles[index] = tile;
                tile.setGravity(Gravity.CENTER_VERTICAL);
                tile.setMinimumHeight(dp(48));
                tile.setPadding(dp(11), dp(4), dp(9), dp(4));
                tile.setContentDescription(TONE_LABELS[index]);
                tile.setFocusable(true);
                int selected = index;
                tile.setOnClickListener(view -> selectTone(selected));

                View swatch = new View(activity);
                swatch.setBackground(shape(TONES[index], 12, 0xaaffffff));
                tile.addView(swatch, new LinearLayout.LayoutParams(dp(18), dp(18)));

                TextView label = text(TONE_LABELS[index], 14, INK, true);
                label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                LinearLayout.LayoutParams labelSize = new LinearLayout.LayoutParams(0, -2, 1);
                labelSize.setMarginStart(dp(8));
                tile.addView(label, labelSize);

                LinearLayout.LayoutParams tileSize = new LinearLayout.LayoutParams(0, -2, 1);
                if (index != first) tileSize.setMarginStart(dp(8));
                tonesRow.addView(tile, tileSize);
            }
            return tonesRow;
        }

        private void selectTone(int index) {
            tone = index;
            for (int item = 0; item < tiles.length; item++) {
                boolean selected = item == tone;
                LinearLayout tile = tiles[item];
                tile.setSelected(selected);
                tile.setBackground(ripple(shape(
                        selected ? 0xff34485b : 0xff262d37, 13,
                        selected ? ACCENT : 0xff43566a)));
            }
            updatePreview();
        }

        private void updatePreview() {
            preview.scrim(position);
            preview.clock.tall = !compactClock;
            preview.clock.setClockMaterial(material);
            preview.clock.setStacked(stacked);
            preview.clock.align(alignment);
            preview.render(TONES[tone], compactClock, dateVisible, widgetsVisible);
            preview.clock.setDisplayScale(scale);
            preview.clock.setTallStretch(stretchFor(family));
            preview.clock.typeface(face(family,weight));
            preview.clock.setTime(new SimpleDateFormat((full?"HH:mm":"hh:mm")+(seconds?":ss":""),PORTUGUESE).format(new Date()));
            FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)preview.content.getLayoutParams();
            lp.gravity=position==0?Gravity.TOP:position==2?Gravity.BOTTOM:Gravity.CENTER;
            preview.content.setLayoutParams(lp);
        }
    }

    private final class Preview {
        private final FrameLayout frame = new FrameLayout(activity);
        private final Glass.Clock clock = new Glass.Clock(activity);
        private final LinearLayout content = column();
        private final TextView date;
        private final LinearLayout widgets;
        private LinearLayout compactStrip;
        private View veil;
        private float backdropLuma = .35f;

        void scrim(int position) {
            veil.setBackground(LockScrim.build(backdropLuma, position));
        }

        Preview(ImageView source) {
            frame.setBackground(shape(0xff262d37, 18, 0xff434e5b));
            frame.setClipToOutline(true);
            frame.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);

            ImageView wallpaper = new ImageView(activity);
            wallpaper.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Drawable sourceImage = source == null ? null : source.getDrawable();
            Drawable.ConstantState sourceState = sourceImage == null ? null : sourceImage.getConstantState();
            if (sourceState == null) {
                wallpaper.setImageResource(R.drawable.dawn);
            } else {
                wallpaper.setImageDrawable(sourceState.newDrawable(activity.getResources()).mutate());
                wallpaper.setColorFilter(source.getColorFilter());
            }
            frame.addView(wallpaper, new FrameLayout.LayoutParams(-1, -1));
            veil = new View(activity);
            backdropLuma = LockScrim.luma(wallpaper, StyleValues.value(preferences, "clockPosition", 0, 0, 2));
            scrim(StyleValues.value(preferences, "clockPosition", 0, 0, 2));
            frame.addView(veil, new FrameLayout.LayoutParams(-1, -1));

            Date now = new Date();
            String clockTime = new SimpleDateFormat("HH:mm", PORTUGUESE).format(now);
            clock.setTime(clockTime);
            clock.setStrength(preferences.getInt("glass", 35));
            clock.setBackdrop(wallpaper);
            date = text(new SimpleDateFormat("EEE, d MMM", PORTUGUESE).format(now), 13, INK, true);
            date.setGravity(Gravity.CENTER);
            date.setShadowLayer(dp(2), 0, dp(1), 0xdd2d2132);

            widgets = row();
            widgets.setGravity(Gravity.CENTER);
            BatteryManager battery = activity.getSystemService(BatteryManager.class);
            int capacity = battery == null ? -1 : battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            AlarmManager alarms = activity.getSystemService(AlarmManager.class);
            AlarmManager.AlarmClockInfo next = alarms == null ? null : alarms.getNextAlarmClock();
            String alarmLabel = next == null ? "Sem alarme"
                    : DateFormat.getTimeFormat(activity).format(new Date(next.getTriggerTime()));
            widgets.addView(widget("battery", capacity < 0 || capacity > 100 ? "Bateria" : capacity + "%"));
            LinearLayout.LayoutParams alarmSize = new LinearLayout.LayoutParams(-2, -2);
            alarmSize.setMarginStart(dp(7));
            widgets.addView(widget("alarm", alarmLabel), alarmSize);

            content.setPadding(dp(12), dp(8), dp(12), dp(8));
            content.setGravity(Gravity.CENTER);
            frame.addView(content, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        }

        void render(int tone, boolean compactClock, boolean dateVisible, boolean widgetsVisible) {
            if (compactStrip != null) {
                compactStrip.removeAllViews();
                compactStrip = null;
            }
            content.removeAllViews();
            clock.setTone(tone);
            clock.setCompact(compactClock);
            if (compactClock) {
                LinearLayout strip = row();
                strip.setGravity(Gravity.CENTER);
                if (dateVisible) {
                    LinearLayout.LayoutParams dateSize = new LinearLayout.LayoutParams(-2, -2);
                    dateSize.setMarginEnd(dp(8));
                    strip.addView(date, dateSize);
                }
                strip.addView(clock, new LinearLayout.LayoutParams(dp(120), dp(42)));
                content.addView(strip);
                compactStrip = strip;
            } else {
                if (dateVisible) content.addView(date, new LinearLayout.LayoutParams(-1, -2));
                content.addView(clock, new LinearLayout.LayoutParams(-1, dp(76)));
            }
            if (widgetsVisible) add(content, widgets, -2, 5);
        }

        private View widget(String icon, String label) {
            LinearLayout tile = row();
            tile.setGravity(Gravity.CENTER_VERTICAL);
            tile.setPadding(dp(8), dp(4), dp(8), dp(4));
            tile.setBackground(Glass.surface(activity, 12, TINT, 48));
            tile.addView(new Glyph(activity, icon, ACCENT), new LinearLayout.LayoutParams(dp(16), dp(16)));
            TextView value = text(label, 12, INK, true);
            LinearLayout.LayoutParams valueSize = new LinearLayout.LayoutParams(-2, -2);
            valueSize.setMarginStart(dp(4));
            tile.addView(value, valueSize);
            return tile;
        }
    }

    private Switch toggle(String label, boolean checked) {
        int[][] state = {{android.R.attr.state_checked}, {}};
        Switch view = new Switch(activity);
        view.setText(label);
        view.setTextColor(INK);
        view.setTextSize(15);
        view.setSplitTrack(false);
        PanelMaterial.switchStyle(view);
        view.setPadding(dp(12),0,dp(10),0);
        view.setBackground(PanelMaterial.action(activity,14));
        view.setMinHeight(dp(48));
        view.setChecked(checked);
        return view;
    }

    private TextView button(String label, boolean prominent) {
        Button view = new Button(activity);
        view.setText(label);
        view.setTextSize(15);
        view.setTextColor(prominent ? 0xff101c30 : INK);
        view.setAllCaps(false);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(8), dp(9), dp(8), dp(9));
        view.setMinHeight(dp(48));
        view.setBackground(prominent ? ripple(shape(ACCENT, 24, ACCENT)) : PanelMaterial.action(activity,24));
        view.setFocusable(true);
        return view;
    }

    private TextView text(String label, int size, int color, boolean medium) {
        TextView view = new TextView(activity);
        view.setText(label);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return view;
    }

    private Drawable ripple(Drawable backing) {
        return new RippleDrawable(ColorStateList.valueOf(0x36ffffff), backing, null);
    }

    private GradientDrawable shape(int color, int radius, int border) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        shape.setStroke(dp(1), border);
        return shape;
    }

    private LinearLayout row() {
        return new LinearLayout(activity);
    }

    private LinearLayout column() {
        LinearLayout view = new LinearLayout(activity);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    private void add(LinearLayout column, View child, int height, int topMargin) {
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, height);
        size.topMargin = dp(topMargin);
        column.addView(child, size);
    }

    private int dp(float value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
