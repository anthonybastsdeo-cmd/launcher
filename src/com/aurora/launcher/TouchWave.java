package com.aurora.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

final class TouchWave extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ValueAnimator animator = ValueAnimator.ofFloat(0, 1);
    private float x, y, phase = 1;

    TouchWave(Context context) {
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        paint.setStyle(Paint.Style.STROKE);
        animator.setDuration(520);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a -> {
            phase = (float) a.getAnimatedValue();
            invalidate();
        });
    }
    void emit(float x, float y) {
        this.x = x;
        this.y = y;
        animator.cancel();
        animator.start();
    }
    @Override protected void onDetachedFromWindow() {
        animator.cancel();
        super.onDetachedFromWindow();
    }
    @Override protected void onDraw(Canvas canvas) {
        if (phase >= 1) return;
        float density = getResources().getDisplayMetrics().density;
        float radius = (7 + 100 * phase) * density;
        paint.setColor(0xffffe1d2);
        paint.setAlpha(Math.round(100 * (1 - phase)));
        paint.setStrokeWidth((2.8f - 1.7f * phase) * density);
        canvas.drawCircle(x, y, radius, paint);
        paint.setColor(0xffc8b3ed);
        paint.setAlpha(Math.round(46 * (1 - phase)));
        paint.setStrokeWidth(5 * density);
        canvas.drawCircle(x, y, radius * .82f, paint);
    }
}
