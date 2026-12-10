package com.aurora.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.view.View;

/** Ícone de lanterna e acionamento do flash (não pede permissão de câmera). */
final class TorchGlyph extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final float density;

    TorchGlyph(Context context, int color) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        paint.setColor(color);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight(), unit = Math.min(w, h);
        float cx = w / 2f;
        paint.setStyle(Paint.Style.FILL);
        box.set(cx - unit * .22f, h * .12f, cx + unit * .22f, h * .34f);   // cabeça
        canvas.drawRoundRect(box, unit * .05f, unit * .05f, paint);
        box.set(cx - unit * .15f, h * .38f, cx + unit * .15f, h * .88f);   // corpo
        canvas.drawRoundRect(box, unit * .07f, unit * .07f, paint);
        paint.setColor(0xff1b2a3d);
        box.set(cx - unit * .05f, h * .5f, cx + unit * .05f, h * .62f);    // botão
        canvas.drawRoundRect(box, unit * .05f, unit * .05f, paint);
        paint.setColor(0xffffffff);
    }

    private static boolean on;

    /** Liga ou desliga o flash. Devolve false se o aparelho não tem lanterna. */
    static boolean toggle(Context context) {
        try {
            CameraManager manager = context.getSystemService(CameraManager.class);
            if (manager == null) return false;
            for (String id : manager.getCameraIdList()) {
                CameraCharacteristics info = manager.getCameraCharacteristics(id);
                Boolean flash = info.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                Integer facing = info.get(CameraCharacteristics.LENS_FACING);
                if (Boolean.TRUE.equals(flash) && facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    on = !on;
                    manager.setTorchMode(id, on);
                    return true;
                }
            }
        } catch (CameraAccessException | IllegalArgumentException | SecurityException unavailable) {
            on = false;
        }
        return false;
    }
}
