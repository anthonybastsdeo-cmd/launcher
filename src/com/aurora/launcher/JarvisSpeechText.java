package com.aurora.launcher;

import java.util.ArrayList;
import java.util.List;

/** Prepara a resposta para a voz: sem links nem marcadores e em trechos aceitos pelo Fish Audio. */
final class JarvisSpeechText {
    private JarvisSpeechText() {}

    static String spoken(String raw) {
        if (raw == null) return "";
        return raw.replaceAll("https?://\\S+", " ")
                .replaceAll("\\[\\d{1,2}\\]", " ")
                .replaceAll("[•*_`#>]+", " ")
                .replaceAll("\\s+", " ").trim();
    }

    /** Divide em até {@code limit} trechos de no máximo {@code max} caracteres, cortando em frases. */
    static List<String> chunks(String raw, int max, int limit) {
        List<String> out = new ArrayList<>();
        String text = spoken(raw);
        if (text.isEmpty() || max < 20 || limit < 1) return out;
        StringBuilder current = new StringBuilder();
        for (String sentence : text.split("(?<=[.!?…])\\s+")) {
            while (sentence.length() > max) {
                int cut = sentence.lastIndexOf(' ', max);
                if (cut < max / 2) cut = max;
                flush(out, current);
                if (out.size() >= limit) return out;
                out.add(sentence.substring(0, cut).trim());
                if (out.size() >= limit) return out;
                sentence = sentence.substring(cut).trim();
            }
            if (sentence.isEmpty()) continue;
            if (current.length() + sentence.length() + 1 > max) {
                flush(out, current);
                if (out.size() >= limit) return out;
            }
            if (current.length() > 0) current.append(' ');
            current.append(sentence);
        }
        flush(out, current);
        while (out.size() > limit) out.remove(out.size() - 1);
        return out;
    }

    private static void flush(List<String> out, StringBuilder current) {
        if (current.length() > 0) {
            out.add(current.toString());
            current.setLength(0);
        }
    }
}
