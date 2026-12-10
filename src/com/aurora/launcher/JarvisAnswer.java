package com.aurora.launcher;

/** Decide whether the built-in study material can answer the whole request. */
final class JarvisAnswer {
    static JarvisLocalBrain.Result choose(String input, JarvisLocalBrain.Result brain) {
        String q=JarvisDialogue.normalized(input);
        boolean request=q.matches("(?:crie|escreva|faca|invente|traduza|corrija|reescreva|vamos|bora|quero criar|quanto custa|qual o preco|qual a previsao) .*");
        if(request) return null;
        JarvisLocalBrain.Result lesson=JarvisLearningCatalog.lookup(input);
        if(lesson!=null)return lesson;
        if(brain.source.equals("Conhecimento local") && !brain.topic.equals("Identidade") && !brain.topic.equals("Saudação"))return brain;
        return null;
    }
}
