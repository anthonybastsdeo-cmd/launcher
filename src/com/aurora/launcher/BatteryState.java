package com.aurora.launcher;

/** Cor e texto do estado da bateria, sem depender do Android. */
final class BatteryState {
    private BatteryState() {}

    static int color(int percent, boolean charging) {
        if (charging) return 0xff71d7ab;
        if (percent <= 15) return 0xffee877f;
        if (percent <= 30) return 0xffffc266;
        return 0xfff2f6ff;
    }

    static String text(int percent, boolean charging, boolean full) {
        if (full) return "Carga completa";
        if (charging) return "Carregando";
        if (percent <= 15) return "Bateria baixa";
        return "Em uso";
    }
}
