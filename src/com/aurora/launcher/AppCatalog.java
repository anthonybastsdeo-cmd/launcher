package com.aurora.launcher;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.Collator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

final class AppCatalog {
    private static final int WIDTH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final int BACKGROUND = AuraPalette.PANEL;
    private static final int INK = AuraPalette.INK;
    private static final int SECONDARY = AuraPalette.MUTED;
    private static final int COPPER = AuraPalette.ACCENT;
    private static final String RECENT_APPS = "recentLaunches";
    private static final int RECENT_LIMIT = 12;
    private static final Pattern ACCENTS = Pattern.compile("\\p{M}+");

    interface Selection {
        void onSelect(Entry entry, View source);
    }

    private enum Group {
        ALL("Todos"), RECENT("Recentes"), SOCIAL("Comunicação"), MEDIA("Mídia"),
        PRODUCTIVITY("Produtividade"), TOOLS("Ferramentas"), GAME("Jogos"), OTHER("Outros");

        final String label;

        Group(String label) {
            this.label = label;
        }
    }

    static final class Entry {
        final String label;
        final ComponentName component;
        final Drawable icon;
        private final String searchLabel;
        private final Group group;

        Entry(String label, ComponentName component, Drawable icon) {
            this(label, component, icon, ApplicationInfo.CATEGORY_UNDEFINED);
        }

        Entry(String label, ComponentName component, Drawable icon, int category) {
            this.label = label;
            this.component = component;
            this.icon = icon;
            this.searchLabel = normalize(label);
            group = groupFor(category, component.getPackageName(), searchLabel);
        }

        int matchRank(String normalized) {
            if (searchLabel.equals(normalized)) return 0;
            if (searchLabel.startsWith(normalized)) return 1;
            if (searchLabel.contains(normalized)) return 2;
            if (component.getPackageName().contains(normalized)) return 3;
            return -1;
        }

        private android.graphics.drawable.Drawable cachedArtwork;
        private int cachedShape=-1, cachedFinish=-1, cachedCurvature=-1,cachedOverride=-2;
        private String cachedPack="";
        private boolean cachedFrame;

        Drawable newIcon(Context context) {
            int shape=IconShape.selected(context);
            int override=AppArtwork.override(context,component.flattenToString());
            int finish=AppArtwork.finish(context,override);
            int curvature=IconShape.curvature(context);
            String pack=InstalledIconPacks.selected(context);
            boolean frame=context.getSharedPreferences("aurora",0).getBoolean("packFrameUnmapped",false);
            if(cachedArtwork==null || cachedShape!=shape || cachedFinish!=finish || cachedCurvature!=curvature || !cachedPack.equals(pack)||cachedOverride!=override||cachedFrame!=frame){
                Drawable original=originalIcon(context,override);
                try{cachedArtwork=IconShape.render(context,original);}
                catch(RuntimeException invalidArtwork){cachedArtwork=original;}
                cachedShape=shape;
                cachedFinish=finish;
                cachedCurvature=curvature;
                cachedPack=pack;cachedOverride=override;cachedFrame=frame;
            }
            Drawable.ConstantState cached=cachedArtwork==null?null:cachedArtwork.getConstantState();
            Drawable result=cached==null?originalIcon(context,override):cached.newDrawable(context.getResources()).mutate();
            if(result!=null)result.setColorFilter(AppArtwork.tint(finish));
            return result;
        }

        private Drawable originalIcon(Context context,int override) {
            String pack=override==3?"builtin:classic16":override==4?"builtin:crystal27":
                    override<0?InstalledIconPacks.selected(context):"";
            if(override>=3){
                Drawable built=SpectrumIcons.forPackage(context,pack,component.getPackageName());
                if(built!=null)return built;
            }else if(override<0){
                Drawable packed=InstalledIconPacks.forComponent(context,component);
                if(packed!=null)return packed;
                Drawable custom=SpectrumRoles.builtin(pack)?null:GlassIcons.forEntry(context,component.getPackageName());
                if(custom!=null)return custom;
            }
            Drawable original;
            Drawable.ConstantState state=icon.getConstantState();
            if(state!=null)original=state.newDrawable(context.getResources()).mutate();
            else{
                PackageManager packages=context.getPackageManager();
                try{original=packages.getActivityIcon(component);}
                catch(PackageManager.NameNotFoundException gone){original=packages.getDefaultActivityIcon();}
            }
            if(SpectrumRoles.builtin(pack)&&(override>=3||context.getSharedPreferences("aurora",0).getBoolean("packFrameUnmapped",false)))
                return SpectrumIcons.frameOriginal(context,pack,original);
            return original;
        }
    }

    private final Activity context;

    AppCatalog(Activity context) {
        this.context = context;
    }

    List<Entry> load() {
        PackageManager packages = context.getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        Set<ComponentName> seen = new HashSet<>();
        List<Entry> entries = new ArrayList<>();
        for (ResolveInfo info : packages.queryIntentActivities(main, 0)) {
            if (info.activityInfo == null || context.getPackageName().equals(info.activityInfo.packageName)) {
                continue;
            }
            ComponentName component = new ComponentName(info.activityInfo.packageName, info.activityInfo.name);
            if (!seen.add(component)) {
                continue;
            }
            CharSequence name = info.loadLabel(packages);
            String label = name == null ? "" : name.toString().trim();
            if (label.isEmpty()) {
                label = component.getPackageName();
            }
            Drawable icon = info.loadIcon(packages);
            if (icon == null) {
                icon = packages.getDefaultActivityIcon();
            }
            ApplicationInfo app = info.activityInfo.applicationInfo;
            int category = app == null ? ApplicationInfo.CATEGORY_UNDEFINED : app.category;
            entries.add(new Entry(label, component, icon, category));
        }

        Collator order = Collator.getInstance(Locale.forLanguageTag("pt-BR"));
        order.setStrength(Collator.PRIMARY);
        entries.sort((first, second) -> {
            int byLabel = order.compare(first.label, second.label);
            return byLabel == 0 ? first.component.compareTo(second.component) : byLabel;
        });
        return entries;
    }

    static void recordLaunch(Context context, Entry entry) {
        SharedPreferences prefs = context.getSharedPreferences("aurora", Context.MODE_PRIVATE);
        Set<String> order = new LinkedHashSet<>();
        order.add(entry.component.flattenToString());
        for (String value : recentComponents(prefs)) {
            if (!value.isEmpty() && order.size() < RECENT_LIMIT) {
                order.add(value);
            }
        }
        prefs.edit().putString(RECENT_APPS, TextUtils.join("\n", order)).apply();
    }

    static List<Entry> recent(Context context, List<Entry> entries) {
        Map<String, Entry> available = new LinkedHashMap<>();
        for (Entry entry : entries) {
            available.put(entry.component.flattenToString(), entry);
        }
        SharedPreferences prefs = context.getSharedPreferences("aurora", Context.MODE_PRIVATE);
        List<Entry> recent = new ArrayList<>();
        for (String component : recentComponents(prefs)) {
            Entry entry = available.remove(component);
            if (entry != null) {
                recent.add(entry);
            }
        }
        return recent;
    }

    private static String[] recentComponents(SharedPreferences prefs) {
        return prefs.getString(RECENT_APPS, "").split("\n");
    }

    View drawer(List<Entry> entries, Runnable onClose, Selection onSelect, Selection onHold, View folders, ImageView wallpaper) {
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        if(context.getSharedPreferences("aurora",0).getBoolean("amoledPanels",false))root.setBackgroundColor(Color.BLACK);
        else if (GlassAppearance.mode(context)==GlassAppearance.OPAQUE) root.setBackgroundColor(BACKGROUND);
        else root.setBackground(LockScrim.library(wallpaper));
        root.setPadding(dp(16), dp(10), dp(16), 0);
        root.setFocusableInTouchMode(true);
        root.requestFocus();

        LinearLayout heading = new LinearLayout(context);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setMinimumHeight(dp(48));
        root.addView(heading, new LinearLayout.LayoutParams(WIDTH, WRAP));

        SymbolView close = symbolButton(Symbol.BACK, "Voltar para a tela inicial");
        close.setBackground(GlassKit.libraryButton(context,22,GlassKit.CONTROL));
        heading.addView(close, new LinearLayout.LayoutParams(dp(44), dp(44)));

        TextView title = text("Biblioteca de apps", 23, INK);
        title.setLetterSpacing(-.025f);
        title.setSingleLine(true);title.setEllipsize(TextUtils.TruncateAt.END);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            title.setAccessibilityHeading(true);
        }
        LinearLayout.LayoutParams titleLayout = new LinearLayout.LayoutParams(0, WRAP, 1);
        titleLayout.setMarginStart(dp(14));
        heading.addView(title, titleLayout);

        FrameLayout searchBar = new FrameLayout(context);
        searchBar.setBackground(GlassKit.librarySurface(context,25,GlassKit.CONTROL));
        LinearLayout.LayoutParams searchLayout = new LinearLayout.LayoutParams(WIDTH, dp(50));
        searchLayout.bottomMargin = dp(13);
        root.addView(searchBar, searchLayout);

        EditText search = new EditText(context);
        search.setTag("aura-drawer-search");
        search.setHint("Biblioteca de Apps");
        search.setTextSize(16);
        search.setTextColor(INK);
        search.setSingleLine(true);
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        search.setBackground(null);
        search.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        search.setPaddingRelative(dp(16), 0, dp(52), 0);
        searchBar.addView(search, new FrameLayout.LayoutParams(WIDTH, WIDTH));

        LinearLayout hint = new LinearLayout(context);
        hint.setGravity(Gravity.CENTER);
        hint.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        hint.addView(new SymbolView(Symbol.SEARCH, INK), new LinearLayout.LayoutParams(dp(24), dp(32)));
        TextView hintLabel = text(search.getHint().toString(), 17, INK);
        hintLabel.setSingleLine(true);
        hintLabel.setEllipsize(TextUtils.TruncateAt.END);
        hintLabel.setPaddingRelative(dp(5), 0, 0, 0);
        hint.addView(hintLabel);
        FrameLayout.LayoutParams hintLayout = new FrameLayout.LayoutParams(WIDTH, WIDTH);
        hintLayout.setMargins(dp(48), 0, dp(48), 0);
        searchBar.addView(hint, hintLayout);

        Runnable updateHint = () -> {
            boolean centered = !search.hasFocus() && search.length() == 0;
            hint.setVisibility(centered ? View.VISIBLE : View.GONE);
            search.setHintTextColor(centered ? Color.TRANSPARENT : SECONDARY);
        };
        search.setOnFocusChangeListener((v, focus) -> updateHint.run());
        updateHint.run();
        SymbolView clear = symbolButton(Symbol.CLOSE, "Limpar busca");
        clear.setVisibility(View.GONE);
        clear.setOnClickListener(view -> search.setText(""));
        searchBar.addView(clear, new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.END | Gravity.CENTER_VERTICAL));
        SymbolView options = symbolButton(Symbol.MORE, "Mostrar opções da Biblioteca");
        searchBar.addView(options, new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.END | Gravity.CENTER_VERTICAL));
        close.setOnClickListener(view -> {
            hideKeyboard(search);
            onClose.run();
        });
        search.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) {
                return false;
            }
            hideKeyboard(search);
            return true;
        });

        TextView count = text("", 13, COPPER);
        count.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams countLayout = new LinearLayout.LayoutParams(WIDTH, WRAP);
        countLayout.topMargin = dp(13);
        countLayout.bottomMargin = dp(8);

        FrameLayout body = new FrameLayout(context);
        root.addView(body, new LinearLayout.LayoutParams(WIDTH, 0, 1));

        GridView grid = new GridView(context);
        SharedPreferences ui=context.getSharedPreferences("aurora",Context.MODE_PRIVATE);
        grid.setNumColumns(Math.min(StyleValues.value(ui,"drawerColumns",4,3,6),
                Math.max(2,(context.getResources().getConfiguration().screenWidthDp-40)/56)));
        grid.setColumnWidth(dp(69));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setHorizontalSpacing(dp(5));
        grid.setVerticalSpacing(dp(7));
        grid.setGravity(Gravity.CENTER);
        grid.setPadding(0, dp(2), 0, dp(18));
        grid.setClipToPadding(false);
        grid.setSelector(android.R.color.transparent);
        grid.setVerticalScrollBarEnabled(false);
        body.addView(grid, new FrameLayout.LayoutParams(WIDTH, WIDTH));

        TextView empty = text("Nenhum app encontrado", 16, SECONDARY);
        empty.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams emptyLayout = new FrameLayout.LayoutParams(WIDTH, dp(76), Gravity.TOP);
        emptyLayout.topMargin = dp(22);
        body.addView(empty, emptyLayout);
        grid.setEmptyView(empty);

        CatalogAdapter adapter = new CatalogAdapter(entries, recent(context, entries));
        Runnable[] refreshCards = {null};
        HorizontalScrollView categories = categoryStrip(entries, group -> {
            adapter.select(group);
            if (refreshCards[0] != null) refreshCards[0].run();
            count.setText(appCount(adapter.getCount()));
            showEmptyState(empty, group, search.getText().length() != 0);
            grid.setSelection(0);
        });
        root.addView(categories, 2);
        root.addView(count, 3, countLayout);
        grid.setAdapter(adapter);
        count.setText(appCount(adapter.getCount()));
        grid.setOnItemLongClickListener((parent, row, position, id) -> {
            hideKeyboard(search);
            onHold.onSelect(adapter.getItem(position), ((AppTile) row).icon);
            return true;
        });
        grid.setOnItemClickListener((parent, row, position, id) -> {
            hideKeyboard(search);
            search.clearFocus();
            onSelect.onSelect(adapter.getItem(position), ((AppTile) row).icon);
        });
        View cards = libraryCards(entries, recent(context, entries), onSelect, onHold);
        body.addView(cards, new FrameLayout.LayoutParams(WIDTH, WIDTH));
        LinearLayout modeRow=new LinearLayout(context);
        modeRow.setGravity(Gravity.CENTER_VERTICAL);
        GlassSegments mode=new GlassSegments(context,new String[]{"Categorias","A–Z"},
                ui.getBoolean("drawerAlphabetical",false)?1:0,selected->{
                    ui.edit().putBoolean("drawerAlphabetical",selected==1).apply();
                    ((LinearLayout)categories.getChildAt(0)).getChildAt(0).performClick();
                    if(refreshCards[0]!=null)refreshCards[0].run();
                });
        mode.setContentDescription("Exibição da biblioteca");
        modeRow.addView(mode,new LinearLayout.LayoutParams(dp(148),dp(44)));
        HorizontalScrollView index=new HorizontalScrollView(context);
        index.setHorizontalScrollBarEnabled(false);
        index.setFillViewport(false);
        LinearLayout letters=new LinearLayout(context);index.addView(letters);
        for(char c='A';c<='Z';c++){
            String letter=String.valueOf(c);
            TextView item=text(letter,13,COPPER);item.setGravity(Gravity.CENTER);item.setFocusable(true);
            item.setContentDescription("Ir para "+letter);
            item.setOnClickListener(v->{
                int position=adapter.indexFor(letter);
                if(position>=0){grid.setSelection(position);if(ui.getBoolean("gridHaptics",true))
                    v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);}
            });
            letters.addView(item,new LinearLayout.LayoutParams(dp(32),dp(44)));
        }
        modeRow.addView(index,new LinearLayout.LayoutParams(0,dp(44),1));
        root.addView(modeRow,4,new LinearLayout.LayoutParams(WIDTH,dp(46)));
        boolean[] showOptions = {false};
        refreshCards[0] = () -> {
            boolean grouped=ui.getBoolean("libraryFolders",false);
            boolean alphabetical=ui.getBoolean("drawerAlphabetical",false);
            boolean show=!grouped&&!alphabetical&&!entries.isEmpty()&&search.getText().length()==0&&adapter.group==Group.ALL;
            cards.setVisibility(show?View.VISIBLE:View.GONE);
            grid.setVisibility(!grouped&&!show&&adapter.getCount()>0?View.VISIBLE:View.GONE);
            empty.setVisibility(!grouped&&!show&&adapter.getCount()==0?View.VISIBLE:View.GONE);
            count.setVisibility(!grouped&&!show?View.VISIBLE:View.GONE);
            heading.setVisibility(grouped || showOptions[0] ? View.VISIBLE : View.GONE);
            categories.setVisibility(!grouped && showOptions[0] ? View.VISIBLE : View.GONE);
            modeRow.setVisibility(!grouped && (showOptions[0] || alphabetical) ? View.VISIBLE : View.GONE);
            index.setVisibility(!grouped&&!show&&adapter.group!=Group.RECENT?View.VISIBLE:View.GONE);
            mode.setSelection(alphabetical?1:0,false);
        };
        body.addView(folders,new FrameLayout.LayoutParams(WIDTH,WIDTH));
        TextView folderTab=text("Pastas",15,COPPER);
        folderTab.setGravity(Gravity.CENTER);folderTab.setPadding(dp(12),0,dp(12),0);
        folderTab.setBackground(GlassKit.libraryButton(context,24,GlassKit.CONTROL));folderTab.setFocusable(true);
        heading.addView(folderTab,new LinearLayout.LayoutParams(WRAP,dp(48)));
        options.setOnClickListener(v -> {
            showOptions[0] = !showOptions[0];
            options.setContentDescription(showOptions[0] ? "Ocultar opções da Biblioteca" : "Mostrar opções da Biblioteca");
            refreshCards[0].run();
        });
        Runnable switchTab=()->{
            boolean grouped=ui.getBoolean("libraryFolders",false);
            folders.setVisibility(grouped?View.VISIBLE:View.GONE);
            grid.setVisibility(!grouped && adapter.getCount()>0?View.VISIBLE:View.GONE);
            empty.setVisibility(!grouped && adapter.getCount()==0?View.VISIBLE:View.GONE);
            searchBar.setVisibility(grouped ? View.GONE : View.VISIBLE);
            title.setText(grouped?"Minhas pastas":"Biblioteca de apps");folderTab.setText(grouped?"Apps":"Pastas");
            if(refreshCards[0]!=null)refreshCards[0].run();
        };
        folderTab.setOnClickListener(v->{hideKeyboard(search);ui.edit().putBoolean("libraryFolders",!ui.getBoolean("libraryFolders",false)).apply();switchTab.run();});
        switchTab.run();
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int amount) {
                updateHint.run();
                clear.setVisibility(text.length() == 0 ? View.GONE : View.VISIBLE);
                options.setVisibility(text.length() == 0 ? View.VISIBLE : View.GONE);
                adapter.filter(text.toString());
                count.setText(appCount(adapter.getCount()));
                showEmptyState(empty, adapter.group, text.length() != 0);
                grid.setSelection(0);
                if (refreshCards[0] != null) refreshCards[0].run();
            }
            @Override public void afterTextChanged(Editable text) {}
        });
        return root;
    }

    private View libraryCards(List<Entry> entries, List<Entry> recent, Selection onSelect, Selection onHold) {
        android.widget.ScrollView scroll = new EdgeScrollView(context);
        scroll.setClickable(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(0, dp(6), 0, dp(24));
        scroll.addView(column, new FrameLayout.LayoutParams(WIDTH, WRAP));

        List<View> cells = new ArrayList<>();
        if (!recent.isEmpty()) cells.add(libraryCard(Group.RECENT, recent, onSelect, onHold));
        for (Group group : Group.values()) {
            if (group == Group.ALL || group == Group.RECENT) continue;
            List<Entry> members = new ArrayList<>();
            for (Entry entry : entries) if (entry.group == group) members.add(entry);
            if (!members.isEmpty()) cells.add(libraryCard(group, members, onSelect, onHold));
        }
        for (int i = 0; i < cells.size(); i += 2) {
            LinearLayout row = new LinearLayout(context);
            row.addView(cells.get(i), new LinearLayout.LayoutParams(0, WRAP, 1));
            if (i + 1 < cells.size()) row.addView(cells.get(i + 1), new LinearLayout.LayoutParams(0, WRAP, 1));
            else row.addView(new View(context), new LinearLayout.LayoutParams(0, 0, 1));
            column.addView(row, new LinearLayout.LayoutParams(WIDTH, WRAP));
        }
        return scroll;
    }

    private View libraryCard(Group group, List<Entry> members, Selection onSelect, Selection onHold) {
        LinearLayout cell = new LinearLayout(context);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setPadding(dp(5), dp(6), dp(5), dp(10));

        final int slotGap = dp(3);
        LinearLayout card = new LinearLayout(context) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                int inner = MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight();
                int side = Math.max(1, inner / 2 - slotGap * 2);
                for (int r = 0; r < getChildCount(); r++) {
                    LinearLayout line = (LinearLayout) getChildAt(r);
                    for (int c = 0; c < line.getChildCount(); c++) {
                        ViewGroup.LayoutParams lp = line.getChildAt(c).getLayoutParams();
                        lp.width = side;
                        lp.height = side;
                    }
                }
                super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthSpec), MeasureSpec.EXACTLY));
            }
        };
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dp(9), dp(9), dp(9), dp(9));
        card.setBackground(GlassKit.librarySurface(context,28,GlassKit.TILE));
        card.setClickable(true);
        card.setContentDescription(group.label + ", " + appCount(members.size()));
        card.setOnClickListener(v -> openCategory(group,members,onSelect,onHold,card));
        Press.apply(card);
        cell.addView(card, new LinearLayout.LayoutParams(WIDTH, WRAP));

        int shape = context.getSharedPreferences("aurora", 0).getInt("iconShape", 0);
        for (int r = 0; r < 2; r++) {
            LinearLayout line = new LinearLayout(context);
            line.setGravity(Gravity.CENTER);
            card.addView(line, new LinearLayout.LayoutParams(WIDTH, WRAP));
            for (int c = 0; c < 2; c++) {
                int index = r * 2 + c;
                LinearLayout.LayoutParams slot = new LinearLayout.LayoutParams(0, 0);
                slot.setMargins(slotGap, slotGap, slotGap, slotGap);
                if (index >= members.size()) {
                    line.addView(new View(context), slot);
                } else if (index == 3 && members.size() > 4) {
                    LinearLayout preview = new LinearLayout(context);
                    preview.setOrientation(LinearLayout.VERTICAL);
                    preview.setBackground(null);
                    for(int rr=0;rr<2;rr++){
                        LinearLayout mini=new LinearLayout(context);
                        preview.addView(mini,new LinearLayout.LayoutParams(WIDTH,0,1));
                        for(int cc=0;cc<2;cc++){
                            int idx=3+rr*2+cc;
                            ImageView mark=new ImageView(context);
                            if(idx<members.size())mark.setImageDrawable(members.get(idx).newIcon(context));
                            mark.setPadding(dp(2),dp(2),dp(2),dp(2));
                            mini.addView(mark,new LinearLayout.LayoutParams(0,WIDTH,1));
                        }
                    }
                    preview.setContentDescription("Abrir "+group.label);
                    preview.setOnClickListener(v->openCategory(group,members,onSelect,onHold,card));
                    line.addView(preview,slot);
                } else {
                    Entry entry = members.get(index);
                    ImageView icon = new ImageView(context);
                    icon.setImageDrawable(entry.newIcon(context));
                    icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    IconShape.apply(icon, shape);
                    icon.setContentDescription(entry.label);
                    icon.setOnClickListener(v -> onSelect.onSelect(entry, icon));
                    icon.setOnLongClickListener(v -> {
                        onHold.onSelect(entry, icon);
                        return true;
                    });
                    line.addView(icon, slot);
                }
            }
        }

        TextView label = text(group.label, 14, INK);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        label.setGravity(Gravity.CENTER);
        label.setShadowLayer(dp(3), 0, dp(1), 0xc0000000);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setOnClickListener(v -> openCategory(group,members,onSelect,onHold,card));
        LinearLayout.LayoutParams labelLayout = new LinearLayout.LayoutParams(WIDTH, WRAP);
        labelLayout.topMargin = dp(6);
        cell.addView(label, labelLayout);
        return cell;
    }

    private void openCategory(Group group,List<Entry> members,Selection select,Selection hold,View anchor){
        if(!(context instanceof android.app.Activity))return;
        android.app.Activity activity=(android.app.Activity)context;
        LinearLayout panel=new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16),dp(14),dp(16),dp(16));
        panel.setBackground(GlassKit.librarySurface(context,34,GlassKit.MENU));
        FolderMotionDialog dialog=new FolderMotionDialog(activity,anchor,panel);
        LinearLayout heading=new LinearLayout(context);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=text(group.label,23,INK);
        heading.addView(title,new LinearLayout.LayoutParams(0,dp(48),1));
        TextView close=text("×",26,INK);
        close.setGravity(Gravity.CENTER);
        close.setContentDescription("Fechar categoria");
        close.setBackground(Glass.button(context,19,0xff43546a,65));
        close.setOnClickListener(v->dialog.dismiss());
        heading.addView(close,new LinearLayout.LayoutParams(dp(38),dp(38)));
        panel.addView(heading);
        android.widget.ScrollView scroll=new EdgeScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout rows=new LinearLayout(context);rows.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(rows);
        int available=Math.min(380,context.getResources().getConfiguration().screenWidthDp-32)-32;
        int requested=StyleValues.value(context.getSharedPreferences("aurora",0),"libraryIconScale",100,65,140)*53/100;
        int columns=Math.max(2,Math.min(3,available/Math.max(1,requested+16)));
        int edge=Math.max(28,Math.min(requested,available/columns-8));
        int rowHeight=edge+33;
        for(int start=0;start<members.size();start+=columns){
            LinearLayout row=new LinearLayout(context);
            for(int i=start;i<start+columns;i++){
                if(i>=members.size()){row.addView(new View(context),new LinearLayout.LayoutParams(0,dp(rowHeight),1));continue;}
                Entry entry=members.get(i);
                LinearLayout cell=new LinearLayout(context);cell.setOrientation(LinearLayout.VERTICAL);cell.setGravity(Gravity.CENTER);
                ImageView image=new ImageView(context);image.setImageDrawable(entry.newIcon(context));IconShape.apply(image,IconShape.selected(context));
                cell.addView(image,new LinearLayout.LayoutParams(dp(edge),dp(edge)));
                TextView name=text(entry.label,11,INK);name.setGravity(Gravity.CENTER);name.setSingleLine(true);name.setEllipsize(TextUtils.TruncateAt.END);
                cell.addView(name,new LinearLayout.LayoutParams(WIDTH,dp(24)));
                cell.setContentDescription(entry.label);
                cell.setOnClickListener(v->dialog.closeThen(()->select.onSelect(entry,anchor)));
                cell.setOnLongClickListener(v->{dialog.closeThen(()->hold.onSelect(entry,anchor));return true;});
                row.addView(cell,new LinearLayout.LayoutParams(0,dp(rowHeight),1));
            }
            rows.addView(row);
        }
        int height=Math.min(((members.size()+columns-1)/columns)*rowHeight,Math.max(rowHeight,context.getResources().getConfiguration().screenHeightDp-190));
        panel.addView(scroll,new LinearLayout.LayoutParams(WIDTH,dp(height)));
        dialog.showMotion();
    }

    private HorizontalScrollView categoryStrip(List<Entry> entries, java.util.function.Consumer<Group> onSelect) {
        HorizontalScrollView strip = new HorizontalScrollView(context);
        strip.setHorizontalScrollBarEnabled(false);
        strip.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout.LayoutParams stripLayout = new LinearLayout.LayoutParams(WIDTH, WRAP);
        stripLayout.topMargin = dp(13);
        strip.setLayoutParams(stripLayout);

        LinearLayout chips = new LinearLayout(context);
        chips.setGravity(Gravity.CENTER_VERTICAL);
        strip.addView(chips, new FrameLayout.LayoutParams(WRAP, WRAP));
        Set<Group> groups = new HashSet<>();
        for (Entry entry : entries) {
            groups.add(entry.group);
        }
        for (Group group : Group.values()) {
            if (group != Group.ALL && group != Group.RECENT && !groups.contains(group)) {
                continue;
            }
            TextView chip = text(group.label, 13, SECONDARY);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(13), 0, dp(13), 0);
            chip.setFocusable(true);
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(WRAP, dp(44));
            size.setMarginEnd(dp(7));
            chips.addView(chip, size);
            decorateChip(chip, group == Group.ALL, group.label);
            chip.setOnClickListener(view -> {
                for (int i = 0; i < chips.getChildCount(); i++) {
                    TextView other = (TextView) chips.getChildAt(i);
                    decorateChip(other, other == chip, other.getText().toString());
                }
                onSelect.accept(group);
            });
        }
        return strip;
    }

    private void decorateChip(TextView chip, boolean selected, String label) {
        chip.setSelected(selected);
        chip.setContentDescription(selected ? label + ", selecionado" : label);
        chip.setTextColor(selected ? COPPER : SECONDARY);
        chip.setTypeface(Typeface.create(selected ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        chip.setBackground(GlassKit.libraryButton(context,22,selected ? GlassKit.CONTROL : GlassKit.DOCK));
    }

    private void showEmptyState(TextView empty, Group group, boolean hasQuery) {
        empty.setText(group == Group.RECENT && !hasQuery
                ? "Abra um app para encontrá-lo aqui." : "Nenhum app encontrado");
    }

    private final class CatalogAdapter extends BaseAdapter {
        private final List<Entry> entries;
        private final List<Entry> recent;
        private final List<Entry> visible;
        private Group group = Group.ALL;
        private String query = "";

        CatalogAdapter(List<Entry> entries, List<Entry> recent) {
            this.entries = new ArrayList<>(entries);
            this.recent = recent;
            this.visible = new ArrayList<>(entries);
        }

        void filter(String query) {
            this.query = normalize(query.trim());
            update();
        }

        void select(Group group) {
            this.group = group;
            update();
        }

        private void update() {
            visible.clear();
            List<Entry> candidates = group == Group.RECENT ? recent : entries;
            for (Entry entry : candidates) {
                boolean inGroup = group == Group.ALL || group == Group.RECENT || group == entry.group;
                if (inGroup && (query.isEmpty() || entry.matchRank(query) >= 0)) {
                    visible.add(entry);
                }
            }
            notifyDataSetChanged();
        }

        int indexFor(String letter){
            String target=letter.toLowerCase(Locale.ROOT);
            for(int i=0;i<visible.size();i++)if(normalize(visible.get(i).label).startsWith(target))return i;
            return -1;
        }

        @Override public int getCount() { return visible.size(); }
        @Override public Entry getItem(int position) { return visible.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View recycled, ViewGroup parent) {
            AppTile tile = recycled == null ? new AppTile() : (AppTile) recycled;
            Entry entry = getItem(position);
            tile.icon.setImageDrawable(entry.newIcon(context));
            tile.label.setText(entry.label);
            tile.setContentDescription(entry.label);
            return tile;
        }
    }

    private final class AppTile extends LinearLayout {
        final ImageView icon;
        final TextView label;

        AppTile() {
            super(context);
            setOrientation(LinearLayout.VERTICAL);
            setGravity(Gravity.CENTER_HORIZONTAL);
            setPadding(dp(3), dp(8), dp(3), dp(4));
            setBackground(ripple(14, Color.TRANSPARENT, Color.TRANSPARENT));
            setMinimumHeight(dp(68));
            Press.apply(this);
            setLayoutParams(new GridView.LayoutParams(WIDTH, WRAP));

            icon = new ImageView(context);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            IconShape.apply(icon,context.getSharedPreferences("aurora",0).getInt("iconShape",0));
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            int columns=Math.min(StyleValues.value(context.getSharedPreferences("aurora",0),"drawerColumns",4,3,6),
                    Math.max(2,(context.getResources().getConfiguration().screenWidthDp-40)/56));
            int preferred=StyleValues.value(context.getSharedPreferences("aurora",0),"libraryIconScale",100,65,140)*52/100;
            int edge=Math.max(28,Math.min(preferred,(context.getResources().getConfiguration().screenWidthDp-40)/columns-12));
            addView(icon,new LinearLayout.LayoutParams(dp(edge),dp(edge)));

            label = text("", 12, INK);
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams labelLayout = new LinearLayout.LayoutParams(WIDTH, WRAP);
            labelLayout.topMargin = dp(5);
            addView(label, labelLayout);
        }
    }

    private enum Symbol { BACK, SEARCH, CLOSE, MORE }

    private final class SymbolView extends View {
        private final Symbol symbol;
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);

        SymbolView(Symbol symbol, int color) {
            super(context);
            this.symbol = symbol;
            stroke.setColor(color);
            stroke.setStrokeWidth(dp(2));
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setStyle(Paint.Style.STROKE);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float x = getWidth() / 2f;
            float y = getHeight() / 2f;
            float size = dp(7);
            switch (symbol) {
                case BACK:
                    canvas.drawLine(x - size, y, x + size, y, stroke);
                    canvas.drawLine(x - size, y, x - dp(1), y - dp(6), stroke);
                    canvas.drawLine(x - size, y, x - dp(1), y + dp(6), stroke);
                    break;
                case SEARCH:
                    canvas.drawCircle(x - dp(1), y - dp(1), dp(5), stroke);
                    canvas.drawLine(x + dp(3), y + dp(3), x + size, y + size, stroke);
                    break;
                case MORE:
                    stroke.setStyle(Paint.Style.FILL);
                    for (int i = -1; i <= 1; i++) canvas.drawCircle(x + i * dp(5), y, 1.5f * getResources().getDisplayMetrics().density, stroke);
                    break;
                case CLOSE:
                    canvas.drawLine(x - dp(5), y - dp(5), x + dp(5), y + dp(5), stroke);
                    canvas.drawLine(x + dp(5), y - dp(5), x - dp(5), y + dp(5), stroke);
                    break;
            }
        }

        @Override
        public CharSequence getAccessibilityClassName() {
            return isClickable() ? "android.widget.Button" : super.getAccessibilityClassName();
        }
    }

    private SymbolView symbolButton(Symbol symbol, String name) {
        SymbolView button = new SymbolView(symbol, symbol == Symbol.MORE ? INK : COPPER);
        button.setContentDescription(name);
        button.setFocusable(true);
        button.setBackground(ripple(20, Color.TRANSPARENT, Color.TRANSPARENT));
        return button;
    }

    private TextView text(String value, float size, int color) {
        TextView text = new TextView(context);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setIncludeFontPadding(false);
        return text;
    }

    private GradientDrawable rounded(int radius, int fill, int outline) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(radius));
        if (outline != Color.TRANSPARENT) {
            shape.setStroke(dp(1), outline);
        }
        return shape;
    }

    private Drawable ripple(int radius, int fill, int outline) {
        return new RippleDrawable(ColorStateList.valueOf(0x31fac294), rounded(radius, fill, outline),
                rounded(radius, Color.WHITE, Color.TRANSPARENT));
    }

    private void hideKeyboard(EditText search) {
        InputMethodManager keyboard = context.getSystemService(InputMethodManager.class);
        if (keyboard != null) {
            keyboard.hideSoftInputFromWindow(search.getWindowToken(), 0);
        }
    }

    private int dp(float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static String normalize(String value) {
        String decomposed = Normalizer.normalize(value, Normalizer.Form.NFD);
        return ACCENTS.matcher(decomposed).replaceAll("").toLowerCase(Locale.ROOT);
    }

    private static String appCount(int count) {
        return count == 1 ? "1 aplicativo" : count + " aplicativos";
    }

    private static Group groupFor(int category, String packageName, String label) {
        switch (category) {
            case ApplicationInfo.CATEGORY_GAME: return Group.GAME;
            case ApplicationInfo.CATEGORY_SOCIAL: return Group.SOCIAL;
            case ApplicationInfo.CATEGORY_AUDIO:
            case ApplicationInfo.CATEGORY_IMAGE:
            case ApplicationInfo.CATEGORY_NEWS:
            case ApplicationInfo.CATEGORY_VIDEO: return Group.MEDIA;
            case ApplicationInfo.CATEGORY_PRODUCTIVITY: return Group.PRODUCTIVITY;
            case ApplicationInfo.CATEGORY_MAPS:
            case ApplicationInfo.CATEGORY_ACCESSIBILITY: return Group.TOOLS;
            default:
        }
        String key = packageName + " " + label;
        if (containsAny(key, "dialer", "telefone", "messaging", "mensagens", "contacts",
                "contatos", "whatsapp", "telegram", "signal", "discord")) return Group.SOCIAL;
        if (containsAny(key, "camera", "galeria", "gallery", "photos", "media", "youtube",
                "spotify", "music", "fotos", "netflix", "video")) return Group.MEDIA;
        if (containsAny(key, "calendar", "agenda", "mail", "office", "todo", "docs", "notas")) {
            return Group.PRODUCTIVITY;
        }
        if (containsAny(key, "settings", "ajustes", "configuracoes", "calculator", "calculadora",
                "clock", "relogio", "files", "arquivos", "chrome", "browser", "firefox", "maps")) {
            return Group.TOOLS;
        }
        return Group.OTHER;
    }

    private static boolean containsAny(String value, String... needles) {
        for (String needle : needles) {
            if (value.contains(needle)) return true;
        }
        return false;
    }
}
