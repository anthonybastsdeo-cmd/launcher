package com.aurora.launcher;

public class VoiceCommandTest {
    static void eq(Object a,Object b){if(!java.util.Objects.equals(a,b))throw new AssertionError(a+" != "+b);}
    static String app(String w){JarvisDeviceIntent i=JarvisDeviceIntent.read(w);return i==null?null:i.action+":"+i.target;}
    public static void main(String[] x){
        eq(app("E aí, Jarvis, abre o WhatsApp"),"APP:whatsapp");
        eq(app("e ai jarvis abrir o whatsapp"),"APP:whatsapp");
        eq(app("Jarvis, abre o Instagram"),"APP:instagram");
        eq(app("ei jarvi abre a camera"),"APP:camera");
        eq(app("abre o whatsapp"),"APP:whatsapp");
        eq(app("e ai jarvis ativar wifi"),"ACTIVATE:wifi");
        eq(VoiceCommandText.request("E aí, Jarvis"),"");
        eq(VoiceCommandText.request("e aí"),"");
        eq(VoiceCommandText.request("Jarvis"),"");
        eq(VoiceCommandText.request("E aí, Jarvis, cancelar"),"cancelar");
        eq(VoiceCommandText.cancel("cancelar"),true);
        eq(VoiceCommandText.cancel("abre o whatsapp"),false);
        java.util.List<String> apps=java.util.Arrays.asList("WhatsApp","WhatsApp Business","Instagram","Instagram Lite","Camera","Camera Lite");
        eq(JarvisDeviceIntent.match("whatsapp",apps).toString(),"[0]");
        eq(JarvisDeviceIntent.match("instagram",apps).toString(),"[2]");
        eq(JarvisDeviceIntent.match("whats",apps).toString(),"[0, 1]");
        eq(JarvisDeviceIntent.match("telegram",apps).toString(),"[]");
        System.out.println("VoiceCommandTest ok");
    }
}
