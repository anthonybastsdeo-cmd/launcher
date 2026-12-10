package com.aurora.launcher;

/** Testes locais dos níveis adaptativos de qualidade do vidro (GlassTuning).
 * Roda sem Android: java -cp classes com.aurora.launcher.GlassTuningTest */
public final class GlassTuningTest {
    private static int checks;
    private static void check(boolean valid){
        if(!valid)throw new AssertionError("glass tuning "+(checks+1));
        checks++;
    }
    public static void main(String[] args){
        // Nomes cobrem todos os níveis e valores fora de faixa.
        for(int level=0;level<=4;level++)check(!GlassTuning.levelName(level).isEmpty());
        check(GlassTuning.levelName(9).equals("Alto"));

        // Classe de dispositivo: A15 4G (totalMem ~3.6-4 GB) deve ficar no nível 3 (alto).
        check(GlassTuning.forDevice(3.6f,4)==3);
        check(GlassTuning.forDevice(4f,4)==3);
        // Teto do usuário é respeitado: qualidade 2 nunca passa de 2.
        check(GlassTuning.forDevice(8f,2)==2);
        check(GlassTuning.forDevice(3.6f,1)==1);
        // RAM baixa cai para níveis leves.
        check(GlassTuning.forDevice(2f,4)==1);
        check(GlassTuning.forDevice(3f,4)==2);
        // 6 GB ou mais liberam o nível máximo.
        check(GlassTuning.forDevice(6f,4)==4);
        check(GlassTuning.forDevice(12f,4)==4);
        // Cap de nível inválido é sanitizado.
        check(GlassTuning.forDevice(8f,99)==4);
        check(GlassTuning.forDevice(8f,-3)==0);

        // Ajuste dinâmico: economia de energia reduz, nunca abaixo de 1.
        check(GlassTuning.adjust(4,true,false)==2);
        check(GlassTuning.adjust(1,true,false)==1);
        check(GlassTuning.adjust(4,false,true)==3);
        check(GlassTuning.adjust(2,true,true)==1);
        check(GlassTuning.adjust(0,false,false)==1);

        // Perda é monotônica: níveis maiores perdem menos.
        for(int level=0;level<4;level++)check(GlassTuning.loss(level)>=GlassTuning.loss(level+1));
        check(GlassTuning.loss(0)==1f&&GlassTuning.loss(4)==0f);

        // Blur: com nível alto e blur zero continua zero; com blur pedido, nunca abaixo do piso.
        check(GlassTuning.blurFor(0f,3)==0f);
        check(GlassTuning.blurFor(0f,1)==0f);
        check(GlassTuning.blurFor(16f,1)>=2f);
        check(GlassTuning.blurFor(16f,4)==16f);
        check(GlassTuning.blurFor(16f,1)<=GlassTuning.blurFor(16f,3));

        // Refração: piso não-zero quando o usuário pediu refração; zero continua zero.
        check(GlassTuning.refractionFor(0f,1)==0f);
        check(GlassTuning.refractionFor(40f,1)>=6f);
        check(GlassTuning.refractionFor(40f,4)==40f);
        check(GlassTuning.refractionFor(30f,1)<=GlassTuning.refractionFor(30f,3));

        // Dispersão cromática só nos níveis altos (exige quality>=3 no LensApi).
        check(GlassTuning.chromaFor(.2f,3)==.2f);
        check(GlassTuning.chromaFor(.2f,2)==0f);

        // Banda de borda: dentro dos limites do slider (2..30 dp).
        check(GlassTuning.bandFor(2f,1)>=2f);
        check(GlassTuning.bandFor(30f,1)<=30f);
        check(GlassTuning.bandFor(16f,4)==16f);

        // Percurso A15 4G em economia de energia: nível 3 -> 1, refração e blur
        // continuam ativos (vidro não desliga), dispersão desligada.
        int level=GlassTuning.adjust(GlassTuning.forDevice(3.6f,4),true,false);
        check(level==1);
        check(GlassTuning.refractionFor(30f,level)>0f);
        check(GlassTuning.blurFor(8f,level)>=2f);
        check(GlassTuning.chromaFor(.08f,level)==0f);

        System.out.println(checks+" verificações de qualidade adaptativa do vidro aprovadas.");
    }
}
