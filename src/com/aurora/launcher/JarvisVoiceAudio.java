package com.aurora.launcher;

import android.content.Context;
import android.media.*;
import android.os.SystemClock;
import io.homeassistant.companion.android.microwakeword.MicroWakeWord;
import java.io.*;
import java.util.Arrays;
import org.json.JSONObject;
import org.vosk.*;

final class JarvisVoiceAudio implements Runnable {
    interface Events {
        void listening();
        void partial(String text);
        void level(float amplitude);
        void result(String text, byte[] pcm);
        void timeout();
        void failed();
    }
    private final Context context;
    private final Events events;
    private volatile boolean stopped,paused,followUp;
    private volatile int resetSerial;
    JarvisVoiceAudio(Context c,Events e){context=c;events=e;}
    void stop(){stopped=true;}
    void reset(){resetSerial++;paused=false;}
    void follow(){followUp=true;reset();}
    private static byte[] bytes(InputStream in)throws IOException{
        try(InputStream src=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;while((n=src.read(buf))!=-1)out.write(buf,0,n);return out.toByteArray();
        }
    }
    public void run(){
        AudioRecord rec=null;
        try(Model model=new Model(JarvisVoiceModel.path(context).getPath());
            Recognizer speech=new Recognizer(model,16000f);
            MicroWakeWord wake=new MicroWakeWord(bytes(context.getAssets().open("jarvis-voice/hey_jarvis.tflite")))){
            PortugueseCall whatsApp=commandPattern("whatsapp"),youtube=commandPattern("youtube");
            String acousticCommand="";
            PortugueseCall pt=new PortugueseCall(context.getAssets().open("jarvis-voice/chamada-pt.bin"));
            if(stopped)return;
            int min=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
            rec=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,Math.max(6400,min));
            rec.startRecording();
            if(rec.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IOException();
            short[] frame=new short[320];short[][] ring=new short[10][320];
            ByteArrayOutputStream audio=new ByteArrayOutputStream();
            boolean active=false,hasSpeech=false;
            long start=0,lastLoud=0,nextText=0;
            int pos=0,serial=resetSerial;long nextLevel=0;
            while(!stopped){
                int offset=0;
                while(offset<320&&!stopped){
                    int n=rec.read(frame,offset,320-offset);
                    if(n<=0)throw new IOException("Microfone ocupado");offset+=n;
                }
                if(stopped)break;
                if(serial!=resetSerial){
                    serial=resetSerial;active=false;audio.reset();speech.reset();wake.reset();pt.reset();
                    for(short[] slot:ring)Arrays.fill(slot,(short)0);
                }
                if(paused)continue;
                long now=SystemClock.elapsedRealtime();
                if(!active){
                    System.arraycopy(frame,0,ring[pos],0,320);pos=(pos+1)%ring.length;
                    boolean follow=followUp;
                    if(!follow && !wake.detect(frame) && !pt.detect(frame))continue;
                    followUp=false;active=true;hasSpeech=false;start=now;lastLoud=now;nextText=now+250;
                    speech.reset();audio.reset();
                    whatsApp.reset();youtube.reset();acousticCommand="";
                    if(!follow){
                        events.listening();
                        for(int i=0;i<ring.length;i++){
                            short[] piece=ring[(pos+i)%ring.length];speech.acceptWaveForm(piece,320);write(audio,piece);
                        }
                    }
                    continue;
                }
                long sum=0;for(short v:frame)sum+=(long)v*v;
                if(now>=nextLevel){
                    nextLevel=now+90;events.level((float)Math.min(1,Math.sqrt(sum/320.0)/2200));
                }
                if(sum/frame.length>180L*180 && now-start>100){lastLoud=now;hasSpeech=true;}
                write(audio,frame);
                if(now-start<3300 && acousticCommand.isEmpty()){
                    if(whatsApp.detect(frame))acousticCommand="abre o WhatsApp";
                    else if(youtube.detect(frame))acousticCommand="abre o YouTube";
                }
                boolean endpoint=speech.acceptWaveForm(frame,frame.length);
                String text="";
                if(endpoint)text=new JSONObject(speech.getResult()).optString("text");
                else if(now>=nextText){
                    nextText=now+250;text=new JSONObject(speech.getPartialResult()).optString("partial");
                    if(!clean(text).isEmpty())events.partial(clean(text));
                }
                boolean ended=(endpoint&&hasSpeech&&!clean(text).isEmpty())||(hasSpeech&&now-lastLoud>900&&now-start>500)||now-start>=12000;
                if(ended){
                    if(!endpoint)text=new JSONObject(speech.getFinalResult()).optString("text");
                    String heard=clean(text);
                    if(!acousticCommand.isEmpty() && (heard.isEmpty() || heard.matches("(?iu)^(abr[ae]|abrir)( .*)?$")))
                        heard=acousticCommand;
                    paused=true;events.result(heard,audio.toByteArray());
                }else if(!hasSpeech&&now-start>5500){paused=true;events.timeout();}
            }
        }catch(Exception|LinkageError e){if(!stopped)events.failed();}
        finally{if(rec!=null){try{rec.stop();}catch(RuntimeException ignored){}rec.release();}}
    }
    private PortugueseCall commandPattern(String name)throws IOException{
        return new PortugueseCall(context.getAssets().open("jarvis-voice/"+name+".bin"),.10f);
    }
    static String clean(String value){
        return value.trim().replaceFirst("(?iu)^(?:(?:e a[ií]|a[ií]|ei|hey|oi)\\s*[,!]?\\s*)?(?:d?j[aá]rvis|j[aá]rves|jarves)\\b[\\s,!.]*","").trim()
                .replaceFirst("(?iu)^(?:[aá]rvis|vis|ves|[aá]rves)\\b[\\s,!.]*(?=(?:abr[ae]|abrir|ativar|ative|ligar)\\b|$)","").trim();
    }
    private static void write(ByteArrayOutputStream out,short[] samples){
        for(short v:samples){out.write(v&255);out.write((v>>>8)&255);}
    }
}
