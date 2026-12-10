package com.aurora.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.widget.*;
import android.view.Gravity;
import android.view.View;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.lang.ref.WeakReference;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

/** Optional city-based weather. No device location permission and no background service. */
final class WeatherPanel {
    private final Activity host;
    private final SharedPreferences prefs;
    private final Runnable changed;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final List<WeakReference<TextView>> labels=new ArrayList<>();
    private boolean busy,closed;
    private int ticket;
    private long lastAttempt;

    WeatherPanel(Activity host,SharedPreferences prefs,Runnable changed){
        this.host=host;this.prefs=prefs;this.changed=changed;
    }
    boolean enabled(){return prefs.getBoolean("weatherEnabled",false)&&!prefs.getString("weatherCity","").isEmpty();}
    void configure(){
        if(closed||host.isFinishing()||host.isDestroyed())return;
        EditText city=new EditText(host);city.setSingleLine(true);city.setHint("Nome da cidade");
        city.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(80)});
        LinearLayout form=new LinearLayout(host);form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20),dp(10),dp(20),0);
        TextView detail=new TextView(host);
        detail.setTextColor(AuraPalette.MUTED);
        detail.setText("A cidade escolhida é consultada no Open-Meteo. O widget atualiza enquanto o AURA está em uso. Sua localização GPS não é solicitada.");
        form.addView(detail);form.addView(city,new LinearLayout.LayoutParams(-1,dp(52)));
        AlertDialog.Builder builder=new AlertDialog.Builder(host).setTitle("Clima por cidade").setView(form)
                .setNegativeButton("Cancelar",null).setPositiveButton("Buscar",(d,i)->{
                    String name=city.getText().toString().trim();
                    if(name.length()>=2)findCity(name);
                    else Toast.makeText(host,"Informe pelo menos duas letras.",Toast.LENGTH_SHORT).show();
                });
        if(enabled())builder.setNeutralButton("Desativar",(d,i)->disable());
        AlertDialog dialog=builder.create();
        EditMotion.styleDialog(host,dialog);dialog.show();
    }
    private void disable(){
        ticket++;busy=false;lastAttempt=0;
        prefs.edit().remove("weatherCity").remove("weatherLatitude").remove("weatherLongitude")
                .remove("weatherReading").remove("weatherTime").putBoolean("weatherEnabled",false).apply();
        labels.clear();changed.run();
    }
    private void findCity(String city){
        if(closed)return;
        busy=true;
        int token=++ticket;
        Toast.makeText(host,"Buscando cidades…",Toast.LENGTH_SHORT).show();
        worker.execute(()->{
            List<Place> places=new ArrayList<>();
            try{
                JSONObject doc=request("https://geocoding-api.open-meteo.com/v1/search?name="+
                        URLEncoder.encode(city,"UTF-8")+"&count=8&language=pt&format=json");
                JSONArray results=doc.optJSONArray("results");
                if(results!=null)for(int i=0;i<results.length();i++){
                    JSONObject item=results.getJSONObject(i);
                    double lat=item.optDouble("latitude"),lon=item.optDouble("longitude");
                    if(!validCoordinates(lat,lon))continue;
                    String label=item.optString("name");
                    if(label.isEmpty())continue;
                    String admin=item.optString("admin1"),country=item.optString("country");
                    if(!admin.isEmpty()&&!admin.equals(label))label+=" · "+admin;
                    if(!country.isEmpty())label+=" · "+country;
                    places.add(new Place(label,lat,lon));
                }
                host.runOnUiThread(()->{
                    if(!available(token))return;
                    busy=false;
                    if(!host.hasWindowFocus())return;
                    if(places.isEmpty()){toast("Nenhuma cidade encontrada.");return;}
                    String[] names=new String[places.size()];
                    for(int i=0;i<names.length;i++)names[i]=places.get(i).label;
                    new AlertDialog.Builder(host).setTitle("Escolha sua cidade")
                            .setItems(names,(d,i)->select(places.get(i))).setNegativeButton("Cancelar",null).show();
                });
            }catch(Exception failure){host.runOnUiThread(()->{if(available(token)){busy=false;toast("Consulta indisponível. Tente novamente.");}});}
        });
    }
    private void select(Place place){
        prefs.edit().putBoolean("weatherEnabled",true).putString("weatherCity",place.label)
                .putString("weatherLatitude",Double.toString(place.lat)).putString("weatherLongitude",Double.toString(place.lon))
                .remove("weatherReading").remove("weatherTime").apply();
        busy=false;lastAttempt=0;
        changed.run();
        refresh(true);
    }
    void maybeRefresh(){
        if(enabled())refresh(false);
    }
    private void refresh(boolean force){
        if(!enabled()||closed||busy)return;
        long now=System.currentTimeMillis();
        long last=prefs.getLong("weatherTime",0);
        if(!force&&((now>=last&&now-last<30*60_000L)||(now>=lastAttempt&&now-lastAttempt<5*60_000L)))return;
        double lat,lon;
        try{lat=Double.parseDouble(prefs.getString("weatherLatitude",""));lon=Double.parseDouble(prefs.getString("weatherLongitude",""));}
        catch(NumberFormatException bad){return;}
        if(!validCoordinates(lat,lon))return;
        busy=true;lastAttempt=now;int token=++ticket;
        String query=String.format(Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,weather_code&temperature_unit=celsius&timezone=auto",lat,lon);
        worker.execute(()->{
            try{
                JSONObject current=request(query).getJSONObject("current");
                double temperature=current.getDouble("temperature_2m");
                if(!Double.isFinite(temperature)||temperature < -100||temperature>100)throw new IOException("invalid temperature");
                int code=current.getInt("weather_code");
                String value=Math.round(temperature)+" °C · "+description(code);
                host.runOnUiThread(()->{
                    if(!available(token))return;
                    busy=false;
                    prefs.edit().putString("weatherReading",value).putLong("weatherTime",System.currentTimeMillis()).apply();
                    refreshCards();
                });
            }catch(Exception e){host.runOnUiThread(()->{
                if(!available(token))return;
                busy=false;refreshCards();if(force)toast("Clima indisponível no momento.");
            });}
        });
    }
    private boolean available(int token){return !closed&&!host.isFinishing()&&!host.isDestroyed()&&ticket==token;}
    private static boolean validCoordinates(double lat,double lon){
        return Double.isFinite(lat)&&Double.isFinite(lon)&&Math.abs(lat)<=90&&Math.abs(lon)<=180;
    }
    private static JSONObject request(String address)throws Exception{
        HttpURLConnection connection=(HttpURLConnection)new URL(address).openConnection();
        connection.setConnectTimeout(8000);connection.setReadTimeout(8000);
        connection.setInstanceFollowRedirects(false);connection.setRequestProperty("Accept","application/json");
        try{
            if(connection.getResponseCode()!=200)throw new IOException("HTTP");
            try(InputStream in=connection.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buffer=new byte[4096];int n;
                while((n=in.read(buffer))!=-1){if(out.size()+n>128*1024)throw new IOException("too large");out.write(buffer,0,n);}
                return new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
            }
        }finally{connection.disconnect();}
    }
    private static String description(int code){
        if(code==0)return "Céu limpo";
        if(code<=3&&code>=1)return "Nuvens";
        if(code==45||code==48)return "Neblina";
        if(code>=95)return "Trovoadas";
        if(code>=71&&code<=77||code==85||code==86)return "Neve";
        if(code>=51&&code<=82)return "Chuva";
        return "Condições variáveis";
    }
    View card(){
        LinearLayout card=new LinearLayout(host);card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14),dp(12),dp(14),dp(10));
        card.setBackground(Glass.surface(host,23,0xff295574,54));
        TextView name=new TextView(host);name.setText(prefs.getString("weatherCity",""));
        name.setTextSize(13);name.setTextColor(AuraPalette.MUTED);name.setSingleLine(true);name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        card.addView(name);
        TextView value=new TextView(host);value.setTextSize(20);value.setTextColor(AuraPalette.INK);value.setText(reading());
        card.addView(value,new LinearLayout.LayoutParams(-1,-2));
        for(int i=labels.size()-1;i>=0;i--)if(labels.get(i).get()==null)labels.remove(i);
        labels.add(new WeakReference<>(value));
        TextView update=new TextView(host);update.setText("Atualizar · Open-Meteo");update.setTextSize(12);update.setTextColor(AuraPalette.ACCENT);
        update.setMinHeight(dp(40));update.setGravity(Gravity.CENTER_VERTICAL);
        update.setOnClickListener(v->refresh(true));update.setOnLongClickListener(v->{configure();return true;});
        card.addView(update);
        return card;
    }
    private String reading(){
        String reading=prefs.getString("weatherReading","");
        long time=prefs.getLong("weatherTime",0);
        if(reading.isEmpty()||time<=0)return "Toque para atualizar";
        return reading+"\n"+DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT,Locale.forLanguageTag("pt-BR")).format(new Date(time));
    }
    private void refreshCards(){
        for(int i=labels.size()-1;i>=0;i--){
            TextView label=labels.get(i).get();if(label==null)labels.remove(i);else label.setText(reading());
        }
    }
    void close(){closed=true;ticket++;worker.shutdownNow();}
    private void toast(String copy){Toast.makeText(host,copy,Toast.LENGTH_SHORT).show();}
    private int dp(float value){return Math.round(value*host.getResources().getDisplayMetrics().density);}
    private static final class Place {
        final String label;final double lat,lon;
        Place(String label,double lat,double lon){this.label=label;this.lat=lat;this.lon=lon;}
    }
}
