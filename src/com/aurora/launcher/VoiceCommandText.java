package com.aurora.launcher;

/** Remove a chamada falada (“E aí, Jarvis”) do começo da transcrição, para o pedido ser interpretado sozinho. */
final class VoiceCommandText {
    private VoiceCommandText() {}

    private static final String GREETING = "(?:e ?ai|e a|ei|ae|oi|ola|ok|hey|opa|fala)";
    private static final String NAME = "(?:jarvis|jarvi|jarves|jarbis|jarvice|jarvs|jarvez)";

    /** Texto normalizado, sem a chamada. Vazio quando só houve a chamada. */
    static String request(String words) {
        String q = JarvisLocalBrain.normalize(words == null ? "" : words).trim();
        String previous;
        do {
            previous = q;
            q = q.replaceFirst("^" + GREETING + " " + NAME + "\\b\\s*", "")
                 .replaceFirst("^" + NAME + "\\b\\s*", "")
                 .replaceFirst("^" + GREETING + "$", "")
                 .trim();
        } while (!q.equals(previous));
        return q;
    }

    static boolean cancel(String request) {
        return request.matches("(?:cancelar|cancela|cancele|deixa pra la|deixa isso|esquece|esqueca|nao precisa|para|parar)");
    }
}
