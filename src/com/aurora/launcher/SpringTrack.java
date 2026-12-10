package com.aurora.launcher;

/**
 * Mola 1D de passo fechado (usa FlowMath.State) que mantém posição E velocidade ao mudar de alvo.
 * Sem dependência do Android: é a parte testável em JVM.
 * Parâmetros: omega = frequência natural (rad/s), zeta = razão de amortecimento
 * (zeta &lt; 1 ultrapassa o alvo; zeta &gt;= 1 assenta sem ultrapassar).
 */
final class SpringTrack {
    /** Amortecimento "crítico" seguro: um pouco acima de 1 evita o ramo degenerado do solver. */
    static final float CRITICAL = 1.02f;

    private final FlowMath.State state = new FlowMath.State();
    float target;
    float omega = 24f, zeta = CRITICAL;
    /** Se verdadeiro, o valor para exatamente ao alcançar o alvo, sem passar dele. */
    boolean stopAtTarget;
    float restDelta = .0008f, restSpeed = .02f;

    float x() { return state.x; }
    float v() { return state.v; }

    SpringTrack tune(float omega, float zeta) {
        this.omega = Math.max(1f, omega);
        this.zeta = Math.max(.2f, zeta);
        return this;
    }

    /** Equivalente à resposta normalizada de FlowMath.response(decay, turns) dispersa em "seconds". */
    SpringTrack fromResponse(float decay, float turns, float seconds) {
        float natural = (float) Math.hypot(decay, turns);
        return tune(natural / Math.max(.05f, seconds), decay / natural);
    }

    SpringTrack set(float x, float v) { state.x = x; state.v = v; return this; }

    /** Muda o alvo sem tocar na posição nem na velocidade: é isso que dá continuidade ao movimento. */
    void retarget(float newTarget) { target = newTarget; }

    void step(float dt) {
        if (!Float.isFinite(dt) || dt <= 0) return;
        float before = state.x - target;
        state.step(target, Math.min(dt, .05f), omega * omega, 2f * zeta * omega);
        float after = state.x - target;
        if (stopAtTarget && before != 0 && before * after <= 0) { state.x = target; state.v = 0; }
    }

    boolean settled() {
        return Math.abs(state.x - target) < restDelta && Math.abs(state.v) < restSpeed;
    }

    void snap() { state.x = target; state.v = 0; }

    static float clamp(float value, float min, float max) { return Math.max(min, Math.min(max, value)); }
}
