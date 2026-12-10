package com.aurora.launcher;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

final class LauncherSettings {
    interface Actions {
        void onClose();
        void onGlass(int strength);
        void onTheme(int theme);
        void onWallpaperGallery();
        void onLayout();
        void onPickPhoto();
        void onSetHome();
        void onReduceMotion(boolean reduced);
        void onStudio(StudioSettings.Section section);
        void onAbout();
    }

    private static final int BACKGROUND = AuraPalette.PANEL;
    private static final int INK = AuraPalette.INK;
    private static final int MUTED = AuraPalette.MUTED;
    private static final int ACCENT = AuraPalette.ACCENT;
    private static final int CARD_TINT = 0xff344657;
    private static final String[] THEMES = {"Alvorada", "Crepúsculo", "Neblina"};

    private final Activity activity;
    private final Actions actions;
    private final FrameLayout[] tiles = new FrameLayout[THEMES.length];
    private final View[] tileBorders = new View[THEMES.length];
    private final TextView[] tileChecks = new TextView[THEMES.length];
    private TextView photoButton;

    static View create(Activity activity, int strength, int theme, boolean reducedMotion,
                       boolean isDefaultHome, Actions actions) {
        return new LauncherSettings(activity, actions).build(strength, theme, reducedMotion,
                isDefaultHome);
    }

    private LauncherSettings(Activity activity, Actions actions) {
        this.activity = activity;
        this.actions = actions;
    }

    private View build(int strength, int theme, boolean reducedMotion, boolean isDefaultHome) {
        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        boolean black=activity.getSharedPreferences("aurora",0).getBoolean("amoledPanels",false);
        if (black || GlassAppearance.mode(activity)==GlassAppearance.OPAQUE)
            scroll.setBackgroundColor(black?0xff000000:0xff101926);
        else scroll.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xbe101b2c,0x90213347,0xc80c1624}));

        LinearLayout panel = column();
        panel.setPadding(dp(18), dp(14), dp(18), dp(24));
        scroll.addView(panel, new ScrollView.LayoutParams(-1, -2));

        LinearLayout header=row();
        View spacer=new View(activity);
        header.addView(spacer,new LinearLayout.LayoutParams(0,dp(46),1));
        TextView back=text("Concluir",16,ACCENT,true);
        back.setBackground(PanelMaterial.action(activity,23));back.setGravity(Gravity.CENTER);back.setContentDescription("Voltar");
        back.setOnClickListener(v->actions.onClose());
        header.addView(back,new LinearLayout.LayoutParams(dp(96),dp(46)));
        panel.addView(header);
        TextView title = text("AURA OS", 36, INK, true);
        AuraTypography.title(title,36);
        add(panel, title, 0);

        View glass=glassControls(strength);
        View wallpaper=wallpaperControls(theme);
        View motion=motionControls(reducedMotion);
        View home=homeControls(isDefaultHome);
        LinearLayout shortcuts=column();
        shortcuts.setBackground(PanelMaterial.group(activity,24));
        groupRow(shortcuts,settingsRow("settings","Geral",0xff64748b,()->jump(scroll,panel,home)));
        groupRow(shortcuts,settingsRow("spark","Acessibilidade",0xff427ef5,()->jump(scroll,panel,motion)));
        add(panel,shortcuts,24);
        TextView section=text("LAUNCHER",12,MUTED,true);section.setPadding(dp(12),0,0,0);add(panel,section,20);
        LinearLayout launcher=column();
        launcher.setBackground(PanelMaterial.group(activity,24));
        groupRow(launcher,settingsRow("camera","Papel de parede e aparência",0xff3498ae,()->jump(scroll,panel,wallpaper)));
        groupRow(launcher,settingsRow("apps","Tela inicial e Dock",0xff416fff,actions::onLayout));
        groupRow(launcher,settingsRow("spark","Material do vidro",0xff8268df,()->actions.onStudio(StudioSettings.Section.GLASS)));
        groupRow(launcher,settingsRow("settings","Painéis em outros apps",0xff367caa,()->LivePanels.configure(activity)));
        add(panel,launcher,8);
        TextView studioTitle=text("ESTÚDIO AURA",12,MUTED,true);
        studioTitle.setPadding(dp(12),0,0,0);add(panel,studioTitle,20);
        LinearLayout studio=column();
        studio.setBackground(PanelMaterial.group(activity,24));
        String[] glyphs={"apps","apps","spark","search","clock","spark","camera","lock"};
        StudioSettings.Section[] sections=StudioSettings.Section.values();
        for(int index=0;index<sections.length;index++){
            StudioSettings.Section target=sections[index];
            groupRow(studio,settingsRow(glyphs[index],target.title,0xff3c789c,()->actions.onStudio(target)));
        }
        add(panel,studio,8);

        add(panel,glass,22);
        add(panel,wallpaper,20);
        add(panel,motion,20);
        add(panel,home,20);
        add(panel,settingsRow("settings","Sobre o AURA OS",0xff416fff,actions::onAbout),20);
        PanelMotion.revealSections(panel, reducedMotion);
        return scroll;
    }

    private void groupRow(LinearLayout group,View row){
        if(group.getChildCount()>0){
            View divider=new View(activity);divider.setBackgroundColor(0x28deebff);
            LinearLayout.LayoutParams line=new LinearLayout.LayoutParams(-1,1);
            line.setMarginStart(dp(60));line.setMarginEnd(dp(14));group.addView(divider,line);
        }
        row.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x24c8eaff),null,AuraPalette.solid(activity,-1,16)));
        group.addView(row);
    }

    private View settingsRow(String glyph,String label,int color,Runnable click){
        LinearLayout row=row();
        row.setPadding(dp(13),dp(8),dp(13),dp(8));
        row.setBackground(PanelMaterial.action(activity,16));
        FrameLayout icon=new FrameLayout(activity);
        icon.setBackground(AuraPalette.solid(activity,color,9));
        icon.addView(new Glyph(activity,glyph,INK),new FrameLayout.LayoutParams(-1,-1));
        row.addView(icon,new LinearLayout.LayoutParams(dp(34),dp(34)));
        TextView title=text(label,16,INK,false);title.setPadding(dp(12),0,dp(4),0);
        row.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        TextView arrow=text("›",24,MUTED,false);arrow.setGravity(Gravity.CENTER);
        row.addView(arrow,new LinearLayout.LayoutParams(dp(20),dp(34)));
        row.setMinimumHeight(dp(58));Press.apply(row);row.setFocusable(true);
        row.setContentDescription(label);row.setOnClickListener(v->click.run());
        return row;
    }

    private void jump(ScrollView scroll,LinearLayout panel,View target){
        scroll.post(()->scroll.smoothScrollTo(0,Math.max(0,target.getTop()-dp(12))));
    }

    private View glassControls(int strength) {
        LinearLayout card = column();
        card.setPadding(dp(16), dp(16), dp(16), dp(13));
        card.setBackground(PanelMaterial.group(activity,24));

        LinearLayout header = row();
        TextView title = text("Liquid Glass", 19, INK, true);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView value = text(strength + "%", 14, ACCENT, true);
        value.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        header.addView(value);
        card.addView(header);
        add(card, text("Transparência do relógio e dos controles", 14, MUTED, false), 4);

        SeekBar slider = new SeekBar(activity);
        slider.setMax(100);
        slider.setProgress(strength);
        slider.setContentDescription("Intensidade do Liquid Glass");
        slider.setProgressTintList(ColorStateList.valueOf(ACCENT));
        slider.setProgressBackgroundTintList(ColorStateList.valueOf(0xff424b58));
        slider.setThumbTintList(ColorStateList.valueOf(INK));
        slider.setPadding(dp(8), 0, dp(8), 0);
        card.addView(slider, new LinearLayout.LayoutParams(-1, dp(48)));

        LinearLayout ends = row();
        ends.addView(text("Cristal", 13, MUTED, false), new LinearLayout.LayoutParams(0, -2, 1));
        ends.addView(text("Tonalizado", 13, MUTED, false));
        card.addView(ends);

        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                value.setText(progress + "%");
                card.setBackground(AuraPalette.glass(activity,20,CARD_TINT,progress));
                if (fromUser) actions.onGlass(progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        return card;
    }

    private View wallpaperControls(int theme) {
        LinearLayout section = column();
        section.addView(text("Papel de parede", 19, INK, true));

        LinearLayout choices = row();
        for (int index = 0; index < THEMES.length; index++) {
            FrameLayout tile = wallpaperTile(index);
            LinearLayout.LayoutParams tileLayout = new LinearLayout.LayoutParams(0, dp(112), 1);
            if (index != 0) tileLayout.leftMargin = dp(8);
            choices.addView(tile, tileLayout);
        }
        add(section, choices, 11);

        TextView gallery = text("Ver coleção de papéis de parede", 15, ACCENT, true);
        gallery.setGravity(Gravity.CENTER);
        gallery.setMinHeight(dp(48));
        gallery.setBackground(Glass.button(activity, 15, CARD_TINT, 48));
        gallery.setOnClickListener(view -> actions.onWallpaperGallery());
        add(section, gallery, 9);

        photoButton = text("Escolher foto da galeria", 15, INK, true);
        photoButton.setGravity(Gravity.CENTER);
        photoButton.setMinHeight(dp(48));
        photoButton.setBackground(Glass.button(activity, 15, CARD_TINT, 42));
        photoButton.setOnClickListener(view -> actions.onPickPhoto());
        add(section, photoButton, 9);
        selectTheme(theme);
        return section;
    }

    private FrameLayout wallpaperTile(int index) {
        FrameLayout tile = new FrameLayout(activity);
        tile.setBackground(shape(0xff282126, 15));
        tile.setClipToOutline(true);
        tile.setContentDescription(THEMES[index]);
        tile.setFocusable(true);
        tile.setOnClickListener(view -> {
            selectTheme(index);
            actions.onTheme(index);
        });
        tiles[index] = tile;

        ImageView photo = new ImageView(activity);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setImageResource(R.drawable.dawn);
        tintPreview(photo, index);
        tile.addView(photo, new FrameLayout.LayoutParams(-1, -1));

        View fade = new View(activity);
        fade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {0x001d1520, 0xcc1d1520}));
        tile.addView(fade, new FrameLayout.LayoutParams(-1, dp(48), Gravity.BOTTOM));

        TextView name = text(THEMES[index], 12, INK, true);
        name.setGravity(Gravity.CENTER);
        name.setMaxLines(1);
        name.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        tile.addView(name, new FrameLayout.LayoutParams(-1, dp(33), Gravity.BOTTOM));

        TextView check = text("✓", 12, BACKGROUND, true);
        check.setGravity(Gravity.CENTER);
        check.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        check.setBackground(shape(ACCENT, 12));
        FrameLayout.LayoutParams checkLayout = new FrameLayout.LayoutParams(dp(22), dp(22),
                Gravity.TOP | Gravity.END);
        checkLayout.setMargins(dp(6), dp(6), dp(6), 0);
        tile.addView(check, checkLayout);
        tileChecks[index] = check;

        View border = new View(activity);
        tile.addView(border, new FrameLayout.LayoutParams(-1, -1));
        tileBorders[index] = border;
        return tile;
    }

    private void selectTheme(int theme) {
        for (int index = 0; index < tiles.length; index++) {
            boolean selected = theme == index;
            tiles[index].setSelected(selected);
            GradientDrawable border = shape(0x00000000, 15);
            border.setStroke(dp(selected ? 2 : 1), selected ? ACCENT : 0x558e757b);
            tileBorders[index].setBackground(border);
            tileChecks[index].setVisibility(selected ? View.VISIBLE : View.INVISIBLE);
        }
        photoButton.setSelected(theme == 3);
        photoButton.setText(theme == 3 ? "Minha foto · trocar" : "Escolher foto da galeria");
        photoButton.setTextColor(theme == 3 ? ACCENT : INK);
    }

    private void tintPreview(ImageView photo, int index) {
        if (index == 0) return;
        ColorMatrix tint = new ColorMatrix();
        tint.setSaturation(index == 1 ? 0.78f : 0.25f);
        ColorMatrix balance = new ColorMatrix();
        if (index == 1) {
            balance.setScale(0.80f, 0.84f, 1.24f, 1f);
        } else {
            balance.setScale(1.02f, 1.06f, 1.15f, 1f);
        }
        tint.postConcat(balance);
        photo.setColorFilter(new ColorMatrixColorFilter(tint));
    }

    private View motionControls(boolean reducedMotion) {
        LinearLayout card = row();
        card.setPadding(dp(16), dp(10), dp(13), dp(10));
        card.setBackground(PanelMaterial.group(activity,22));
        LinearLayout copy = column();
        copy.addView(text("Reduzir movimento", 16, INK, true));
        add(copy, text("Suaviza as transições dos apps", 13, MUTED, false), 3);
        card.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));

        int[][] states = {{android.R.attr.state_checked}, {}};
        Switch toggle = new Switch(activity);
        toggle.setMinHeight(dp(48));
        toggle.setShowText(false);
        toggle.setContentDescription("Reduzir movimento");
        toggle.setThumbTintList(new ColorStateList(states, new int[] {ACCENT, INK}));
        toggle.setTrackTintList(new ColorStateList(states, new int[] {0xff427da1, 0xff414954}));
        toggle.setChecked(reducedMotion);
        toggle.setOnCheckedChangeListener((button, checked) -> actions.onReduceMotion(checked));
        card.addView(toggle, new LinearLayout.LayoutParams(-2, -2));
        return card;
    }

    private View homeControls(boolean isDefaultHome) {
        LinearLayout section = column();
        section.addView(text("Tela inicial do Android", 19, INK, true));
        TextView status = text(isDefaultHome ? "Aurora é sua tela inicial" : "Definir Aurora como tela inicial",
                15, isDefaultHome ? ACCENT : BACKGROUND, true);
        status.setGravity(Gravity.CENTER);
        status.setMinHeight(dp(48));
        if (isDefaultHome) {
            status.setBackground(Glass.surface(activity, 15, CARD_TINT, 38));
        } else {
            status.setBackground(shape(ACCENT, 15));
            status.setOnClickListener(view -> actions.onSetHome());
        }
        add(section, status, 10);
        TextView explanation = text("O Aurora tem uma tela de bloqueio visual. O Android continua "
                + "cuidando do desbloqueio seguro do aparelho.", 13, MUTED, false);
        explanation.setLineSpacing(dp(2), 1f);
        add(section, explanation, 12);
        return section;
    }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private TextView text(String value, float size, int color, boolean medium) {
        TextView text = new TextView(activity);
        text.setText(value);
        AuraTypography.apply(text,size,medium);
        text.setTextColor(color);
        return text;
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private void add(LinearLayout parent, View child, int gap) {
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        layout.topMargin = dp(gap);
        parent.addView(child, layout);
    }

    private int dp(float value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
