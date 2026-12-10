package com.aurora.launcher;

import java.util.*;

public final class JarvisLocalBrainTest {
    private static int total;
    private static void check(boolean condition,String name) {
        total++;
        if(!condition)throw new AssertionError(name);
        System.out.println("PASS "+name);
    }
    private static void topic(JarvisLocalBrain brain,String q,String expected) {
        JarvisLocalBrain.Result r=brain.reply(q);
        check(expected.equals(r.topic),q+" -> "+r.topic+" ("+r.source+")");
    }
    public static void main(String[] args) {
        JarvisLocalBrain brain=new JarvisLocalBrain(Collections.emptyList());
        check(brain.topics()>=55,"Knowledge base >=55 topics");
        check(brain.examples()>=170,"Training set >=170 examples");
        topic(brain,"Olá!","Saudação");
        topic(brain,"O que é inteligência artificial?","Inteligência artificial");
        topic(brain,"Explique para mim o que significa a fotossíntese.","Fotossíntese");
        topic(brain,"O que significa FPS?","FPS");
        topic(brain,"Me diga o que é CPU","Processador");
        topic(brain,"Me explique o efeito de vidro translúcido","Liquid Glass");
        topic(brain,"o que é machine learning","Aprendizado de máquina");
        topic(brain,"pode me explicar redes neurais?","Redes neurais");
        topic(brain,"o que é a memória RAM?","RAM");
        topic(brain,"o que é o APK?","APK");
        topic(brain,"como zip vira apk","APK");
        topic(brain,"o que é Python?","Python");
        topic(brain,"me explique as frações","Frações");
        topic(brain,"o que são números primos","Números primos");
        topic(brain,"qual é o ciclo da água?","Ciclo da água");
        topic(brain,"o que é o sistema solar","Sistema Solar");
        topic(brain,"o que você sabe fazer","Capacidades");
        check(brain.reply("Quanto é 12 * 8?").text.endsWith("96"),"multiplication");
        check(brain.reply("calcule (2+3)*4").text.endsWith("20"),"precedence");
        check(brain.reply("2^3^2").text.endsWith("512"),"right associative powers");
        check(brain.reply("-2^2").text.endsWith("-4"),"unary sign precedence");
        check(brain.reply("2^-2").text.endsWith("0,25"),"negative power");
        check(brain.reply("1,5 + 2,5").text.endsWith("4"),"Portuguese decimal");
        check(brain.reply("20% * 80").text.endsWith("16"),"percentage");
        check(brain.reply("1 / 0").text.contains("Não consegui"),"division by zero");
        check(brain.reply("2 + (3*4").text.contains("Não consegui"),"malformed input");
        check(brain.reply("2^9999").text.contains("Não consegui"),"overflow");
        check(brain.reply("calcule 2+2; System.exit(1)").source.contains("sem resposta"),"no code evaluation");
        String deep=String.join("", Collections.nCopies(180,"-"))+"1";
        check(brain.reply(deep).text.contains("Não consegui"),"parser recursion bounded");
        Date when=new GregorianCalendar(2026,Calendar.DECEMBER,2,2,15).getTime();
        check(brain.reply("qual é a data de hoje?",when).text.contains("dezembro de 2026"),"local date");
        check(brain.reply("que horas são agora?",when).text.contains("02:15"),"local time");
        topic(brain,"HTML","HTML");
        check(brain.reply("me dê um exemplo").text.contains("<h1>"),"context follow-up");
        check(brain.reply("conte palavras: Um dois três").text.contains("3 palavras"),"word count");
        check(brain.reply("resuma: A Terra gira em torno do Sol. Ela possui água. O solo tem minerais. As árvores crescem. A água sustenta a vida.").source.contains("Resumo"),"extractive summary");
        check(brain.reply("qual é a previsão de chuva de amanhã em Sambaqui?").topic.isEmpty(),"unknown current weather");
        check(brain.reply("quem ganhou o jogo ontem?").topic.isEmpty(),"unknown current event");
        check(brain.reply("zxqv plmk").topic.isEmpty(),"unknown gibberish");
        check(brain.reply("qual a versão exata do próximo Android?").topic.isEmpty(),"unknown unreleased version");
        List<JarvisLocalBrain.Lesson> lessons=new ArrayList<>();
        lessons.add(new JarvisLocalBrain.Lesson("Qual o nome do meu projeto de programação?","Projeto Azul"));
        JarvisLocalBrain learned=new JarvisLocalBrain(lessons);
        check(learned.examples()==brain.examples()+1,"learning adds a new training example");
        check(learned.reply("Qual é o nome do meu projeto de programação?").text.equals("Projeto Azul"),"learned paraphrase");
        check(learned.reply("qual o nome do meu projeto de programação").source.contains("Memória ensinada"),"learned answer clearly labelled");
        check(!learned.reply("qual projeto de escola").text.equals("Projeto Azul"),"no unrelated memory disclosure");
        JarvisLocalBrain removed=new JarvisLocalBrain(Collections.emptyList());
        check(!removed.reply("Qual o nome do meu projeto de programação?").text.equals("Projeto Azul"),"removed lesson no longer available");
        System.out.println("ALL "+total+" TESTS PASSED; "+brain.topics()+" topics, "+brain.examples()+" examples.");
    }
}
