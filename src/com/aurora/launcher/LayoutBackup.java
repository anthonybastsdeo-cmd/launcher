package com.aurora.launcher;

import android.content.SharedPreferences;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Portable appearance preferences. System widget grants and unlock credentials are device-local. */
final class LayoutBackup {
    private static final String[] FLAGS={"lockCompact","lockDate","lockWidgets","clockSeconds","clock24","showLabels","clockWidget","calendarWidget","noteWidget","touchWave","reduceMotion","focusMode","sideDock","notificationBadges","gridGuides","dockGlass","dockDynamic","dockLabels","glassAdaptive","searchTop","drawerKeyboard","drawerAlphabetical","gestureDouble","gesturePinch","gridHaptics","elasticScroll","spatialEnabled","rainEnabled","amoledPanels","reduceTransparency","noticesTop","lockShortDate","nativeAppShortcuts","todayQuickActions","todayBattery","batteryWidget","packFrameUnmapped","photonOptics","lockStacked","lumenOptics","lockWidgetsBottom","lockDepthClock"};
    private static final String[] TEXT={"homeShortcutOrder","homeShortcutNames","homeFolders","dockShortcut0","dockShortcut1","dockShortcut2","dockShortcut3","homeAppSpans","iconPackPackage","appArtworkFinishes"};
    private static final String[] NUMBERS={"gridColumns","glass","theme","iconFinish","lockTone","clockFace","clockWeight","iconShape","openMotion","closeMotion","dockStyle","liquidQuality","liquidBlur","liquidHeight","liquidRefraction","gridRows","workspaceMargin","workspaceGap","homeIconScale","iconCurvature","dockMargin","dockElevation","dockPaddingX","dockPaddingY","dockIconSize","glassVibrancy","glassChroma","drawerColumns","webSearchEngine","gestureUp","gestureDown","springStiffness","springDamping","folderMotionSpeed","spatialDepth","spatialForegroundDepth","spatialZoom","rainDensity","lockLeftShortcut","lockRightShortcut","glassMode","glassReflection","glassLightAngle","libraryIconScale","wallpaperDim","lockClockScale","lockClockMaterial","panelStyle","clockPosition","clockAlignment","dockCurvature","motionProfile","photonFresnel","photonProgressive"};
    private static final int[] MIN={3,0,0,0,0,0,0,0,0,0,0,0,0,2,0, 2,4,2,60,18,0,0,2,4,38,70,0,3,0,0,0,65,80,70,5,0,4,5,0,0,0,0,0,65,0,70,0,0,0,0,26,0,0,0},
            MAX={5,100,3,3,3,4,5,2,5,5,1,4,16,30,40, 5,24,14,100,38,22,24,20,22,76,190,20,6,2,5,5,145,125,140,100,100,18,45,4,4,3,100,360,140,60,115,2,2,2,2,50,2,100,100};

    static void exportTo(SharedPreferences prefs,OutputStream out) throws IOException,JSONException {
        JSONObject doc=new JSONObject(),data=new JSONObject();
        Map<String,?> source=prefs.getAll();
        for(String[] group:new String[][]{FLAGS,TEXT,NUMBERS})for(String key:group)
            if(source.containsKey(key))data.put(key,source.get(key));
        doc.put("format","aura-layout-1");doc.put("layout",data);
        out.write(doc.toString(2).getBytes(StandardCharsets.UTF_8));
    }

    static void restore(SharedPreferences prefs,InputStream in) throws IOException,JSONException {
        ByteArrayOutputStream buffer=new ByteArrayOutputStream();
        byte[] block=new byte[4096];int count;
        while((count=in.read(block))!=-1){
            if(buffer.size()+count>512*1024)throw new IOException("Tamanho");
            buffer.write(block,0,count);
        }
        JSONObject doc=new JSONObject(buffer.toString("UTF-8"));
        if(!"aura-layout-1".equals(doc.getString("format")))throw new IOException("Formato");
        JSONObject data=doc.getJSONObject("layout");
        SharedPreferences.Editor edit=prefs.edit();
        for(String key:FLAGS) if(data.has(key))edit.putBoolean(key,data.getBoolean(key));else edit.remove(key);
        for(String key:TEXT) if(data.has(key))edit.putString(key,data.getString(key));else edit.remove(key);
        for(int i=0;i<NUMBERS.length;i++) {
            String key=NUMBERS[i];
            if(!data.has(key)){edit.remove(key);continue;}
            int value=data.getInt(key);
            edit.putInt(key,Math.max(MIN[i],Math.min(MAX[i],value)));
        }
        if(!edit.commit())throw new IOException("Gravação");
    }
}
