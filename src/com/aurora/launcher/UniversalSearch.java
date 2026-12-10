package com.aurora.launcher;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract.Contacts;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.*;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.regex.*;

final class UniversalSearch extends LinearLayout {
    private final Activity host;
    private final List<AppCatalog.Entry> apps;
    private final AppCatalog.Selection launch;
    private final LinearLayout results;
    private final EditText input;
    private final SharedPreferences prefs;
    private final java.util.concurrent.ExecutorService worker = java.util.concurrent.Executors.newSingleThreadExecutor();
    private int generation;
    private final Runnable lookup = this::lookupContacts;

    static View panel(Activity a, List<AppCatalog.Entry> apps, AppCatalog.Selection launch, Runnable close) {
        return new UniversalSearch(a, apps, launch, close);
    }

    private UniversalSearch(Activity a, List<AppCatalog.Entry> entries, AppCatalog.Selection selection, Runnable close) {
        super(a);
        host=a; apps=entries; launch=selection;
        prefs=a.getSharedPreferences("aurora",0);
        setOrientation(VERTICAL);
        setPadding(dp(16),dp(14),dp(16),dp(8));
        if(prefs.getBoolean("amoledPanels",false))setBackgroundColor(android.graphics.Color.BLACK);
        else setBackground(PanelMaterial.surface(a,28));
        TextView heading=row("Busca");
        AuraTypography.title(heading,32);
        addView(heading,new LayoutParams(-1,-2));
        LinearLayout header=new LinearLayout(a);
        addView(header);
        input=new EditText(a);
        input.setSingleLine(); input.setHint("Apps e atalhos"); input.setTextColor(AuraPalette.INK);
        input.setTextSize(18);input.setPadding(dp(14),0,dp(10),0);input.setBackground(PanelMaterial.field(a,24));
        input.setHintTextColor(AuraPalette.MUTED);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        input.setOnEditorActionListener((v,action,event)->{
            if(action!=android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH)return false;
            String q=AppCatalog.normalize(input.getText().toString().trim());
            if(q.isEmpty()||SpotlightMath.answer(q)!=null)return true;
            AppCatalog.Entry best=null;int rank=Integer.MAX_VALUE;
            for(AppCatalog.Entry app:apps){int m=app.matchRank(q);if(m>=0&&m<rank){rank=m;best=app;}}
            if(best!=null){remember(input.getText().toString());launch.onSelect(best,input);}
            return true;
        });
        header.addView(input,new LayoutParams(0,dp(50),1));
        TextView done=row("Cancelar"); done.setTextColor(AuraPalette.ACCENT); done.setOnClickListener(v->close.run()); header.addView(done);
        ScrollView scroll=new ScrollView(a);
        addView(scroll,new LayoutParams(-1,0,1));
        results=new LinearLayout(a); results.setOrientation(VERTICAL); scroll.addView(results);
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) { refresh(); }
            public void afterTextChanged(Editable s) {}
        });
        refresh();
    }

    private int dp(int n) {return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView row(String label) {
        TextView v=new TextView(host); v.setText(label); v.setTextSize(16); v.setTextColor(-1);
        v.setPadding(dp(12),dp(8),dp(12),dp(8)); v.setGravity(android.view.Gravity.CENTER_VERTICAL);
        v.setMinHeight(dp(48)); return v;
    }
    private TextView add(String title, android.view.View.OnClickListener action) {
        TextView v=row(title); v.setBackground(PanelMaterial.action(host,15));v.setOnClickListener(action);
        LayoutParams params=new LayoutParams(-1,-2);params.topMargin=dp(3);results.addView(v,params);return v;
    }
    private void open(Intent intent) {
        try {host.startActivity(intent);} catch(android.content.ActivityNotFoundException ignored) {
            Toast.makeText(host,"Ação indisponível neste aparelho",Toast.LENGTH_SHORT).show();
        }
    }
    void focusSearch(){
        if(!isAttachedToWindow())return;
        input.requestFocus();
        android.view.inputmethod.InputMethodManager keyboard=host.getSystemService(android.view.inputmethod.InputMethodManager.class);
        if(keyboard!=null)keyboard.showSoftInput(input,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
    }

    void refresh() {
        generation++; removeCallbacks(lookup); results.removeAllViews();
        String raw=input.getText().toString().trim();
        String q=AppCatalog.normalize(raw);
        String answer=SpotlightMath.answer(q);
        if(answer!=null){
            TextView calculator=add("= "+answer+"   · Toque para copiar",v->{
                android.content.ClipboardManager clip=host.getSystemService(android.content.ClipboardManager.class);
                if(clip!=null)clip.setPrimaryClip(android.content.ClipData.newPlainText("Resultado",answer));
            });
            calculator.setBackground(PanelMaterial.surface(host,20));
            calculator.setTextColor(AuraPalette.ACCENT);
        }
        List<AppCatalog.Entry> recent=AppCatalog.recent(host,apps);
        List<AppCatalog.Entry> matches=q.isEmpty()&&!recent.isEmpty()?recent:new java.util.ArrayList<>(apps);
        if(!q.isEmpty())matches.sort(java.util.Comparator.comparingInt(e->{int n=e.matchRank(q);return n<0?Integer.MAX_VALUE:n;}));
        int count=0;
        if(q.isEmpty()){
            TextView label=row("Sugestões");label.setTextColor(AuraPalette.MUTED);label.setTextSize(13);
            results.addView(label);
            LinearLayout suggestions=new LinearLayout(host);
            suggestions.setPadding(dp(8),dp(10),dp(8),dp(10));
            suggestions.setBackground(Glass.surface(host,22,0xff344657,74));
            for(AppCatalog.Entry app:matches){
                if(count++>=4)break;
                LinearLayout tile=new LinearLayout(host);tile.setOrientation(VERTICAL);tile.setGravity(android.view.Gravity.CENTER);
                ImageView icon=new ImageView(host);icon.setImageDrawable(app.newIcon(host));IconShape.apply(icon,IconShape.selected(host));
                tile.addView(icon,new LayoutParams(dp(48),dp(48)));
                TextView name=new TextView(host);name.setText(app.label);name.setTextColor(AuraPalette.INK);name.setTextSize(11);
                name.setGravity(android.view.Gravity.CENTER);name.setSingleLine();name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                tile.addView(name,new LayoutParams(-1,dp(28)));tile.setContentDescription(app.label);
                tile.setOnClickListener(v->launch.onSelect(app,v));
                suggestions.addView(tile,new LayoutParams(0,-2,1));
            }
            results.addView(suggestions,new LayoutParams(-1,-2));
        }else for(AppCatalog.Entry app:matches) if(q.isEmpty() || app.matchRank(q)>=0) {
            TextView tile=add(app.label,v->{remember(raw);launch.onSelect(app,v);});
            android.graphics.drawable.Drawable icon=app.newIcon(host);
            if(icon!=null) {icon.setBounds(0,0,dp(32),dp(32));tile.setCompoundDrawables(icon,null,null,null);tile.setCompoundDrawablePadding(dp(12));}
            if(++count >= (q.isEmpty()?4:18)) break;
        }
        if(!q.isEmpty()){
            for(QuickActions.Action action:QuickActions.actions())if(action.matches(q))
                add("Ação rápida · "+action.label,v->QuickActions.open(host,action,v)).setTextColor(AuraPalette.ACCENT);
            String[] names={"Google","DuckDuckGo","Brave"};
            String[] addresses={"https://www.google.com/search","https://duckduckgo.com/","https://search.brave.com/search"};
            int engine=StyleValues.value(prefs,"webSearchEngine",0,0,2);
            add("Pesquisar na web · "+names[engine],v->{
                remember(raw);
                Uri uri=Uri.parse(addresses[engine]).buildUpon().appendQueryParameter("q",raw).build();
                open(new Intent(Intent.ACTION_VIEW,uri));
            }).setTextColor(AuraPalette.ACCENT);
        }
        if(q.isEmpty())results.addView(QuickActions.card(host),new LayoutParams(-1,-2));
        String previous=prefs.getString("lastSearch","");
        if(q.isEmpty()&&!previous.isEmpty()) add("Busca anterior · "+previous,v->{input.setText(previous);input.setSelection(input.length());});
        String[][] actions={{"Configurações do Android",Settings.ACTION_SETTINGS},{"Wi-Fi",Settings.ACTION_WIFI_SETTINGS},{"Bluetooth",Settings.ACTION_BLUETOOTH_SETTINGS},{"Som",Settings.ACTION_SOUND_SETTINGS}};
        for(String[] item:actions) if(q.isEmpty() || AppCatalog.normalize(item[0]).contains(q))
            add(item[0],v->{remember(raw);open(new Intent(item[1]));});
        if(q.isEmpty() || q.startsWith("nota") || AppCatalog.normalize(prefs.getString("homeQuickNote","")).contains(q))
            results.addView(HomeWidgets.note(host,prefs,60,this::refresh));
        if(!q.isEmpty() && host.checkSelfPermission(Manifest.permission.READ_CONTACTS)==PackageManager.PERMISSION_GRANTED) postDelayed(lookup,140);
        else if(!q.isEmpty()) add("Incluir contatos na busca",v->host.requestPermissions(new String[]{Manifest.permission.READ_CONTACTS},71));
    }
    private void remember(String q) { if(!q.isEmpty())prefs.edit().putString("lastSearch",q).apply(); }
    private void lookupContacts() {
        final int ticket=generation;
        String query=input.getText().toString().trim();
        worker.execute(()->{
            java.util.Map<Long,String> found=new java.util.LinkedHashMap<>();
            Uri filter=Uri.withAppendedPath(Contacts.CONTENT_FILTER_URI,Uri.encode(query));
            try(Cursor c=host.getContentResolver().query(filter,new String[]{Contacts._ID,Contacts.DISPLAY_NAME},null,null,null)) {
                while(c!=null && found.size()<8 && c.moveToNext()) found.put(c.getLong(0),c.getString(1));
            } catch(SecurityException ignored) {return;}
            host.runOnUiThread(()->{if(ticket==generation && isAttachedToWindow()) found.forEach((id,name)->
                add("Contato · "+name,v->{remember(query);open(new Intent(Intent.ACTION_VIEW,android.content.ContentUris.withAppendedId(Contacts.CONTENT_URI,id)));}));});
        });
    }
    @Override protected void onDetachedFromWindow(){super.onDetachedFromWindow();generation++;removeCallbacks(lookup);worker.shutdown();}
}
