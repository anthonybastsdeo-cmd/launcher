package com.aurora.launcher;

import java.util.Set;
import java.util.HashSet;

/** Locate a supporting sentence in a user-supplied passage; no network calls. */
final class JarvisPassage {
    static String find(String question,String passage){
        Set<String> terms=JarvisLearningCatalog.words(question);
        if(terms.isEmpty())return "";
        String best="";
        double high=0;
        for(String line:passage.trim().split("(?<=[.!?])\\s+|[\\r\\n]+")){
            Set<String> words=JarvisLearningCatalog.words(line);
            Set<String> overlap=new HashSet<>(terms);
            overlap.retainAll(words);
            if(overlap.size()<Math.min(terms.size(),2))continue;
            double score=(double)overlap.size()/terms.size();
            if(score>=.5 && score>high){best=line.trim();high=score;}
        }
        return best;
    }
}
