package com.aurora.launcher;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/**
 * Orbe animado do Jarvis: esfera de vidro com luz fluida por dentro, halo suave,
 * ondas ao ouvir/falar e arco giratório ao pensar. Desenho 100% vetorial, sem imagens.
 * Estados: 0 repouso, 1 ouvindo, 2 pensando, 3 falando.
 */
final class JarvisRobot extends View {
    private static final float R = 56f;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path ribbon=new Path();
    private final Path clip = new Path();
    private final RectF oval = new RectF();
    private final boolean animate;
    private final Shader halo, body, blobBlue, blobViolet, blobPink, shine;
    private int state;
    private float level = .25f;
    private float phase;
    private long last;

    JarvisRobot(Context context, boolean animate) {
        super(context);
        this.animate = animate;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        halo = new RadialGradient(0, 0, 100, new int[]{0x7a6fb4ff, 0x226fb4ff, 0x00000000}, new float[]{.5f, .72f, 1f}, Shader.TileMode.CLAMP);
        body = new RadialGradient(-16, -22, 96, new int[]{0xff27407a, 0xff101c3a, 0xff050914}, new float[]{0f, .55f, 1f}, Shader.TileMode.CLAMP);
        blobBlue = new RadialGradient(0, 0, 100, new int[]{0xdd62d4ff, 0x0062d4ff}, null, Shader.TileMode.CLAMP);
        blobViolet = new RadialGradient(0, 0, 100, new int[]{0xdd9b7bff, 0x009b7bff}, null, Shader.TileMode.CLAMP);
        blobPink = new RadialGradient(0, 0, 100, new int[]{0xccff7fc4, 0x00ff7fc4}, null, Shader.TileMode.CLAMP);
        shine = new LinearGradient(0, -54, 0, -12, 0x70ffffff, 0x00ffffff, Shader.TileMode.CLAMP);
        clip.addCircle(0, 0, R, Path.Direction.CW);
    }

    private float microphoneLevel;
    void microphoneLevel(float level){microphoneLevel=level;invalidate();}
    void state(int value) {
        state = value;
        invalidate();
    }

    private static float ease(float x) { return x * x * (3f - 2f * x); }

    @Override protected void onDraw(Canvas canvas) {
        float size = Math.min(getWidth(), getHeight());
        if (size <= 0) return;
        long now = android.os.SystemClock.uptimeMillis();
        float dt = last == 0 ? 0f : Math.min(.05f, (now - last) * .001f);
        last = now;
        float target = state == 3 ? 1f : state == 1 ? .45f+microphoneLevel*.55f : state == 2 ? .55f : .22f;
        level += (target - level) * .09f;
        phase += animate ? dt * (.5f + level * 1.9f) : 0f;
        float seconds = (now % 600000L) * .001f;

        canvas.save();
        canvas.translate(getWidth() / 2f, getHeight() / 2f);
        canvas.scale(size / 200f, size / 200f);
        float breathe = animate ? 1f + (float) Math.sin(seconds * 1.6f) * (.012f + level * .02f) : 1f;
        canvas.scale(breathe, breathe);

        // halo
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(halo);
        paint.setAlpha(Math.round(120 + level * 135));
        canvas.drawCircle(0, 0, 100, paint);

        // corpo
        paint.setAlpha(255);
        paint.setShader(body);
        canvas.drawCircle(0, 0, R, paint);

        // luzes fluidas dentro da esfera
        canvas.save();
        canvas.clipPath(clip);
        float amp = 16f + level * 14f;
        blob(canvas, blobBlue, (float) Math.cos(phase) * amp, (float) Math.sin(phase * 1.3f) * amp * .8f, .56f + level * .1f);
        blob(canvas, blobViolet, (float) Math.cos(phase * .8f + 2.1f) * amp, (float) Math.sin(phase * 1.1f + 1.4f) * amp, .5f + level * .1f);
        blob(canvas, blobPink, (float) Math.cos(phase * 1.2f + 4.2f) * amp * .9f, (float) Math.sin(phase * .9f + 3.3f) * amp, .38f + level * .12f);
        if(state==1 || state==2){
            paint.setShader(null);paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);
            for(int k=0;k<9;k++){
                float offset=(k-4)*1.7f;
                float sway=(float)Math.sin(phase+k*.10f)*9;
                paint.setColor(k%2==0?0x9555e8ff:0x998f7aff);paint.setStrokeWidth(k==4?2.8f:1f);
                ribbon.reset();ribbon.moveTo(-39+offset,51);
                ribbon.cubicTo(-74,4+sway,52,-4+sway,28+offset,-56);
                canvas.drawPath(ribbon,paint);
            }
            paint.setStyle(Paint.Style.FILL);
        }
        if (state == 3) {
            paint.setShader(null);
            paint.setColor(0xe6ffffff);
            paint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 5; i++) {
                float h = 6f + (float) (Math.sin(seconds * 9f + i * 1.25f) * .5f + .5f) * 26f;
                oval.set(-27f + i * 12f, -h / 2f, -21f + i * 12f, h / 2f);
                canvas.drawRoundRect(oval, 3f, 3f, paint);
            }
        }
        // brilho especular de vidro
        paint.setShader(shine);
        oval.set(-38, -52, 38, -14);
        canvas.drawOval(oval, paint);
        canvas.restore();

        // borda de vidro
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.4f);
        paint.setColor(0x80dcecff);
        canvas.drawCircle(0, 0, R, paint);

        // ondas ao ouvir/falar
        if (state == 1 || state == 3) {
            for (int k = 0; k < 3; k++) {
                float t = (seconds * (state == 3 ? .7f : .45f) + k / 3f) % 1f;
                float e = ease(t);
                paint.setStrokeWidth(1.6f);
                paint.setColor(((int) ((1f - e) * 110) << 24) | (state == 1 ? 0x8cffe2 : 0xa8d4ff));
                canvas.drawCircle(0, 0, R + 3 + e * 34f, paint);
            }
        }
        // arco ao pensar
        if (state == 2) {
            paint.setStrokeWidth(3f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(0xd0a7d3ff);
            oval.set(-R - 9, -R - 9, R + 9, R + 9);
            canvas.drawArc(oval, seconds * 220f % 360f, 80f, false, paint);
            paint.setColor(0x70c9a8ff);
            canvas.drawArc(oval, seconds * 220f % 360f + 180f, 50f, false, paint);
            paint.setStrokeCap(Paint.Cap.BUTT);
        }
        canvas.restore();
        paint.setShader(null);
        if (animate) postInvalidateOnAnimation();
    }

    private void blob(Canvas canvas, Shader shader, float x, float y, float scale) {
        paint.setShader(shader);
        paint.setStyle(Paint.Style.FILL);
        canvas.save();
        canvas.translate(x, y);
        canvas.scale(scale, scale);
        canvas.drawCircle(0, 0, 100, paint);
        canvas.restore();
    }
}
