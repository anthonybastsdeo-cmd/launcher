package com.aurora.launcher;

import java.util.*;

public final class JarvisSmartTest {
    private static int count=0;
    private static void check(boolean pass,String name){count++;if(!pass)throw new AssertionError(name);System.out.println("PASS "+name);}
    private static void action(String q,JarvisDeviceIntent.Action expected,String target){
        JarvisDeviceIntent intent=JarvisDeviceIntent.read(q);
        check(intent!=null&&intent.action==expected&&intent.target.equals(target),q+" → "+expected+" "+target);
    }
    private static void research(String q,JarvisResearchIntent.Source expected,String topic){
        JarvisResearchIntent r=JarvisResearchIntent.explicit(q);
        check(r!=null&&r.source==expected&&r.topic.equals(topic),q+" → "+expected);
    }
    private static void study(String q,String topic){
        JarvisLocalBrain.Result r=JarvisLearningCatalog.lookup(q);
        check(r!=null&&r.topic.equals(topic),q+" → "+topic);
    }
    public static void main(String[] args){
        check(JarvisLearningCatalog.count()>=90,"Supplemental library contains at least 90 curated topics");
        check(JarvisLearningCatalog.samples()>=200,"Supplemental library training aliases");
        study("Jarvis me explique o que é a tabela periódica","Tabela periódica");
        study("O que é um buraco negro?","Buracos negros");
        study("Como funciona a regra de três?","Regra de três");
        study("pode explicar o que significa o github","GitHub");
        study("diga o conceito de DNA","DNA");
        study("me explique sobre a quantização","Quantização de IA");
        check(JarvisLearningCatalog.isFollowup("me dê um exemplo"),"Example is a follow-up");
        check(JarvisLearningCatalog.lookup("qual o resultado de ontem na loteria")==null,"Unknown topics stay unknown");
        action("Jarvis, abrir YouTube",JarvisDeviceIntent.Action.APP,"youtube");
        action("Abra o WhatsApp",JarvisDeviceIntent.Action.APP,"whatsapp");
        action("Abre o aplicativo Calculadora",JarvisDeviceIntent.Action.APP,"calculadora");
        action("Pode abrir o Wi-Fi por favor?",JarvisDeviceIntent.Action.APP,"wi fi");
        action("Mostrar aplicativos instalados",JarvisDeviceIntent.Action.APPS,"");
        action("Qual é a bateria?",JarvisDeviceIntent.Action.BATTERY_INFO,"");
        action("RAM disponível",JarvisDeviceIntent.Action.MEMORY_INFO,"");
        action("Informações do aparelho",JarvisDeviceIntent.Action.DEVICE_INFO,"");
        action("Comandos do Jarvis",JarvisDeviceIntent.Action.GUIDE,"");
        check(JarvisDeviceIntent.read("Como abrir YouTube?")==null,"Question does not launch app");
        check(JarvisDeviceIntent.read("Não abrir YouTube")==null,"Negated request does not launch");
        check(JarvisDeviceIntent.read("Explique abrir aplicativos")==null,"Description is not a command");
        action("Jarvis, ativar o Wi-Fi",JarvisDeviceIntent.Action.ACTIVATE,"wi fi");
        action("Ligue o Bluetooth",JarvisDeviceIntent.Action.ACTIVATE,"bluetooth");
        check(JarvisDeviceIntent.read("Ativar localização").availableOffline(),"System settings available offline");
        check(JarvisDeviceIntent.read("Abrir câmera").availableOffline(),"App launch available offline");
        check(!JarvisDeviceIntent.read("RAM disponível").availableOffline(),"No offline RAM queries");
        check(!JarvisDeviceIntent.read("Comandos").availableOffline(),"No offline command listing");
        check(JarvisDeviceIntent.read("Não ativar Wi-Fi")==null,"Negation ignored");
        List<String> installed=Arrays.asList("YouTube","YouTube Music","WhatsApp","Configurações","Câmera","Calculadora");
        check(JarvisDeviceIntent.match("Youtube",installed).equals(Arrays.asList(0)),"Exact match wins over prefix");
        check(JarvisDeviceIntent.match("you",installed).equals(Arrays.asList(0,1)),"Ambiguous prefix requires selection");
        check(JarvisDeviceIntent.match("ca",installed).isEmpty(),"Short prefix is not guessed");
        check(JarvisDeviceIntent.match("camera",installed).equals(Arrays.asList(4)),"Accent-insensitive matching");
        check(JarvisDeviceIntent.match("app inexistente",installed).isEmpty(),"Missing app");
        research("Jarvis, pesquisar na Wikipédia sobre fotossíntese",JarvisResearchIntent.Source.WIKIPEDIA,"fotossíntese");
        research("Pesquisar na NASA sobre Marte",JarvisResearchIntent.Source.NASA,"Marte");
        research("Buscar artigos sobre energia solar",JarvisResearchIntent.Source.SCIENCE,"energia solar");
        research("Consultar IBGE sobre São João Batista SC",JarvisResearchIntent.Source.IBGE,"São João Batista SC");
        check(JarvisResearchIntent.of("O que é um ecossistema?").topic.equals("um ecossistema"),"General topic extraction");
        check(JarvisResearchIntent.explicit("qual o significado de calor")==null,"Ordinary question remains ordinary");
        check(!JarvisResearchIntent.canSend("email@exemplo.com"),"Private identifiers not submitted");
        check(!JarvisResearchIntent.canSend("https://example.com"),"Untrusted URL never fetched");
        check(!JarvisResearchIntent.canSendAutomatically("qual meu endereço"),"Personal query stays local");
        check(JarvisResearchIntent.canSendAutomatically("o que é a revolução industrial"),"General educational subject may use lookup");
        JarvisLocalBrain brain=new JarvisLocalBrain(Collections.emptyList());
        check(brain.reply(JarvisSpokenMath.translate("Calcule 12 vezes 8")).text.endsWith("96"),"Spoken multiplication");
        check(brain.reply(JarvisSpokenMath.translate("Quanto é três mais cinco")).text.endsWith("8"),"Spoken number words");
        check(brain.reply(JarvisSpokenMath.translate("Calcule 20 por cento de 80")).text.endsWith("16"),"Spoken percentage");
        check(brain.reply(JarvisSpokenMath.translate("Quanto é 20 dividido por 4")).text.endsWith("5"),"Spoken division");
        check(JarvisSpokenMath.translate("como funciona a multiplicação").equals("como funciona a multiplicação"),"Ordinary text unchanged");
        System.out.println("ALL "+count+" SMART TESTS PASSED. TOTAL TOPICS "+(brain.topics()+JarvisLearningCatalog.count())+"; ALIASES "+(brain.examples()+JarvisLearningCatalog.samples()));
    }
}
