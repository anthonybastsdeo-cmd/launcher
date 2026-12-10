package com.aurora.launcher;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;

/**
 * Material de vidro compartilhado do AURA. Cada tipo ajusta o véu e o escurecimento de
 * LiquidSurface: o papel de parede continua visível através do vidro e o texto continua legível
 * em fotos claras e escuras. Respeita "reduzir transparência" (vidro vira sólido, sem sombra).
 */
final class GlassKit {
    static final int DOCK = 1, MENU = 2, LOCK = 3, CONTROL = 4, TILE = 5, LIBRARY = 6;

    private GlassKit() {}

    static int tone(int kind) {
        switch (kind) {
            case DOCK: return 0xff304551;
            case MENU: return 0xff202d40;
            case CONTROL: return 0xff26394f;
            case TILE: return 0xff374957;
            default: return 0xff2c384e;
        }
    }

    static int strength(int kind) {
        switch (kind) {
            case DOCK: return 28;
            case MENU: return 64;
            case CONTROL: return 50;
            case TILE: return 36;
            default: return 42;
        }
    }

    /** Fundo de vidro sobre o papel de parede, com sombra curta. */
    static void attach(View host, ImageView wallpaper, int radiusDp, int kind, boolean interactive) {
        LiquidSurface.attach(host, wallpaper, radiusDp, tone(kind), strength(kind), interactive, kind);
        lift(host, kind);
    }

    /** Fundo de vidro para janelas e folhas sem acesso direto ao papel de parede. */
    static Drawable surface(Context context, int radiusDp, int kind) {
        return LiquidSurface.material(context, radiusDp, tone(kind), strength(kind), kind);
    }

    static Drawable librarySurface(Context context, int radius, int kind) {
        if (context.getSharedPreferences("aurora", 0).getBoolean("amoledPanels", false)) {
            return AuraPalette.solid(context, 0xff181c23, radius);
        }
        if (context.getSharedPreferences("aurora", 0).getInt("panelStyle", 0) != 0) {
            return PanelMaterial.surface(context, radius);
        }
        return LiquidSurface.material(context, radius, 0xff424242, kind == MENU ? 60 : 32, LIBRARY);
    }

    static Drawable libraryButton(Context context, int radius, int kind) {
        return new RippleDrawable(ColorStateList.valueOf(0x30ffffff),
                librarySurface(context, radius, kind), AuraPalette.solid(context, -1, radius));
    }

    /** Sombra curta e suave. Sem sombra quando a transparência está reduzida. */
    static void lift(View host, int kind) {
        Context context = host.getContext();
        if (GlassAppearance.mode(context) == GlassAppearance.OPAQUE) return;
        float density = context.getResources().getDisplayMetrics().density;
        host.setElevation(density * (kind == DOCK ? 2f : kind == MENU ? 6f : 3f));
        host.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        host.setClipToOutline(false);
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            host.setOutlineAmbientShadowColor(0x26000000);
            host.setOutlineSpotShadowColor(0x59050c18);
        }
    }
}
