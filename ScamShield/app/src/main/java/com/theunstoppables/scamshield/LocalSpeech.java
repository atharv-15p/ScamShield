package com.theunstoppables.scamshield;
import android.content.*;
import android.os.*;
import android.speech.*;

// Only the explicitly on-device recognizer may be used for regional languages.
final class LocalSpeech implements RecognitionListener {
    private final VoiceEngine.Listener listener;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Intent intent=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
    private SpeechRecognizer engine;
    private boolean stopped,finishing;
    LocalSpeech(VoiceEngine.Listener l){listener=l;}
    void start(Context context,String lang){
        try{
            if(Build.VERSION.SDK_INT<31||!SpeechRecognizer.isOnDeviceRecognitionAvailable(context)){fail();return;}
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE,lang);
            intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true);
            intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);
            engine=SpeechRecognizer.createOnDeviceSpeechRecognizer(context);
            engine.setRecognitionListener(this);listen();
        }catch(Exception e){fail();}
    }
    private void listen(){if(!stopped)try{engine.startListening(intent);}catch(Exception e){fail();}}
    private void fail(){if(!stopped){close();listener.ended("regional");}}
    void finish(){
        finishing=true;
        handler.removeCallbacksAndMessages(null);
        try{engine.stopListening();}catch(Exception ignored){complete();}
    }
    private void complete(){if(!stopped){close();listener.ended(null);}}
    void close(){stopped=true;handler.removeCallbacksAndMessages(null);if(engine!=null){engine.destroy();engine=null;}}
    public void onReadyForSpeech(Bundle b){if(!stopped)listener.ready();}
    public void onBeginningOfSpeech(){}
    public void onBufferReceived(byte[] b){}
    public void onRmsChanged(float n){if(!stopped)listener.meter(Math.min(100,Math.max(0,(int)(n*7))));}
    public void onEndOfSpeech(){}
    public void onEvent(int n,Bundle b){}
    public void onError(int error){
        if(stopped)return;
        if(finishing){complete();return;}
        if(error==SpeechRecognizer.ERROR_SPEECH_TIMEOUT||error==SpeechRecognizer.ERROR_NO_MATCH)handler.postDelayed(this::listen,500);
        else fail();
    }
    private void parse(Bundle b,boolean done){
        if(stopped)return;
        java.util.ArrayList<String> lines=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if(lines!=null&&!lines.isEmpty())listener.speech(lines.get(0),done,SystemClock.elapsedRealtime());
    }
    public void onPartialResults(Bundle b){parse(b,false);}
    public void onResults(Bundle b){parse(b,true);if(finishing)complete();else if(!stopped)handler.postDelayed(this::listen,400);}
}
