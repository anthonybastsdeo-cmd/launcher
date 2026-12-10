package com.aurora.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.JSONArray;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.List;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Encrypted, app-private memory; no automatic learning or transmission. */
final class JarvisLocalStore {
    private static final String ALIAS="aura.jarvis.local.memory";
    private final SharedPreferences storage;
    JarvisLocalStore(Context context) {
        storage=context.getSharedPreferences("jarvis_local_memory", Context.MODE_PRIVATE);
    }
    private SecretKey key(boolean create) throws Exception {
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        SecretKey existing=(SecretKey)store.getKey(ALIAS,null);
        if(existing!=null)return existing;
        if(!create)throw new java.security.KeyStoreException("Missing local memory key");
        KeyGenerator generator=KeyGenerator.getInstance("AES","AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return generator.generateKey();
    }
    synchronized List<JarvisLocalBrain.Lesson> load() throws Exception {
        List<JarvisLocalBrain.Lesson> lessons=new ArrayList<>();
        if(!storage.contains("data"))return lessons;
        JSONArray array=new JSONArray(decrypt("data","iv"));
        for(int i=0;i<array.length()&&i<JarvisLocalBrain.MAX_LESSONS;i++){
            JSONObject entry=array.getJSONObject(i);
            lessons.add(new JarvisLocalBrain.Lesson(entry.getString("q"),entry.getString("a")));
        }
        return lessons;
    }
    synchronized void write(List<JarvisLocalBrain.Lesson> lessons) throws Exception {
        if(lessons.size()>JarvisLocalBrain.MAX_LESSONS)throw new IllegalArgumentException("too many lessons");
        if(lessons.isEmpty()){
            if(!storage.edit().remove("data").remove("iv").commit())throw new java.io.IOException();
            return;
        }
        JSONArray array=new JSONArray();
        for(JarvisLocalBrain.Lesson l:lessons)array.put(new JSONObject().put("q",l.question).put("a",l.answer));
        encrypt("data","iv",array.toString());
    }

    synchronized String loadProfile() throws Exception {
        return storage.contains("profile") ? decrypt("profile","profile_iv") : "";
    }

    synchronized void saveProfile(String value) throws Exception {
        encrypt("profile","profile_iv",value);
    }

    private String decrypt(String dataName,String ivName) throws Exception {
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,Base64.decode(storage.getString(ivName,""),Base64.DEFAULT)));
        byte[] plain=cipher.doFinal(Base64.decode(storage.getString(dataName,""),Base64.DEFAULT));
        return new String(plain,StandardCharsets.UTF_8);
    }

    private void encrypt(String dataName,String ivName,String value) throws Exception {
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key(true));
        byte[] encrypted=cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
        if(!storage.edit().putString(dataName,Base64.encodeToString(encrypted,Base64.NO_WRAP))
                .putString(ivName,Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)).commit())
            throw new java.io.IOException();
    }
}
