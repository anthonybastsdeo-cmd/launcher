package com.aurora.launcher;

public final class SpringTrackTest {
    static int n;
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError("falhou: " + what); n++; }

    static SpringTrack track(float omega, float zeta, float x, float v, float target) {
        SpringTrack t = new SpringTrack().tune(omega, zeta);
        t.set(x, v);
        t.retarget(target);
        return t;
    }

    public static void main(String[] args) {
        // 1. Crítico: monotônico, sem ultrapassar, assenta.
        for (float hz : new float[]{30, 60, 90, 120, 144}) {
            SpringTrack t = track(26, SpringTrack.CRITICAL, 0, 0, 1);
            float last = 0;
            for (int i = 0; i < hz * 2; i++) {
                t.step(1 / hz);
                check(Float.isFinite(t.x()) && t.x() <= 1.0001f && t.x() >= last - 1e-6f, "monotonico " + hz);
                last = t.x();
            }
            check(t.settled(), "assenta " + hz);
        }
        // 2. Independência de taxa de quadros (60 Hz vs 120 Hz) com velocidade inicial.
        SpringTrack a = track(38.6f, .573f, .2f, 1.5f, 1), b = track(38.6f, .573f, .2f, 1.5f, 1);
        for (int i = 0; i < 30; i++) a.step(1 / 60f);
        for (int i = 0; i < 60; i++) b.step(1 / 120f);
        check(Math.abs(a.x() - b.x()) < 1e-4f && Math.abs(a.v() - b.v()) < 1e-2f, "frame-rate");
        // 3. Continuidade de velocidade ao redirecionar (abrir -> fechar no meio).
        SpringTrack c = track(38.6f, .573f, 0, 0, 1);
        for (int i = 0; i < 9; i++) c.step(1 / 120f);
        float x0 = c.x(), v0 = c.v();
        check(v0 > 0.5f, "esta em movimento");
        c.tune(22, SpringTrack.CRITICAL);
        c.retarget(0);
        check(c.x() == x0 && c.v() == v0, "retarget preserva estado");
        c.step(1 / 240f);
        float dv = Math.abs(c.v() - v0);
        check(dv < 22 * 22 * 1.2f * (1 / 240f) + 2 * 22 * Math.abs(v0) * (1 / 240f) + 1e-3f, "velocidade continua (sem salto)");
        // 4. stopAtTarget nunca ultrapassa, mesmo com velocidade alta em direção ao alvo.
        SpringTrack d = track(22, SpringTrack.CRITICAL, 0.5f, -40f, 0);
        d.stopAtTarget = true;
        for (int i = 0; i < 240; i++) { d.step(1 / 120f); check(d.x() >= -1e-6f, "nao passa do alvo"); }
        check(d.x() == 0 && d.settled(), "para no alvo");
        // 5. Subamortecido ultrapassa ~11% (mesma sensação da abertura original).
        SpringTrack e = new SpringTrack().fromResponse(7.296f, 10.45f, .33f);
        e.set(0, 0); e.retarget(1);
        float peak = 0;
        for (int i = 0; i < 120; i++) { e.step(1 / 240f); peak = Math.max(peak, e.x()); }
        check(peak > 1.08f && peak < 1.14f, "overshoot da abertura " + peak);
        // 6. Equivale à resposta de FlowMath.response até a cauda (0.82).
        SpringTrack f = new SpringTrack().fromResponse(7.296f, 10.45f, .33f);
        f.set(0, 0); f.retarget(1);
        for (int i = 1; i <= 198; i++) {
            f.step(1 / 600f);
            float t = i / 600f / .33f;
            if (t <= .8f) check(Math.abs(f.x() - FlowMath.response(t, 7.296f, 10.45f)) < .01f, "igual a FlowMath.response");
        }
        // 7. Robustez: dt inválido, alvo igual ao ponto atual, valores extremos.
        SpringTrack g = track(30, .8f, 0, 0, 0);
        g.step(Float.NaN); g.step(-1); g.step(10f);
        check(g.settled() && Float.isFinite(g.x()), "dt invalido");
        SpringTrack h = track(30, .82f, 0, 40f, 0);
        for (int i = 0; i < 600; i++) { h.step(1 / 120f); check(Float.isFinite(h.x()) && Math.abs(h.x()) < 5, "estavel"); }
        check(h.settled(), "velocidade extrema assenta");
        System.out.println(n + " verificações de SpringTrack aprovadas.");
    }
}
