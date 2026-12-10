package com.aurora.launcher;

public class JarvisProfileTest {
    static void check(boolean yes){if(!yes)throw new AssertionError();}
    public static void main(String[] args){
        JarvisStudyProfile p=new JarvisStudyProfile();
        check(p.favorite().isEmpty());
        check(p.observe("O que é crase?"));
        check(p.observe("Quando usar crase?"));
        check(p.observe("O que é um buraco negro?"));
        check(p.favorite().equals("Crase"));
        String data=p.encode();
        check(!data.contains("?") && !data.contains("Quando"));
        JarvisStudyProfile restored=JarvisStudyProfile.decode(data);
        check(restored.review().contains("Vou à escola"));
        check(!p.observe("qual é minha senha?"));
        check(!p.observe("meu email é aluno@example.com"));
        check(data.equals(p.encode()));
        check(JarvisStudyProfile.decode("frase qualquer\t12\nCrase\t-1").favorite().isEmpty());
        check(JarvisPassage.find("Onde começa a trilha azul?", "O parque abre cedo. A trilha azul começa no lago.").equals("A trilha azul começa no lago."));
        check(JarvisPassage.find("Quanto custa a bicicleta?", "O parque abre cedo.").isEmpty());
        System.out.println("13 verificações de aprendizado aprovadas.");
    }
}
