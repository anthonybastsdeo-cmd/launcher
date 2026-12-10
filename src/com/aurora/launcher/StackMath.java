package com.aurora.launcher;

/** Decisões do gesto da pilha de widgets, sem depender do Android. */
final class StackMath {
    private StackMath() {}

    /** Sentido do arraste: +1 leva ao próximo (dedo sobe), -1 ao anterior, 0 parado. */
    static int direction(float offset) {
        return offset < 0 ? 1 : offset > 0 ? -1 : 0;
    }

    /** Conclui a troca se passou de um terço da altura ou se o gesto foi rápido no mesmo sentido. */
    static boolean commit(float offset, float height, float velocityY, float fastPixelsPerSecond) {
        if (offset == 0 || height <= 0) return false;
        float progress = Math.abs(offset) / height;
        boolean fast = Math.abs(velocityY) > fastPixelsPerSecond && (velocityY < 0 ? 1 : -1) == direction(offset);
        return progress > .32f || fast;
    }

    /** Posição do cartão que entra: começa fora da área e chega a 0 conforme o dedo avança. */
    static float incomingTranslation(float offset, float height) {
        float progress = Math.min(1f, Math.abs(offset) / Math.max(1f, height));
        return direction(offset) * height * (1f - progress);
    }
}
