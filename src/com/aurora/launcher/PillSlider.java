package com.aurora.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** Controle deslizante vertical em cápsula de vidro (brilho e volume), como na central de controle do iOS. */
final class PillSlider extends View {
    interface Listener { void changed(int value, boolean fromUser); }

    private final Paint back = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint icon = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final Path shape = new Path();
    private final RectF box = new RectF();
    private final float density;
    private final int max, kind;
    private int value;
    private Listener listener;

    /** kind 0: brilho (sol); kind 1: volume (alto-falante). */
    PillSlider(Context context, int max, int value, int kind) {
        super(context);
        this.max = Math.max(1, max);
        this.value = Math.max(0, Math.min(this.max, value));
        this.kind = kind;
        density = context.getResources().getDisplayMetrics().density;
        back.setColor(0x33dcecff);
        fill.setColor(0xf2ffffff);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(density);
        rim.setColor(0x66ffffff);
        icon.setStyle(Paint.Style.FILL);
        setFocusable(true);
    }

    void listener(Listener value) { listener = value; }
    int value() { return value; }

    void set(int next) {
        value = Math.max(0, Math.min(max, next));
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        box.set(density, density, w - density, h - density);
        float r = Math.min(box.width(), box.height()) / 2f;
        clip.reset();
        clip.addRoundRect(box, r, r, Path.Direction.CW);
    }

    @Override protected void onDraw(Canvas canvas) {
        float r = Math.min(box.width(), box.height()) / 2f;
        canvas.drawRoundRect(box, r, r, back);
        int save = canvas.save();
        canvas.clipPath(clip);
        float top = box.bottom - box.height() * value / (float) max;
        canvas.drawRect(box.left, top, box.right, box.bottom, fill);
        canvas.restoreToCount(save);
        canvas.drawRoundRect(box, r, r, rim);
        float cx = box.centerX(), cy = box.bottom - r;
        boolean onFill = top < cy - r * .2f;
        icon.setColor(onFill ? 0xff23364d : 0xffffffff);
        icon.setStrokeWidth(2f * density);
        if (kind == 0) sun(canvas, cx, cy, r * .42f); else speaker(canvas, cx, cy, r * .42f);
    }

    private void sun(Canvas canvas, float cx, float cy, float unit) {
        canvas.drawCircle(cx, cy, unit * .45f, icon);
        icon.setStyle(Paint.Style.STROKE);
        icon.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i;
            canvas.drawLine(cx + (float) Math.cos(a) * unit * .75f, cy + (float) Math.sin(a) * unit * .75f,
                    cx + (float) Math.cos(a) * unit, cy + (float) Math.sin(a) * unit, icon);
        }
        icon.setStyle(Paint.Style.FILL);
    }

    private void speaker(Canvas canvas, float cx, float cy, float unit) {
        shape.reset();
        shape.moveTo(cx - unit, cy - unit * .35f);
        shape.lineTo(cx - unit * .45f, cy - unit * .35f);
        shape.lineTo(cx + unit * .1f, cy - unit * .85f);
        shape.lineTo(cx + unit * .1f, cy + unit * .85f);
        shape.lineTo(cx - unit * .45f, cy + unit * .35f);
        shape.lineTo(cx - unit, cy + unit * .35f);
        shape.close();
        canvas.drawPath(shape, icon);
        if (value > 0) {
            icon.setStyle(Paint.Style.STROKE);
            icon.setStrokeCap(Paint.Cap.ROUND);
            RectF wave = new RectF(cx - unit * .2f, cy - unit * .55f, cx + unit * .7f, cy + unit * .55f);
            canvas.drawArc(wave, -50, 100, false, icon);
            icon.setStyle(Paint.Style.FILL);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                update(event.getY());
                return true;
            case MotionEvent.ACTION_MOVE:
                update(event.getY());
                return true;
            case MotionEvent.ACTION_UP:
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            case MotionEvent.ACTION_CANCEL:
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void update(float y) {
        float height = Math.max(1f, box.height());
        int next = Math.round(max * (1f - (y - box.top) / height));
        next = Math.max(0, Math.min(max, next));
        if (next == value) return;
        value = next;
        invalidate();
        if (listener != null) listener.changed(value, true);
    }
}
