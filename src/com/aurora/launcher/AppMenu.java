package com.aurora.launcher;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.DecelerateInterpolator;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

final class AppMenu {
    private static final int INK = AuraPalette.INK;
    private static final int MUTED = AuraPalette.MUTED;
    private static final int ACCENT = AuraPalette.ACCENT;
    private static final int TINT = 0xff344657;
    private static final int REMOVE = 0xffffb8b4;
    private static final String PREFS_KEY = "homeFolders";

    private final Activity activity;
    private final SharedPreferences preferences;
    private List<AppCatalog.Entry> apps = Collections.emptyList();
    private PopupWindow activePopup;
    private FolderMotionDialog activeFolder;
    void closeActiveFolder(){
        if(activeFolder!=null){FolderMotionDialog folder=activeFolder;activeFolder=null;folder.forceDismiss();}
    }

    AppMenu(Activity activity, SharedPreferences preferences) {
        this.activity = activity;
        this.preferences = preferences;
    }

    void show(View anchor, AppCatalog.Entry entry, Runnable open, Runnable edit, Runnable remove,
              Runnable pin, Runnable customize, Runnable changed) {
        if (!anchor.isAttachedToWindow() || activity.isFinishing() || activity.isDestroyed()) return;
        if (activePopup != null) activePopup.dismiss();
        anchor.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);

        MenuFrame frame = new MenuFrame();
        LinearLayout card = column();
        card.setPadding(dp(8), dp(6), dp(8), dp(8));
        card.setBackground(material(28));
        card.setClipToOutline(true);
        frame.addView(card, new FrameLayout.LayoutParams(-1, -1));
        frame.card = card;

        View grip = new View(activity);
        grip.setBackground(rounded(0xff7a8796, 3));
        LinearLayout.LayoutParams gripSize = new LinearLayout.LayoutParams(dp(31), dp(3));
        gripSize.gravity = Gravity.CENTER_HORIZONTAL;
        gripSize.topMargin = dp(3);
        gripSize.bottomMargin = dp(5);
        card.addView(grip, gripSize);

        LinearLayout heading = row();
        heading.setPadding(dp(9), 0, dp(7), 0);
        heading.addView(appIcon(entry), new LinearLayout.LayoutParams(dp(35), dp(35)));
        TextView caption = label(entry.label, 18, INK);
        caption.setSingleLine(true);
        caption.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams titleSize = new LinearLayout.LayoutParams(0, -2, 1);
        titleSize.leftMargin = dp(10);
        heading.addView(caption, titleSize);
        View closer = new Symbol("close", MUTED);
        closer.setBackground(ripple());
        button(closer, "Fechar menu", () -> frame.close(null));
        heading.addView(closer, new LinearLayout.LayoutParams(dp(48), dp(48)));
        card.addView(heading, new LinearLayout.LayoutParams(-1, dp(50)));

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(false);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout actions = column();
        actions.setPadding(0, dp(3), 0, 0);
        scroll.addView(actions);
        card.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        menuItem(actions, frame, "open", "Abrir app", INK, open);
        for(android.content.pm.ShortcutInfo shortcut:NativeShortcuts.list(activity,entry)){
            menuItem(actions,frame,"open",shortcut.getShortLabel().toString(),INK,()->NativeShortcuts.open(activity,shortcut));
        }
        menuItem(actions, frame, "edit", "Editar atalho", INK, edit);
        menuItem(actions, frame, "pin", "Fixar no Dock", INK, pin);
        menuItem(actions, frame, "spark", "Aparência deste ícone", INK, ()->AppArtwork.choose(activity,entry,changed));
        menuItem(actions, frame, "spark", "Personalizar ícones", INK, customize);
        menuItem(actions, frame, "folder", "Adicionar à pasta", INK, () -> chooseFolder(entry, changed));
        menuItem(actions, frame, "info", "Informações do app", INK, () -> appInfo(entry));
        menuItem(actions, frame, "share", "Compartilhar app", INK, () -> share(entry));
        menuItem(actions, frame, "remove", "Remover da tela inicial", REMOVE, remove);

        Rect visible = new Rect();
        anchor.getWindowVisibleDisplayFrame(visible);
        int gap = dp(9);
        int width = Math.min(dp(310), visible.width() - gap * 2);
        int required=dp(78);
        for(int i=0;i<actions.getChildCount();i++){ View v=actions.getChildAt(i);LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)v.getLayoutParams();required+=lp.height+lp.topMargin+lp.bottomMargin; }
        int height=Math.min(required,visible.height()-gap*2);
        if (width < dp(150) || height < dp(120)) return;
        int[] origin = new int[2];
        anchor.getLocationOnScreen(origin);
        int anchorX = origin[0] + anchor.getWidth() / 2;
        int anchorY = origin[1] + anchor.getHeight() / 2;
        int x = clamp(anchorX - width / 2, visible.left + gap, visible.right - width - gap);
        int below = origin[1] + anchor.getHeight() + gap;
        int above = origin[1] - height - gap;
        int y = below + height <= visible.bottom - gap ? below
                : above >= visible.top + gap ? above
                : clamp(anchorY - height / 2, visible.top + gap, visible.bottom - height - gap);

        PopupWindow popup = new PopupWindow(frame, width, height, true);
        frame.popup = popup;
        popup.setAnimationStyle(0);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setOutsideTouchable(true);
        popup.setElevation(dp(16));
        popup.setInputMethodMode(PopupWindow.INPUT_METHOD_NOT_NEEDED);
        View.OnAttachStateChangeListener attachment = new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {}
            @Override public void onViewDetachedFromWindow(View view) { popup.dismiss(); }
        };
        anchor.addOnAttachStateChangeListener(attachment);
        popup.setOnDismissListener(() -> {
            anchor.removeOnAttachStateChangeListener(attachment);
            if (activePopup == popup) activePopup = null;
        });
        try {
            popup.showAtLocation(anchor.getRootView(), Gravity.TOP | Gravity.LEFT, x, y);
        } catch (WindowManager.BadTokenException closed) {
            anchor.removeOnAttachStateChangeListener(attachment);
            return;
        }
        activePopup = popup;
        card.setPivotX(clamp(anchorX - x, 0, width));
        card.setPivotY(clamp(anchorY - y, 0, height));
        if (motion()) {
            card.setAlpha(0f);
            card.setScaleX(.83f);
            card.setScaleY(.72f);
            card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(MotionProfile.duration(activity,250))
                    .setInterpolator(MotionProfile.spring(activity)).start();
        }
    }

    View folders(List<AppCatalog.Entry> all, AppCatalog.Selection launch, Runnable changed,boolean editing,int edge) {
        apps = new ArrayList<>(all);
        List<Folder> folders = load();
        int columns = clamp(preferences.getInt("gridColumns", 4), 3, 5);
        LinearLayout result = column();
        int count=folders.size()+(editing?1:0);
        for (int start = 0; start < count; start += columns) {
            LinearLayout row = row();
            row.setGravity(Gravity.TOP);
            for (int i = start; i < start + columns; i++) {
                View cell;
                if (i < folders.size()) {
                    Folder folder = folders.get(i);
                    cell = folderTile(folder.protectedFolder?"🔒 "+folder.name:folder.name, members(folder), anchor -> { if(editing)editFolder(folder,Collections.emptyList(),changed); else openFolder(folder, launch, changed,anchor); },edge);
                    if(editing){
                        EditMotion.wiggle(cell,!preferences.getBoolean("reduceMotion",false));
                        cell.setOnDragListener((view,event)->{
                            if(!(event.getLocalState() instanceof WorkspaceDrag))return false;
                            if(event.getAction()==android.view.DragEvent.ACTION_DRAG_ENTERED)view.setAlpha(.6f);
                            if(event.getAction()==android.view.DragEvent.ACTION_DRAG_EXITED||event.getAction()==android.view.DragEvent.ACTION_DRAG_ENDED)view.setAlpha(1);
                            if(event.getAction()==android.view.DragEvent.ACTION_DROP){
                                view.setAlpha(1);
                                editFolder(folder,((WorkspaceDrag)event.getLocalState()).entries,changed);
                            }
                            return true;
                        });
                    }
                    cell.setOnLongClickListener(v -> {
                        editFolder(folder, Collections.emptyList(), changed);
                        return true;
                    });
                } else if (editing && i == folders.size()) {
                    cell = folderTile("Nova pasta", null, anchor -> editFolder(null, Collections.emptyList(), changed),edge);
                } else {
                    cell = new View(activity);
                }
                row.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
            }
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, -2);
            size.topMargin = dp(9);
            result.addView(row, size);
        }
        return result;
    }

    View library(List<AppCatalog.Entry> all,AppCatalog.Selection launch,Runnable changed) {
        apps=new ArrayList<>(all);
        ScrollView scroll=new ScrollView(activity);
        LinearLayout grid=column();scroll.addView(grid);
        List<Folder> folders=load();
        for(int start=0;start<=folders.size();start+=2){
            LinearLayout pair=row();grid.addView(pair);
            for(int i=start;i<start+2;i++){
                LinearLayout card=column();
                LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(0,-2,1);
                size.setMargins(dp(3),dp(5),dp(3),dp(5));pair.addView(card,size);
                if(i>folders.size())continue;
                card.setPadding(dp(12),dp(12),dp(12),dp(12));
                card.setBackground(GlassKit.librarySurface(activity,26,GlassKit.TILE));
                if(i==folders.size()){
                    card.addView(new Symbol("plus",ACCENT),new LinearLayout.LayoutParams(dp(44),dp(48)));
                    card.addView(label("Nova pasta",16,INK));
                    button(card,"Criar pasta",()->editFolder(null,Collections.emptyList(),changed));continue;
                }
                Folder folder=folders.get(i);List<AppCatalog.Entry> entries=members(folder);
                LinearLayout preview=row();card.addView(preview,new LinearLayout.LayoutParams(-1,dp(48)));
                for(int n=0;n<Math.min(3,entries.size());n++)preview.addView(appIcon(entries.get(n)),new LinearLayout.LayoutParams(0,dp(36),1));
                TextView name=label(folder.name+(folder.protectedFolder?" · protegido":""),17,INK);name.setSingleLine(true);name.setEllipsize(TextUtils.TruncateAt.END);
                card.addView(name);card.addView(label(entries.size()==1?"1 app":entries.size()+" apps",12,MUTED));
                button(card,folder.name,()->openFolder(folder,launch,changed,card));
                card.setOnLongClickListener(v->{editFolder(folder,Collections.emptyList(),changed);return true;});
            }
        }
        return scroll;
    }

    void group(AppCatalog.Entry first, AppCatalog.Entry second, Runnable changed) {
        List<AppCatalog.Entry> initial = new ArrayList<>();
        initial.add(first);
        if (!first.component.equals(second.component)) initial.add(second);
        editFolder(null, initial, changed);
    }

    private void menuItem(LinearLayout items, MenuFrame frame, String icon, String title, int color,
                          Runnable action) {
        if (action == null) return;
        if(items.getChildCount()==2||items.getChildCount()==6||color==REMOVE){
            View divider=new View(activity);
            divider.setBackgroundColor(0x25ffffff);
            LinearLayout.LayoutParams line=new LinearLayout.LayoutParams(-1,dp(1));line.setMargins(dp(12),dp(3),dp(12),dp(3));items.addView(divider,line);
        }
        LinearLayout item = row();
        item.setPadding(dp(10), 0, dp(6), 0);
        item.setBackground(PanelMaterial.action(activity,14));
        item.addView(new Symbol(icon, color == REMOVE ? REMOVE : ACCENT),
                new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView text = label(title, 14, color);
        text.setSingleLine(true);text.setEllipsize(TextUtils.TruncateAt.END);
        text.setPadding(dp(12), 0, 0, 0);
        item.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        button(item, title, () -> frame.close(action));
        Press.apply(item);
        LinearLayout.LayoutParams itemSize=new LinearLayout.LayoutParams(-1,dp(50));itemSize.topMargin=dp(2);items.addView(item,itemSize);
    }

    private void appInfo(AppCatalog.Entry entry) {
        start(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.fromParts("package", entry.component.getPackageName(), null)));
    }

    private void share(AppCatalog.Entry entry) {
        Uri listing = Uri.parse("https://play.google.com/store/apps/details").buildUpon()
                .appendQueryParameter("id", entry.component.getPackageName()).build();
        Intent share = new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, entry.label)
                .putExtra(Intent.EXTRA_TEXT, entry.label + "\n" + listing);
        start(Intent.createChooser(share, "Compartilhar app"));
    }

    private void start(Intent intent) {
        try {
            activity.startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            Toast.makeText(activity, "Esta ação está indisponível no aparelho.", Toast.LENGTH_SHORT).show();
        }
    }

    private void chooseFolder(AppCatalog.Entry entry, Runnable changed) {
        List<Folder> folders = load();
        if (folders.isEmpty()) {
            editFolder(null, Collections.singletonList(entry), changed);
            return;
        }
        String[] names = new String[folders.size() + 1];
        for (int index = 0; index < folders.size(); index++) names[index] = folders.get(index).name;
        names[folders.size()] = "Nova pasta";
        new AlertDialog.Builder(activity).setTitle("Adicionar à pasta").setItems(names, (dialog, index) -> {
            if (index == folders.size()) {
                editFolder(null, Collections.singletonList(entry), changed);
                return;
            }
            Folder folder = folders.get(index);
            if(folder.protectedFolder)editFolder(folder,Collections.singletonList(entry),changed);
            else if (folder.members.add(key(entry))) save(folders, changed);
        }).setNegativeButton("Cancelar", null).show();
    }

    void createFolder(List<AppCatalog.Entry> initial,Runnable changed){
        if(!initial.isEmpty())editFolder(null,initial,changed);
    }

    private void editFolder(Folder folder,List<AppCatalog.Entry> initial,Runnable changed){
        Runnable edit=()->editFolderForm(folder,initial,changed);
        if(folder!=null&&folder.protectedFolder&&activity instanceof MainActivity)
            ((MainActivity)activity).authenticateFolder(edit);
        else edit.run();
    }

    private void editFolderForm(Folder folder, List<AppCatalog.Entry> initial, Runnable changed) {
        List<AppCatalog.Entry> available = new ArrayList<>(apps);
        for (AppCatalog.Entry app : initial) {
            if (available.stream().noneMatch(entry -> entry.component.equals(app.component))) available.add(app);
        }
        Set<String> selected = folder == null ? new LinkedHashSet<>() : new LinkedHashSet<>(folder.members);
        for (AppCatalog.Entry entry : initial) selected.add(key(entry));

        LinearLayout form = column();
        form.setPadding(dp(20), dp(8), dp(20), 0);
        EditText name = new EditText(activity);
        name.setSingleLine(true);
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        name.setFilters(new InputFilter[] {new InputFilter.LengthFilter(30)});
        name.setHint("Nome da pasta");
        name.setTextColor(INK);
        name.setPadding(dp(14),dp(10),dp(14),dp(10));
        name.setBackground(Glass.surface(activity,18,TINT,65));
        if (folder != null) name.setText(folder.name);
        form.addView(name, new LinearLayout.LayoutParams(-1, -2));

        ListView choices = new ListView(activity);
        choices.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);
        choices.setDividerHeight(0);
        List<String> labels = new ArrayList<>();
        for (AppCatalog.Entry entry : available) labels.add(entry.label);
        choices.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_list_item_multiple_choice, labels));
        for (int index = 0; index < available.size(); index++) {
            choices.setItemChecked(index, selected.contains(key(available.get(index))));
        }
        int listHeight = Math.min(Math.min(available.size(), 5) * 48,
                Math.max(70, activity.getResources().getConfiguration().screenHeightDp / 3));
        form.addView(choices, new LinearLayout.LayoutParams(-1, dp(listHeight)));
        android.widget.Switch protect=new android.widget.Switch(activity);
        protect.setText("Pedir autenticação para abrir a pasta");
        protect.setTextColor(INK);
        protect.setChecked(folder!=null&&folder.protectedFolder);
        boolean availableProtection=activity instanceof MainActivity&&((MainActivity)activity).folderProtectionAvailable();
        protect.setEnabled(availableProtection);
        protect.setMinHeight(dp(48));form.addView(protect);
        TextView warning=label(availableProtection?"Proteção apenas desta pasta no AURA; apps continuam na biblioteca."
                :"Configure a proteção do AURA em Segurança e desbloqueio para ativar.",12,MUTED);
        form.addView(warning);

        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle(folder == null ? "Nova pasta" : "Editar pasta")
                .setView(form).setPositiveButton("Concluir", null).setNegativeButton("Cancelar", null);
        if (folder != null) builder.setNeutralButton("Excluir", (dialog, which) -> deleteFolder(folder, changed));
        AlertDialog dialog = builder.create();
        EditMotion.styleDialog(activity,dialog);
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String title = name.getText().toString().trim();
            if (title.isEmpty()) {
                name.setError("Informe o nome da pasta");
                return;
            }
            for (int index = 0; index < available.size(); index++) {
                String component = key(available.get(index));
                if (choices.isItemChecked(index)) selected.add(component);
                else selected.remove(component);
            }
            List<Folder> folders = load();
            String id = folder == null ? UUID.randomUUID().toString() : folder.id;
            int position = folders.size();
            for (int index = 0; index < folders.size(); index++) {
                if (folders.get(index).id.equals(id)) {
                    position = index;
                    folders.remove(index);
                    break;
                }
            }
            folders.add(position, new Folder(id, title, selected,protect.isChecked()));
            if (save(folders, changed)) dialog.dismiss();
        }));
        Window window = dialog.getWindow();
        if (window != null) window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.show();
    }

    private void deleteFolder(Folder folder, Runnable changed) {
        new AlertDialog.Builder(activity).setTitle("Excluir pasta?")
                .setMessage("Os aplicativos de “" + folder.name + "” continuam instalados.")
                .setNegativeButton("Cancelar", null).setPositiveButton("Excluir", (dialog, which) -> {
                    List<Folder> folders = load();
                    folders.removeIf(item -> item.id.equals(folder.id));
                    save(folders, changed);
                }).show();
    }

    private void openFolder(Folder folder,AppCatalog.Selection launch,Runnable changed,View anchor){
        Runnable open=()->openFolderPanel(folder,launch,changed,anchor);
        if(folder.protectedFolder&&activity instanceof MainActivity)((MainActivity)activity).authenticateFolder(open);
        else open.run();
    }

    private void openFolderPanel(Folder folder, AppCatalog.Selection launch, Runnable changed,View anchor) {
        LinearLayout panel=column();
        panel.setPadding(dp(16),dp(12),dp(16),dp(12));
        panel.setBackground(GlassKit.librarySurface(activity,34,GlassKit.MENU));
        FolderMotionDialog dialog=new FolderMotionDialog(activity,anchor,panel);
        LinearLayout heading=row();
        TextView title=label(folder.name,22,INK);
        title.setGravity(Gravity.CENTER);title.setSingleLine(true);title.setEllipsize(TextUtils.TruncateAt.END);
        heading.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        View close=new Symbol("close",MUTED);
        close.setBackground(ripple());
        button(close,"Fechar pasta",dialog::dismiss);
        heading.addView(close,new LinearLayout.LayoutParams(dp(44),dp(44)));
        panel.addView(heading);
        ScrollView scroll=new ScrollView(activity);scroll.setVerticalScrollBarEnabled(false);
        LinearLayout grid=column();scroll.addView(grid);
        List<AppCatalog.Entry> entries=members(folder);
        int availableWidth=Math.min(380,activity.getResources().getConfiguration().screenWidthDp-32)-32;
        int preferred=StyleValues.value(preferences,"homeIconScale",93,60,100)*60/100;
        int columns=Math.max(2,Math.min(3,availableWidth/Math.max(1,preferred+12)));
        int edge=Math.max(26,Math.min(preferred,availableWidth/columns-10));
        int rowHeight=edge+38;
        for(int start=0;start<entries.size();start+=columns){
            LinearLayout row=row();
            for(int index=start;index<start+columns;index++){
                View cell=index<entries.size()?folderApp(entries.get(index),dialog,launch,anchor,edge):new View(activity);
                row.addView(cell,new LinearLayout.LayoutParams(0,-2,1));
            }
            grid.addView(row);
        }
        if(entries.isEmpty()){
            TextView empty=label("Adicione apps para usar esta pasta.",14,MUTED);
            empty.setPadding(0,dp(8),0,dp(14));grid.addView(empty);
        }
        int rows=(entries.size()+columns-1)/columns;
        int available=Math.max(70,activity.getResources().getConfiguration().screenHeightDp-148);
        panel.addView(scroll,new LinearLayout.LayoutParams(-1,dp(rows==0?56:Math.min(rows*rowHeight,Math.min(380,available)))));
        TextView edit=label("Editar pasta",15,ACCENT);edit.setGravity(Gravity.CENTER);edit.setBackground(ripple());
        button(edit,"Editar pasta",()->dialog.closeThen(()->editFolder(folder,Collections.emptyList(),changed)));
        panel.addView(edit,new LinearLayout.LayoutParams(-1,dp(48)));
        closeActiveFolder();
        activeFolder=dialog;
        dialog.setOnDismissListener(v->{if(activeFolder==dialog)activeFolder=null;});
        dialog.showMotion();
    }

    private View folderApp(AppCatalog.Entry entry,FolderMotionDialog folder,AppCatalog.Selection launch,View anchor,int edge) {
        LinearLayout cell=column();cell.setPadding(dp(3),dp(7),dp(3),dp(5));cell.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView icon=appIcon(entry);cell.addView(icon,new LinearLayout.LayoutParams(dp(edge),dp(edge)));
        TextView name=label(entry.label,11,INK);name.setGravity(Gravity.CENTER);name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);cell.addView(name,new LinearLayout.LayoutParams(-1,-2));
        button(cell,entry.label,()->folder.closeThen(()->launch.onSelect(entry,anchor!=null?anchor:icon)));
        return cell;
    }

    private View folderTile(String title, List<AppCatalog.Entry> entries, java.util.function.Consumer<View> onClick,int edge) {
        LinearLayout cell = column();
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(dp(3), dp(2), dp(3), dp(1));
        int strength = preferences.getInt("glass", 35);
        edge=Math.max(30,Math.min(73,edge));
        FrameLayout tile = new FrameLayout(activity);
        tile.setBackground(Glass.button(activity, 17, TINT, strength));
        cell.addView(tile, new LinearLayout.LayoutParams(dp(edge), dp(edge)));
        if (entries == null || entries.isEmpty()) {
            tile.addView(new Symbol(entries == null ? "plus" : "folder", ACCENT),
                    new FrameLayout.LayoutParams(-1, -1));
        } else {
            int iconEdge = Math.max(6,(edge-14)/3);
            int inset = (edge - iconEdge * 3 - 4) / 2;
            for (int index = 0; index < Math.min(9, entries.size()); index++) {
                ImageView image = appIcon(entries.get(index));
                FrameLayout.LayoutParams slot = new FrameLayout.LayoutParams(dp(iconEdge), dp(iconEdge));
                slot.leftMargin = dp(inset + index % 3 * (iconEdge + 2));
                slot.topMargin = dp(inset + index / 3 * (iconEdge + 2));
                tile.addView(image, slot);
            }
        }
        if (preferences.getBoolean("showLabels", true) || entries == null) {
            TextView label = label(title, 11, INK);
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setGravity(Gravity.CENTER);
            label.setShadowLayer(dp(3), 0, dp(1), 0xff332129);
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, -2);
            size.topMargin = dp(4);
            cell.addView(label, size);
        }
        button(cell, title, ()->onClick.accept(tile));
        return cell;
    }

    private List<AppCatalog.Entry> members(Folder folder) {
        List<AppCatalog.Entry> result = new ArrayList<>();
        for (String component : folder.members) {
            for (AppCatalog.Entry entry : apps) {
                if (component.equals(key(entry))) {
                    result.add(entry);
                    break;
                }
            }
        }
        return result;
    }

    private List<Folder> load() {
        List<Folder> folders = new ArrayList<>();
        try {
            JSONArray stored = new JSONArray(preferences.getString(PREFS_KEY, "[]"));
            for (int index = 0; index < stored.length(); index++) {
                JSONObject item = stored.optJSONObject(index);
                if (item == null) continue;
                String id = item.optString("id");
                String name = item.optString("name");
                JSONArray keys = item.optJSONArray("apps");
                if (id.isEmpty() || name.isEmpty() || keys == null) continue;
                Set<String> members = new LinkedHashSet<>();
                for (int app = 0; app < keys.length(); app++) {
                    String key = keys.optString(app);
                    if (!key.isEmpty()) members.add(key);
                }
                folders.add(new Folder(id, name, members,item.optBoolean("protected",false)));
            }
        } catch (JSONException invalid) {
            return new ArrayList<>();
        }
        return folders;
    }

    private boolean save(List<Folder> folders, Runnable changed) {
        JSONArray stored = new JSONArray();
        try {
            for (Folder folder : folders) {
                stored.put(new JSONObject().put("id", folder.id).put("name", folder.name)
                        .put("apps", new JSONArray(folder.members)).put("protected",folder.protectedFolder));
            }
        } catch (JSONException invalid) {
            Toast.makeText(activity, "Não foi possível salvar a pasta.", Toast.LENGTH_SHORT).show();
            return false;
        }
        preferences.edit().putString(PREFS_KEY, stored.toString()).apply();
        if (changed != null) changed.run();
        return true;
    }

    private static String key(AppCatalog.Entry entry) {
        return entry.component.flattenToString();
    }

    private ImageView appIcon(AppCatalog.Entry entry) {
        ImageView icon = new ImageView(activity);
        icon.setImageDrawable(entry.newIcon(activity));
        IconShape.apply(icon,preferences.getInt("iconShape",0));
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return icon;
    }

    private void button(View view, String description, Runnable callback) {
        view.setContentDescription(description);
        view.setFocusable(true);
        view.setOnClickListener(clicked -> callback.run());
        view.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Button");
            }
        });
    }

    private boolean motion() {
        return !preferences.getBoolean("reduceMotion", false) && ValueAnimator.areAnimatorsEnabled();
    }

    private TextView label(String content, float size, int color) {
        TextView label = new TextView(activity);
        label.setText(content);
        label.setTextSize(size);
        label.setTextColor(color);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return label;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout row() {
        LinearLayout layout = new LinearLayout(activity);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        layout.setBaselineAligned(false);
        return layout;
    }

    private Drawable material(int radius) {
        return PanelMaterial.surface(activity,radius);
    }

    private Drawable ripple() {
        return new RippleDrawable(ColorStateList.valueOf(0x24ffffff), null, rounded(Color.WHITE, 14));
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private int dp(float value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static final class Folder {
        final String id;
        final String name;
        final Set<String> members;
        final boolean protectedFolder;

        Folder(String id, String name, Set<String> members,boolean protectedFolder) {
            this.id = id;
            this.name = name;
            this.members = members;
            this.protectedFolder=protectedFolder;
        }
    }

    private final class MenuFrame extends FrameLayout {
        LinearLayout card;
        PopupWindow popup;
        private float downX;
        private float downY;
        private android.view.VelocityTracker velocity;
        private boolean dragging;
        private boolean closing;

        MenuFrame() {
            super(activity);
        }

        void close(Runnable next) {
            if (closing) return;
            closing = true;
            Runnable finish = () -> {
                popup.dismiss();
                if (next != null && !activity.isFinishing() && !activity.isDestroyed()) next.run();
            };
            if (!motion()) {
                finish.run();
                return;
            }
            card.animate().cancel();ViewSpring.cancel(card);
            card.animate().alpha(0f).scaleX(.88f).scaleY(.81f).setDuration(MotionProfile.duration(activity,145))
                    .setInterpolator(new DecelerateInterpolator()).withEndAction(finish).start();
        }

        @Override public boolean onInterceptTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                if (velocity != null) velocity.recycle();
                velocity = android.view.VelocityTracker.obtain();
                downX = event.getX();
                downY = event.getY();
                dragging = false;
            }
            if (velocity != null) velocity.addMovement(event);
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                // início do gesto: nada além do rastreio de velocidade
            } else if (event.getActionMasked() == MotionEvent.ACTION_MOVE && downY < dp(67)) {
                float distanceY = Math.abs(event.getY() - downY);
                if (distanceY > dp(10) && distanceY > Math.abs(event.getX() - downX)) {
                    dragging = true;
                    card.animate().cancel();ViewSpring.cancel(card);

                    return true;
                }
            }
            return false;
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) return true;
            if (velocity != null) velocity.addMovement(event);
            float delta = event.getY() - downY;
            if (event.getActionMasked() == MotionEvent.ACTION_MOVE && downY < dp(67)) {
                dragging = dragging || Math.abs(delta) > dp(10);
                if (dragging && motion()) {
                    card.setTranslationY(delta * .72f);
                    card.setAlpha(Math.max(.33f, 1f - Math.abs(delta) / dp(170f)));
                }
            }
            if (event.getActionMasked() == MotionEvent.ACTION_UP  && dragging && Math.abs(delta) > dp(56)) {
                close(null);
            } else if (event.getActionMasked() == MotionEvent.ACTION_UP
                    || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                if (dragging && motion()) {
                    float releaseY = 0f;
                    if (velocity != null && event.getActionMasked() == MotionEvent.ACTION_UP) {
                        velocity.computeCurrentVelocity(1000);
                        releaseY = velocity.getYVelocity() * .72f;
                    }
                    card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(MotionProfile.duration(activity,175)).setInterpolator(MotionProfile.spring(activity)).start();
                    ViewSpring.translationY(card, 0f, releaseY);
                }
                dragging = false;
            }
            return true;
        }
    }

    private final class Symbol extends View {
        private final String glyph;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path line = new Path();

        Symbol(String glyph, int color) {
            super(activity);
            this.glyph = glyph;
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.6f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float extent = Math.min(dp(23), Math.min(getWidth(), getHeight()));
            int save = canvas.save();
            canvas.translate((getWidth() - extent) / 2f, (getHeight() - extent) / 2f);
            canvas.scale(extent / 24f, extent / 24f);
            line.rewind();
            switch (glyph) {
                case "open":
                    canvas.drawRoundRect(3, 5, 17, 21, 2, 2, paint);
                    path(12, 13, 21, 4, 16, 4);
                    path(21, 4, 21, 9);
                    break;
                case "edit":
                    path(4, 20, 9, 19, 21, 7, 17, 3, 5, 15, 4, 20);
                    path(15, 5, 19, 9);
                    break;
                case "pin":
                    path(7, 4, 17, 4, 15, 9, 18, 13, 6, 13, 9, 9, 7, 4);
                    canvas.drawLine(12, 13, 12, 21, paint);
                    break;
                case "spark":
                    path(12, 3, 14.5f, 9.5f, 21, 12, 14.5f, 14.5f, 12, 21, 9.5f, 14.5f,
                            3, 12, 9.5f, 9.5f, 12, 3);
                    break;
                case "folder":
                    path(3, 6, 9, 6, 11, 8, 21, 8, 21, 19, 3, 19, 3, 6);
                    break;
                case "info":
                    canvas.drawCircle(12, 12, 8.5f, paint);
                    canvas.drawLine(12, 11, 12, 16, paint);
                    canvas.drawCircle(12, 8, .32f, paint);
                    break;
                case "share":
                    canvas.drawRoundRect(5, 9, 19, 21, 2, 2, paint);
                    path(12, 15, 12, 3, 8, 7);
                    path(12, 3, 16, 7);
                    break;
                case "remove":
                    canvas.drawCircle(12, 12, 8.5f, paint);
                    canvas.drawLine(8.5f, 12, 15.5f, 12, paint);
                    break;
                case "plus":
                    canvas.drawLine(6, 12, 18, 12, paint);
                    canvas.drawLine(12, 6, 12, 18, paint);
                    break;
                default:
                    canvas.drawLine(8, 8, 16, 16, paint);
                    canvas.drawLine(16, 8, 8, 16, paint);
                    break;
            }
            canvas.drawPath(line, paint);
            canvas.restoreToCount(save);
        }

        private void path(float... points) {
            line.moveTo(points[0], points[1]);
            for (int index = 2; index < points.length; index += 2) {
                line.lineTo(points[index], points[index + 1]);
            }
        }
    }
}
