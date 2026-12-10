package com.aurora.launcher;

public class JarvisDialogueTest {
    private static int count;
    private static void expect(boolean value) {
        if(!value) throw new AssertionError("Falhou cenário " + (count+1));
        count++;
    }
    public static void main(String[] args) {
        JarvisDialogue d = new JarvisDialogue();
        expect(d.reply("Jarvis, vamos programar?").contains("Python ou JavaScript"));
        expect(d.reply("Python").contains("quiz ou um contador"));
        expect(d.reply("um contador").contains("range(1, 6, 1)"));
        expect(d.reply("conte de 3 em 3").contains("range(3, 16, 3)"));
        expect(d.reply("explique").contains("última volta mostra 15"));
        expect(d.reply("agora JavaScript").contains("numero += 3"));
        expect(d.reply("quiz").contains("window.prompt"));
        expect(d.reply("explique melhor").contains("cancelamento"));
        expect(d.reply("vamos programar um quiz em Python").contains("input("));
        expect(d.reply("obrigado").contains("Por nada"));
        expect(d.reply("O que é programação?")==null);
        expect(JarvisDialogue.factual("O que é programação?"));
        expect(!JarvisDialogue.factual("vamos programar"));
        expect(!JarvisDialogue.factual("Crie uma história"));
        expect(d.reply("contador")==null);
        expect(d.reply("Bora codar").contains("Vamos programar"));
        expect(d.reply("pode escolher").contains("range("));
        expect(d.reply("mudar de assunto").contains("agora"));
        expect(d.reply("Crie uma história")==null);
        expect(d.reply("quero programar em Python").contains("quiz ou um contador"));
        expect(d.reply("qual a melhor cor para minha sala?")==null);
        expect(d.reply("me ajuda a criar um contador em JavaScript").contains("console.log"));
        expect(d.reply("como funciona esse código?").contains("última volta"));
        expect(d.reply("vamos estudar").contains("Qual assunto"));
        expect(d.reply("tabela periódica")!=null);
        expect(d.reply("me dê um exemplo")!=null);
        System.out.println(count+" cenários de conversa aprovados.");
    }
}
