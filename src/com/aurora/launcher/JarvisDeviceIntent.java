package com.aurora.launcher;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Routes only direct requests from the user. Text returned by research is never executed. */
final class JarvisDeviceIntent {
    enum Action { APP, ACTIVATE, APPS, BATTERY_INFO, MEMORY_INFO, DEVICE_INFO, GUIDE }
    final Action action;
    final String target;
    private JarvisDeviceIntent(Action action, String target) { this.action=action; this.target=target; }

    static JarvisDeviceIntent read(String text) {
        String q=VoiceCommandText.request(text);
        q=q.replaceFirst("^por favor ", "")
            .replaceFirst("^(?:voce )?pode ", "").replaceFirst(" por favor$", "");
        if(q.matches("(?:quais sao os |quais os |mostrar |mostre |listar |liste |ver )?(?:meus )?(?:aplicativos|apps) instalados"))
            return new JarvisDeviceIntent(Action.APPS,"");
        if(q.equals("comandos") || q.equals("mostrar comandos") || q.equals("lista de comandos") || q.equals("comandos do jarvis"))
            return new JarvisDeviceIntent(Action.GUIDE,"");
        if(q.matches("(?:qual e a |qual a |ver |mostre |mostrar |nivel de |quanto de |quanta )bateria(?: do celular| restante| atual)?"))
            return new JarvisDeviceIntent(Action.BATTERY_INFO,"");
        if(q.matches("(?:quanto de |quanta |qual a |mostrar |mostre |ver )?(?:memoria )?ram (?:livre|disponivel|do celular|total)") || q.equals("quanto de ram"))
            return new JarvisDeviceIntent(Action.MEMORY_INFO,"");
        if(q.matches("(?:mostrar |mostre |ver )?(?:informacoes|especificacoes|dados) do (?:meu )?(?:celular|aparelho|dispositivo)"))
            return new JarvisDeviceIntent(Action.DEVICE_INFO,"");
        Matcher activate=Pattern.compile("^(?:ative|ativa|ativar|ligue|ligar|liga|habilite|habilitar) (?:o |a |os |as )?(.{1,90})$").matcher(q);
        if(activate.matches())return new JarvisDeviceIntent(Action.ACTIVATE,activate.group(1));
        Matcher open=Pattern.compile("^(?:abra|abre|abrir|inicie|inicia|iniciar) (?:o |a )?(?:aplicativo |app )?(.{1,90})$").matcher(q);
        if(open.matches()) return new JarvisDeviceIntent(Action.APP,open.group(1).trim());
        return null;
    }

    boolean availableOffline() { return action == Action.APP || action == Action.ACTIVATE; }

    static String labelKey(String label) { return JarvisLocalBrain.normalize(label).replace(" ",""); }

    static List<Integer> match(String requested,List<String> labels) {
        String key=labelKey(requested);
        ArrayList<Integer> exact=new ArrayList<>(), prefix=new ArrayList<>();
        if(key.isEmpty())return exact;
        for(int i=0;i<labels.size();i++){
            String candidate=labelKey(labels.get(i));
            if(candidate.equals(key))exact.add(i);
            else if(key.length()>=3 && candidate.startsWith(key))prefix.add(i);
        }
        return exact.isEmpty()?prefix:exact;
    }

    static String commands() {
        return "Sem internet: abrir apps ou ativar recursos nas configurações. Ex.: ativar Wi-Fi, Bluetooth, localização, NFC ou economia de bateria.\nCom internet:\n• Abrir YouTube / WhatsApp / nome do aplicativo instalado\n• Mostrar aplicativos instalados\n• Abrir configurações, Wi-Fi, Bluetooth, som, tela ou armazenamento\n• Abrir câmera, calculadora ou relógio\n• Qual a bateria? / RAM disponível / informações do aparelho\n• Que horas são? / Qual a data de hoje?\n• Calcule 12 vezes 8\n• Pesquisar na Wikipédia sobre ...\n• Pesquisar na NASA sobre ...\n• Buscar artigos sobre ...";
    }
}
