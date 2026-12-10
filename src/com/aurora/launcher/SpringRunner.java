package com.aurora.launcher;

import android.view.Choreographer;

/** Executa um SpringTrack quadro a quadro (Choreographer). Interrompível: stop() preserva posição e velocidade. */
final class SpringRunner implements Choreographer.FrameCallback {
    interface Listener {
        void onFrame(float x);
        void onEnd();
    }

    final SpringTrack track = new SpringTrack();
    private final Listener listener;
    private boolean running;
    private long lastFrame, firstFrame;
    /** Segurança: nenhuma animação passa deste tempo, mesmo se a mola não assentar. */
    private float maxSeconds = 1.6f;

    SpringRunner(Listener listener) { this.listener = listener; }

    boolean running() { return running; }

    void maxSeconds(float seconds) { maxSeconds = seconds; }

    /** Inicia (ou redireciona) rumo a "to", mantendo a velocidade atual da mola. */
    void start(float to) {
        track.retarget(to);
        stop();
        running = true;
        firstFrame = lastFrame = 0;
        Choreographer.getInstance().postFrameCallback(this);
    }

    /** Congela no valor atual; a velocidade fica em track.v() para um eventual redirecionamento. */
    void stop() {
        running = false;
        Choreographer.getInstance().removeFrameCallback(this);
        lastFrame = firstFrame = 0;
    }

    @Override public void doFrame(long now) {
        if (!running) return;
        if (firstFrame == 0) firstFrame = now;
        float dt = lastFrame == 0 ? 1f / 120f : Math.max(0f, (now - lastFrame) * 1e-9f);
        lastFrame = now;
        track.step(dt);
        boolean end = track.settled() || (now - firstFrame) * 1e-9f > maxSeconds;
        if (end) track.snap();
        listener.onFrame(track.x());
        if (end) {
            running = false;
            lastFrame = firstFrame = 0;
            listener.onEnd();
        } else {
            Choreographer.getInstance().postFrameCallback(this);
        }
    }
}
