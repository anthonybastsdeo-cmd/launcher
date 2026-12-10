package com.aurora.launcher;

import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.widget.ImageView;

/** Véu azul-marinho da tela de bloqueio: escurece só onde há texto e só o necessário para o papel de parede claro, escuro ou cheio de detalhes. */
final class LockScrim {
    private static final int NAVY = 0x000b1424;
    private LockScrim() {}

    /** Brilho médio (0..1) da região onde o relógio fica. 0,35 quando não há imagem. */
    static float luma(ImageView wallpaper, int position) {
        Drawable drawable = wallpaper == null ? null : wallpaper.getDrawable();
        if (!(drawable instanceof BitmapDrawable)) return .35f;
        Bitmap bitmap = ((BitmapDrawable) drawable).getBitmap();
        if (bitmap == null || bitmap.isRecycled()) return .35f;
        WallpaperTone tone = WallpaperTone.of(bitmap);
        float y = position == 0 ? .2f : position == 2 ? .75f : .45f;
        float sum = 0;
        float[] xs = {.15f, .35f, .5f, .65f, .85f};
        for (float x : xs) sum += WallpaperTone.luminance(tone.at(x, y));
        return Math.max(0f, Math.min(1f, sum / xs.length));
    }

    private static int color(float alpha) {
        return (Math.max(0, Math.min(255, Math.round(alpha))) << 24) | NAVY;
    }

    /** A light veil over the library. Recompute only when the wallpaper changes. */
    static Drawable library(ImageView wallpaper) {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x23000000, 0x18000000, 0x28000000}) {
            private Drawable sampled;
            @Override public void draw(android.graphics.Canvas canvas) {
                Drawable current = wallpaper == null ? null : wallpaper.getDrawable();
                if (current != sampled) {
                    sampled = current;
                    setColors(new int[]{neutral(16 + 70 * luma(wallpaper, 0)),
                            neutral(12 + 82 * luma(wallpaper, 1)), neutral(22 + 82 * luma(wallpaper, 2))});
                }
                super.draw(canvas);
            }
        };
    }

    private static int neutral(float alpha) { return Math.round(alpha) << 24; }

    static GradientDrawable build(float luma, int position) {
        float clock = 20 + luma * 105;      // sobre o relógio: de leve a firme
        float soft = clock * .3f;
        float base = 70 + luma * 60;        // atrás dos atalhos e do botão de entrada
        int top = position == 0 ? color(clock) : position == 1 ? color(clock * .45f) : color(soft);
        int mid = position == 1 ? color(clock) : position == 2 ? color(clock * .55f) : color(soft);
        int bottom = position == 2 ? color(Math.max(clock, base)) : color(base);
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, mid, bottom});
    }
}
