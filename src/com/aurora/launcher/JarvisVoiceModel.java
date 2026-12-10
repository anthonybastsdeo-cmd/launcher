package com.aurora.launcher;

import android.content.Context;
import java.io.*;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

final class JarvisVoiceModel {
    static final String MODEL = "vosk-model-small-pt-0.3";
    static final long BYTES = 32453112L;
    static final String SHA256 = "6e1ce909032e1afa7a88e68a3d628ecafff302bdf195befab308826c395e93b7";
    static File path(Context c) {return new File(c.getNoBackupFilesDir(), MODEL);}
    static boolean ready(Context c) {return new File(path(c), ".ready").isFile();}
    interface Progress {void update(int percentage);}
    static synchronized void install(Context c, Progress progress) throws Exception {
        if (ready(c)) return;
        File archive = File.createTempFile("voice-", ".zip", c.getCacheDir());
        File stage = new File(c.getNoBackupFilesDir(), MODEL+".stage");
        remove(stage);
        try {
            MessageDigest hash = MessageDigest.getInstance("SHA-256");
            HttpsURLConnection conn = (HttpsURLConnection)new URL("https://alphacephei.com/vosk/models/"+MODEL+".zip").openConnection();
            conn.setConnectTimeout(15000); conn.setReadTimeout(20000);
            byte[] buffer = new byte[65536]; long count=0; int last=-1;
            try (InputStream in = conn.getInputStream(); OutputStream out = new FileOutputStream(archive)) {
                int n;
                while ((n=in.read(buffer))!=-1) {
                    count+=n;
                    if(count>BYTES) throw new IOException("Tamanho inesperado");
                    out.write(buffer,0,n); hash.update(buffer,0,n);
                    int pct=(int)(count*100/BYTES);
                    if(pct!=last){progress.update(pct);last=pct;}
                }
            } finally {conn.disconnect();}
            StringBuilder checksum=new StringBuilder();
            for(byte b:hash.digest())checksum.append(String.format(Locale.ROOT,"%02x",b&255));
            if(count!=BYTES || !SHA256.contentEquals(checksum))throw new IOException("Download incompleto");
            if(!stage.mkdir())throw new IOException("Armazenamento indisponível");
            try (ZipInputStream zip=new ZipInputStream(new BufferedInputStream(new FileInputStream(archive)))) {
                ZipEntry e;
                while ((e=zip.getNextEntry())!=null) {
                    if(e.isDirectory()) continue;
                    if(!e.getName().startsWith(MODEL+"/"))throw new IOException("Modelo inválido");
                    File f=new File(stage,e.getName().substring(MODEL.length()+1));
                    if(!f.getCanonicalPath().startsWith(stage.getCanonicalPath()+File.separator))throw new IOException("Caminho inválido");
                    File parent=f.getParentFile();
                    if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("Sem espaço");
                    try(OutputStream out=new BufferedOutputStream(new FileOutputStream(f))){
                        int n;while((n=zip.read(buffer))!=-1)out.write(buffer,0,n);
                    }
                }
            }
            if(!new File(stage,"final.mdl").isFile()||!new File(stage,".ready").createNewFile())throw new IOException("Modelo inválido");
            if(!stage.renameTo(path(c)))throw new IOException("Falha ao instalar");
        } finally {archive.delete();remove(stage);}
    }
    private static void remove(File f){File[] kids=f.listFiles();if(kids!=null)for(File k:kids)remove(k);f.delete();}
}
