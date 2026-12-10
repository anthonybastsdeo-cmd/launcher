package com.aurora.launcher;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Identity of the official, pinned Q4_K_M model file. */
final class JarvisQwenModel {
    static final String FILE_NAME = "qwen2.5-1.5b-instruct-q4_k_m.gguf";
    static final String DOWNLOAD_URL =
            "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/"
            + "dd26da440ef0330c47919d1ecae0966d24022222/" + FILE_NAME;
    static final long SIZE = 1117320736L;
    static final String SHA256 = "6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e";

    static final JarvisQwenModel LARGE = new JarvisQwenModel("1.5", FILE_NAME, DOWNLOAD_URL, SIZE, SHA256, "qwen");
    static final JarvisQwenModel SMALL = new JarvisQwenModel("0.5", "qwen2.5-0.5b-instruct-q4_k_m.gguf",
            "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf",
            491400032L, "74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db", "qwen05");
    static final JarvisQwenModel SMOL = new JarvisQwenModel("0.36", "SmolLM2-360M-Instruct-Q4_K_M.gguf",
            "https://huggingface.co/bartowski/SmolLM2-360M-Instruct-GGUF/resolve/ab928a97ee49f3a015f35194879f68211291d6ca/SmolLM2-360M-Instruct-Q4_K_M.gguf",
            270590880L, "2fa3f013dcdd7b99f9b237717fa0b12d75bbb89984cc1274be1471a465bac9c2", "smollm2");
    static final JarvisQwenModel QWEN3 = new JarvisQwenModel("0.6", "Qwen_Qwen3-0.6B-Q4_K_M.gguf",
            "https://huggingface.co/bartowski/Qwen_Qwen3-0.6B-GGUF/resolve/7bcae0bc7b0606f1e948f8cdb31b98a2c10635db/Qwen_Qwen3-0.6B-Q4_K_M.gguf",
            484220320L, "9acfc1e001311f34b4252001b626f2e466d592a42065f66571bff3790d4e1b14", "qwen3");
    final String parameters, fileName, url, sha, prefix;
    final long size;
    private JarvisQwenModel(String parameters, String fileName, String url, long size, String sha, String prefix) {
        this.parameters = parameters; this.fileName = fileName; this.url = url;
        this.size = size; this.sha = sha; this.prefix = prefix;
    }
    String sizeLabel() { return this == SMOL ? "271 MB" : this == QWEN3 ? "484 MB" : this == SMALL ? "491 MB" : "1,12 GB"; }
    String name() { return this == SMOL ? "SmolLM2 360M" : this == QWEN3 ? "Qwen3 0.6B" : "Qwen 2.5 " + parameters + "B"; }
    String modelId() { return this == SMOL ? "SmolLM2-360M-Instruct" : this == QWEN3 ? "Qwen3-0.6B" : "qwen2.5-" + parameters + "b-instruct"; }
    static boolean supports(String provider) { return "qwen".equals(provider) || "qwen05".equals(provider) || "smollm2".equals(provider) || "qwen3".equals(provider); }
    String idKey() { return prefix + "_download_id"; }
    String checkedKey() { return prefix + "_checked_id"; }
    String resultKey() { return prefix + "_check_result"; }
    static JarvisQwenModel forProvider(String provider) { return "smollm2".equals(provider) ? SMOL : "qwen3".equals(provider) ? QWEN3 : "qwen05".equals(provider) ? SMALL : LARGE; }


    static boolean verify(InputStream source) throws IOException {
        return matches(source, SIZE, SHA256);
    }

    static boolean matches(InputStream source, long size, String sha256) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
        byte[] buffer = new byte[256 * 1024];
        long count = 0;
        int read;
        while ((read = source.read(buffer)) != -1) {
            count += read;
            if (count > size) return false;
            digest.update(buffer, 0, read);
        }
        if (count != size) return false;
        StringBuilder hash = new StringBuilder(64);
        for (byte value : digest.digest()) {
            hash.append(Character.forDigit((value >>> 4) & 15, 16));
            hash.append(Character.forDigit(value & 15, 16));
        }
        return sha256.contentEquals(hash);
    }
}
