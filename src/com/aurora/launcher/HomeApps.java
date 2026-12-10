package com.aurora.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class HomeApps {
    private static final String ORDER = "homeShortcutOrder";
    private static final String NAMES = "homeShortcutNames";
    private static final int DEFAULT_COUNT = 8;
    private static final int INK = AuraPalette.INK;
    private static final int SECONDARY = AuraPalette.MUTED;
    private static final int ACCENT = AuraPalette.ACCENT;
    private static final int SURFACE = AuraPalette.SURFACE;
    private static final int GLASS_TINT = 0xff344657;

    private final Activity activity;
    private final SharedPreferences preferences;

    HomeApps(Activity activity, SharedPreferences preferences) {
        this.activity = activity;
        this.preferences = preferences;
    }

    List<AppCatalog.Entry> visible(List<AppCatalog.Entry> installed) {
        return visibleEntries(index(installed));
    }

    String label(AppCatalog.Entry entry) {
        return label(entry, names());
    }

    void move(AppCatalog.Entry from, AppCatalog.Entry to, List<AppCatalog.Entry> all, Runnable changed) {
        List<String> order = order(index(all));
        int source = order.indexOf(key(from));
        int destination = order.indexOf(key(to));
        if (source >= 0 && destination >= 0 && source != destination) {
            order.add(destination, order.remove(source));
            persist(order, names(), changed);
        }
    }

    WorkspacePacking.Span span(AppCatalog.Entry entry) {
        String saved=spans().optString(key(entry),"1x1");
        try{
            String[] parts=saved.split("x",2);
            if(parts.length==2)return new WorkspacePacking.Span(
                    Math.max(1,Math.min(5,Integer.parseInt(parts[0]))),
                    Math.max(1,Math.min(5,Integer.parseInt(parts[1]))));
        }catch(NumberFormatException ignored){}
        return new WorkspacePacking.Span(1,1);
    }

    private JSONObject spans(){
        try{return new JSONObject(preferences.getString("homeAppSpans","{}"));}
        catch(JSONException invalid){return new JSONObject();}
    }

    void resize(AppCatalog.Entry entry,int width,int height,Runnable changed){
        JSONObject sizes=spans();
        try{
            if(width==1&&height==1)sizes.remove(key(entry));
            else sizes.put(key(entry),Math.max(1,Math.min(5,width))+"x"+Math.max(1,Math.min(5,height)));
            preferences.edit().putString("homeAppSpans",sizes.toString()).apply();
            changed.run();
        }catch(JSONException ignored){}
    }

    void moveGroup(Set<String> selected,AppCatalog.Entry target,List<AppCatalog.Entry> all,Runnable changed){
        List<String> before=order(index(all));
        List<String> after=WorkspacePacking.moveGroup(before,selected,key(target));
        if(!before.equals(after))persist(after,names(),changed);
    }

    void manage(List<AppCatalog.Entry> all, Runnable changed) {
        Map<String, AppCatalog.Entry> installed = index(all);
        LinearLayout panel = dialogPanel();
        TextView guidance = text("Toque no nome para editar. Use os botões para mudar a ordem.", 14, SECONDARY);
        panel.addView(guidance, new LinearLayout.LayoutParams(-1, -2));

        ListView list = new ListView(activity);
        list.setDivider(new ColorDrawable(Color.TRANSPARENT));
        list.setDividerHeight(dp(6));
        list.setItemsCanFocus(true);
        list.setSelector(new ColorDrawable(Color.TRANSPARENT));
        int screenHeight = activity.getResources().getConfiguration().screenHeightDp;
        int listHeight = Math.max(116, Math.min(344, screenHeight / 2));
        LinearLayout.LayoutParams listSize = new LinearLayout.LayoutParams(-1, dp(listHeight));
        listSize.topMargin = dp(12);
        panel.addView(list, listSize);

        TextView empty = text(installed.isEmpty()
                ? "Nenhum app disponível no momento." : "Sua tela inicial está sem atalhos.", 15, INK);
        empty.setPadding(0, dp(21), 0, dp(12));
        panel.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        list.setEmptyView(empty);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Editar tela inicial")
                .setView(panel)
                .setNeutralButton("Adicionar apps", null)
                .setPositiveButton("Concluir", null)
                .create();
        OrderAdapter adapter = new OrderAdapter(installed, () -> {
            refreshAddButton(dialog, installed);
            changed.run();
        });
        list.setAdapter(adapter);
        EditMotion.styleDialog(activity,dialog);
        dialog.show();
        refreshAddButton(dialog, installed);
        dialog.getButton(DialogInterface.BUTTON_NEUTRAL).setOnClickListener(view ->
                chooseApps(installed, adapter::refreshAndNotify));
    }

    void edit(AppCatalog.Entry entry, List<AppCatalog.Entry> all, Runnable changed) {
        Map<String, AppCatalog.Entry> installed = index(all);
        String key = key(entry);
        if (!installed.containsKey(key)) {
            return;
        }
        List<String> order = order(installed);
        int position = order.indexOf(key);
        List<String> actions = new ArrayList<>();
        List<Runnable> handlers = new ArrayList<>();
        if (position < 0) {
            actions.add("Adicionar à tela inicial");
            handlers.add(() -> add(Collections.singletonList(key), installed, changed));
        } else {
            actions.add("Renomear atalho");
            handlers.add(() -> rename(entry, installed, changed));
            if (position > 0) {
                actions.add("Subir na ordem");
                handlers.add(() -> move(key, -1, installed, changed));
            }
            if (position + 1 < order.size()) {
                actions.add("Descer na ordem");
                handlers.add(() -> move(key, 1, installed, changed));
            }
            actions.add("Remover da tela inicial");
            handlers.add(() -> remove(key, installed, changed));
        }
        AlertDialog editor = new AlertDialog.Builder(activity)
                .setTitle(label(entry))
                .setItems(actions.toArray(new String[0]), (dialog, which) -> handlers.get(which).run())
                .setNegativeButton("Cancelar", null)
                .create();
        EditMotion.styleDialog(activity,editor);
        editor.show();
    }

    private void chooseApps(Map<String, AppCatalog.Entry> installed, Runnable changed) {
        Set<String> selected = new LinkedHashSet<>(order(installed));
        List<String> candidates = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (Map.Entry<String, AppCatalog.Entry> item : installed.entrySet()) {
            if (!selected.contains(item.getKey())) {
                candidates.add(item.getKey());
                labels.add(item.getValue().label);
            }
        }
        if (candidates.isEmpty()) {
            return;
        }
        boolean[] checked = new boolean[candidates.size()];
        new AlertDialog.Builder(activity)
                .setTitle("Adicionar apps")
                .setMultiChoiceItems(labels.toArray(new String[0]), checked,
                        (dialog, which, isChecked) -> checked[which] = isChecked)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Adicionar", (dialog, which) -> {
                    List<String> additions = new ArrayList<>();
                    for (int i = 0; i < checked.length; i++) {
                        if (checked[i]) {
                            additions.add(candidates.get(i));
                        }
                    }
                    add(additions, installed, changed);
                })
                .show();
    }

    private void rename(AppCatalog.Entry entry, Map<String, AppCatalog.Entry> installed, Runnable changed) {
        LinearLayout panel = dialogPanel();
        EditText field = new EditText(activity);
        field.setHint("Nome do atalho");
        field.setSingleLine(true);
        field.setSelectAllOnFocus(true);
        field.setTextColor(INK);
        field.setHintTextColor(SECONDARY);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(64)});
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        field.setText(label(entry));
        panel.addView(field, new LinearLayout.LayoutParams(-1, -2));

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Renomear atalho")
                .setView(panel)
                .setNeutralButton("Nome original", (popup, which) -> setName(entry, entry.label, installed, changed))
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar", null)
                .create();
        field.requestFocus();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.show();
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(view -> {
            String name = field.getText().toString().trim();
            if (name.isEmpty()) {
                field.setError("Informe um nome.");
                return;
            }
            setName(entry, name, installed, changed);
            dialog.dismiss();
        });
    }

    private void add(List<String> additions, Map<String, AppCatalog.Entry> installed, Runnable changed) {
        List<String> order = order(installed);
        int size = order.size();
        for (String key : additions) {
            if (installed.containsKey(key) && !order.contains(key)) {
                order.add(key);
            }
        }
        if (order.size() != size) {
            persist(order, names(), changed);
        }
    }

    private void move(String key, int step, Map<String, AppCatalog.Entry> installed, Runnable changed) {
        List<String> order = order(installed);
        int position = order.indexOf(key);
        int destination = position + step;
        if (position >= 0 && destination >= 0 && destination < order.size()) {
            Collections.swap(order, position, destination);
            persist(order, names(), changed);
        }
    }

    android.os.Bundle takeShortcut(AppCatalog.Entry entry, List<AppCatalog.Entry> all) {
        String id = key(entry);
        List<String> keys = order(index(all));
        int position = keys.indexOf(id);
        if (position < 0) return null;
        android.os.Bundle removed = new android.os.Bundle();
        removed.putString("id", id);
        removed.putString("label", label(entry));
        removed.putInt("position", position);
        if (position + 1 < keys.size()) removed.putString("next", keys.get(position + 1));
        keys.remove(position);
        preferences.edit().putString(ORDER, new JSONArray(keys).toString()).apply();
        return removed;
    }

    void restoreShortcut(android.os.Bundle removed, List<AppCatalog.Entry> all) {
        Map<String, AppCatalog.Entry> installed = index(all);
        String id = removed.getString("id");
        if (!installed.containsKey(id)) return;
        List<String> keys = order(installed);
        if (keys.contains(id)) return;
        int next = keys.indexOf(removed.getString("next"));
        keys.add(next >= 0 ? next : Math.min(removed.getInt("position"), keys.size()), id);
        preferences.edit().putString(ORDER, new JSONArray(keys).toString()).apply();
    }

    void remove(AppCatalog.Entry entry, List<AppCatalog.Entry> all, Runnable changed) {
        remove(key(entry), index(all), changed);
    }

    private void remove(String key, Map<String, AppCatalog.Entry> installed, Runnable changed) {
        List<String> order = order(installed);
        if (order.remove(key)) {
            JSONObject names = names();
            names.remove(key);
            JSONObject sizes=spans();sizes.remove(key);
            preferences.edit().putString("homeAppSpans",sizes.toString()).apply();
            persist(order, names, changed);
        }
    }

    private void setName(AppCatalog.Entry entry, String name,
                         Map<String, AppCatalog.Entry> installed, Runnable changed) {
        String key = key(entry);
        List<String> order = order(installed);
        JSONObject names = names();
        if (!order.contains(key) || name.equals(label(entry, names))) {
            return;
        }
        if (name.equals(entry.label)) {
            names.remove(key);
        } else {
            try {
                names.put(key, name);
            } catch (JSONException invalidName) {
                return;
            }
        }
        persist(order, names, changed);
    }

    private void persist(List<String> order, JSONObject names, Runnable changed) {
        preferences.edit().putString(ORDER, new JSONArray(order).toString())
                .putString(NAMES, names.toString()).apply();
        changed.run();
    }

    private List<String> order(Map<String, AppCatalog.Entry> installed) {
        String saved = preferences.getString(ORDER, null);
        if (saved != null) {
            try {
                JSONArray array = new JSONArray(saved);
                Set<String> selected = new LinkedHashSet<>();
                for (int i = 0; i < array.length(); i++) {
                    String key = array.optString(i);
                    if (installed.containsKey(key)) {
                        selected.add(key);
                    }
                }
                return new ArrayList<>(selected);
            } catch (JSONException invalidOrder) {
                // Use the default shortcuts when stored data is malformed.
            }
        }
        List<String> defaults = new ArrayList<>(installed.keySet());
        return new ArrayList<>(defaults.subList(0, Math.min(DEFAULT_COUNT, defaults.size())));
    }

    private List<AppCatalog.Entry> visibleEntries(Map<String, AppCatalog.Entry> installed) {
        List<AppCatalog.Entry> visible = new ArrayList<>();
        for (String key : order(installed)) {
            visible.add(installed.get(key));
        }
        return visible;
    }

    private JSONObject names() {
        try {
            return new JSONObject(preferences.getString(NAMES, "{}"));
        } catch (JSONException invalidNames) {
            return new JSONObject();
        }
    }

    private static String label(AppCatalog.Entry entry, JSONObject names) {
        return names.optString(key(entry), entry.label);
    }

    private static Map<String, AppCatalog.Entry> index(List<AppCatalog.Entry> entries) {
        Map<String, AppCatalog.Entry> byComponent = new LinkedHashMap<>();
        if (entries != null) {
            for (AppCatalog.Entry entry : entries) {
                byComponent.putIfAbsent(key(entry), entry);
            }
        }
        return byComponent;
    }

    private static String key(AppCatalog.Entry entry) {
        return entry.component.flattenToString();
    }

    private void refreshAddButton(AlertDialog dialog, Map<String, AppCatalog.Entry> installed) {
        dialog.getButton(DialogInterface.BUTTON_NEUTRAL).setEnabled(order(installed).size() < installed.size());
    }

    private final class OrderAdapter extends BaseAdapter {
        private final Map<String, AppCatalog.Entry> installed;
        private final Runnable changed;
        private List<AppCatalog.Entry> entries;
        private JSONObject names;

        OrderAdapter(Map<String, AppCatalog.Entry> installed, Runnable changed) {
            this.installed = installed;
            this.changed = changed;
            entries = visibleEntries(installed);
            names = HomeApps.this.names();
        }

        void refreshAndNotify() {
            entries = visibleEntries(installed);
            names = HomeApps.this.names();
            notifyDataSetChanged();
            changed.run();
        }

        @Override public int getCount() { return entries.size(); }
        @Override public AppCatalog.Entry getItem(int position) { return entries.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override public View getView(int position, View recycled, ViewGroup parent) {
            ShortcutRow row = recycled instanceof ShortcutRow ? (ShortcutRow) recycled : new ShortcutRow();
            AppCatalog.Entry entry = getItem(position);
            String name = label(entry, names);
            row.icon.setImageDrawable(entry.newIcon(activity));
            row.name.setText(name);
            row.identity.setContentDescription("Renomear " + name);
            row.identity.setOnClickListener(view -> rename(entry, installed, this::refreshAndNotify));
            row.up.setEnabled(position > 0);
            row.up.setContentDescription("Subir " + name + " na ordem");
            row.up.setOnClickListener(view -> move(key(entry), -1, installed, this::refreshAndNotify));
            row.down.setEnabled(position + 1 < getCount());
            row.down.setContentDescription("Descer " + name + " na ordem");
            row.down.setOnClickListener(view -> move(key(entry), 1, installed, this::refreshAndNotify));
            row.remove.setContentDescription("Remover " + name + " da tela inicial");
            row.remove.setOnClickListener(view -> remove(key(entry), installed, this::refreshAndNotify));
            return row;
        }
    }

    private final class ShortcutRow extends LinearLayout {
        final LinearLayout identity;
        final ImageView icon;
        final TextView name;
        final Button up;
        final Button down;
        final Button remove;

        ShortcutRow() {
            super(activity);
            setGravity(Gravity.CENTER_VERTICAL);
            setMinimumHeight(dp(62));
            setPadding(dp(5), dp(3), dp(3), dp(3));
            GradientDrawable background = new GradientDrawable();
            background.setColor(SURFACE);
            background.setCornerRadius(dp(17));
            background.setStroke(dp(1), 0xff49352d);
            setBackground(background);

            identity = new LinearLayout(activity);
            identity.setGravity(Gravity.CENTER_VERTICAL);
            identity.setFocusable(true);
            identity.setPadding(dp(4), 0, dp(3), 0);
            addView(identity, new LinearLayout.LayoutParams(0, dp(50), 1));
            icon = new ImageView(activity);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            identity.addView(icon, new LinearLayout.LayoutParams(dp(30), dp(30)));
            name = text("", 14, INK);
            name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            name.setMaxLines(2);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams nameSize = new LinearLayout.LayoutParams(0, -2, 1);
            nameSize.setMarginStart(dp(7));
            identity.addView(name, nameSize);
            up = control("↑");
            down = control("↓");
            remove = control("×");
        }

        private Button control(String symbol) {
            Button button = new Button(activity);
            button.setText(symbol);
            button.setTextSize(20);
            button.setTextColor(new android.content.res.ColorStateList(
                    new int[][]{{-android.R.attr.state_enabled}, {}}, new int[]{0xff876f61, ACCENT}));
            button.setGravity(Gravity.CENTER);
            button.setMinWidth(0);
            button.setMinimumWidth(0);
            button.setMinHeight(0);
            button.setMinimumHeight(0);
            button.setPadding(0, 0, 0, 0);
            button.setStateListAnimator(null);
            button.setBackground(Glass.button(activity, 14, GLASS_TINT, 55));
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(40), dp(48));
            size.setMarginStart(dp(3));
            addView(button, size);
            return button;
        }
    }

    private LinearLayout dialogPanel() {
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(19), dp(9), dp(19), dp(6));
        return panel;
    }

    private TextView text(String value, int size, int color) {
        TextView label = new TextView(activity);
        label.setText(value);
        label.setTextSize(size);
        label.setTextColor(color);
        return label;
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
