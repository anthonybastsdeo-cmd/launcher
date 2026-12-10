package com.aurora.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

/** Compact native volume capsule. Input remains within the device's normal media range. */
final class VerticalVolumeSlider extends View {
    private final AudioManager audio;
    private final Runnable interacted;
    private final int minimum;
    private final int maximum;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF track = new RectF();
    private final RectF fill = new RectF();
    private final Path mask = new Path();
    private final float density;
    private final android.graphics.Typeface numbers = android.graphics.Typeface.create("sans-serif-medium", 0);
    private Shader fillShader;
    private int current;
    private float fraction;
    private boolean dragging;
    private ValueAnimator animation;

    VerticalVolumeSlider(Context context, AudioManager audio, Runnable interacted) {
        super(context);
        this.audio = audio;
        this.interacted = interacted;
        density = context.getResources().getDisplayMetrics().density;
        minimum = Build.VERSION.SDK_INT >= 28 ? audio.getStreamMinVolume(AudioManager.STREAM_MUSIC) : 0;
        maximum = Math.max(minimum + 1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        current = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        fraction = fraction(current);
        setFocusable(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setContentDescription("Volume de mídia");
        setClickable(true);
        if (Build.VERSION.SDK_INT >= 30) setStateDescription(Math.round(100 * fraction) + "%");
    }

    private float fraction(int level) {
        return Math.max(0f, Math.min(1f, (level - minimum) / (float) (maximum - minimum)));
    }

    boolean dragging() { return dragging; }

    void sync() {
        if (dragging) return;
        int actual = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        if (current != actual) update(actual, true);
    }

    private void update(int level, boolean animate) {
        current = level;
        float target = fraction(level);
        if (animation != null) animation.cancel();
        if (animate && !PanelMotion.reduced(getContext()) && ValueAnimator.areAnimatorsEnabled()) {
            animation = ValueAnimator.ofFloat(fraction, target);
            animation.setDuration(145);
            animation.addUpdateListener(animator -> {
                fraction = (float) animator.getAnimatedValue();
                invalidate();
            });
            animation.start();
        } else {
            fraction = target;
            invalidate();
        }
        if (Build.VERSION.SDK_INT >= 30) setStateDescription(Math.round(100 * target) + "%");
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        track.set(8 * density, 5 * density, width - 8 * density, height - 5 * density);
        mask.reset();
        if (!track.isEmpty()) {
            float radius = track.width() * .43f;
            mask.addRoundRect(track, radius, radius, Path.Direction.CW);
            fillShader = new LinearGradient(0, track.top, 0, track.bottom,
                    new int[] {0xffd4ebff, 0xff83bdff, 0xff538fd4}, null, Shader.TileMode.CLAMP);
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (track.isEmpty()) return;
        float radius = track.width() * .43f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x55202b3e);
        canvas.drawRoundRect(track, radius, radius, paint);
        int saved = canvas.save();
        canvas.clipPath(mask);
        fill.set(track.left, track.bottom - track.height() * fraction, track.right, track.bottom);
        paint.setShader(fillShader);
        canvas.drawRect(fill, paint);
        paint.setShader(null);
        canvas.restoreToCount(saved);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(density);
        paint.setColor(0x89c6e5ff);
        canvas.drawRoundRect(track, radius, radius, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(fraction > .55f ? 0xff173351 : 0xfff6f8fb);
        paint.setTypeface(numbers);
        paint.setTextSize(19 * density);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(Math.round(fraction(current) * 100) + "%", track.centerX(),
                track.centerY() + 7 * density, paint);
    }

    private boolean setVolume(int value) {
        int wanted = Math.max(minimum, Math.min(maximum, value));
        if (wanted == current) return false;
        try {
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, wanted, 0);
            int actual = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
            if (actual != current) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            update(actual, !dragging);
            return true;
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    private void touch(float y) {
        float proportion = (track.bottom - y) / Math.max(1f, track.height());
        setVolume(minimum + Math.round(Math.max(0f, Math.min(1f, proportion)) * (maximum - minimum)));
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragging = true;
                getParent().requestDisallowInterceptTouchEvent(true);
                interacted.run();
                touch(event.getY());
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging) touch(event.getY());
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging) touch(event.getY());
                dragging = false;
                getParent().requestDisallowInterceptTouchEvent(false);
                interacted.run();
                performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                getParent().requestDisallowInterceptTouchEvent(false);
                interacted.run();
                return true;
            default: return super.onTouchEvent(event);
        }
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.SeekBar");
        info.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(
                AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT, minimum, maximum, current));
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS);
        info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
        info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
    }

    @Override public boolean performAccessibilityAction(int action, Bundle args) {
        int wanted = current;
        if (action == AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId() && args != null) {
            wanted = Math.round(args.getFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE));
        } else if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) wanted++;
        else if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) wanted--;
        else return super.performAccessibilityAction(action, args);
        interacted.run();
        return setVolume(wanted);
    }

    @Override protected void onDetachedFromWindow() {
        if (animation != null) animation.cancel();
        super.onDetachedFromWindow();
    }
}
