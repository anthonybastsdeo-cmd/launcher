package com.aurora.launcher;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import java.lang.ref.WeakReference;
import java.util.Iterator;
import java.util.WeakHashMap;

/** Refresh cached display lists on frames that actually change the position of a lens. */
final class GlassMotion implements ViewTreeObserver.OnPreDrawListener, View.OnAttachStateChangeListener {
    private static final WeakHashMap<View, WeakReference<GlassMotion>> windows = new WeakHashMap<>();
    private final WeakHashMap<LiquidSurface, Boolean> lenses = new WeakHashMap<>();
    private final WeakReference<View> window;
    boolean touching;
    float touchX, touchY;

    private GlassMotion(View root) {
        window = new WeakReference<>(root);
        root.addOnAttachStateChangeListener(this);
        root.getViewTreeObserver().addOnPreDrawListener(this);
    }

    static GlassMotion track(View root, LiquidSurface lens) {
        WeakReference<GlassMotion> ref = windows.get(root);
        GlassMotion motion = ref == null ? null : ref.get();
        if (motion == null) {
            motion = new GlassMotion(root);
            windows.put(root, new WeakReference<>(motion));
        }
        motion.lenses.put(lens, Boolean.TRUE);
        return motion;
    }

    boolean belongsTo(View root) { return window.get() == root; }

    static void touch(View root, MotionEvent event) {
        WeakReference<GlassMotion> ref = windows.get(root);
        GlassMotion motion = ref == null ? null : ref.get();
        if (motion == null) return;
        int action = event.getActionMasked();
        if (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_MOVE
                && action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL) return;
        boolean down = action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE;
        float x = event.getRawX(), y = event.getRawY();
        if (down == motion.touching && (!down || (x == motion.touchX && y == motion.touchY))) return;
        motion.touching = down;
        motion.touchX = x;
        motion.touchY = y;
        // Schedule a traversal without consuming touch, including drags on a stationary card.
        root.invalidate();
    }

    @Override public boolean onPreDraw() {
        View root = window.get();
        Iterator<LiquidSurface> it = lenses.keySet().iterator();
        while (it.hasNext()) {
            LiquidSurface lens = it.next();
            if (!lens.refreshPose(this, root)) it.remove();
        }
        return true;
    }

    @Override public void onViewDetachedFromWindow(View root) {
        if (root.getViewTreeObserver().isAlive()) root.getViewTreeObserver().removeOnPreDrawListener(this);
        touching = false;
    }

    @Override public void onViewAttachedToWindow(View root) {
        root.getViewTreeObserver().addOnPreDrawListener(this);
    }
}
