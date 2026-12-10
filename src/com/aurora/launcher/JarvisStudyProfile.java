package com.aurora.launcher;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

final class JarvisStudyProfile {
    // Only built-in titles and counters can be serialized. Never store question text.
    private static final Map<String,String[]> catalog=new TreeMap<>();
    static {
        for(String row:JarvisStudyData.ITEMS){
            String[] entry=row.split("\\|",-1);
            catalog.put(entry[0],entry);
        }
    }
    private final LinkedHashMap<String,Integer> counts=new LinkedHashMap<>();

    boolean observe(String question) {
        if(!JarvisResearchIntent.canSendAutomatically(question))return false;
        JarvisLocalBrain.Result match=JarvisLearningCatalog.lookup(question);
        if(match==null || !catalog.containsKey(match.topic))return false;
        Integer old=counts.remove(match.topic);
        counts.put(match.topic,old==null?1:Math.min(old+1,999));
        if(counts.size()>24)counts.remove(counts.keySet().iterator().next());
        return true;
    }

    String favorite() {
        int high=0;
        String title="";
        for(Map.Entry<String,Integer> e:counts.entrySet()){
            if(e.getValue()>=high){title=e.getKey();high=e.getValue();}
        }
        return title;
    }

    String review() {
        String title=favorite();
        if(title.isEmpty())return "Ainda não reconheci um tema de estudo nas suas perguntas. Sobre qual assunto você quer conversar?";
        String[] entry=catalog.get(title);
        return "Vamos retomar "+title+". "+entry[1]+"\n\n"+entry[2]+"\n\nComo você explicaria essa ideia com suas palavras?";
    }

    String list() {
        StringBuilder out=new StringBuilder();
        for(Map.Entry<String,Integer> e:counts.entrySet())
            out.append(e.getKey()).append(" · ").append(e.getValue()).append("\n");
        return out.length()==0?"Nenhum tema registrado por enquanto.":out.toString().trim();
    }

    String encode(){
        StringBuilder out=new StringBuilder();
        for(Map.Entry<String,Integer> e:counts.entrySet())
            out.append(e.getKey()).append('\t').append(e.getValue()).append('\n');
        return out.toString();
    }

    static JarvisStudyProfile decode(String data){
        JarvisStudyProfile profile=new JarvisStudyProfile();
        for(String line:data.split("\n")){
            String[] f=line.split("\t");
            if(f.length==2 && catalog.containsKey(f[0]) && f[1].matches("[1-9][0-9]{0,2}") && profile.counts.size()<24)
                profile.counts.put(f[0],Integer.parseInt(f[1]));
        }
        return profile;
    }
}
