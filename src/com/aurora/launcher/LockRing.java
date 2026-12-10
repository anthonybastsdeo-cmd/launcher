package com.aurora.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Anel de progresso dos widgets da tela de bloqueio (bateria, alarme). */
final class LockRing extends View {
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private float progress = 1f;

    LockRing(Context context) {
        super(context);
        float density = context.getResources().getDisplayMetrics().density;
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeWidth(4f * density);
        track.setColor(0x4dffffff);
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeWidth(4f * density);
        arc.setStrokeCap(Paint.Cap.ROUND);
        arc.setColor(0xf2ffffff);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void progress(float value) {
        float next = Math.max(0f, Math.min(1f, value));
        if (next == progress) return;
        progress = next;
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        float inset = arc.getStrokeWidth() / 2f + 1f;
        box.set(inset, inset, getWidth() - inset, getHeight() - inset);
        canvas.drawArc(box, 0, 360, false, track);
        if (progress > 0f) canvas.drawArc(box, -90, 360f * progress, false, arc);
    }
}
