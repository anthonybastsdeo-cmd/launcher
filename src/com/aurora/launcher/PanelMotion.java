package com.aurora.launcher;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

/**
 * Keeps dialog window semantics while animating its surface and the first visible rows.
 *
 * O movimento é guiado por molas (SpringTrack), não por durações fixas:
 *  - abrir, fechar e voltar ao lugar partem da posição E da velocidade atuais;
 *  - tocar na alça durante a abertura (ou durante um fechamento reversível) segura o painel;
 *  - fechar no meio da abertura inverte o movimento sem salto;
 *  - ao soltar o arraste, a velocidade do dedo decide o destino e a rapidez.
 */
final class PanelMotion extends Dialog {
    private static final int MAX_CASCADE = 8;
    private static final PathInterpolator RETRACT =
            new PathInterpolator(.34f, .04f, .57f, 1f);
    /** Frequência natural da abertura: mesma resposta de FlowMath.response(7.296, 10.45) em 330 ms. */
    private static final float OPEN_DECAY = 7.296f, OPEN_TURNS = 10.45f, OPEN_SECONDS = .33f;
    /** Fechamento sem ultrapassar (~215 ms) e arremesso por gesto (~230 ms). */
    private static final float CLOSE_OMEGA = 22f, DISMISS_OMEGA = 26f, SETTLE_OMEGA = 30f;
    private static final float SETTLE_ZETA = .82f;
    private static final float MAX_VELOCITY = 9000f;

    private enum Mode { NONE, OPENING, SETTLING, CLOSING }

    private final Activity host;
    private View surface;
    private ViewGroup cascade;
    private View grip;
    private RectF sourceBounds;
    private boolean animated;
    private boolean fromBottom;
    private boolean ready;
    private boolean closing;
    private boolean reversible;
    private boolean directDismiss;
    private boolean closeCancel;
    private Runnable closeAfter;
    private Mode mode = Mode.NONE;
    private boolean dismissing;
    private VelocityTracker velocity;
    private float downY;
    private float dragBase;
    /** Deslocamento vertical causado pelo dedo (px, + para baixo), somado ao movimento de abertura. */
    private float dragY;
    private float dismissDistance;
    private float offsetX;
    private float offsetY;
    private float collapsedX;
    private float collapsedY;
    private float progress;

    /** Progresso de abertura/fechamento: 0 = recolhido sobre a origem, 1 = aberto. */
    private final SpringRunner progressRunner = new SpringRunner(new SpringRunner.Listener() {
        @Override public void onFrame(float x) { applyProgress(x); }
        @Override public void onEnd() { progressEnded(); }
    });
    /** Deslocamento do dedo, em unidades de "dragUnit" px. */
    private final SpringRunner dragRunner = new SpringRunner(new SpringRunner.Listener() {
        @Override public void onFrame(float x) { dragY = x * dragUnit; applyProgress(progress); }
        @Override public void onEnd() { dragEnded(); }
    });
    private float dragUnit = 1f;

    PanelMotion(Activity host) {
        super(host);
        this.host = host;
    }

    PanelMotion(Activity host, int theme) {
        super(host, theme);
        this.host = host;
    }

    static boolean reduced(Context context) {
        return context.getSharedPreferences("aurora", Context.MODE_PRIVATE)
                .getBoolean("reduceMotion", false);
    }

    static View grip(Context context, int color) {
        FrameLayout handle = new FrameLayout(context);
        handle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        handle.setMinimumHeight(dp(context, 32));
        View dash = new View(context);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(context, 2));
        dash.setBackground(shape);
        handle.addView(dash, new FrameLayout.LayoutParams(dp(context, 36), dp(context, 4),
                Gravity.CENTER));
        return handle;
    }

    void setMotion(View surface, View anchor, ViewGroup cascade, View dragHandle,
                   boolean reduceMotion, boolean fromBottom) {
        this.surface = surface;
        this.cascade = cascade;
        this.grip = dragHandle;
        this.sourceBounds = screenBounds(anchor);
        this.animated = !reduceMotion && ValueAnimator.areAnimatorsEnabled();
        this.fromBottom = fromBottom;
        if (grip != null) grip.setOnTouchListener(this::drag);
    }

    @Override public void show() {
        if (surface == null) {
            super.show();
            return;
        }
        if (isShowing() || host.isFinishing() || host.isDestroyed()) return;
        closing = false;
        ready = false;
        dragY = 0f;
        mode = Mode.NONE;
        dismissing = false;
        reversible = false;
        closeAfter = null;
        applyProgress(1f);
        getWindow().setWindowAnimations(0);
        if (animated) surface.setAlpha(0f);
        super.show();
        surface.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                if (surface.getWidth() == 0 || surface.getHeight() == 0) return true;
                surface.getViewTreeObserver().removeOnPreDrawListener(this);
                ready = true;
                if (animated && !closing) {
                    calculateOrigin();
                    applyProgress(0f);
                    progressRunner.track.set(0f, 0f);
                    runProgress(1f, Mode.OPENING);
                } else {
                    applyProgress(1f);
                }
                return true;
            }
        });
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        GlassMotion.touch(getWindow().getDecorView(), event);
        if (closing) {
            // Um fechamento reversível (sem ação pendente) pode ser agarrado pela alça.
            boolean grab = reversible && event.getActionMasked() == MotionEvent.ACTION_DOWN
                    && onGrip(event);
            if (!grab) return true;
        }
        return super.dispatchTouchEvent(event);
    }

    @Override protected void onStop() {
        stopRunners();
        super.onStop();
    }

    @Override public void cancel() {
        close(true, false, null, 0f);
    }

    @Override public void dismiss() {
        if (directDismiss) {
            super.dismiss();
        } else {
            dismissAfter(null);
        }
    }

    void dismissAfter(Runnable after) {
        close(false, false, after, 0f);
    }

    private void close(boolean cancel, boolean dragged, Runnable after, float releaseVelocity) {
        if (closing) return;
        closing = true;
        closeCancel = cancel;
        closeAfter = after;
        reversible = after == null;
        stopRunners();
        if (!isShowing() || !ready || !animated || !surface.isAttachedToWindow()
                || host.isFinishing() || host.isDestroyed()) {
            finishClose();
            return;
        }
        if (dragged) {
            dismissing = true;
            startDismiss(releaseVelocity);
        } else {
            // Mantém a velocidade da abertura, se havia uma em curso: o painel desacelera e volta.
            runProgress(0f, Mode.CLOSING);
            if (dragY != 0f) startDragSettle(0f);
        }
    }

    private void progressEnded() {
        if (mode == Mode.CLOSING) {
            if (closing && !dismissing) finishClose();
        } else if (mode == Mode.OPENING || mode == Mode.SETTLING) {
            applyProgress(1f);
            mode = Mode.NONE;
        }
    }

    private void dragEnded() {
        if (dismissing && closing) {
            finishClose();
        } else {
            dragY = 0f;
            applyProgress(progress);
        }
    }

    private void finishClose() {
        stopRunners();
        recycleVelocity();
        Runnable after = closeAfter;
        boolean cancel = closeCancel;
        closeAfter = null;
        directDismiss = true;
        if (cancel) super.cancel();
        else super.dismiss();
        directDismiss = false;
        if (after != null && !host.isFinishing() && !host.isDestroyed()) after.run();
    }

    // --- molas -------------------------------------------------------------------------------

    private float omegaScale() {
        android.content.SharedPreferences prefs = host.getSharedPreferences("aurora", Context.MODE_PRIVATE);
        float stiffness = StyleValues.value(prefs, "springStiffness", 100, 65, 145) / 100f;
        return (float) Math.sqrt(stiffness) / FlowMath.duration(MotionProfile.get(host));
    }

    private float zetaScale() {
        android.content.SharedPreferences prefs = host.getSharedPreferences("aurora", Context.MODE_PRIVATE);
        return StyleValues.value(prefs, "springDamping", 100, 80, 125) / 100f;
    }

    private void runProgress(float to, Mode next) {
        SpringTrack track = progressRunner.track;
        mode = next;
        if (next == Mode.OPENING) {
            track.fromResponse(OPEN_DECAY, OPEN_TURNS, OPEN_SECONDS);
            track.tune(track.omega * omegaScale(), track.zeta * zetaScale());
            track.stopAtTarget = false;
        } else if (next == Mode.CLOSING) {
            track.tune(CLOSE_OMEGA * omegaScale(), SpringTrack.CRITICAL * zetaScale());
            track.stopAtTarget = true;
        } else {
            track.tune(SETTLE_OMEGA * omegaScale(), SETTLE_ZETA * zetaScale());
            track.stopAtTarget = false;
        }
        track.set(progress, track.v());
        progressRunner.start(to);
    }

    private void startDismiss(float vy) {
        dismissDistance = surface.getHeight() + dp(host, 24);
        dragUnit = dismissDistance;
        SpringTrack track = dragRunner.track;
        track.tune(DISMISS_OMEGA * omegaScale(), SpringTrack.CRITICAL * zetaScale());
        track.stopAtTarget = true;
        track.set(dragY / dragUnit, clamp(vy, 0f, MAX_VELOCITY) / dragUnit);
        dragRunner.start(1f);
    }

    private void startDragSettle(float vy) {
        dragUnit = dp(host, 120);
        SpringTrack track = dragRunner.track;
        track.tune(SETTLE_OMEGA * omegaScale(), SETTLE_ZETA * zetaScale());
        track.stopAtTarget = false;
        track.set(dragY / dragUnit, clamp(vy, -MAX_VELOCITY, MAX_VELOCITY) / dragUnit);
        dragRunner.start(0f);
    }

    private void stopRunners() {
        progressRunner.stop();
        dragRunner.stop();
    }

    // --- geometria ---------------------------------------------------------------------------

    private void calculateOrigin() {
        RectF panel = screenBounds(surface);
        if (panel == null) return;
        if (sourceBounds != null) {
            collapsedX = clamp(sourceBounds.width() / panel.width(), .18f, .72f);
            collapsedY = clamp(sourceBounds.height() / panel.height(), .16f, .64f);
            // A floating window clips to its bounds, even while its content is transformed.
            float horizontalRoom = panel.width() * (1f - collapsedX) * .5f;
            float verticalRoom = panel.height() * (1f - collapsedY) * .5f;
            offsetX = clamp(sourceBounds.centerX() - panel.centerX(), -horizontalRoom, horizontalRoom);
            offsetY = clamp(sourceBounds.centerY() - panel.centerY(), -verticalRoom, verticalRoom);
        } else {
            offsetX = 0f;
            offsetY = Math.min(panel.height() * (fromBottom ? .40f : .22f),
                    dp(host, fromBottom ? 144 : 96));
            collapsedX = fromBottom ? .82f : .91f;
            collapsedY = fromBottom ? .80f : .90f;
        }
        surface.setPivotX(surface.getWidth() * .5f);
        surface.setPivotY(surface.getHeight() * (fromBottom && sourceBounds == null ? .85f : .5f));
    }

    /** Opacidade em função do arraste: igual ao anterior até 55% da altura e depois some de vez. */
    private float dragFade(float y) {
        float height = Math.max(1f, surface.getHeight());
        float knee = .55f * height;
        if (y <= 0f) return 1f;
        if (y <= knee) return 1f - y / height;
        float end = Math.max(knee + 1f, dismissDistance > 0f ? dismissDistance : height + dp(host, 24));
        return .45f * clamp(1f - (y - knee) / (end - knee), 0f, 1f);
    }

    private void applyProgress(float value) {
        progress = value;
        surface.setAlpha(clamp(value * 1.46f, 0f, 1f) * dragFade(dragY));
        surface.setTranslationX(blend(offsetX, 0f, value));
        surface.setTranslationY(blend(offsetY, 0f, value) + dragY);
        surface.setScaleX(blend(collapsedX, 1f, value));
        surface.setScaleY(blend(collapsedY, 1f, value));
        if (cascade == null) return;
        int total = Math.min(MAX_CASCADE, cascade.getChildCount());
        for (int i = 0; i < total; i++) {
            View item = cascade.getChildAt(i);
            if (item == grip) continue;
            float row = clamp((value - .09f - i * .033f) / .49f, 0f, 1f);
            item.setAlpha(row);
            item.setTranslationY(dp(host, 9) * (1f - row));
        }
    }

    private boolean onGrip(MotionEvent event) {
        RectF bounds = screenBounds(grip);
        return bounds != null && bounds.contains(event.getRawX(), event.getRawY());
    }

    // --- gesto -------------------------------------------------------------------------------

    private boolean drag(View handle, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (!ready || (closing && !reversible)) return false;
                // Agarra o painel onde ele está, em qualquer fase (abrindo, voltando ou fechando).
                stopRunners();
                if (closing) {
                    closing = false;
                    dismissing = false;
                    closeAfter = null;
                }
                mode = Mode.NONE;
                // O dedo assume o controle: zera a velocidade residual das molas interrompidas.
                progressRunner.track.set(progress, 0f);
                dragRunner.track.set(dragRunner.track.x(), 0f);
                recycleVelocity();
                velocity = VelocityTracker.obtain();
                downY = event.getRawY();
                dragBase = dragY;
                dismissDistance = surface.getHeight() + dp(host, 24);
                if (handle.getParent() != null) handle.getParent().requestDisallowInterceptTouchEvent(true);
                track(event);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (velocity == null) return false;
                track(event);
                float total = dragBase + (event.getRawY() - downY);
                dragY = total >= 0f ? total : OpticsMath.resistance(total, dp(host, 48));
                if (animated) applyProgress(progress);
                return true;
            case MotionEvent.ACTION_UP:
                if (velocity == null) return false;
                track(event);
                velocity.computeCurrentVelocity(1000);
                float vy = velocity.getYVelocity();
                float projected = dragY + Math.max(0f, vy) * .11f;
                float threshold = clamp(surface.getHeight() * .20f, dp(host, 64), dp(host, 118));
                recycleVelocity();
                if (dragY >= dp(host, 20) && projected >= threshold) {
                    close(true, true, null, vy);
                } else {
                    settle(vy);
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                recycleVelocity();
                settle(0f);
                return true;
            default:
                return velocity != null;
        }
    }

    /** Volta ao lugar com mola, levando junto a velocidade do dedo. */
    private void settle(float vy) {
        if (!animated) {
            dragY = 0f;
            applyProgress(1f);
            return;
        }
        if (progress != 1f || progressRunner.track.v() != 0f) runProgress(1f, Mode.SETTLING);
        if (dragY != 0f || vy != 0f) startDragSettle(vy);
    }

    private void track(MotionEvent event) {
        MotionEvent screenEvent = MotionEvent.obtain(event);
        screenEvent.offsetLocation(event.getRawX() - event.getX(), event.getRawY() - event.getY());
        velocity.addMovement(screenEvent);
        screenEvent.recycle();
    }

    private void recycleVelocity() {
        if (velocity == null) return;
        velocity.recycle();
        velocity = null;
        if(grip!=null&&grip.getParent()!=null)grip.getParent().requestDisallowInterceptTouchEvent(false);
    }

    static void revealSections(ViewGroup sections, boolean reducedMotion) {
        if (reducedMotion || !ValueAnimator.areAnimatorsEnabled()) return;
        int count = Math.min(sections.getChildCount(), MAX_CASCADE);
        for (int i = 0; i < count; i++) {
            View row = sections.getChildAt(i);
            row.setAlpha(0f);
            row.setTranslationY(dp(row.getContext(), 11));
            row.animate().alpha(1f).translationY(0f).setStartDelay(i * 23L)
                    .setDuration(255).setInterpolator(RETRACT).start();
        }
    }

    static float spring(float fraction) {
        if (fraction >= 1f) return 1f;
        return FlowMath.response(fraction,7.296f,10.45f);

    }

    private static RectF screenBounds(View view) {
        if (view == null || !view.isAttachedToWindow() || view.getWidth() == 0
                || view.getHeight() == 0) return null;
        int[] position = new int[2];
        view.getLocationOnScreen(position);
        return new RectF(position[0], position[1], position[0] + view.getWidth(),
                position[1] + view.getHeight());
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static float blend(float start, float end, float progress) {
        return start + (end - start) * progress;
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
