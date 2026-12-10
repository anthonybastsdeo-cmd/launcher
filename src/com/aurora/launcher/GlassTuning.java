package com.aurora.launcher;

/** Níveis adaptativos de qualidade do vidro, calculados por classe de dispositivo.
 * Lógica pura, sem dependência do Android, para rodar nos testes locais.
 * Alvo de referência: Galaxy A15 4G com 4 GB de RAM (classe média).
 * Nível resultante: 0 = mínimo, 1 = leve, 2 = médio, 3 = alto, 4 = máximo. */
final class GlassTuning {
    private GlassTuning(){}

    /** Limiar de RAM total (GB) acima do qual o nível máximo é liberado. */
    static final float MID_RAM_GB = 6f;

    /** Perdas aplicadas quando algo força o nível para baixo. Índice = nível final. */
    private static final float[] LEVEL_LOSS = {1f, .62f, .38f, .18f, 0f};

    static String levelName(int level){
        switch (level){
            case 0: return "Mínimo";
            case 1: return "Leve";
            case 2: return "Médio";
            case 3: return "Alto";
            case 4: return "Máximo";
            default: return "Alto";
        }
    }

    /** Classe-base: aparelhos de 4 GB (Galaxy A15 4G) ficam no nível alto;
     * 6 GB ou mais desbloqueiam o máximo. RAM de até 3 GB cai para o nível leve. */
    static int forDevice(float totalRamGb, float maxLevel){
        float cap = Math.max(0f, Math.min(4f, maxLevel));
        if (totalRamGb <= 2f) return (int) Math.min(1f, cap);
        if (totalRamGb <= 3f) return (int) Math.min(2f, cap);
        if (totalRamGb < MID_RAM_GB) return (int) Math.min(3f, cap);
        return (int) Math.min(4f, cap);
    }

    /** Ajuste dinâmico por carga: economia de energia e estabilidade térmica
     * reduzem o nível, mas nunca abaixo de 1 enquanto o vidro está ativo,
     * para não desligar a refração por completo em fones intermediários. */
    static int adjust(int level, boolean powerSave, boolean thermalStress){
        int tuned = level;
        if (powerSave) tuned -= 2;
        if (thermalStress) tuned -= 1;
        return Math.max(1, Math.min(4, tuned));
    }

    /** Fator de perda proporcional ao nível (usado para escalar blur/refração). */
    static float loss(int level){
        return LEVEL_LOSS[Math.max(0, Math.min(4, level))];
    }

    /** Blur efetivo em dp: preserva o mínimo perceptível de difusão nos níveis baixos. */
    static float blurFor(float userBlurDp, int level){
        float floor = level >= 3 ? 4f : 2f;
        float scaled = userBlurDp * (1f - loss(level) * .75f);
        return Math.max(userBlurDp > 0 ? floor : 0f, Math.min(16f, scaled));
    }

    /** Refração efetiva: nunca zera quando o usuário pediu refração, mesmo no nível 1. */
    static float refractionFor(float userRefraction, int level){
        float floor = userRefraction > 0 ? 6f : 0f;
        return Math.max(floor, userRefraction * (1f - loss(level) * .5f));
    }

    /** Dispersão cromática só compensa o custo nos níveis altos (exigem quality>=3). */
    static float chromaFor(float userChroma, int level){
        return level >= 3 ? userChroma : 0f;
    }

    /** Espessura da faixa de borda (band) que recebe a distorção óptica. */
    static float bandFor(float userHeightDp, int level){
        float scaled = userHeightDp * (1f - loss(level) * .55f);
        return Math.max(2f, Math.min(30f, scaled));
    }
}
