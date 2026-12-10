package com.aurora.launcher;

import android.view.animation.Interpolator;

/** Mola amortecida (estilo iOS): sobe rápido, passa um pouco do alvo e assenta. */
final class Spring implements Interpolator {
    private final float decay;
    private final float turns;

    Spring() { this(6.5f, 9.5f); }

    Spring(float decay, float turns) {
        this.decay = decay;
        this.turns = turns;
    }

    float decay() { return decay; }

    float turns() { return turns; }

    @Override public float getInterpolation(float t) {
        return FlowMath.response(t,decay,turns);
    }
}
