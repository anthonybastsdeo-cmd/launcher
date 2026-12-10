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
        System.out.println("5 Qwen download integrity checks passed.");
    }

    private static void check(boolean ok, String description) {
        if (!ok) throw new AssertionError(description);
    }
}
