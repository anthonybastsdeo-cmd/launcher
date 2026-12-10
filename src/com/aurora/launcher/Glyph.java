package com.aurora.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

final class Glyph extends View {
    private static final float SIZE = 24f;

    private final String name;
    private final float density;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path pen = new Path();

    Glyph(Context context, String name, int color) {
        super(context);
        this.name = name == null ? "" : name;
        density = context.getResources().getDisplayMetrics().density;
        paint.setColor(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.75f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int iconSize = Math.round(SIZE * density);
        setMeasuredDimension(
                resolveSize(iconSize + getPaddingLeft() + getPaddingRight(), widthSpec),
                resolveSize(iconSize + getPaddingTop() + getPaddingBottom(), heightSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth() - getPaddingLeft() - getPaddingRight();
        int height = getHeight() - getPaddingTop() - getPaddingBottom();
        float size = Math.min(SIZE * density, Math.min(width, height));
        if (size <= 0f) {
            return;
        }

        int save = canvas.save();
        canvas.translate(getPaddingLeft() + (width - size) / 2f,
                getPaddingTop() + (height - size) / 2f);
        canvas.scale(size / SIZE, size / SIZE);
        pen.rewind();
        switch (name) {
            case "robot":
                canvas.drawRoundRect(3f, 7f, 21f, 19f, 4f, 4f, paint);
                canvas.drawLine(12, 4, 12, 7, paint);
                canvas.drawCircle(8, 12, .8f, paint);
                canvas.drawCircle(16, 12, .8f, paint);
                canvas.drawLine(10, 16, 14, 16, paint);
                break;
            case "lock":
                lock(canvas, false);
                break;
            case "unlock":
                lock(canvas, true);
                break;
            case "search":
                canvas.drawCircle(10f,10f,5.5f,paint);
                canvas.drawLine(14f,14f,20f,20f,paint);
                break;
            case "back":
                canvas.drawLine(5,12,20,12,paint);
                canvas.drawLine(5,12,11,6,paint);
                canvas.drawLine(5,12,11,18,paint);
                break;
            case "up":
                pen.moveTo(6.3f, 14.7f);
                pen.lineTo(12f, 9f);
                pen.lineTo(17.7f, 14.7f);
                canvas.drawPath(pen, paint);
                break;
            case "settings":
                gear(canvas);
                break;
            case "apps":
                apps(canvas);
                break;
            case "clock":
                clock(canvas, 8.7f);
                break;
            case "battery":
                canvas.drawRoundRect(2.8f, 7f, 19.7f, 17f, 2.4f, 2.4f, paint);
                canvas.drawLine(22f, 10.4f, 22f, 13.6f, paint);
                break;
            case "alarm":
                alarm(canvas);
                break;
            case "phone":
                phone(canvas);
                break;
            case "message":
                message(canvas);
                break;
            case "camera":
                camera(canvas);
                break;
            case "browser":
                compass(canvas);
                break;
            case "calendar":
                calendar(canvas);
                break;
            case "spark":
                spark(canvas);
                break;
            default:
                break;
        }
        canvas.restoreToCount(save);
    }

    private void lock(Canvas canvas, boolean open) {
        canvas.drawRoundRect(5.6f, 10.6f, 18.4f, 20.9f, 2.7f, 2.7f, paint);
        pen.moveTo(8.3f, open ? 8f : 10.6f);
        pen.lineTo(8.3f, 7.3f);
        pen.cubicTo(8.3f, 2f, 15.7f, 2f, 15.7f, 7.3f);
        pen.lineTo(15.7f, 10.6f);
        canvas.drawPath(pen, paint);
        canvas.drawLine(12f, 15f, 12f, 16.5f, paint);
    }

    private void gear(Canvas canvas) {
        int teeth = 8;
        for (int tooth = 0; tooth < teeth; tooth++) {
            double center = tooth * Math.PI * 2 / teeth;
            gearPoint(center - .28, 7.3f, tooth == 0);
            gearPoint(center - .17, 9f, false);
            gearPoint(center + .17, 9f, false);
            gearPoint(center + .28, 7.3f, false);
        }
        pen.close();
        canvas.drawPath(pen, paint);
        canvas.drawCircle(12f, 12f, 3f, paint);
    }

    private void gearPoint(double angle, float radius, boolean start) {
        float x = 12f + radius * (float) Math.cos(angle);
        float y = 12f + radius * (float) Math.sin(angle);
        if (start) {
            pen.moveTo(x, y);
        } else {
            pen.lineTo(x, y);
        }
    }

    private void apps(Canvas canvas) {
        canvas.drawRoundRect(4f, 4f, 10.2f, 10.2f, 1.55f, 1.55f, paint);
        canvas.drawRoundRect(13.8f, 4f, 20f, 10.2f, 1.55f, 1.55f, paint);
        canvas.drawRoundRect(4f, 13.8f, 10.2f, 20f, 1.55f, 1.55f, paint);
        canvas.drawRoundRect(13.8f, 13.8f, 20f, 20f, 1.55f, 1.55f, paint);
    }

    private void clock(Canvas canvas, float radius) {
        canvas.drawCircle(12f, 12f, radius, paint);
        pen.moveTo(12f, 7.4f);
        pen.lineTo(12f, 12f);
        pen.lineTo(15.3f, 13.7f);
        canvas.drawPath(pen, paint);
    }

    private void alarm(Canvas canvas) {
        clock(canvas, 7f);
        canvas.drawArc(2.7f, 2.8f, 10.2f, 9f, 192f, 95f, false, paint);
        canvas.drawArc(13.8f, 2.8f, 21.3f, 9f, 252f, 95f, false, paint);
        canvas.drawLine(6.8f, 17.2f, 4.7f, 20.3f, paint);
        canvas.drawLine(17.2f, 17.2f, 19.3f, 20.3f, paint);
    }

    private void phone(Canvas canvas) {
        pen.moveTo(7.2f, 3.6f);
        pen.cubicTo(5.9f, 2.7f, 3.1f, 5.3f, 3.2f, 7f);
        pen.cubicTo(3.5f, 13.7f, 10.3f, 20.6f, 17f, 20.8f);
        pen.cubicTo(18.7f, 20.9f, 21.3f, 18.1f, 20.4f, 16.8f);
        pen.cubicTo(19.9f, 16.1f, 17.1f, 14.4f, 16.2f, 14.4f);
        pen.cubicTo(15.5f, 14.4f, 14.5f, 15.8f, 13.9f, 15.7f);
        pen.cubicTo(12.3f, 15.4f, 8.6f, 11.7f, 8.3f, 10.1f);
        pen.cubicTo(8.2f, 9.5f, 9.6f, 8.5f, 9.6f, 7.8f);
        pen.cubicTo(9.6f, 6.9f, 7.9f, 4.1f, 7.2f, 3.6f);
        pen.close();
        canvas.drawPath(pen, paint);
    }

    private void message(Canvas canvas) {
        pen.moveTo(12f, 4.2f);
        pen.cubicTo(17.2f, 4.2f, 20.7f, 7.2f, 20.7f, 11.5f);
        pen.cubicTo(20.7f, 15.9f, 17.2f, 18.8f, 12f, 18.8f);
        pen.cubicTo(10.8f, 18.8f, 9.6f, 18.6f, 8.6f, 18.2f);
        pen.lineTo(4.4f, 20.1f);
        pen.lineTo(5.2f, 16.4f);
        pen.cubicTo(4f, 15.1f, 3.3f, 13.5f, 3.3f, 11.5f);
        pen.cubicTo(3.3f, 7.2f, 6.8f, 4.2f, 12f, 4.2f);
        pen.close();
        canvas.drawPath(pen, paint);
        canvas.drawLine(8f, 11.5f, 16f, 11.5f, paint);
    }

    private void camera(Canvas canvas) {
        pen.moveTo(5.1f, 6.8f);
        pen.lineTo(7.5f, 6.8f);
        pen.lineTo(9.1f, 4.5f);
        pen.lineTo(14.9f, 4.5f);
        pen.lineTo(16.5f, 6.8f);
        pen.lineTo(18.9f, 6.8f);
        pen.quadTo(21f, 6.8f, 21f, 8.9f);
        pen.lineTo(21f, 17.7f);
        pen.quadTo(21f, 19.8f, 18.9f, 19.8f);
        pen.lineTo(5.1f, 19.8f);
        pen.quadTo(3f, 19.8f, 3f, 17.7f);
        pen.lineTo(3f, 8.9f);
        pen.quadTo(3f, 6.8f, 5.1f, 6.8f);
        pen.close();
        canvas.drawPath(pen, paint);
        canvas.drawCircle(12f, 12.9f, 3.4f, paint);
    }

    private void compass(Canvas canvas) {
        canvas.drawCircle(12f, 12f, 8.7f, paint);
        pen.moveTo(15.8f, 8.2f);
        pen.lineTo(13.5f, 13.5f);
        pen.lineTo(8.2f, 15.8f);
        pen.lineTo(10.5f, 10.5f);
        pen.close();
        canvas.drawPath(pen, paint);
    }

    private void calendar(Canvas canvas) {
        canvas.drawRoundRect(3.7f, 5.1f, 20.3f, 20.6f, 2.7f, 2.7f, paint);
        canvas.drawLine(7.8f, 3.4f, 7.8f, 6.8f, paint);
        canvas.drawLine(16.2f, 3.4f, 16.2f, 6.8f, paint);
        canvas.drawLine(3.9f, 9.5f, 20.1f, 9.5f, paint);
        canvas.drawPoint(9f, 13.4f, paint);
        canvas.drawPoint(12f, 13.4f, paint);
        canvas.drawPoint(15f, 13.4f, paint);
        canvas.drawPoint(9f, 16.5f, paint);
        canvas.drawPoint(12f, 16.5f, paint);
        canvas.drawPoint(15f, 16.5f, paint);
    }

    private void spark(Canvas canvas) {
        pen.moveTo(11f, 3f);
        pen.quadTo(11.6f, 9.2f, 18.4f, 10.8f);
        pen.quadTo(11.6f, 12.4f, 11f, 18.6f);
        pen.quadTo(10.4f, 12.4f, 3.6f, 10.8f);
        pen.quadTo(10.4f, 9.2f, 11f, 3f);
        pen.close();
        canvas.drawPath(pen, paint);
        canvas.drawLine(18.8f, 15.4f, 18.8f, 21.2f, paint);
        canvas.drawLine(15.9f, 18.3f, 21.7f, 18.3f, paint);
    }
}
