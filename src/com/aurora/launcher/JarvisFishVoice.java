package com.aurora.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/** Optional speech service. Only explicitly selected text, using the free developer model. */
final class JarvisFishVoice {
    static final String REFERENCE_ID="82d13948027e4be69892dd3d0104e681";
    private static final String ALIAS="aura.jarvis.fish.voice";
    private final SharedPreferences settings;

    JarvisFishVoice(Context context) {
        settings=context.getSharedPreferences("jarvis_fish_voice",Context.MODE_PRIVATE);
    }

    boolean configured(){return settings.contains("data");}

    void remove(){settings.edit().clear().apply();}

    private SecretKey key(boolean create)throws Exception{
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        SecretKey secret=(SecretKey)store.getKey(ALIAS,null);
        if(secret!=null)return secret;
        if(!create)throw new IOException("Chave indisponível");
        KeyGenerator generator=KeyGenerator.getInstance("AES","AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return generator.generateKey();
    }

    void save(String token)throws Exception{
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key(true));
        byte[] encrypted=cipher.doFinal(token.getBytes(StandardCharsets.UTF_8));
        if(!settings.edit().putString("data",Base64.encodeToString(encrypted,Base64.NO_WRAP))
                .putString("iv",Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)).commit())throw new IOException();
    }

    private String token()throws Exception{
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,Base64.decode(settings.getString("iv",""),Base64.DEFAULT)));
        return new String(cipher.doFinal(Base64.decode(settings.getString("data",""),Base64.DEFAULT)),StandardCharsets.UTF_8);
    }

    byte[] synthesize(String text)throws Exception{
        if(text.trim().isEmpty()||text.length()>500)throw new IOException("Selecione até 500 caracteres.");
        HttpsURLConnection connection=(HttpsURLConnection)new URL("https://api.fish.audio/v1/tts").openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(25000);
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setRequestProperty("Authorization","Bearer "+token());
        connection.setRequestProperty("Content-Type","application/json");
        connection.setRequestProperty("model","s2.1-pro-free");
        JSONObject body=new JSONObject().put("text",text).put("reference_id",REFERENCE_ID).put("format","mp3");
        try{
            try(OutputStream out=connection.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}
            int code=connection.getResponseCode();
            if(code!=200)throw new IOException("Fish Audio HTTP "+code);
            String mime=connection.getContentType();
            if(mime==null||!(mime.startsWith("audio/")||mime.startsWith("application/octet-stream")))throw new IOException("Áudio inválido");
            try(InputStream in=connection.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buffer=new byte[8192];int count;
                while((count=in.read(buffer))!=-1){
                    if(out.size()+count>3000000)throw new IOException("Áudio muito grande");
                    out.write(buffer,0,count);
                }
                if(out.size()==0)throw new IOException("Áudio vazio");
                return out.toByteArray();
            }
        } finally {connection.disconnect();}
    }
}
