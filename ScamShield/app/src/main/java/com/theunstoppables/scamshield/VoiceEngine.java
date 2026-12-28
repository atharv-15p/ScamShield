package com.theunstoppables.scamshield;

import android.content.Context;
import android.content.res.AssetManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;
import java.io.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

/** Audio stays in memory. Only the bundled acoustic model is copied to app-private disk. */
final class VoiceEngine {
    interface Listener {
        void ready();
        void meter(int level);
        void speech(String text, boolean complete, long decodedAt);
        void ended(String error);
    }
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Context context;
    private final Listener listener;
    private final int language;
    private volatile boolean stop, cancelled;

    VoiceEngine(Context context,Listener listener){this(context,listener,0);}
    VoiceEngine(Context context,Listener listener,int language){
        this.language=language;
        this.context=context.getApplicationContext();
        this.listener=listener;
    }
    void start(){worker.execute(this::run);}
    void finish(){stop=true;}
    void cancel(){cancelled=true;stop=true;main.removeCallbacksAndMessages(null);}
    private void post(Runnable r){main.post(()->{if(!cancelled)r.run();});}

    private void copy(AssetManager assets,String path,File dest) throws IOException {
        if(stop)throw new InterruptedIOException();
        String[] files=assets.list(path);
        if(files==null)throw new IOException();
        if(files.length>0){
            if(!dest.isDirectory()&&!dest.mkdirs())throw new IOException();
            for(String f:files)copy(assets,path+"/"+f,new File(dest,f));
        }else{
            try(InputStream in=assets.open(path);OutputStream out=new FileOutputStream(dest)){
                byte[] buf=new byte[32768];
                int read;
                while((read=in.read(buf))!=-1)out.write(buf,0,read);
            }
        }
    }
    private void run(){
        String error="Offline English model unavailable. Check free space and reinstall the call build.";
        try{
            File folder=language==0?new File(context.getNoBackupFilesDir(),"in-en-04"):SpeechPack.folder(context.getNoBackupFilesDir(),language);
            File done=new File(folder,".ready");
            if(language!=0&&!SpeechPack.ready(folder)){
                try(InputStream bundled=context.getAssets().open(folder.getName()+".zip",AssetManager.ACCESS_STREAMING)){
                    SpeechPack.install(folder,bundled,mb->{if(stop)throw new java.util.concurrent.CancellationException();});
                }
            }
            if(language==0&&!done.exists()){copy(context.getAssets(),"model",folder);done.createNewFile();}
            int sampleRate=language==0?8000:16000;
            try(Model model=new Model(folder.getAbsolutePath());Recognizer recognizer=new Recognizer(model,(float)sampleRate)){
                error="Microphone unavailable. Close other audio apps or use a separate listening phone.";
                if(record(recognizer))error=null;
            }
        }catch(Exception|LinkageError ignored){ /* Never log audio, transcript or native diagnostics. */ }
        String message=stop?null:error;
        post(()->listener.ended(message));
    }
    private void notifySpeech(String words,boolean done){
        if(words.trim().isEmpty())return;
        long time=SystemClock.elapsedRealtime();
        post(()->listener.speech(words,done,time));
    }
    @android.annotation.SuppressLint("MissingPermission")
    private boolean record(Recognizer r)throws Exception{
        int channel=AudioFormat.CHANNEL_IN_MONO,format=AudioFormat.ENCODING_PCM_16BIT;
        for(int source:new int[]{MediaRecorder.AudioSource.VOICE_RECOGNITION,MediaRecorder.AudioSource.MIC}){
            for(int rate:language==0?new int[]{8000,16000}:new int[]{16000}){
                if(stop)return true;
                AudioRecord mic=null;
                try{
                    int min=AudioRecord.getMinBufferSize(rate,channel,format);
                    if(min<=0)continue;
                    mic=new AudioRecord(source,rate,channel,format,Math.max(min*2,rate));
                    if(mic.getState()!=AudioRecord.STATE_INITIALIZED)continue;
                    mic.startRecording();
                    if(mic.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)continue;
                    post(listener::ready);
                    short[] buffer=new short[rate/10];
                    int silent=0,blocks=0;
                    String last="";
                    while(!stop){
                        int n=mic.read(buffer,0,buffer.length);
                        if(n<=0)break;
                        double power=0;
                        for(int i=0;i<n;i++)power+=(double)buffer[i]*buffer[i];
                        silent=power==0?silent+n:0;
                        if(++blocks%2==0){
                            int level=(int)Math.min(100,Math.max(0,32*Math.log10(Math.max(1,Math.sqrt(power/n))/6)));
                            post(()->listener.meter(level));
                        }
                        if(silent>=3*rate)continue;
                        if(language==0&&rate==16000){
                            n/=2;
                            for(int i=0;i<n;i++)buffer[i]=(short)((buffer[2*i]+buffer[2*i+1])/2);
                        }
                        boolean done=r.acceptWaveForm(buffer,n);
                        String text=new JSONObject(done?r.getResult():r.getPartialResult()).optString(done?"text":"partial");
                        if(done||!text.equals(last))notifySpeech(text,done);
                        last=done?"":text;
                    }
                    if(stop){
                        if(!cancelled)notifySpeech(new JSONObject(r.getFinalResult()).optString("text"),true);
                        return true;
                    }
                    if(silent>=3*rate)break;
                }catch(IllegalArgumentException|IllegalStateException ignored){
                    // Try another supported input format without attempting to capture telephony audio.
                }finally{if(mic!=null)mic.release();}
            }
        }
        return false;
    }
}
