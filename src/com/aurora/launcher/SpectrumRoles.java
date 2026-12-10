package com.aurora.launcher;
import java.util.HashMap;
import java.util.Map;
/** Exact package matches only: unrecognized apps keep their genuine artwork. */
final class SpectrumRoles {
    private static final Map<String,String> ROLES=new HashMap<>();
    static {
        add("phone","com.google.android.dialer","com.android.dialer","com.samsung.android.dialer","com.android.phone");
        add("contacts","com.google.android.contacts","com.android.contacts","com.samsung.android.contacts");
        add("message","com.google.android.apps.messaging","com.android.mms","com.samsung.android.messaging");
        add("camera","com.android.camera","com.android.camera2","com.sec.android.app.camera","com.google.android.GoogleCamera","com.motorola.camera3","com.motorola.camera2");
        add("browser","com.android.browser","com.sec.android.app.sbrowser");
        add("settings","com.android.settings");
        add("calendar","com.google.android.calendar","com.android.calendar","com.samsung.android.calendar","com.sec.android.app.calendar");
        add("clock","com.google.android.deskclock","com.android.deskclock","com.sec.android.app.clockpackage");
        add("calculator","com.google.android.calculator","com.android.calculator2","com.sec.android.app.popupcalculator");
        add("photos","com.google.android.apps.photos","com.sec.android.gallery3d","com.android.gallery3d","com.miui.gallery");
        add("music","com.sec.android.app.music","com.android.music","com.google.android.music","com.miui.player");
        add("files","com.google.android.documentsui","com.android.documentsui","com.sec.android.app.myfiles","com.google.android.apps.nbu.files","com.mi.android.globalFileexplorer");
        add("mail","com.android.email","com.samsung.android.email.provider");
        add("weather","com.sec.android.daemonapp","com.miui.weather2","com.coloros.weather2");
        add("notes","com.samsung.android.app.notes","com.google.android.keep","com.miui.notes");
        add("store","com.sec.android.app.samsungapps","com.android.vending");
        add("recorder","com.sec.android.app.voicenote","com.google.android.apps.recorder","com.android.soundrecorder");
        add("health","com.sec.android.app.shealth","com.google.android.apps.fitness");
        add("wallet","com.samsung.android.spay","com.google.android.apps.walletnfcrel");
        add("radio","com.sec.android.app.fm","com.android.fmradio");
        add("downloads","com.android.providers.downloads.ui");
        add("video","com.samsung.android.video","com.miui.videoplayer","com.google.android.videos");
        add("translate","com.google.android.apps.translate");
        add("maps","com.google.android.apps.maps");
        add("documents","com.google.android.apps.docs.editors.docs");
    }
    private static void add(String role,String... packages){for(String p:packages)ROLES.put(p,role);}
    static String role(String pkg){return ROLES.get(pkg);}
    static int count(){return ROLES.size();}
    static boolean builtin(String id){return "builtin:classic16".equals(id)||"builtin:crystal27".equals(id);}
}
