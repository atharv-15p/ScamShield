package com.theunstoppables.scamshield;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;

public final class CallAnalysisActivity extends Activity implements VoiceEngine.Listener {
    private static final int NAVY=0xff091525,CARD=0xff142438,TEAL=0xff36d6c5,
        TEXT=0xfff4f7fc,MUTED=0xffbfd0df,AMBER=0xffffd180,RED=0xffffa298;
    private ScrollView scroll;
    private LinearLayout page;
    private TextView status,title,reason,advice,words,clock,signal,timing;
    private Button control,alert,mark,pair,receiverButton,metrics,history;
    private TextView receipt;
    private FamilyChannel sender;
    private volatile FamilyChannel receiver;
    private SessionEvidence evidence=new SessionEvidence();
    private ProgressBar meter;
    private CheckBox consent;
    private VoiceEngine engine;
    private long started,lastSpeech,lastSound,lastFinal;
    private boolean reviewed,finishing,permissionPrompt;
    private String previous="";
    private CallRisk highest=CallRisk.NONE;
    private final Handler main=new Handler(Looper.getMainLooper());

    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable box(int color){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(16));return d;
    }
    private <T extends View> T add(T v){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(10);page.addView(v,lp);return v;
    }
    private TextView label(String value,int size,int color){
        TextView v=add(new TextView(this));v.setText(value);v.setTextSize(size);v.setTextColor(color);
        if(size>=20)v.setTypeface(Typeface.DEFAULT_BOLD);return v;
    }
    private Button button(String value,View.OnClickListener click){
        Button b=add(new Button(this));b.setText(value);b.setAllCaps(false);b.setTextSize(18);
        b.setTextColor(NAVY);b.setBackground(box(TEAL));b.setMinHeight(dp(54));b.setOnClickListener(click);return b;
    }
    @Override protected void onCreate(Bundle bundle){
        super.onCreate(bundle);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setStatusBarColor(NAVY);
        getWindow().setNavigationBarColor(NAVY);
        getWindow().getDecorView().setSystemUiVisibility(0);
        scroll=new ScrollView(this);scroll.setBackgroundColor(NAVY);scroll.setFillViewport(true);
        scroll.setFitsSystemWindows(true);
        page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20),dp(12),dp(20),dp(32));scroll.addView(page);setContentView(scroll);
        Button back=button("‹   Back to ScamShield",v->finish());back.setBackground(box(CARD));back.setTextColor(TEAL);
        label("Live call analysis",28,TEXT);
        clock=label("OFFLINE   /   ENGLISH",15,TEAL);
        title=label("Ready to listen",24,TEXT);
        title.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE);
        reason=label("Use a second device on speakerphone, or play a fictional recording aloud.",18,TEXT);
        advice=label("This listens through the microphone. It cannot tap a SIM call on this phone.",17,MUTED);
        status=label("Microphone off",17,TEAL);
        signal=label("Input level",15,MUTED);
        meter=add(new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal));
        meter.setMax(100);meter.setProgressTintList(android.content.res.ColorStateList.valueOf(TEAL));
        consent=add(new CheckBox(this));consent.setText("Everyone agrees to local speech analysis. No audio or transcript is saved.");
        consent.setTextSize(17);consent.setTextColor(TEXT);consent.setButtonTintList(android.content.res.ColorStateList.valueOf(TEAL));
        consent.setSaveEnabled(false);
        control=button("Start listening",v->{if(engine==null)requestStart();else stopListening();});
        receipt=label("Family alerts off · private Wi-Fi optional",17,TEAL);
        receipt.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        mark=button("Mark cue now · start 5 s timer",v->{
            evidence.mark(SystemClock.elapsedRealtime());mark.setVisibility(View.GONE);
            clock.setText(evidence.summary(SystemClock.elapsedRealtime()));
        });
        mark.setVisibility(View.GONE);
        pair=button("Set up automatic family alerts",v->setupFamily());
        receiverButton=button("Receive family alerts",v->receiveFamily());
        history=button("Call alert history",v->openHistory());
        metrics=button("Run detection metrics",v->openMetrics());
        for(Button tool:new Button[]{pair,receiverButton,history,metrics,mark}){
            tool.setBackground(box(CARD));tool.setTextColor(TEAL);
        }
        alert=button("Review family alert",v->chooseContact());alert.setVisibility(View.GONE);
        label("Live transcript",20,TEXT);
        words=label("Speak a full English sentence, then pause.",18,TEXT);
        words.setBackground(box(CARD));words.setPadding(dp(16),dp(16),dp(16),dp(16));words.setSaveEnabled(false);
        timing=label("",15,MUTED);
        label("Try saying “Your parcel is out for delivery.” Then say “Please share your one time password.” Never use real codes.",16,MUTED);
    }
    private void requestStart(){
        if(!consent.isChecked()){status.setText("Confirm everyone’s consent first.");return;}
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            permissionPrompt=true;
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},8);return;
        }
        begin();
    }
    @Override public void onRequestPermissionsResult(int code,String[] names,int[] results){
        super.onRequestPermissionsResult(code,names,results);
        if(code!=8)return;
        permissionPrompt=false;
        if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED&&consent.isChecked()&&!isFinishing())begin();
        else status.setText("Allow microphone access in Android settings and try again.");
    }
    private void begin(){
        if(engine!=null)return;
        evidence=new SessionEvidence();
        for(Button tool:new Button[]{pair,receiverButton,history,metrics})tool.setVisibility(View.GONE);
        receipt.setText(sender==null?"Automatic family alerts off":"Automatic alerts on · first high-risk category only");
        highest=CallRisk.NONE;started=lastSpeech=lastSound=lastFinal=0;
        previous="";reviewed=finishing=false;
        consent.setVisibility(View.GONE);alert.setVisibility(View.GONE);timing.setText("");
        title.setText("Waiting for speech");title.setTextColor(TEXT);
        reason.setText("No verdict yet.");advice.setText("Keep this screen open. The highest risk stays visible.");
        words.setText("Waiting for clear words…");status.setText("Loading offline speech model…");
        control.setText("Stop listening");control.setBackground(box(RED));
        clock.setText("OFFLINE   /   ENGLISH");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        engine=new VoiceEngine(this,this);engine.start();scroll.smoothScrollTo(0,0);
        main.postDelayed(()->{if(engine!=null&&started==0)abort("Could not start recognition. Please retry.");},30000);
    }
    public void ready(){
        if(started==0){started=SystemClock.elapsedRealtime();evidence.start(started);mark.setVisibility(View.VISIBLE);tick();}
        status.setText("Listening · English");
    }
    private void tick(){
        if(engine==null||finishing)return;
        long now=SystemClock.elapsedRealtime();
        clock.setText(evidence.summary(now));
        if(now-Math.max(lastSpeech,started)>4600)
            status.setText(now-lastSound<3000?"Sound detected. Speak English slowly and pause.":"Very quiet or muted. Check microphone access and the speaker volume.");
        main.postDelayed(this::tick,1000);
    }
    public void meter(int value){
        evidence.audio(SystemClock.elapsedRealtime());
        meter.setProgress(value);
        signal.setText(value<14?"Input · quiet":"Input · sound detected");
        if(value>=14)lastSound=SystemClock.elapsedRealtime();
    }
    public void speech(String text,boolean done,long decodedAt){
        lastSpeech=SystemClock.elapsedRealtime();
        status.setText(done?"Sentence recognized":"Recognizing speech…");
        words.setText(text.substring(Math.max(0,text.length()-240)));
        String context=lastSpeech-lastFinal<6000?previous:"";
        CallRisk risk=CallRisk.assess(context,text);
        if(done){lastFinal=lastSpeech;previous=text.substring(Math.max(0,text.length()-120));}
        if(risk.level==0&&!done){
            if(!reviewed)title.setText("Checking speech…");
            return;
        }
        if(reviewed&&risk.level<=highest.level)return;
        reviewed=true;highest=risk;
        title.setText(risk.level==2?"High risk · possible scam":risk.level==1?"Caution · can’t verify":"No obvious red flags");
        title.setTextColor(risk.level==2?RED:risk.level==1?AMBER:TEAL);
        reason.setText(risk.reason);advice.setText(risk.action);
        timing.setText("Transcript to decision · "+(SystemClock.elapsedRealtime()-decodedAt)+" ms. Excludes speech recognition.");
        if(risk.level>0){
            scroll.smoothScrollTo(0,0);
            Vibrator vibrator=(Vibrator)getSystemService(VIBRATOR_SERVICE);
            if(vibrator!=null)vibrator.vibrate(VibrationEffect.createOneShot(risk.level==2?600:180,VibrationEffect.DEFAULT_AMPLITUDE));
        }
        if(risk.level==2){alert.setVisibility(View.VISIBLE);highRisk(risk);}
    }
    private void stopListening(){
        finishing=true;control.setEnabled(false);status.setText("Checking last words…");engine.finish();
        main.postDelayed(()->{if(engine!=null)abort("Stopped. Last words may be incomplete.");},3500);
    }
    private void abort(String message){
        if(engine!=null){engine.cancel();ended(message);}
    }
    public void ended(String error){
        main.removeCallbacksAndMessages(null);
        engine=null;previous="";finishing=false;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        consent.setChecked(false);consent.setVisibility(View.VISIBLE);
        words.setText("Transcript cleared.");meter.setProgress(0);signal.setText("Input off");
        control.setEnabled(true);control.setBackground(box(TEAL));control.setText("Start listening");
        status.setText(error==null?"Microphone off":error);
        clock.setText("SESSION ENDED\n"+evidence.summary(SystemClock.elapsedRealtime()));
        mark.setVisibility(View.GONE);
        for(Button tool:new Button[]{pair,receiverButton,history,metrics})tool.setVisibility(View.VISIBLE);
        if(!reviewed){title.setText("No verdict");reason.setText("Not enough clear speech was recognized.");advice.setText("Move closer and try a full sentence.");}
    }
    @Override protected void onPause(){
        abort("Monitoring stopped when you left the screen.");
        stopReceiver();
        if(sender!=null&&!permissionPrompt){
            sender=null;pair.setText("Set up automatic family alerts");
            receipt.setText("Pairing cleared. Check Call alert history for receipts.");
        }
        super.onPause();
    }

    private void openMetrics(){
        CallMetrics report=new CallMetrics();
        StringBuilder text=new StringBuilder("20 fictional scenarios in 3 languages. Labels score high-risk text only. Live recognition is English only.\n\nTargets: accuracy ≥85%, false alarms ≤10%.\n\n");
        for(int i=0;i<report.scores.length;i++){
            CallMetrics.Counts b=report.scores[i];
            text.append(CallMetrics.languages[i]).append(b.meets()?" · Meets targets":" · Below target")
                .append("\n").append(b.summary()).append("\n\n");
        }
        text.append("Errors\n").append(report.errors.length()==0?"None in this set":report.errors);
        new AlertDialog.Builder(this).setTitle("Detection metrics").setMessage(text).setPositiveButton("Close",null).show();
    }
    private void openHistory(){
        new AlertDialog.Builder(this).setTitle("Call alerts · latest 30")
            .setMessage("This device only. Cleared when the app process ends. Reopen to refresh.\n\n"+CallHistory.report())
            .setNegativeButton("Close",null).setPositiveButton("Clear history",(d,i)->CallHistory.clear()).show();
    }
    private void setupFamily(){
        if(engine!=null)return;
        if(sender!=null){
            sender=null;pair.setText("Set up automatic family alerts");
            receipt.setText("Automatic family alerts off.");return;
        }
        EditText input=new EditText(this);
        input.setHint("Private pairing code");
        input.setSingleLine(true);
        input.setSaveEnabled(false);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(this).setTitle("Send one alert per session")
            .setMessage("On the other phone tap Receive family alerts. Enter its code here. I agree to send the first high-risk category automatically over this private Wi-Fi. No voice, names or words are shared. Anyone with this code can send or read alerts. Keep both screens open.")
            .setView(input).setNegativeButton("Cancel",null).setPositiveButton("Agree and enable",(d,i)->{
                try{
                    sender=new FamilyChannel(input.getText().toString().trim());
                    pair.setText("Disable automatic family alerts");
                    receipt.setText("Automatic alerts on · first high-risk category only.");
                }catch(IllegalArgumentException e){receipt.setText("Invalid code. Enter the 22 characters exactly.");}
                input.setText("");
            }).show();
    }
    private void receiveFamily(){
        if(engine!=null)return;
        if(receiver!=null){stopReceiver();return;}
        if(sender!=null){receipt.setText("Disable sending before switching to receiver mode.");return;}
        String code=FamilyChannel.newCode();
        FamilyChannel channel=new FamilyChannel(code);
        receiver=channel;
        receipt.setText("Opening private Wi-Fi receiver…");
        receiverButton.setText("Stop receiving");
        control.setVisibility(View.GONE);consent.setVisibility(View.GONE);pair.setVisibility(View.GONE);
        alert.setVisibility(View.GONE);
        title.setText("Family receiver");title.setTextColor(TEAL);
        reason.setText("Keep this screen open on the same private Wi-Fi. Show the code only to the protected person.");
        advice.setText("Microphone off. Only a short warning is received.");
        timing.setText("");clock.setText("FAMILY   /   WI-FI");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        scroll.smoothScrollTo(0,0);
        new Thread(()->{
            try{
                channel.open(FamilyChannel.PORT);
                if(receiver!=channel){channel.close();return;}
                runOnUiThread(()->{if(receiver==channel)receipt.setText("Ready · private pairing code\n"+code);});
                channel.receive(category->{
                    if(receiver!=channel)return;
                    CallHistory.add(category,"Received on family device");
                    runOnUiThread(()->{
                        if(receiver!=channel)return;
                        title.setText("High risk · check in now");title.setTextColor(RED);
                        reason.setText(category.reason);
                        advice.setText("Contact your family member using a number you know.");
                        receipt.setText("Alert received · see Call alert history.");
                        scroll.smoothScrollTo(0,0);
                        Vibrator v=(Vibrator)getSystemService(VIBRATOR_SERVICE);
                        if(v!=null)v.vibrate(VibrationEffect.createOneShot(600,VibrationEffect.DEFAULT_AMPLITUDE));
                    });
                });
            }catch(Exception e){
                runOnUiThread(()->{if(receiver==channel){stopReceiver();receipt.setText("Receiver unavailable. Check private Wi-Fi and retry.");}});
            }finally{channel.close();}
        },"shield-receiver").start();
    }
    private void stopReceiver(){
        FamilyChannel current=receiver;
        if(current==null)return;
        receiver=null;current.close();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        receiverButton.setText("Receive family alerts");
        control.setVisibility(View.VISIBLE);consent.setVisibility(View.VISIBLE);pair.setVisibility(View.VISIBLE);
        consent.setChecked(false);
        receipt.setText("Receiver stopped. A new code is required next time.");
        title.setText("Ready to listen");title.setTextColor(TEXT);
        reason.setText("Use a separate device on speakerphone.");advice.setText("Listen only with consent.");
        clock.setText("OFFLINE   /   ENGLISH");
    }
    private void highRisk(CallRisk category){
        mark.setVisibility(View.GONE);
        evidence.warning(SystemClock.elapsedRealtime());
        clock.setText(evidence.summary(SystemClock.elapsedRealtime()));
        final FamilyChannel link=sender;
        final CallHistory item=CallHistory.add(category,link==null?"Local only":"Awaiting receipt");
        if(link==null){receipt.setText("Local warning · automatic alerts off");return;}
        receipt.setText("Sending encrypted warning…");
        new Thread(()->{
            item.delivery=link.send(category)?"Family device acknowledged":"No receipt · contact family directly";
            runOnUiThread(()->{if(sender==link&&!isDestroyed())receipt.setText(item.delivery);});
        },"shield-send").start();
    }

    private void chooseContact(){
        abort("Monitoring stopped for family alert review.");
        ArrayList<String> names=new ArrayList<>(),phones=new ArrayList<>();
        try{
            String json=getSharedPreferences("scamshield_family_preferences",MODE_PRIVATE).getString("trusted_contacts","[]");
            JSONArray contacts=new JSONArray(json);
            for(int i=0;i<contacts.length();i++){
                JSONObject contact=contacts.getJSONObject(i);
                String phone=contact.optString("phone","");
                if(!phone.matches("\\+?[0-9]{7,15}"))continue;
                names.add(contact.optString("name","Family")+" · ending "+phone.substring(phone.length()-4));
                phones.add(phone);
            }
        }catch(JSONException ignored){}
        String body="ScamShield flagged a possible scam. "+highest.reason+". Please check in with me.";
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle("Review before sending").setNegativeButton("Cancel",null);
        if(phones.isEmpty()){
            dialog.setMessage(body+"\n\nNo trusted contact yet. Add one in Family or choose a recipient in Messages.")
                .setPositiveButton("Open draft",(d,i)->draft("",body)).show();
        }else{
            dialog.setTitle("Select a trusted contact").setItems(names.toArray(new String[0]),(d,i)->
                new AlertDialog.Builder(this).setTitle("Review family alert").setMessage(body+"\n\nYou choose whether to send in Messages.")
                  .setNegativeButton("Cancel",null).setPositiveButton("Open draft",(x,y)->draft(phones.get(i),body)).show()).show();
        }
    }
    private void draft(String phone,String body){
        try{startActivity(new Intent(Intent.ACTION_SENDTO,Uri.parse("smsto:"+phone)).putExtra("sms_body",body));}
        catch(ActivityNotFoundException e){status.setText("No messaging app available. Contact your family directly.");}
    }
}
