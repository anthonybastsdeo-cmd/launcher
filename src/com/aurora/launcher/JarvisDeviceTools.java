package com.aurora.launcher;

import android.app.ActivityManager;
import android.content.Intent;
import android.os.BatteryManager;
import android.os.Build;
import android.provider.Settings;
import android.provider.MediaStore;
import android.provider.AlarmClock;
import java.util.*;

final class JarvisDeviceTools {
    static final class Outcome {
        final String text;
        final Intent intent;
        final List<AppCatalog.Entry> choices;
        Outcome(String text) { this(text,null,Collections.emptyList()); }
        Outcome(String text,Intent intent,List<AppCatalog.Entry> choices) { this.text=text;this.intent=intent;this.choices=choices; }
    }

    static Outcome evaluate(MainActivity host,JarvisDeviceIntent request) {
        if(!host.jarvisCanAct())return new Outcome("Desbloqueie o aparelho para executar comandos.");
        switch(request.action){
            case ACTIVATE: {
                String screen;
                switch(request.target){
                    case "wifi": case "wi fi": screen=Settings.ACTION_WIFI_SETTINGS;break;
                    case "bluetooth": screen=Settings.ACTION_BLUETOOTH_SETTINGS;break;
                    case "gps": case "localizacao": screen=Settings.ACTION_LOCATION_SOURCE_SETTINGS;break;
                    case "nfc": screen=Settings.ACTION_NFC_SETTINGS;break;
                    case "economia de bateria": case "economia de energia": screen=Settings.ACTION_BATTERY_SAVER_SETTINGS;break;
                    case "modo aviao": screen=Settings.ACTION_AIRPLANE_MODE_SETTINGS;break;
                    default:return new Outcome("Posso abrir o ajuste de Wi-Fi, Bluetooth, localização, NFC, modo avião ou economia de bateria. Qual deles você quer ativar?");
                }
                return new Outcome("Confirme a alteração no Android.",new Intent(screen),Collections.emptyList());
            }
            case GUIDE: return new Outcome(JarvisDeviceIntent.commands());
            case BATTERY_INFO: {
                BatteryManager b=host.getSystemService(BatteryManager.class);
                int percentage=b==null?-1:b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                return new Outcome(percentage>=0&&percentage<=100?"Bateria: "+percentage+"%.":"O Android não informou a bateria.");
            }
            case MEMORY_INFO: {
                ActivityManager am=host.getSystemService(ActivityManager.class);
                if(am==null)return new Outcome("Informação de memória indisponível.");
                ActivityManager.MemoryInfo mi=new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                return new Outcome(String.format(Locale.forLanguageTag("pt-BR"),"RAM total acessível ao sistema: %.1f GB. Disponível agora: %.1f GB.",mi.totalMem/1073741824.0,mi.availMem/1073741824.0));
            }
            case DEVICE_INFO: return new Outcome("Fabricante: "+Build.MANUFACTURER+"\nModelo: "+Build.MODEL+"\nAndroid "+Build.VERSION.RELEASE);
            case APPS: {
                List<AppCatalog.Entry> apps=host.jarvisApps();
                StringBuilder list=new StringBuilder("Aplicativos visíveis: "+apps.size()+"\n");
                for(int i=0;i<Math.min(30,apps.size());i++)list.append("• ").append(apps.get(i).label).append("\n");
                if(apps.size()>30)list.append("… e outros. Diga o nome para abrir.");
                return new Outcome(list.toString().trim());
            }
            case APP: {
                String name=JarvisLocalBrain.normalize(request.target);
                String page=null;
                if(name.equals("configuracoes")||name.equals("ajustes")||name.equals("configuracoes do android"))page=Settings.ACTION_SETTINGS;
                else if(name.equals("wifi")||name.equals("wi fi"))page=Settings.ACTION_WIFI_SETTINGS;
                else if(name.equals("bluetooth"))page=Settings.ACTION_BLUETOOTH_SETTINGS;
                else if(name.equals("tela")||name.equals("brilho"))page=Settings.ACTION_DISPLAY_SETTINGS;
                else if(name.equals("som")||name.equals("volume"))page=Settings.ACTION_SOUND_SETTINGS;
                else if(name.equals("armazenamento"))page=Settings.ACTION_INTERNAL_STORAGE_SETTINGS;
                else if(name.equals("bateria")||name.equals("economia de bateria"))page=Settings.ACTION_BATTERY_SAVER_SETTINGS;
                else if(name.equals("camera"))page=MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA;
                else if(name.equals("relogio")||name.equals("alarmes"))page=AlarmClock.ACTION_SHOW_ALARMS;
                if(page!=null)return new Outcome("Abrir "+request.target,new Intent(page),Collections.emptyList());
                List<AppCatalog.Entry> apps=host.jarvisApps();
                List<String> labels=new ArrayList<>();
                for(AppCatalog.Entry app:apps)labels.add(app.label);
                List<Integer> matches=JarvisDeviceIntent.match(name,labels);
                if(matches.isEmpty())return new Outcome("Não encontrei um aplicativo visível com o nome “"+request.target+"”. Diga o nome como aparece na tela inicial.");
                ArrayList<AppCatalog.Entry> choices=new ArrayList<>();
                for(int index:matches) choices.add(apps.get(index));
                return new Outcome(choices.size()==1?"Abrindo "+choices.get(0).label:"Qual aplicativo você quis abrir?",null,choices);
            }
            default: return new Outcome("Comando indisponível.");
        }
    }
}
