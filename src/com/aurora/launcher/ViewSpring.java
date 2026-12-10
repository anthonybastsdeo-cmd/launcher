package com.aurora.launcher;

import android.view.View;
import java.util.WeakHashMap;

/**
 * Leva um View até translationX/Y = alvo com mola, partindo da posição atual e de uma velocidade
 * inicial (px/s), por exemplo a do dedo ao soltar. Uma nova chamada ou cancel() assume o controle.
 */
final class ViewSpring {
    private static final WeakHashMap<View, Runner> X = new WeakHashMap<>(), Y = new WeakHashMap<>();

    private ViewSpring() {}

    static void translationX(View view, float target, float velocity) { run(X, view, true, target, velocity); }

    static void translationY(View view, float target, float velocity) { run(Y, view, false, target, velocity); }

    /** Para qualquer mola em curso neste view, mantendo a posição atual. */
    static void cancel(View view) {
        Runner x = X.get(view), y = Y.get(view);
        if (x != null) x.runner.stop();
        if (y != null) y.runner.stop();
    }

    private static void run(WeakHashMap<View, Runner> map, View view, boolean horizontal, float target, float velocity) {
        Runner r = map.get(view);
        if (r == null) { r = new Runner(view, horizontal); map.put(view, r); }
        r.go(target, velocity);
    }

    private static final class Runner implements SpringRunner.Listener {
        private final View view;
        private final boolean horizontal;
        final SpringRunner runner = new SpringRunner(this);
        private float unit = 1f;

        Runner(View view, boolean horizontal) { this.view = view; this.horizontal = horizontal; }

        void go(float target, float velocity) {
            unit = Math.max(1f, 100f * view.getResources().getDisplayMetrics().density);
            float current = horizontal ? view.getTranslationX() : view.getTranslationY();
            SpringTrack track = runner.track;
            Spring spring = MotionProfile.spring(view.getContext());
            track.fromResponse(spring.decay(), spring.turns(), MotionProfile.duration(view.getContext(), 270) / 1000f);
            track.stopAtTarget = false;
            // Reiniciando do repouso usa a posição real e a velocidade informada; em movimento, mantém a da mola.
            if (!runner.running()) track.set(current / unit, SpringTrack.clamp(velocity, -6000f, 6000f) / unit);
            runner.maxSeconds(.9f);
            runner.start(target / unit);
        }

        @Override public void onFrame(float x) {
            if (horizontal) view.setTranslationX(x * unit); else view.setTranslationY(x * unit);
        }

        @Override public void onEnd() {}
    }
}
