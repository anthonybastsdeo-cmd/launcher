package com.aurora.launcher;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

public final class JarvisQwenModelTest {
    public static void main(String[] args) throws Exception {
        byte[] expected = "abc".getBytes(StandardCharsets.UTF_8);
        String digest = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
        check(JarvisQwenModel.matches(new ByteArrayInputStream(expected), 3, digest), "matches hash and size");
        check(!JarvisQwenModel.matches(new ByteArrayInputStream(expected), 4, digest), "rejects truncated model");
        check(!JarvisQwenModel.matches(new ByteArrayInputStream(expected), 2, digest), "rejects excess bytes");
        check(!JarvisQwenModel.matches(new ByteArrayInputStream(new byte[]{97, 98, 100}), 3, digest),
                "rejects corrupted content with matching file size");
        check(!JarvisQwenModel.verify(new ByteArrayInputStream(expected)), "rejects non-model response");
        check(JarvisQwenModel.forProvider("smollm2") == JarvisQwenModel.SMOL, "Smol selection");
        check(JarvisQwenModel.forProvider("qwen3") == JarvisQwenModel.QWEN3, "Qwen3 selection");
        check(JarvisQwenModel.forProvider("qwen05") == JarvisQwenModel.SMALL, "existing small selection");
        check(JarvisQwenModel.forProvider("qwen") == JarvisQwenModel.LARGE, "existing large selection");
        check(!JarvisQwenModel.supports("gemini") && JarvisQwenModel.supports("smollm2") && JarvisQwenModel.supports("qwen3"), "local routing");
        check(JarvisQwenModel.SMOL.size == 270590880L && JarvisQwenModel.QWEN3.size == 484220320L, "pinned sizes");
        check(!JarvisQwenModel.SMOL.idKey().equals(JarvisQwenModel.QWEN3.idKey()), "independent downloads");
        check(JarvisQwenModel.QWEN3.modelId().equals("Qwen3-0.6B"), "new model ID");
        System.out.println("13 local model catalog and integrity checks passed.");
    }

    private static void check(boolean ok, String description) {
        if (!ok) throw new AssertionError(description);
    }
}
