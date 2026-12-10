package com.aurora.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.view.MotionEvent;
import android.view.View;

/**
 * Feedback de toque no estilo iOS: afunda ao tocar e volta com mola ao soltar.
 * A escala é guiada por uma mola real: se o dedo sai/entra no meio do movimento, a velocidade
 * atual é mantida (sem recomeçar do zero) e o gesto pode ser revertido a qualquer instante.
 */
final class Press {
    private static final float PRESSED = .965f;

    private Press() {}

    static void apply(View view) {
        final Driver driver = new Driver(view);
        view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {}
            @Override public void onViewDetachedFromWindow(View v) { driver.cancel(); }
        });
        view.setOnTouchListener((v, event) -> {
            if (!ValueAnimator.areAnimatorsEnabled() || PanelMotion.reduced(v.getContext())) {
                driver.cancel();
                v.animate().cancel();
                v.setScaleX(1);
                v.setScaleY(1);
                return false;
            }
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().cancel();
                    driver.go(true);
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().cancel();
                    driver.go(false);
                    break;
                default:
                    break;
            }
            return false;
        });
    }

    private static final class Driver implements SpringRunner.Listener {
        private final View view;
        private final SpringRunner runner = new SpringRunner(this);

        Driver(View view) {
            this.view = view;
            runner.maxSeconds(.9f);
        }

        void go(boolean press) {
            Context c = view.getContext();
            SpringTrack track = runner.track;
            // Em movimento: mantém posição e velocidade. Parado: parte da escala real da view.
            if (!runner.running()) track.set(view.getScaleX(), 0f);
            if (press) {
                // ~85 ms, sem ultrapassar (mesma sensação da desaceleração anterior).
                track.tune(4.74f / (MotionProfile.duration(c, 85) / 1000f), SpringTrack.CRITICAL);
                track.stopAtTarget = true;
            } else {
                Spring spring = MotionProfile.spring(c);
                track.fromResponse(spring.decay(), spring.turns(), MotionProfile.duration(c, 260) / 1000f);
                track.stopAtTarget = false;
            }
            runner.start(press ? PRESSED : 1f);
        }

        void cancel() { runner.stop(); }

        @Override public void onFrame(float x) {
            view.setScaleX(x);
            view.setScaleY(x);
        }

        @Override public void onEnd() {}
    }
}
