package com.aurora.launcher;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.net.ssl.HttpsURLConnection;

final class JarvisApi {
    private static final String ALIAS = "aura.jarvis.api";
    private final android.content.SharedPreferences secrets;
    private final JarvisNativeEngine engine;

    JarvisApi(Context context) {
        engine = new JarvisNativeEngine(context);
        secrets = context.getSharedPreferences("jarvis_secrets", Context.MODE_PRIVATE);
    }

    static final String LOCAL = "local";
    static final String QWEN = "qwen";
    static final String QWEN_SMALL = "qwen05";
    static final String SMOL = "smollm2";
    static final String QWEN3 = "qwen3";
    // Legacy method name: includes every native local model.
    static boolean isQwen(String provider) { return JarvisQwenModel.supports(provider); }
    static final String OPENAI = "openai";
    static final String GEMINI = "gemini";
    static final String GPT_OSS = JarvisCloudModel.GPT_OSS;
    static final String QWEN_CLOUD = JarvisCloudModel.QWEN_38;
    static boolean isCloud(String provider) { return JarvisCloudModel.supports(provider); }

    private static String knownProvider(String provider) {
        return isQwen(provider) || isCloud(provider) || GEMINI.equals(provider) || OPENAI.equals(provider) ? provider : LOCAL;
    }

    String provider() {
        String selected = secrets.getString("active_provider_v2", LOCAL);
        return knownProvider(selected);
    }

    void setProvider(String provider) {
        secrets.edit().putString("active_provider_v2", knownProvider(provider)).apply();
    }

    private static String keyName(String provider) { return isCloud(provider) ? "hfkey" : GEMINI.equals(provider) ? "gkey" : "key"; }

    private static String ivName(String provider) { return isCloud(provider) ? "hfiv" : GEMINI.equals(provider) ? "giv" : "iv"; }

    static boolean withoutKey(String provider) { return LOCAL.equals(provider) || isQwen(provider); }

    static String providerName(String provider) { return isCloud(provider) ? JarvisCloudModel.name(provider) : isQwen(provider) ? JarvisQwenModel.forProvider(provider).name() : LOCAL.equals(provider) ? "Conversa e pesquisa" : GEMINI.equals(provider) ? "Gemini" : "OpenAI"; }

    boolean configured() { return configured(provider()); }

    boolean configured(String provider) { return withoutKey(provider) || (secrets.contains(keyName(provider)) && secrets.contains(ivName(provider))); }

    void remove(String provider) {
        if (!withoutKey(provider)) secrets.edit().remove(keyName(provider)).remove(ivName(provider)).apply();
    }

    private SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        SecretKey existing = (SecretKey) store.getKey(ALIAS, null);
        if (existing != null) return existing;
        KeyGenerator generator = KeyGenerator.getInstance("AES", "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return generator.generateKey();
    }

    void save(String provider, String token) throws Exception {
        if (withoutKey(provider) || !knownProvider(provider).equals(provider)) throw new IllegalArgumentException("Invalid API provider");
        if (isCloud(provider) && !JarvisCloudModel.validToken(token)) throw new IllegalArgumentException("Invalid Hugging Face token");
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key());
        byte[] encrypted = cipher.doFinal(token.getBytes(StandardCharsets.UTF_8));
        if (!secrets.edit().putString(keyName(provider), Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .putString(ivName(provider), Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP))
                .putString("active_provider_v2", knownProvider(provider)).commit())
            throw new java.io.IOException();
    }

    private String token(String provider) throws Exception {
        String encrypted = secrets.getString(keyName(provider), "");
        String iv = secrets.getString(ivName(provider), "");
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, Base64.decode(iv, Base64.DEFAULT)));
        return new String(cipher.doFinal(Base64.decode(encrypted, Base64.DEFAULT)), StandardCharsets.UTF_8);
    }

    String reply(String provider, JSONArray conversation) throws Exception {
        if (LOCAL.equals(provider)) throw new IllegalArgumentException("Local mode cannot make network requests");
        if (isQwen(provider)) return JarvisQwen.reply(engine, JarvisQwenModel.forProvider(provider), conversation);
        boolean gemini = GEMINI.equals(provider);
        boolean cloud = isCloud(provider);
        if (!cloud && !gemini && !OPENAI.equals(provider)) throw new ApiError("Modelo desconhecido.");
        if (!configured(provider)) throw new ApiError("Configure a chave em Cérebro.");
        String credential = token(provider);
        HttpsURLConnection request = (HttpsURLConnection)
                new URL(cloud ? JarvisCloudModel.ENDPOINT : gemini ? "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions"
                        : "https://api.openai.com/v1/chat/completions").openConnection();
        request.setInstanceFollowRedirects(false);
        request.setRequestMethod("POST");
        request.setConnectTimeout(12000);
        request.setReadTimeout(cloud ? JarvisCloudModel.READ_TIMEOUT_MS : 25000);
        request.setDoOutput(true);
        request.setRequestProperty("Authorization", "Bearer " + credential);
        request.setRequestProperty("Content-Type", "application/json");
        JSONObject body = cloud
                ? new JSONObject().put("model", JarvisCloudModel.id(provider)).put("max_tokens", JarvisCloudModel.MAX_TOKENS)
                        .put("stream", false).put("messages", conversation)
                : gemini
                ? new JSONObject().put("model", "gemini-flash-latest").put("reasoning_effort", "low")
                        .put("max_tokens", 2048).put("messages", conversation)
                : new JSONObject().put("model", "gpt-4.1-mini")
                        .put("max_completion_tokens", 2048).put("store", false).put("messages", conversation);
        try {
            try (java.io.OutputStream out = request.getOutputStream()) {
                out.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            int status = request.getResponseCode();
            if (status == 401 || status == 403) throw new ApiError("Confira a chave e as permissões da API.");
            if (status == 402) throw new ApiError("Créditos insuficientes. Confira o limite da conta, sem ativar cobranças automaticamente.");
            if (status == 503 || status == 502) throw new ApiError("Modelo temporariamente indisponível. Tente mais tarde.");
            if (status == 429) throw new ApiError("A API atingiu o limite de uso ou de créditos.");
            if (status != 200) throw new ApiError("A API retornou o erro " + status + ".");
            try (InputStream in = request.getInputStream();
                 java.io.ByteArrayOutputStream result = new java.io.ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                int count;
                while ((count = in.read(buffer)) != -1) {
                    if (result.size() + count > 128 * 1024) throw new java.io.IOException();
                    result.write(buffer, 0, count);
                }
                JSONObject message = new JSONObject(result.toString("UTF-8"))
                        .getJSONArray("choices").getJSONObject(0).getJSONObject("message");
                String answer = message.optString("content", "").trim();
                if (answer.isEmpty()) answer = message.optString("refusal", "").trim();
                if (answer.isEmpty() || "null".equals(answer)) throw new ApiError("A API não retornou uma resposta final. Tente uma pergunta mais curta.");
                return answer;
            }
        } finally {
            request.disconnect();
        }
    }

    void close() { engine.close(); }

    static final class ApiError extends Exception {
        ApiError(String message) { super(message); }
    }
}
