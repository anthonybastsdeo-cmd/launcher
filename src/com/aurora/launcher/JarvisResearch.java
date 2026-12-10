package com.aurora.launcher;

import android.text.Html;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;

/** Public research data; no generative API, keys, background requests or remote execution. */
final class JarvisResearch {
    static final class Report {
        final String answer,source;
        final List<String> links;
        Report(String answer,String source,List<String> links){this.answer=answer;this.source=source;this.links=links;}
    }
    interface Reader { String get(String url,int limit) throws Exception; }
    private final Reader reader;
    JarvisResearch(){this(JarvisResearch::download);}
    JarvisResearch(Reader reader){this.reader=reader;}
    private static String enc(String s)throws Exception{return URLEncoder.encode(s,"UTF-8");}
    private static String clean(String s,int max) {
        if(s==null)return "";
        if(s.indexOf('<')>=0||s.indexOf('&')>=0)s=Html.fromHtml(s,Html.FROM_HTML_MODE_LEGACY).toString();
        s=s.replaceAll("\\s+"," ").trim();
        if(s.length()<=max)return s;
        int stop=s.lastIndexOf(' ',max);
        return s.substring(0,stop>max*.75?stop:max).trim()+"…";
    }
    static Report unavailable(String why){return new Report(why,"Pesquisa · sem resultado",Collections.emptyList());}
    Report search(JarvisResearchIntent req)throws Exception {
        if(!JarvisResearchIntent.canSend(req.topic))return unavailable("Escreva um assunto de pesquisa, sem dados pessoais, links ou credenciais.");
        switch(req.source){
            case MULTIPLE:{
                List<String> links=new ArrayList<>();
                StringBuilder text=new StringBuilder();
                for(boolean useWiki:new boolean[]{true,false}){
                    try{
                        Report part=useWiki?wiki(req.topic):science(req.topic);
                        text.append(part.answer).append("\n\n");
                        links.addAll(part.links);
                    }catch(Exception unavailable){
                        text.append(useWiki?"Wikipédia":"Crossref").append(" indisponível nesta consulta.\n\n");
                    }
                }
                return new Report(text.toString().trim(),"Consulta a Wikipédia e Crossref",links);
            }
            case NASA:return nasa(req.topic);
            case SCIENCE:return science(req.topic);
            case IBGE:return ibge(req.topic);
            default:return wiki(req.topic);
        }
    }
    private Report wiki(String topic)throws Exception{
        String url="https://pt.wikipedia.org/w/api.php?action=query&generator=search&gsrnamespace=0&gsrlimit=3"
                +"&prop=extracts%7Cinfo%7Cpageprops&exintro=1&explaintext=1&exsentences=5&inprop=url&format=json&formatversion=2&gsrsearch="+enc(topic);
        JSONObject doc=new JSONObject(reader.get(url,600000));
        JSONObject query=doc.optJSONObject("query");
        JSONArray pages=query==null?null:query.optJSONArray("pages");
        if(pages==null||pages.length()==0)return unavailable("Não encontrei um artigo correspondente. Tente escrever apenas o nome do assunto.");
        ArrayList<JSONObject> articles=new ArrayList<>();
        for(int i=0;i<pages.length();i++){
            JSONObject p=pages.optJSONObject(i);if(p!=null)articles.add(p);
        }
        articles.sort(Comparator.comparingInt(p->p.optInt("index",999)));
        ArrayList<String> links=new ArrayList<>();
        StringBuilder out=new StringBuilder("Resultados da Wikipédia em português\n");
        for(JSONObject page:articles){
            String title=clean(page.optString("title"),160);
            String extract=clean(page.optString("extract"),links.isEmpty()?1050:350);
            JSONObject props=page.optJSONObject("pageprops");
            if(title.isEmpty()||extract.isEmpty()||(props!=null&&props.has("disambiguation")))continue;
            long id=page.optLong("pageid",-1);if(id<0)continue;
            String link="https://pt.wikipedia.org/?curid="+id;
            links.add(link);
            out.append("\n[").append(links.size()).append("] ").append(title).append("\n").append(extract).append("\n").append(link).append("\n");
            if(links.size()>=2)break;
        }
        if(links.isEmpty())return unavailable("Encontrei resultados relacionados, mas sem um resumo utilizável. Reformule com o nome do tema.");
        out.append("\nTrechos adaptados para exibição da Wikipédia (CC BY-SA, salvo indicação contrária na página). Consulte o artigo e suas referências para verificar os fatos.");
        return new Report(out.toString(),"Wikipédia · "+date(),links);
    }
    private Report nasa(String topic)throws Exception{
        String normalized=JarvisLocalBrain.normalize(topic);
        Map<String,String> common=new HashMap<>();
        common.put("marte","Mars");common.put("lua","Moon");common.put("terra","Earth");common.put("sol","Sun");
        common.put("jupiter","Jupiter");common.put("buraco negro","black hole");common.put("sistema solar","solar system");
        String english=common.getOrDefault(normalized,topic);
        JSONObject j=new JSONObject(reader.get("https://images-api.nasa.gov/search?media_type=image&page_size=3&q="+enc(english),800000));
        JSONObject c=j.optJSONObject("collection");JSONArray entries=c==null?null:c.optJSONArray("items");
        if(entries==null||entries.length()==0)return unavailable("A biblioteca da NASA não retornou resultados para esse assunto. Tente o nome em inglês.");
        StringBuilder out=new StringBuilder("NASA · registros de imagens e missões (legendas originais, em inglês)\n");
        List<String> links=new ArrayList<>();
        for(int i=0;i<Math.min(entries.length(),3);i++){
            JSONObject item=entries.optJSONObject(i);JSONArray data=item==null?null:item.optJSONArray("data");
            JSONObject d=data==null?null:data.optJSONObject(0);if(d==null)continue;
            String id=d.optString("nasa_id"),title=clean(d.optString("title"),160),description=clean(d.optString("description"),450);
            if(!id.matches("[A-Za-z0-9_.-]{1,100}")||title.isEmpty())continue;
            String link="https://images.nasa.gov/details/"+id;
            links.add(link);out.append("\n[").append(links.size()).append("] ").append(title).append("\n").append(description).append("\n").append(link).append("\n");
        }
        if(links.isEmpty())return unavailable("A NASA não trouxe registros utilizáveis.");
        return new Report(out.toString(),"NASA Image and Video Library · "+date(),links);
    }
    private Report science(String topic)throws Exception{
        JSONObject doc=new JSONObject(reader.get("https://api.crossref.org/works?rows=3&select=title,DOI,published,container-title&query.bibliographic="+enc(topic),500000));
        JSONObject message=doc.optJSONObject("message");JSONArray entries=message==null?null:message.optJSONArray("items");
        if(entries==null||entries.length()==0)return unavailable("Não encontrei referências científicas para esse termo.");
        List<String> links=new ArrayList<>();
        StringBuilder out=new StringBuilder("Referências científicas encontradas no Crossref\n");
        for(int i=0;i<Math.min(entries.length(),3);i++){
            JSONObject item=entries.optJSONObject(i);if(item==null)continue;
            JSONArray titles=item.optJSONArray("title");
            String title=titles==null?"":clean(titles.optString(0),250);
            String doi=item.optString("DOI");
            if(title.isEmpty()||!doi.matches("10\\.\\d{4,9}/[^\\s]+"))continue;
            // Encode path segments, preserving the DOI separator.
            String link="https://doi.org/"+enc(doi).replace("%2F","/").replace("+","%20");
            JSONArray journals=item.optJSONArray("container-title");
            String journal=journals==null?"":clean(journals.optString(0),140);
            JSONObject published=item.optJSONObject("published");
            JSONArray dates=published==null?null:published.optJSONArray("date-parts");
            JSONArray parts=dates==null?null:dates.optJSONArray(0);
            int year=parts==null?0:parts.optInt(0,0);
            links.add(link);out.append("\n[").append(links.size()).append("] ").append(title).append("\n");
            if(!journal.isEmpty())out.append(journal).append(" ");
            if(year>0)out.append("(").append(year).append(")");
            out.append("\n").append(link).append("\n");
        }
        if(links.isEmpty())return unavailable("Não encontrei registros bibliográficos completos.");
        out.append("\nOs resultados são referências, não conclusões verificadas dos artigos. Leia os trabalhos originais.");
        return new Report(out.toString(),"Crossref · "+date(),links);
    }
    private Report ibge(String topic)throws Exception{
        String q=JarvisLocalBrain.normalize(topic).replaceFirst("^(municipio|cidade) (de )?","");
        String state="";
        String[] ufs={"ac","al","ap","am","ba","ce","df","es","go","ma","mt","ms","mg","pa","pb","pr","pe","pi","rj","rn","rs","ro","rr","sc","sp","se","to"};
        for(String uf:ufs)if(q.endsWith(" "+uf)){state=uf.toUpperCase(Locale.ROOT);q=q.substring(0,q.length()-3).trim();break;}
        String path=state.isEmpty()?"municipios":"estados/"+state+"/municipios";
        JSONArray entries=new JSONArray(reader.get("https://servicodados.ibge.gov.br/api/v1/localidades/"+path+"?view=nivelado",6000000));
        List<String> links=new ArrayList<>();
        StringBuilder out=new StringBuilder("Localidades · IBGE\n");
        for(int i=0;i<entries.length()&&links.size()<4;i++){
            JSONObject m=entries.optJSONObject(i);if(m==null)continue;
            String name=m.optString("municipio-nome",m.optString("nome"));
            if(!JarvisLocalBrain.normalize(name).equals(q))continue;
            long id=m.optLong("municipio-id",m.optLong("id",-1));if(id<0)continue;
            String uf=m.optString("UF-sigla",state);
            String link="https://servicodados.ibge.gov.br/api/v1/localidades/municipios/"+id;
            links.add(link);out.append("\n").append(name).append(uf.isEmpty()?"":" · "+uf).append("\nCódigo IBGE: ").append(id).append("\n").append(link).append("\n");
        }
        if(links.isEmpty())return unavailable("Não encontrei o município com esse nome. Tente, por exemplo, São João Batista SC.");
        return new Report(out.toString(),"IBGE · Localidades · "+date(),links);
    }
    private static String date(){return new java.text.SimpleDateFormat("dd/MM/yyyy",Locale.ROOT).format(new Date());}
    private static String download(String address,int maxBytes)throws Exception {
        URL url=new URL(address);
        String host=url.getHost();
        if(!"https".equals(url.getProtocol())||!Arrays.asList("pt.wikipedia.org","images-api.nasa.gov","api.crossref.org","servicodados.ibge.gov.br").contains(host))
            throw new IOException("Source not allowed");
        HttpsURLConnection connection=(HttpsURLConnection)url.openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setUseCaches(false);connection.setConnectTimeout(7000);connection.setReadTimeout(10000);
        connection.setRequestProperty("Accept","application/json");
        connection.setRequestProperty("User-Agent","AURA-Jarvis/1.13.0 (Android educational research; personal use)");
        try{
            if(connection.getResponseCode()!=200)throw new IOException("No response from source");
            int bytes=0,count;byte[] buf=new byte[8192];
            try(InputStream stream=connection.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                while((count=stream.read(buf))!=-1){
                    bytes+=count;if(bytes>maxBytes)throw new IOException("Response too large");
                    out.write(buf,0,count);
                }
                return new String(out.toByteArray(),StandardCharsets.UTF_8);
            }
        }finally{connection.disconnect();}
    }
}
