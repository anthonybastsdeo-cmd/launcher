package com.aurora.launcher;

import java.util.regex.Pattern;

/** A small, session-scoped workshop for conversations without a model account. */
final class JarvisDialogue {
    enum Language { PYTHON, JAVASCRIPT }
    enum Project { QUIZ, COUNTER }
    private Language language;
    private Project project;
    private boolean coding;
    private boolean choosingSubject;
    private JarvisLocalBrain.Result study;
    private int step = 1;

    void clear() {
        language = null;
        project = null;
        coding = false;
        choosingSubject = false;
        study = null;
        step = 1;
    }

    static String normalized(String text) {
        return JarvisLocalBrain.normalize(text).replaceFirst("^(?:(?:oi |ei |ok )?jarvis |por favor )+", "")
                .replaceFirst(" por favor$", "");
    }

    static boolean factual(String text) {
        String q = normalized(text);
        return q.matches("^(?:o ?que (?:e|sao|significa)|quem (?:e|foi|era|inventou|criou)|quando (?:foi|surgiu|nasceu)|onde fica|qual (?:e )?a capital|como funciona|defina|qual o significado de|qual a diferenca entre|qual e a diferenca entre|quais sao|me (?:fale|explique) sobre|explique o que e) .+");
    }

    private static boolean word(String q, String alternatives) {
        return Pattern.compile("\\b(?:" + alternatives + ")\\b").matcher(q).find();
    }

    String reply(String input) {
        String q = normalized(input);
        if (q.matches("mudar de assunto|outro assunto|parar de programar|sair da oficina|cancelar|recomecar")) {
            clear();
            return "Certo. O que você gostaria de fazer agora?";
        }
        if (coding && project!=null && language!=null && q.matches("como funciona (?:esse|este|o) (?:codigo|programa|contador|quiz)")) return explanation();
        if (study!=null && JarvisLearningCatalog.isFollowup(input)) return study.example;
        if (q.matches("vamos estudar|bora estudar|me ajuda a estudar|quero estudar")) {
            clear();
            choosingSubject=true;
            return "Qual assunto vamos estudar? Por exemplo, frações, sistema solar ou programação.";
        }
        if (choosingSubject) {
            choosingSubject=false;
            study=JarvisLearningCatalog.lookup(input);
            if(study!=null) return study.text;
        }
        if (factual(input)) {
            clear();
            return null;
        }
        if (q.matches("obrigad[oa]|valeu|muito obrigad[oa]")) return "Por nada!";
        if (q.matches("oi|ola|bom dia|boa tarde|boa noite|tudo bem|e ai")) {
            return coding ? "Oi! Podemos continuar o projeto. " + nextPrompt()
                    : "Oi! Quer criar um programa, estudar um assunto ou fazer uma pergunta?";
        }
        boolean invitation = q.matches("(?:vamos|bora|vamo|quero|gostaria de|me ajude a|me ajuda a|pode me ajudar a|voce pode me ajudar a|me ensine a) (?:aprender a )?(?:programar|codar|escrever codigo|(?:criar|fazer|montar) (?:um |uma )?(?:programa|site|app|aplicativo|jogo|quiz|contador))(?: .*)?")
                || q.matches("(?:crie|criar|faca|fazer|monte|montar) (?:um |uma )?(?:quiz|contador)(?: .*)?");
        if (!coding && !invitation) return null;
        if (invitation) {
            clear();
            coding = true;
        }
        boolean chosen = false;
        if (word(q, "python")) { language=Language.PYTHON; chosen=true; }
        if (word(q, "javascript|java script")) { language=Language.JAVASCRIPT; chosen=true; }
        if (word(q, "quiz|perguntas e respostas")) { project=Project.QUIZ; chosen=true; }
        if (word(q, "contador")) { project=Project.COUNTER; chosen=true; }
        if (language != null && project != null) {
            if (invitation || chosen || q.matches("mostre o codigo|codigo|manda o codigo")) return example();
            if (q.matches("(?:me )?(?:explique|explica|explicar)(?: .*)?|como funciona|por que|linha por linha")) return explanation();
            if (q.matches("(?:mude|altere|troque|conte|contar|aumente)(?: .*)?") && project==Project.COUNTER) {
                java.util.regex.Matcher amount=Pattern.compile("\\b([1-9][0-9]?)\\b").matcher(q);
                if (!amount.find()) return "Qual deve ser o passo? Por exemplo, diga “conte de 2 em 2”.";
                step=Integer.parseInt(amount.group(1));
                return example();
            }
        }
        if (invitation || chosen || q.matches("sim|continuar|proximo|vamos|nao sei|pode escolher")) {
            if (q.matches("nao sei|pode escolher")) {
                if (language==null) language=Language.PYTHON;
                if (project==null) project=Project.COUNTER;
                return example();
            }
            return nextPrompt();
        }
        clear();
        return null;
    }

    private String nextPrompt() {
        if (language==null) return "Vamos programar! Você prefere Python ou JavaScript? Se quiser que eu escolha, diga “pode escolher”.";
        if (project==null) return "Vamos usar " + name() + ". O que você quer criar primeiro: um quiz ou um contador?";
        return "Podemos ver o código ou explicar como ele funciona. Qual você prefere?";
    }

    private String name() { return language==Language.PYTHON ? "Python" : "JavaScript"; }

    private String example() {
        boolean python=language==Language.PYTHON;
        if (project==Project.QUIZ) {
            String code=python ? "resposta = input('Quanto é 3 × 4? ').strip()\nif resposta == '12':\n    print('Acertou!')\nelse:\n    print('A resposta é 12.')"
                    : "const resposta = window.prompt('Quanto é 3 × 4?');\nif (resposta !== null) {\n  window.alert(resposta.trim() === '12' ? 'Acertou!' : 'A resposta é 12.');\n}";
            return "Seu quiz em " + name() + (python ? ":\n\n" : " para o navegador:\n\n") + code + "\n\nTeste com 12 e depois com outro número. Qual mensagem aparece em cada caso?";
        }
        int end=step*5;
        String code=python ? "for numero in range("+step+", "+(end+1)+", "+step+"):\n    print(numero)"
                : "for (let numero = "+step+"; numero <= "+end+"; numero += "+step+") {\n  console.log(numero);\n}";
        return "Seu contador em "+name()+":\n\n"+code+"\n\nSaída esperada: "+step+", "+(step*2)+", "+(step*3)+", "+(step*4)+", "+end+". Você pode pedir “explique” ou “conte de 3 em 3”.";
    }

    private String explanation() {
        if(project==Project.COUNTER) return "A variável numero começa em "+step+". Cada volta mostra o valor e soma "+step+". A última volta mostra "+(5*step)+". "+(language==Language.PYTHON?"O limite final de range fica de fora.":"A condição <= inclui o último número.");
        return (language==Language.PYTHON?"input lê o que você digitou. strip remove espaços do começo e do fim.":"prompt lê o que você digitou. A verificação de null evita tratar um cancelamento como resposta. trim remove espaços das pontas.")+" O programa compara a resposta com o texto '12' e escolhe uma das duas mensagens.";
    }
}
