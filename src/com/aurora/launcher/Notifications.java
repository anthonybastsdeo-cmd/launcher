package com.aurora.launcher;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.ActivityOptions;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Reads active system notifications only while a panel is visible. */
public final class Notifications extends NotificationListenerService {
    private static Notifications live;
    private static final Set<CountView> counts=Collections.newSetFromMap(new WeakHashMap<>());
    private static final android.os.Handler main=new android.os.Handler(android.os.Looper.getMainLooper());
    private static final Runnable refreshCounts=Notifications::updateCounts;
    private static final Set<Panel> panels = Collections.newSetFromMap(new WeakHashMap<>());
    private static final int INK = AuraPalette.INK, COPPER = AuraPalette.ACCENT, MUTED = AuraPalette.MUTED, TINT = 0xff344657;

    @Override public void onListenerConnected() {
        live = this;
        refreshPanels();
    }

    @Override public void onNotificationPosted(StatusBarNotification item) { refreshPanels(); }
    @Override public void onNotificationRemoved(StatusBarNotification item) { refreshPanels(); }

    @Override public void onListenerDisconnected() { disconnect(); }
    @Override public void onDestroy() {
        disconnect();
        super.onDestroy();
    }
    private void disconnect() {
        if (live == this) {
            live = null;
            refreshPanels();
        }
    }

    private static final Set<LockCards> lockCards = Collections.newSetFromMap(new WeakHashMap<>());

    private static void refreshPanels() {
        main.post(() -> { for (LockCards cards : new ArrayList<>(lockCards)) cards.refresh(); });
        for (Panel panel : new ArrayList<>(panels)) panel.updateSoon();
        scheduleCounts();
    }

    private static void scheduleCounts(){
        main.removeCallbacks(refreshCounts);main.postDelayed(refreshCounts,80);
    }

    private static void updateCounts(){
        if(counts.isEmpty())return;
        Map<String,Integer> values=new LinkedHashMap<>();
        if(live!=null){
            try{
                StatusBarNotification[] items=live.getActiveNotifications();
                if(items!=null)for(StatusBarNotification item:items){
                    if(item==null||item.getNotification()==null||
                            item.getNotification().visibility==Notification.VISIBILITY_SECRET||
                            (item.getNotification().flags&Notification.FLAG_GROUP_SUMMARY)!=0)continue;
                    String pkg=item.getPackageName();
                    if(values.size()<1024||values.containsKey(pkg))values.put(pkg,Math.min(999,values.getOrDefault(pkg,0)+1));
                }
            }catch(SecurityException|IllegalStateException unavailable){values.clear();}
        }
        int total=0;for(int count:values.values())total+=count;
        for(CountView view:new ArrayList<>(counts))view.update(view.pkg==null?total:values.getOrDefault(view.pkg,0));
    }

    /** Até dois cartões de vidro com as notificações mais recentes, para a tela de bloqueio. */
    static View lockCards(MainActivity activity, android.widget.ImageView wallpaper, Runnable open) {
        return new LockCards(activity, wallpaper, open);
    }

    private static final class LockCards extends LinearLayout {
        private final MainActivity activity;
        private final android.widget.ImageView wallpaper;
        private final Runnable open;

        LockCards(MainActivity host, android.widget.ImageView backdrop, Runnable open) {
            super(host);
            activity = host; wallpaper = backdrop; this.open = open;
            setOrientation(VERTICAL);
            setVisibility(GONE);
        }

        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); lockCards.add(this); refresh(); }
        @Override protected void onDetachedFromWindow() { lockCards.remove(this); super.onDetachedFromWindow(); }

        private int dp(int units) { return Math.round(units * getResources().getDisplayMetrics().density); }

        void refresh() {
            removeAllViews();
            boolean allowed = activity.getSharedPreferences("aurora", 0).getBoolean("notificationBadges", true);
            if (!allowed || live == null) { setVisibility(GONE); return; }
            boolean readable = activity.jarvisCanAct();
            ArrayList<StatusBarNotification> items = new ArrayList<>();
            try {
                StatusBarNotification[] all = live.getActiveNotifications();
                if (all != null) for (StatusBarNotification n : all) {
                    if (n == null || n.getNotification() == null) continue;
                    Notification note = n.getNotification();
                    if (note.visibility == Notification.VISIBILITY_SECRET) continue;
                    if ((note.flags & (Notification.FLAG_GROUP_SUMMARY | Notification.FLAG_ONGOING_EVENT)) != 0) continue;
                    if (n.getPackageName().equals(activity.getPackageName())) continue;
                    items.add(n);
                }
            } catch (SecurityException | IllegalStateException unavailable) { items.clear(); }
            items.sort(Comparator.comparingLong(StatusBarNotification::getPostTime).reversed());
            int shown = Math.min(2, items.size());
            for (int i = 0; i < shown; i++) addView(card(items.get(i), readable, i), cardParams(i));
            setVisibility(shown == 0 ? GONE : VISIBLE);
        }

        private LinearLayout.LayoutParams cardParams(int index) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(index == 0 ? 68 : 56));
            if (index > 0) { p.topMargin = dp(-14); p.leftMargin = p.rightMargin = dp(14); }
            return p;
        }

        private View card(StatusBarNotification n, boolean readable, int index) {
            LinearLayout card = new LinearLayout(activity);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(14), dp(index == 0 ? 8 : 20), dp(16), dp(6));
            LiquidSurface.attach(card, wallpaper, 28, GlassKit.tone(GlassKit.LOCK), GlassKit.strength(GlassKit.LOCK), index == 0, GlassKit.LOCK);
            GlassKit.lift(card, GlassKit.LOCK);
            if (index == 0) card.setOnClickListener(v -> open.run());
            card.setAlpha(index == 0 ? 1f : .86f);
            String label = n.getPackageName();
            android.graphics.drawable.Drawable icon = null;
            try {
                android.content.pm.PackageManager pm = activity.getPackageManager();
                label = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(n.getPackageName(), 0)));
                icon = pm.getApplicationIcon(n.getPackageName());
            } catch (android.content.pm.PackageManager.NameNotFoundException missing) { }
            android.widget.ImageView image = new android.widget.ImageView(activity);
            if (icon != null) image.setImageDrawable(icon);
            card.addView(image, new LinearLayout.LayoutParams(dp(40), dp(40)));
            LinearLayout words = new LinearLayout(activity);
            words.setOrientation(VERTICAL);
            LinearLayout.LayoutParams wordSize = new LinearLayout.LayoutParams(0, -2, 1);
            wordSize.setMarginStart(dp(12));
            card.addView(words, wordSize);
            String title = label, body = "Notificação";
            if (readable) {
                Bundle extras = n.getNotification().extras;
                CharSequence t = extras == null ? null : extras.getCharSequence(Notification.EXTRA_TITLE);
                CharSequence b = extras == null ? null : extras.getCharSequence(Notification.EXTRA_TEXT);
                if (t != null && t.length() > 0) title = label + " · " + t;
                if (b != null && b.length() > 0) body = b.toString();
            }
            TextView first = new TextView(activity);
            first.setText(title); first.setTextColor(0xffffffff); first.setTextSize(15);
            first.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            first.setSingleLine(true); first.setEllipsize(android.text.TextUtils.TruncateAt.END);
            words.addView(first);
            TextView second = new TextView(activity);
            second.setText(body); second.setTextColor(0xd9ffffff); second.setTextSize(14);
            second.setSingleLine(true); second.setEllipsize(android.text.TextUtils.TruncateAt.END);
            if (index == 0) words.addView(second);
            TextView when = new TextView(activity);
            long ago = System.currentTimeMillis() - n.getPostTime();
            when.setText(ago < 60000 ? "agora" : android.text.format.DateUtils.getRelativeTimeSpanString(n.getPostTime(), System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS, android.text.format.DateUtils.FORMAT_ABBREV_RELATIVE));
            when.setTextColor(0xbfffffff); when.setTextSize(12);
            LinearLayout.LayoutParams whenSize = new LinearLayout.LayoutParams(-2, -2);
            whenSize.setMarginStart(dp(8)); whenSize.gravity = Gravity.TOP;
            card.addView(when, whenSize);
            card.setContentDescription(title + ", " + body);
            return card;
        }
    }

    static View badge(Activity activity,String pkg){return new CountView(activity,pkg,null);}
    static View homeIndicator(Activity activity,Runnable open){return new CountView(activity,null,open);}

    private static final class CountView extends TextView {
        private final Activity activity;
        private final String pkg;
        CountView(Activity host,String pkg,Runnable open){
            super(host);activity=host;this.pkg=pkg;
            setGravity(Gravity.CENTER);
            setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            setTextColor(0xffffffff);
            setTextSize(pkg==null?12:10);
            setPadding(dp(pkg==null?10:4),0,dp(pkg==null?10:4),0);
            setMinWidth(dp(pkg==null?126:18));setMinHeight(dp(pkg==null?36:18));
            setBackground(pkg==null?Glass.button(host,22,TINT,60):AuraPalette.solid(host,0xffe94b58,12));
            if(open!=null){setOnClickListener(v->open.run());setFocusable(true);Press.apply(this);}
            else setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            setVisibility(GONE);
        }
        @Override protected void onAttachedToWindow(){super.onAttachedToWindow();counts.add(this);scheduleCounts();}
        @Override protected void onDetachedFromWindow(){counts.remove(this);super.onDetachedFromWindow();}
        @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused)scheduleCounts();}
        void update(int n){
            KeyguardManager guard=activity.getSystemService(KeyguardManager.class);
            boolean allowed=activity.getSharedPreferences("aurora",0).getBoolean("notificationBadges",true)
                    &&(guard==null||!guard.isDeviceLocked())&&
                    (!(activity instanceof MainActivity)||((MainActivity)activity).jarvisCanAct());
            setVisibility(n>0&&allowed?VISIBLE:GONE);
            if(n>0&&allowed){
                String amount=n>99?"99+":String.valueOf(n);
                setText(pkg==null?amount+(n==1?" notificação":" notificações"):amount);
                setContentDescription(n+(n==1?" notificação":" notificações"));
            }
        }
        private int dp(int units){return Math.round(units*getResources().getDisplayMetrics().density);}
    }

    static View panel(Activity activity, Runnable close) { return new Panel(activity, close); }

    private static final class Panel extends LinearLayout {
        private final Activity host;
        private final Runnable close;
        private boolean queued;
        private TextView headerClock,headerDate;
        private final Runnable minuteTick=new Runnable(){
            @Override public void run(){
                updateClock();
                postDelayed(this,60000-System.currentTimeMillis()%60000);
            }
        };
        private final Runnable redraw = () -> {
            queued = false;
            render();
        };
        private boolean expanded;
        private boolean animateGroup;
        private String expandedPackage;
        private final Map<String, PendingRemoval> removals = new LinkedHashMap<>();
        private ScrollView groupViewport;
        private boolean trackingSwipe;
        private final Map<String, String> labels = new LinkedHashMap<>();

        Panel(Activity activity, Runnable close) {
            super(activity);
            host = activity;
            this.close = close;
            expanded=close!=null;
            setOrientation(VERTICAL);
            setClipChildren(false);
        }
        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            panels.add(this);
            render();
            if(close!=null){removeCallbacks(minuteTick);post(minuteTick);}
        }
        @Override protected void onDetachedFromWindow() {
            panels.remove(this);
            removeCallbacks(minuteTick);
            for (PendingRemoval removal : removals.values()) removeCallbacks(removal);
            removals.clear();
            removeCallbacks(redraw);
            queued = false;
            super.onDetachedFromWindow();
        }
        @Override public void onWindowFocusChanged(boolean focus) {
            super.onWindowFocusChanged(focus);
            if (focus && isAttachedToWindow()) updateSoon();
        }
        void updateSoon() {
            if (!hasWindowFocus() || queued || trackingSwipe) return;
            queued = true;
            postDelayed(redraw, 100);
        }

        private void render() {
            if (trackingSwipe) return;
            int scrollY = groupViewport == null ? 0 : groupViewport.getScrollY();
            groupViewport = null;
            removeAllViews();
            boolean granted = granted();
            List<StatusBarNotification> entries = granted ? active() : Collections.emptyList();
            if(close!=null){
                setPadding(dp(14),dp(10),dp(14),dp(12));
                headerDate=text("",16,INK,true);headerDate.setGravity(Gravity.CENTER);
                addView(headerDate,new LinearLayout.LayoutParams(-1,dp(28)));
                headerClock=text("",64,INK,true);headerClock.setGravity(Gravity.CENTER);headerClock.setIncludeFontPadding(false);
                addView(headerClock,new LinearLayout.LayoutParams(-1,dp(82)));
                updateClock();
            }
            LinearLayout surface = column();
            surface.setPadding(dp(13), dp(7), dp(10), dp(10));
            surface.setBackground(PanelMaterial.surface(host,24));
            FrameLayout stack = new FrameLayout(host);
            int layers = expanded ? 0 : Math.min(2, Math.max(0, entries.size() - 1));
            for (int layer = layers; layer > 0; layer--) {
                View edge = new View(host);
                edge.setBackground(Glass.surface(host, 22, TINT, 54));
                FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, dp(38), Gravity.BOTTOM);
                p.setMargins(dp(layer * 7), 0, dp(layer * 7), dp(4 * (layers - layer)));
                stack.addView(edge, p);
            }
            FrameLayout.LayoutParams content = new FrameLayout.LayoutParams(-1, -2);
            content.bottomMargin = dp(layers * 4);
            stack.addView(surface, content);
            LinearLayout.LayoutParams surfaceSize=new LinearLayout.LayoutParams(-1,-2);
            surfaceSize.topMargin=dp(close==null?0:12);
            addView(stack,surfaceSize);

            LinearLayout heading = row();
            surface.addView(heading);
            TextView title = text(entries.isEmpty() ? "Notificações" : "Notificações · " + entries.size(), 16, INK, true);
            heading.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
            if (close != null) heading.addView(button("Fechar", close));
            if (!granted) {
                surface.addView(text("Conecte as notificações do Android ao Aurora.", 13, MUTED, false));
                surface.addView(button("Permitir acesso", this::requestAccess));
                return;
            }
            if (!removals.isEmpty()) {
                LinearLayout undo = row();
                undo.addView(text(removals.size() == 1 ? "1 notificação dispensada"
                        : removals.size() + " notificações dispensadas", 13, MUTED, false), new LinearLayout.LayoutParams(0,-2,1));
                undo.addView(button("Desfazer", this::undo));
                surface.addView(undo);
            }
            if (entries.isEmpty()) {
                surface.addView(text(live == null ? "Conectando ao Android…" : "Nenhuma notificação agora", 14, MUTED, false));
                return;
            }
            if (expanded) {
                surface.addView(button("Recolher notificações", this::toggle));
                addGroups(surface, entries);
                ScrollView viewport = groupViewport;
                if (viewport != null && scrollY > 0) viewport.post(() -> viewport.scrollTo(0, scrollY));
            } else {
                StatusBarNotification latest = entries.get(0);
                LinearLayout preview = row();
                preview.setMinimumHeight(dp(48));
                ImageView icon = appIcon(latest);
                preview.addView(icon, new LinearLayout.LayoutParams(dp(30), dp(30)));
                LinearLayout copy = column();
                copy.setPadding(dp(9), 0, dp(8), 0);
                copy.addView(text(label(latest), 12, COPPER, true));
                copy.addView(truncate(text(title(latest), 14, INK, true), 1));
                preview.addView(copy, new LinearLayout.LayoutParams(0,-2,1));
                preview.addView(text("Expandir", 13, COPPER, true));
                preview.setOnClickListener(v -> toggle());
                preview.setFocusable(true);
                surface.addView(preview);
            }
            title.setOnClickListener(v -> toggle());
        }

        private void updateClock(){
            java.util.Date now=new java.util.Date();
            if(headerDate!=null)headerDate.setText(new java.text.SimpleDateFormat("EEEE, d 'de' MMMM",new java.util.Locale("pt","BR")).format(now));
            if(headerClock!=null)headerClock.setText(android.text.format.DateFormat.getTimeFormat(host).format(now));
        }

        private boolean granted() {
            ComponentName component = new ComponentName(host, Notifications.class);
            if (Build.VERSION.SDK_INT >= 27) {
                return host.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(component);
            }
            String allowed = Settings.Secure.getString(host.getContentResolver(), "enabled_notification_listeners");
            if (allowed != null) for (String name : allowed.split(":")) {
                if (component.equals(ComponentName.unflattenFromString(name))) return true;
            }
            return false;
        }

        private List<StatusBarNotification> active() {
            if (live == null) return Collections.emptyList();
            try {
                StatusBarNotification[] all = live.getActiveNotifications();
                if (all == null) return Collections.emptyList();
                ArrayList<StatusBarNotification> values = new ArrayList<>(Arrays.asList(all));
                values.removeIf(n -> n == null || n.getNotification() == null
                        || n.getNotification().visibility == Notification.VISIBILITY_SECRET && locked());
                // Keep individual messages in preference to Android-generated group summaries.
                Set<String> children = new java.util.HashSet<>();
                for (StatusBarNotification n : values) {
                    if ((n.getNotification().flags & Notification.FLAG_GROUP_SUMMARY) == 0) children.add(n.getGroupKey());
                }
                values.removeIf(n -> (n.getNotification().flags & Notification.FLAG_GROUP_SUMMARY) != 0
                        && children.contains(n.getGroupKey()));
                values.removeIf(n -> {
                    PendingRemoval pending = removals.get(n.getKey());
                    return pending != null && pending.time == n.getPostTime();
                });
                values.sort(Comparator.comparingLong(StatusBarNotification::getPostTime).reversed());
                return values;
            } catch (SecurityException | IllegalStateException disconnected) {
                return Collections.emptyList();
            }
        }

        private boolean locked() {
            KeyguardManager keyguard = host.getSystemService(KeyguardManager.class);
            return keyguard != null && keyguard.isDeviceLocked();
        }
        private Notification visible(StatusBarNotification item) {
            Notification value = item.getNotification();
            return locked() && value.visibility != Notification.VISIBILITY_PUBLIC ? value.publicVersion : value;
        }
        private String label(StatusBarNotification item) {
            String pkg = item.getPackageName();
            if (!labels.containsKey(pkg)) {
                PackageManager manager = host.getPackageManager();
                try {
                    labels.put(pkg, manager.getApplicationLabel(manager.getApplicationInfo(pkg, 0)).toString());
                } catch (PackageManager.NameNotFoundException missing) {
                    labels.put(pkg, pkg);
                }
            }
            return labels.get(pkg);
        }
        private String title(StatusBarNotification item) {
            Notification value = visible(item);
            if (value == null) return "Notificação privada";
            return extra(value, Notification.EXTRA_TITLE, "Notificação");
        }
        private String extra(Notification notification, String key, String fallback) {
            Bundle extras = notification.extras;
            if (extras == null) return fallback;
            try {
                CharSequence value = extras.getCharSequence(key);
                return TextUtils.isEmpty(value) ? fallback : value.toString();
            } catch (RuntimeException invalidExtras) {
                return fallback;
            }
        }

        private void toggle() {
            expanded = !expanded;animateGroup=true;
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            render();
        }
        private void addGroups(LinearLayout surface, List<StatusBarNotification> entries) {
            LinkedHashMap<String,List<StatusBarNotification>> groups = new LinkedHashMap<>();
            for (StatusBarNotification item : entries) {
                groups.computeIfAbsent(item.getPackageName(), k -> new ArrayList<>()).add(item);
            }
            LinearLayout list = column();
            for (Map.Entry<String,List<StatusBarNotification>> group : groups.entrySet()) {
                List<StatusBarNotification> items = group.getValue();
                String pkg = group.getKey();
                LinearLayout line = row();
                line.setMinimumHeight(dp(56));
                line.setPadding(dp(8),dp(3),dp(9),dp(3));
                line.setBackground(Glass.button(host, 14, TINT, 48));
                line.addView(appIcon(items.get(0)),new LinearLayout.LayoutParams(dp(29),dp(29)));
                LinearLayout preview=column();preview.setPadding(dp(9),0,dp(6),0);
                preview.addView(truncate(text(label(items.get(0)),14,INK,true),1));
                if(!pkg.equals(expandedPackage))preview.addView(truncate(text(title(items.get(0)),12,MUTED,false),1));
                line.addView(preview,new LinearLayout.LayoutParams(0,-2,1));
                line.addView(text(items.size() + (pkg.equals(expandedPackage) ? "  ▴" : "  ▾"),14,COPPER,true));
                line.setOnClickListener(v -> {
                    expandedPackage = pkg.equals(expandedPackage) ? null : pkg;
                    animateGroup=true;render();
                });
                line.setFocusable(true);
                LinearLayout.LayoutParams spacing = new LinearLayout.LayoutParams(-1,-2);
                spacing.topMargin = dp(4);
                list.addView(line,spacing);
                if (pkg.equals(expandedPackage)) for (StatusBarNotification item : items) addEntry(list,item);
            }
            ScrollView viewport = new ScrollView(host) {
                @Override protected void onMeasure(int width, int height) {
                    super.onMeasure(width, MeasureSpec.makeMeasureSpec(dp(close==null?250:Math.max(180,host.getResources().getConfiguration().screenHeightDp-250)), MeasureSpec.AT_MOST));
                }
            };
            groupViewport = viewport;
            viewport.setFillViewport(false);
            viewport.setNestedScrollingEnabled(true);
            viewport.addView(list);
            surface.addView(viewport, new LinearLayout.LayoutParams(-1,-2));
            animateGroup=false;
        }

        private void addEntry(LinearLayout list, StatusBarNotification item) {
            LinearLayout card = item.isClearable() ? new SwipeCard(item) : column();
            card.setPadding(dp(12),dp(9),dp(9),dp(6));
            card.setBackground(GlassKit.surface(host,22,GlassKit.LOCK));
            card.addView(truncate(text(title(item), 14, INK, true),3));
            Notification value = visible(item);
            if (value != null) {
                String body = extra(value, Notification.EXTRA_BIG_TEXT, extra(value, Notification.EXTRA_TEXT, ""));
                if (!body.isEmpty()) card.addView(truncate(text(body, 13, MUTED, false),6));
            }
            LinearLayout actions = row();
            actions.addView(text(DateUtils.getRelativeTimeSpanString(item.getPostTime(),System.currentTimeMillis(),
                    DateUtils.MINUTE_IN_MILLIS).toString(),12,MUTED,false), new LinearLayout.LayoutParams(0,-2,1));
            if (value != null && value.contentIntent != null) {
                actions.addView(button("Abrir", () -> {
                    try {
                        if (Build.VERSION.SDK_INT >= 34) {
                            ActivityOptions options = ActivityOptions.makeBasic()
                                    .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                            value.contentIntent.send(host, 0, null, null, null, null, options.toBundle());
                        } else {
                            value.contentIntent.send();
                        }
                    } catch (PendingIntent.CanceledException unavailable) { toast("Essa notificação expirou."); }
                }));
            }
            if (item.isClearable()) {
                actions.addView(button("Dispensar", () -> queueRemoval(item)));
            }
            card.addView(actions);
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.topMargin=dp(5);
            list.addView(card,params);
            if(animateGroup&&ValueAnimator.areAnimatorsEnabled()&&!host.getSharedPreferences("aurora",0).getBoolean("reduceMotion",false)){
                card.setAlpha(0);card.setTranslationY(-dp(9));card.setScaleX(.97f);card.setScaleY(.97f);
                card.animate().alpha(1).translationY(0).scaleX(1).scaleY(1).setDuration(280)
                        .setInterpolator(new Spring(7f,8f)).start();
            }
        }

        private void queueRemoval(StatusBarNotification item) {
            if (live == null || !item.isClearable()) return;
            PendingRemoval old = removals.remove(item.getKey());
            if (old != null) removeCallbacks(old);
            PendingRemoval removal = new PendingRemoval(item);
            removals.put(removal.key, removal);
            postDelayed(removal, 5000);
            render();
        }

        private void undo() {
            for (PendingRemoval removal : removals.values()) removeCallbacks(removal);
            removals.clear();
            render();
        }

        private final class PendingRemoval implements Runnable {
            final String key;
            final long time;
            PendingRemoval(StatusBarNotification item) {
                key = item.getKey();
                time = item.getPostTime();
            }

            @Override public void run() {
                if (removals.remove(key) != this) return;
                Notifications service = live;
                if (service != null) {
                    try {
                        StatusBarNotification[] current = service.getActiveNotifications(new String[]{key});
                        if (current != null && current.length > 0 && current[0].getPostTime() == time
                                && current[0].isClearable()) service.cancelNotification(key);
                    } catch (SecurityException | IllegalStateException unavailable) { toast("O acesso mudou."); }
                }
                updateSoon();
            }
        }

        private final class SwipeCard extends LinearLayout {
            private final StatusBarNotification item;
            private final int slop;
            private float startX, startY;
            private boolean dragging;
            private boolean vertical;

            SwipeCard(StatusBarNotification item) {
                super(host);
                this.item = item;
                slop = ViewConfiguration.get(host).getScaledTouchSlop();
                setOrientation(VERTICAL);
            }

            @Override public boolean dispatchTouchEvent(MotionEvent event) {
                float delta = event.getRawX() - startX;
                float distanceY = Math.abs(event.getRawY() - startY);
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = event.getRawX();
                        startY = event.getRawY();
                        dragging = false;
                        vertical = false;
                        animate().cancel();
                        setTranslationX(0);
                        setAlpha(1);
                        super.dispatchTouchEvent(event);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (!dragging && distanceY > slop && distanceY > Math.abs(delta)) vertical = true;
                        if (!vertical && !dragging && Math.abs(delta) > slop && Math.abs(delta) > distanceY * 1.35f) {
                            dragging = true;
                            trackingSwipe = true;
                            getParent().requestDisallowInterceptTouchEvent(true);
                            MotionEvent cancel = MotionEvent.obtain(event);
                            cancel.setAction(MotionEvent.ACTION_CANCEL);
                            super.dispatchTouchEvent(cancel);
                            cancel.recycle();
                        }
                        if (dragging) {
                            setTranslationX(delta);
                            setAlpha(Math.max(.34f, 1f - Math.abs(delta) / Math.max(1,getWidth())));
                            return true;
                        }
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (dragging) {
                            dragging = false;
                            trackingSwipe = false;
                            getParent().requestDisallowInterceptTouchEvent(false);
                            float threshold = Math.max(dp(48), Math.min(dp(108), getWidth() * .36f));
                            if (event.getActionMasked() == MotionEvent.ACTION_UP && Math.abs(delta) >= threshold) {
                                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                                queueRemoval(item);
                            } else {
                                boolean animateBack = ValueAnimator.areAnimatorsEnabled()
                                        && !host.getSharedPreferences("aurora", 0).getBoolean("reduceMotion", false);
                                animate().translationX(0).alpha(1f).setDuration(animateBack ? 150 : 0).start();
                            }
                            return true;
                        }
                        break;
                }
                return super.dispatchTouchEvent(event);
            }

            @Override protected void onDetachedFromWindow() {
                if (dragging) trackingSwipe = false;
                super.onDetachedFromWindow();
            }
        }

        private void requestAccess() {
            if (Build.VERSION.SDK_INT >= 30) {
                Intent detail = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                        .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                                new ComponentName(host,Notifications.class).flattenToString());
                try { host.startActivity(detail); return; }
                catch (ActivityNotFoundException | SecurityException unavailable) { /* General settings below. */ }
            }
            try { host.startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); }
            catch (ActivityNotFoundException | SecurityException unavailable) { toast("Ajuste indisponível neste aparelho."); }
        }

        private ImageView appIcon(StatusBarNotification item) {
            ImageView icon = new ImageView(host);
            try {
                Drawable drawable = host.getPackageManager().getApplicationIcon(item.getPackageName());
                icon.setImageDrawable(drawable);
            } catch (PackageManager.NameNotFoundException unseen) {
                icon.setImageResource(android.R.drawable.ic_dialog_info);
            }
            icon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            return icon;
        }
        private TextView button(String name, Runnable action) {
            TextView button = text(name, 13, COPPER, true);
            button.setPadding(dp(8),0,dp(8),0);
            button.setMinHeight(dp(44));
            button.setGravity(Gravity.CENTER);
            button.setFocusable(true);
            button.setOnClickListener(v -> action.run());
            return button;
        }
        private void toast(String message) { Toast.makeText(host,message,Toast.LENGTH_SHORT).show(); }
        private LinearLayout row() {
            LinearLayout row = new LinearLayout(host);
            row.setGravity(Gravity.CENTER_VERTICAL);
            return row;
        }
        private LinearLayout column() { LinearLayout item = new LinearLayout(host); item.setOrientation(VERTICAL); return item; }
        private TextView truncate(TextView view, int lines) { view.setMaxLines(lines); view.setEllipsize(TextUtils.TruncateAt.END); return view; }
        private TextView text(String value,int size,int color,boolean medium) {
            TextView text = new TextView(host);
            text.setText(value);
            text.setTextSize(size);
            text.setTextColor(color);
            text.setTypeface(Typeface.create(medium ? "sans-serif-medium":"sans-serif",Typeface.NORMAL));
            return text;
        }
        private int dp(float units) { return Math.round(units * getResources().getDisplayMetrics().density); }
    }
}
