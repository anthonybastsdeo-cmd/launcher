package com.aurora.launcher;
final class JarvisCloudModelTest {
    private static int count;
    private static void check(boolean ok) { if (!ok) throw new AssertionError("Cloud check " + count); count++; }
    public static void main(String[] args) {
        check(JarvisCloudModel.supports(JarvisCloudModel.GPT_OSS));
        check(JarvisCloudModel.supports(JarvisCloudModel.QWEN_38));
        check(!JarvisCloudModel.supports("qwen3"));
        check(!JarvisCloudModel.supports(null));
        check(!JarvisCloudModel.supports("gemini"));
        check(JarvisCloudModel.id(JarvisCloudModel.GPT_OSS).equals("openai/gpt-oss-120b"));
        check(JarvisCloudModel.id(JarvisCloudModel.QWEN_38).equals("Qwen/Qwen3.8-27B"));
        check(!JarvisCloudModel.name(JarvisCloudModel.GPT_OSS).equals(JarvisCloudModel.name(JarvisCloudModel.QWEN_38)));
        check(JarvisCloudModel.ENDPOINT.equals("https://router.huggingface.co/v1/chat/completions"));
        check(JarvisCloudModel.validToken("hf_TESTONLY123456"));
        check(!JarvisCloudModel.validToken("hf_short"));
        check(!JarvisCloudModel.validToken("hf_TESTONLY123456\n"));
        check(!JarvisCloudModel.validToken("sk_TESTONLY123456"));
        check(!JarvisCloudModel.validToken(null));
        check(JarvisCloudModel.containsToken("texto hf_TESTONLY123456 texto"));
        check(!JarvisCloudModel.containsToken("Hugging Face"));
        check(JarvisCloudModel.MAX_TOKENS == 2048 && JarvisCloudModel.HISTORY_MESSAGES == 8);
        try { JarvisCloudModel.id("unknown"); throw new AssertionError("Accepted unknown"); } catch (IllegalArgumentException expected) { count++; }
        System.out.println(count + " verificações de catálogo cloud e token aprovadas.");
    }
}
