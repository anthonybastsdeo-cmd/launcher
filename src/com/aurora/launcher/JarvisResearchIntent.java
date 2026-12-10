package com.aurora.launcher;

import java.util.Locale;
import java.util.regex.*;

final class JarvisResearchIntent {
    enum Source { WIKIPEDIA, NASA, SCIENCE, IBGE, MULTIPLE }
    final Source source;
    final String topic;
    private JarvisResearchIntent(Source source,String topic){this.source=source;this.topic=topic;}
    static JarvisResearchIntent explicit(String original){
        String s=original==null?"":original.trim();
        Matcher m=Pattern.compile("(?iu)^(?:jarvis[, ]+)?(?:pesquis(?:ar|e)|busc(?:ar|e)|consult(?:ar|e)|encontr(?:ar|e)|procure|procurar)\\s+(.+)$").matcher(s);
        if(!m.matches())return null;
        return of(m.group(1));
    }
    static JarvisResearchIntent of(String original){
        String s=original==null?"":original.trim();
        Source source=Source.WIKIPEDIA;
        Matcher multiple=Pattern.compile("(?iu)^(?:em )?(?:várias|varias|múltiplas|multiplas|diversas) fontes\\s+(.+)$").matcher(s);
        if(multiple.matches()){
            source=Source.MULTIPLE;s=multiple.group(1);
        }else if(s.matches("(?iu)^(?:na |no |em |a )?nasa(?:\\s+.*)?$")){
            source=Source.NASA;s=s.replaceFirst("(?iu)^(?:na |no |em |a )?nasa\\s*","");
        }else if(s.matches("(?iu)^(?:na |no |em |o )?ibge(?:\\s+.*)?$")){
            source=Source.IBGE;s=s.replaceFirst("(?iu)^(?:na |no |em |o )?ibge\\s*","");
        }else if(s.matches("(?iu)^(?:(?:na |no |em )?(?:crossref|artigos(?: científicos| cientificos)?|pesquisas científicas))(?:\\s+.*)?$")){
            source=Source.SCIENCE;s=s.replaceFirst("(?iu)^(?:na |no |em )?(?:crossref|artigos(?: científicos| cientificos)?|pesquisas científicas)\\s*","");
        }else s=s.replaceFirst("(?iu)^(?:na |em |a )?(?:wikip[eé]dia|wikipedia)\\s*","");
        s=s.replaceFirst("(?iu)^(?:sobre |por |a respeito de )","")
                .replaceFirst("(?iu)^(?:o que (?:é|e|são|sao)|quem (?:é|e|foi)|qual (?:é|e) (?:o|a)|me (?:explique|fale) sobre)\\s+","")
                .replaceAll("[?]+$","").trim();
        return new JarvisResearchIntent(source,s.length()>180?s.substring(0,180).trim():s);
    }
    static boolean canSendAutomatically(String topic){
        if(!canSend(topic))return false;
        String q=JarvisLocalBrain.normalize(topic);
        // Automatically search only general subjects; first-person or personal requests
        // stay on the device and can be reformulated in the explicit search dialog.
        if(q.matches(".*\\b(meu|minha|meus|minhas|comigo|moro|endereco|telefone|senha|chave|cpf|rg|documento|conta pessoal)\\b.*"))
            return false;
        return !q.isEmpty()&&q.split(" ").length<=22;
    }
    static boolean canSend(String topic){
        if(topic==null||topic.length()<2||topic.length()>180)return false;
        // Do not put sensitive identifiers or credentials in public search queries.
        if(topic.contains("@")||topic.matches("(?s).*https?://.*")||topic.matches("(?s).*\\d{3}[. -]?\\d{3}[. -]?\\d{3}[- ]?\\d{2}.*")
                ||topic.matches("(?s).*(sk-|AIza|gsk_|ghp_)[A-Za-z0-9_-]{15,}.*"))return false;
        return true;
    }
}
