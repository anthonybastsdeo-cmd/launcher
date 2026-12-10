package com.aurora.launcher;

import android.content.Context;
import android.content.Intent;
import android.os.*;
import android.speech.*;
import java.util.ArrayList;
import java.util.function.Consumer;

/** Re-decode the captured utterance with the device's local pt-BR recognizer when available. */
final class JarvisLocalSpeech implements RecognitionListener {
    private final Handler handler=new Handler(Looper.getMainLooper());
    private SpeechRecognizer recognizer;
    private ParcelFileDescriptor input,output;
    private Consumer<String> done;
    private final Runnable timeout=()->finish("");
    void decode(Context c,byte[] pcm,Consumer<String> callback){
        cancel();done=callback;
        if(Build.VERSION.SDK_INT<33||pcm.length<640||!SpeechRecognizer.isOnDeviceRecognitionAvailable(c)){finish("");return;}
        try{
            ParcelFileDescriptor[] pair=ParcelFileDescriptor.createPipe();
            input=pair[0];output=pair[1];
            recognizer=SpeechRecognizer.createOnDeviceSpeechRecognizer(c);
            recognizer.setRecognitionListener(this);
            Intent req=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"pt-BR")
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE,input)
                .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT,1)
                .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE,16000)
                .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING,android.media.AudioFormat.ENCODING_PCM_16BIT);
            recognizer.startListening(req);
            final ParcelFileDescriptor writer=output;
            new Thread(()->{try(ParcelFileDescriptor.AutoCloseOutputStream out=new ParcelFileDescriptor.AutoCloseOutputStream(writer)){out.write(pcm);}catch(Exception ignored){}},"Jarvis-pcm").start();
            handler.postDelayed(timeout,3500);
        }catch(Exception e){finish("");}
    }
    void cancel(){done=null;clear();}
    private void clear(){
        handler.removeCallbacks(timeout);
        if(recognizer!=null){recognizer.destroy();recognizer=null;}
        try{if(input!=null)input.close();}catch(Exception ignored){}input=null;
        try{if(output!=null)output.close();}catch(Exception ignored){}output=null;
    }
    private void finish(String value){Consumer<String> cb=done;done=null;clear();if(cb!=null)cb.accept(value);}
    public void onResults(Bundle b){ArrayList<String> r=b==null?null:b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);finish(r==null||r.isEmpty()?"":JarvisVoiceAudio.clean(r.get(0)));}
    public void onError(int e){finish("");}
    public void onReadyForSpeech(Bundle b){}public void onBeginningOfSpeech(){}public void onRmsChanged(float v){}
    public void onBufferReceived(byte[] b){}public void onEndOfSpeech(){}public void onPartialResults(Bundle b){}public void onEvent(int e,Bundle b){}
}
