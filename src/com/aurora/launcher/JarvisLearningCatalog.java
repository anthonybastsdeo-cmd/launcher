package com.aurora.launcher;

import java.util.*;

/** Educational supplemental knowledge with topic-based query interpretation. */
final class JarvisLearningCatalog {
    private static final Set<String> FILLERS=new HashSet<>(Arrays.asList("jarvis","o","a","os","as","um","uma","de","do","da","dos","das","para","por","que","e","em","me","mim","voce","qual","quais","como","sobre","pode","poderia","quero","saber","conhecer","conhece","explicar","explique","explica","falar","fale","diga","dizer","significa","significado","conceito","definicao","respeito","assunto","detalhes","favor","melhor","funciona","servem","serve","sao","defina","ensine","aprender","aprenda","entender","entenda"));
    private static final List<Entry> ENTRIES=new ArrayList<>();
    static {
        for(String[] source:new String[][]{JarvisStudyData.ITEMS,JarvisStudyMore.ITEMS}){
            for(String row:source){
                String[] f=row.split("\\|",-1);
                if(f.length==4)ENTRIES.add(new Entry(f[0],f[1],f[2],f[3].split(";")));
            }
        }
    }
    private static class Entry {
        final String title, answer, example;
        final String[] aliases;
        Entry(String title,String answer,String example,String[] aliases){this.title=title;this.answer=answer;this.example=example;this.aliases=aliases;}
    }
    static int count(){return ENTRIES.size();}
    static int samples(){int n=0;for(Entry e:ENTRIES)n+=e.aliases.length;return n;}
    static Set<String> words(String value){
        Set<String> out=new LinkedHashSet<>();
        for(String token:JarvisLocalBrain.normalize(value).split(" ")){
            if(token.length()>1&&!FILLERS.contains(token)){
                // Common plural normalization, without pretending to do full stemming.
                if(token.length()>4&&token.endsWith("s")&&!token.endsWith("ss"))token=token.substring(0,token.length()-1);
                out.add(token);
            }
        }
        return out;
    }
    private static double score(Set<String> query,Set<String> alias){
        if(query.isEmpty()||alias.isEmpty())return 0;
        int common=0;
        for(String t:alias)if(query.contains(t))common++;
        if(common==0)return 0;
        double coverage=(double)common/alias.size(), precision=(double)common/query.size();
        return .55*coverage+.45*precision;
    }
    static JarvisLocalBrain.Result lookup(String text){
        Set<String> query=words(text);
        if(query.isEmpty())return null;
        Entry best=null;double high=0,next=0;
        for(Entry entry:ENTRIES){
            double s=score(query,words(entry.title));
            for(String alias:entry.aliases)s=Math.max(s,score(query,words(alias)));
            if(s>high){next=high;high=s;best=entry;}else if(s>next)next=s;
        }
        if(best==null||high<.78||high-next<.06)return null;
        return new JarvisLocalBrain.Result(best.answer+"\n\n"+best.example,"Biblioteca de estudos · local",best.title,best.example);
    }
    static boolean isFollowup(String text){
        String q=JarvisLocalBrain.normalize(text);
        return q.matches("(me (da|de|mostre) )?(um )?exemplo( disso)?")||q.equals("explique melhor")||q.equals("me explique melhor")||q.equals("exemplifique");
    }
}
