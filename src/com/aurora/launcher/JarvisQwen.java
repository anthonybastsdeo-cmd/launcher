package com.aurora.launcher;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Local llama.cpp chat endpoint. Never forwards credentials or falls back to cloud. */
final class JarvisQwen {
    static String reply(JarvisNativeEngine engine, JarvisQwenModel model, JSONArray conversation) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) engine.start(model).openConnection(Proxy.NO_PROXY);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(3500);
        connection.setReadTimeout(180000);
        connection.setDoOutput(true);
        connection.setRequestProperty("Authorization", "Bearer " + engine.authorization());
        connection.setRequestProperty("Content-Type", "application/json");
        JSONObject body = new JSONObject().put("model", model.modelId())
                .put("messages", conversation).put("max_tokens", 384)
                .put("temperature", 0.6).put("stream", false);
        if (model == JarvisQwenModel.QWEN3) body.put("chat_template_kwargs", new JSONObject().put("enable_thinking", false));
        try {
            try (java.io.OutputStream out = connection.getOutputStream()) {
                out.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            int status = connection.getResponseCode();
            if (status != 200) throw new JarvisApi.ApiError("Modelo local retornou erro " + status + ". Confira o servidor e o contexto.");
            try (InputStream in = connection.getInputStream(); ByteArrayOutputStream result = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                int n;
                while ((n = in.read(buffer)) != -1) {
                    if (result.size() + n > 128 * 1024) throw new java.io.IOException();
                    result.write(buffer, 0, n);
                }
                String answer = new JSONObject(result.toString("UTF-8")).getJSONArray("choices")
                        .getJSONObject(0).getJSONObject("message").optString("content", "").trim();
                if (answer.isEmpty()) throw new JarvisApi.ApiError("O modelo local não retornou texto.");
                return answer;
            }
        } catch (java.io.IOException e) {
            throw new JarvisApi.ApiError("Motor local indisponível. Feche e abra o Jarvis para tentar novamente.");
        } finally {
            connection.disconnect();
        }
    }
}
