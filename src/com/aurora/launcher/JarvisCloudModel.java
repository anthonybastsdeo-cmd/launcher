package com.aurora.launcher;

/** Remote model catalog. No model weights, secrets or SDK dependencies are bundled. */
final class JarvisCloudModel {
    static final String GPT_OSS = "hf_gptoss120b";
    static final String QWEN_38 = "hf_qwen38";
    static final String ENDPOINT = "https://router.huggingface.co/v1/chat/completions";
    static final int MAX_TOKENS = 2048;
    static final int READ_TIMEOUT_MS = 90000;
    static final int HISTORY_MESSAGES = 8;

    static boolean supports(String provider) {
        return GPT_OSS.equals(provider) || QWEN_38.equals(provider);
    }
    static String id(String provider) {
        if (GPT_OSS.equals(provider)) return "openai/gpt-oss-120b";
        if (QWEN_38.equals(provider)) return "Qwen/Qwen3.8-27B";
        throw new IllegalArgumentException("Unknown cloud model");
    }
    static String name(String provider) {
        if (GPT_OSS.equals(provider)) return "GPT-OSS 120B";
        if (QWEN_38.equals(provider)) return "Qwen 3.8 27B";
        throw new IllegalArgumentException("Unknown cloud model");
    }
    static boolean validToken(String token) {
        return token != null && token.matches("hf_[A-Za-z0-9_-]{12,}");
    }
    static boolean containsToken(String text) {
        return text != null && text.matches("(?s).*hf_[A-Za-z0-9_-]{12,}.*");
    }
    private JarvisCloudModel() {}
}
