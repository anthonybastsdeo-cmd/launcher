package com.aurora.launcher;

import java.util.*;
import java.util.regex.*;

final class JarvisSpokenMath {
    static String translate(String raw){
        String q=java.text.Normalizer.normalize(raw.trim().toLowerCase(Locale.ROOT),java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+","");
        // Only translate clearly mathematical expressions; do not change ordinary questions.
        if(!q.matches("(?s)^(quanto (é|e|dá|da)|calcule|calcular|resolva)\\b.*")&&
                !q.matches("^\\d+[,.]?\\d* (mais|menos|vezes|dividido por|por cento).*$"))return raw;
        String s=q.replaceFirst("^(quanto (é|e|dá|da)|calcule|calcular|resolva)[ :]+","");
        s=s.replaceAll("\\bdividid[oa] por\\b","/").replaceAll("\\bmultiplicad[oa] por\\b","*")
                .replaceAll("\\bvezes\\b","*").replaceAll("\\bmais\\b","+").replaceAll("\\bmenos\\b","-");
        s=s.replaceAll("\\belevado a\\b","^").replaceAll("\\bao quadrado\\b","^2").replaceAll("\\bao cubo\\b","^3");
        s=s.replaceAll("\\bpor cento de\\b","% *").replaceAll("\\bpor cento\\b","%");
        String[] originals={"zero","um","uma","dois","duas","três","tres","quatro","cinco","seis","sete","oito","nove","dez","onze","doze","treze","quatorze","catorze","quinze","dezesseis","dezessete","dezoito","dezenove","vinte"};
        int[] numbers={0,1,1,2,2,3,3,4,5,6,7,8,9,10,11,12,13,14,14,15,16,17,18,19,20};
        for(int i=0;i<originals.length;i++)s=s.replaceAll("\\b"+originals[i]+"\\b",String.valueOf(numbers[i]));
        s=s.replaceAll("\\s+vírgula\\s+",",").replaceAll("\\s+virgula\\s+",",");
        return s.matches("[0-9.,+*/()^%\\-×÷?=\\s]+")?"calcule "+s:raw;
    }
}
