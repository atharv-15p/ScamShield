package com.theunstoppables.scamshield;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.speech.tts.TextToSpeech;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.text.DateFormat;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import com.theunstoppables.scamshield.detection.UrlAnalyzer;
import com.theunstoppables.scamshield.sms.SmsAnalyzer;

public final class DemoActivity extends Activity implements VoiceEngine.Listener {
    private final int bg=0xff081525,card=0xff152a40,ink=0xfff4f8fc,muted=0xffbfd1e2,
        aqua=0xff4ce1cb,amber=0xffffd07a,red=0xffffa091;
    private final String[] names={"English","हिन्दी","తెలుగు"},tags={"en-IN","hi-IN","te-IN"};
    private JSONObject strings;
    private SharedPreferences prefs;
    private int lang,revision;
    private String page="",role="",lastAddress="";
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private DemoClient session;
    private ScrollView scroll;
    private LinearLayout stack;
    private TextToSpeech tts;
    private boolean ttsReady,visible;
    private TextView status,headline,transcript,clock,delivery,detail;
    private Button marker,control;
    private CheckBox consent,notify,deviceSpeech;
    private boolean finishing;
    private ProgressBar meter;
    private VoiceEngine english;
    private LocalSpeech regional;
    private boolean running,sharing,permission,reviewed;
    private long start,last,heard,cue,alert;
    private String previous="";
    private CallRisk peak=CallRisk.NONE;
    private final Set<String> shown=new HashSet<>();
    private int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private String s(String key){JSONArray a=strings.optJSONArray(key);return a==null?key:a.optString(lang);}
    private GradientDrawable shape(int color){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(16));return g;
    }
    private <T extends View>T add(T v){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(12);
        stack.addView(v,lp);return v;
    }
    private TextView text(String value,int size,int color){
        TextView t=add(new TextView(this));t.setText(value);t.setTextSize(size);t.setTextColor(color);
        t.setLineSpacing(0,1.1f);if(size>=21)t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    private TextView panel(String message){
        TextView v=text(message,18,ink);v.setPadding(dp(16),dp(14),dp(16),dp(14));v.setBackground(shape(card));return v;
    }
    private Button button(String label,boolean primary,Runnable action){
        Button b=add(new Button(this));b.setText(label);b.setTextSize(19);b.setAllCaps(false);
        b.setPadding(dp(12),dp(12),dp(12),dp(12));b.setMinHeight(dp(56));b.setBackground(shape(primary?aqua:card));
        b.setTextColor(primary?bg:ink);b.setOnClickListener(v->action.run());return b;
    }
    private EditText input(String hint,boolean password){
        EditText e=add(new EditText(this));e.setHint(hint);e.setTextSize(18);e.setTextColor(ink);e.setHintTextColor(muted);
        e.setSaveEnabled(false);e.setSingleLine(true);e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        e.setMinHeight(dp(54));e.setInputType(InputType.TYPE_CLASS_TEXT|(password?InputType.TYPE_TEXT_VARIATION_PASSWORD:InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS));
        return e;
    }
    private CheckBox check(String label){
        CheckBox b=add(new CheckBox(this));b.setText(label);b.setTextSize(18);b.setMinHeight(dp(52));b.setTextColor(ink);
        b.setButtonTintList(android.content.res.ColorStateList.valueOf(aqua));b.setSaveEnabled(false);return b;
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(0);
        try(Scanner scanner=new Scanner(getAssets().open("languages.json"),"UTF-8")){
            strings=new JSONObject(scanner.useDelimiter("\\A").next());
        }catch(Exception e){finish();return;}
        prefs=getSharedPreferences("presentation",MODE_PRIVATE);lang=prefs.getInt("lang",0);
        scroll=new ScrollView(this);scroll.setBackgroundColor(bg);scroll.setFillViewport(true);
        scroll.setFitsSystemWindows(true);stack=new LinearLayout(this);stack.setOrientation(LinearLayout.VERTICAL);
        stack.setPadding(dp(18),dp(14),dp(18),dp(42));scroll.addView(stack);setContentView(scroll);
        tts=new TextToSpeech(this,result->ttsReady=result==TextToSpeech.SUCCESS);
        if(prefs.getBoolean("guide",false))home();else guide();
    }
    private void speak(String value){
        if(!ttsReady||tts==null||tts.setLanguage(Locale.forLanguageTag(tags[lang]))<0){
            Toast.makeText(this,s("voiceMissing"),Toast.LENGTH_LONG).show();return;
        }
        android.speech.tts.Voice voice=tts.getVoice();
        if(voice==null||voice.isNetworkConnectionRequired()){
            Toast.makeText(this,s("voiceMissing"),Toast.LENGTH_LONG).show();return;
        }
        tts.speak(value,TextToSpeech.QUEUE_FLUSH,null,"warning");
    }
    private void reset(String route,String heading){
        revision++;page=route;ui.removeCallbacksAndMessages(null);stack.removeAllViews();scroll.scrollTo(0,0);
        if(tts!=null)tts.stop();
        if(!route.equals("home")&&!route.equals("guide"))
            button(s(session==null?"back":"logout"),false,this::home);
        text(s(heading),28,ink);
    }
    private void languages(){
        LinearLayout row=add(new LinearLayout(this));
        for(int i=0;i<3;i++){
            final int n=i;
            Button b=new Button(this);b.setText(names[i]);b.setAllCaps(false);b.setTextSize(16);b.setMinHeight(dp(54));
            b.setTextColor(lang==i?bg:ink);b.setBackground(shape(lang==i?aqua:card));
            b.setOnClickListener(v->{lang=n;prefs.edit().putInt("lang",lang).apply();if(page.equals("guide"))guide();else home();});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMarginEnd(dp(4));row.addView(b,lp);
        }
    }
    private void guide(){
        reset("guide","brand");languages();text(s("intro"),22,aqua);
        for(String key:new String[]{"one","two","three"})panel(s(key));
        button(s("next"),true,()->{prefs.edit().putBoolean("guide",true).apply();home();});
        button(s("read"),false,()->speak(s("one")+" "+s("two")+" "+s("three")));
    }
    private void home(){
        stopNow();signOut();reset("home","brand");languages();text(s("home"),21,muted);
        button(s("practice"),true,this::monitor);
        button(s("shared"),false,this::login);
        button(s("text"),false,this::scanner);
        button(s("metrics"),false,this::metrics);
        button(s("guide"),false,this::guide);
        button(s("original"),false,()->startActivity(new Intent().setClassName(this,"com.theunstoppables.scamshield.MainActivity")));
        text(s("more"),16,muted);
    }
    private String result(CallRisk risk){
        String level=s(risk.level==2?"high":risk.level==1?"mid":"low");
        if(risk.level==0)return level+"\n"+s("safeAction");
        return level+"\n"+s(risk.name())+"\n"+s(risk==CallRisk.OTP||risk==CallRisk.KYC?"bank":risk.level==2?"action":"safeAction");
    }
    private void scanner(){
        reset("scanner","text");
        EditText entry=input(s("blank"),false);entry.setSingleLine(false);entry.setMinLines(3);entry.setMaxLines(6);
        entry.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2000)});
        TextView output=panel("");output.setVisibility(View.GONE);
        entry.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence q,int a,int b,int c){}
            public void onTextChanged(CharSequence q,int a,int b,int c){output.setText("");output.setVisibility(View.GONE);tts.stop();}
            public void afterTextChanged(Editable e){}
        });
        button(s("example"),false,()->entry.setText(CallMetrics.scripts[0][lang+1]));
        button(s("scan"),true,()->{
            String value=entry.getText().toString().trim();
            output.setVisibility(View.VISIBLE);
            if(value.isEmpty()){output.setText(s("blank"));return;}
            try{
                boolean url=value.matches("(?i)https?://.*");
                String level=url?UrlAnalyzer.INSTANCE.analyze(value).getThreatLevel().name():SmsAnalyzer.INSTANCE.analyze(value).getThreatLevel().name();
                CallRisk r=CallRisk.assess("",value);
                String summary=r.level>0?result(r):s(level.equals("DANGEROUS")?"high":level.equals("SAFE")?"low":"mid")+"\n"+s("safeAction");
                output.setText(summary);speak(summary);
            }catch(Exception e){output.setText(s("mid"));}
        });
    }
    private void metrics(){
        reset("metrics","metrics");text(s("benchmark"),18,muted);
        CallMetrics report=new CallMetrics();
        for(int i=0;i<4;i++){
            CallMetrics.Counts b=report.scores[i];
            text((i==0?s("all"):names[i-1])+"   ·   "+b.size(),22,aqua);
            panel(String.format(Locale.ROOT,"%s   %.1f%%\n%s   %.1f%% (%d/%d)\n%s   %d",
                s("accuracy"),b.accuracy(),s("false"),b.falseAlarms(),b.fp,b.fp+b.tn,s("missed"),b.fn));
        }
        for(String[] row:CallMetrics.scripts)if(Boolean.parseBoolean(row[0])!=(CallRisk.assess("",row[lang+1]).level==2))panel(row[lang+1]);
    }

    private interface Answer {void receive(JSONObject response);}
    private void request(String endpoint,Answer callback,String... args){
        int generation=revision;DemoClient c=session;
        if(c==null)return;
        io.execute(()->{
            JSONObject response=null;
            try{response=c.request(endpoint,args);}catch(Exception ignored){}
            JSONObject result=response;
            ui.post(()->{if(revision==generation&&session==c&&!isDestroyed())callback.receive(result);});
        });
    }
    private String failure(JSONObject r){
        int n=r==null?0:r.optInt("status");
        return n==0?s("error"):n+" · "+s(n==401||n==403||n==429?String.valueOf(n):"error");
    }
    private void signOut(){
        DemoClient old=session;session=null;role="";shown.clear();
        if(old!=null)io.execute(old::close);
    }
    private void login(){
        reset("login","login");
        for(String user:new String[]{"senior","family","admin"})button(s(user),false,()->form(user));
    }
    private void form(String user){
        reset("form",user);EditText ip=input(s("ip"),false);ip.setText(lastAddress);
        EditText password=input(s("pass"),true);
        status=text("",17,amber);
        button(s("signin"),true,()->{
            if(session!=null)return;
            lastAddress=ip.getText().toString().trim();
            String secret=password.getText().toString();password.setText("");
            if(secret.length()<8||secret.length()>64){status.setText(s("401"));return;}
            try{session=new DemoClient(this,lastAddress);}catch(Exception e){status.setText(s("error"));return;}
            status.setText(s("wait"));
            request("login",r->{
                if(r==null||!user.equals(r.optString("user"))){status.setText(failure(r));signOut();return;}
                role=user;
                if(user.equals("senior"))monitor();else dashboard();
            },"user",user,"password",secret);
        });
    }
    private void forbiddenTest(){
        button(s("testRole"),false,()->request(role.equals("admin")?"history":"audit",r->
            Toast.makeText(this,failure(r),Toast.LENGTH_LONG).show()));
    }
    private void dashboard(){
        boolean admin=role.equals("admin");
        reset("dashboard",admin?"audit":"history");status=text(s("wait"),17,aqua);
        if(admin)button(s("refresh"),true,this::refresh);
        forbiddenTest();detail=panel("");refresh();
        if(!admin)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    private String auditAction(String value){
        switch(value){
            case "issued warning":return s("logged");
            case "signed in":return s("loginDone");
            case "signed out":return s("logoutDone");
            case "device acknowledged":return s("received");
            case "viewed audit":return s("viewed");
            case "rate limited 429":return "429 · "+s("429");
            case "denied 403":return "403 · "+s("403");
            default:return s("rejected");
        }
    }
    private void refresh(){
        if(!visible||!page.equals("dashboard"))return;
        final boolean family=role.equals("family");
        request(family?"history":"audit",r->{
            JSONArray rows=r==null?null:r.optJSONArray("rows");
            if(rows==null)status.setText(failure(r));
            else{
                status.setText(rows.length()==0?s("empty"):s(role)+" · "+rows.length());
                StringBuilder history=new StringBuilder();
                for(int i=0;i<rows.length();i++){
                    JSONObject item=rows.optJSONObject(i);
                    if(item==null)continue;
                    history.append(DateFormat.getDateTimeInstance().format(new Date(item.optLong("time")))).append("\n");
                    if(family){
                        String cue=s(item.optString("cue")),id=item.optString("id");
                        history.append(cue).append("\n").append(s("check"));
                        if(!item.optBoolean("received")){
                            if(shown.add(id)&&i==0){buzz();speak(cue+". "+s("check"));}
                            request("receipt",ack->{},"id",id);
                        }
                    }else history.append(s(item.optString("user"))).append(" · ").append(auditAction(item.optString("action")));
                    history.append("\n\n");
                }
                detail.setText(history.toString());
            }
            if(family&&visible&&page.equals("dashboard")&&(r==null||r.optInt("status")!=401))
                ui.postDelayed(this::refresh,2000);
        });
    }
    private void receipt(String id,int attempt){
        request("status",r->{
            if(r!=null&&r.optBoolean("received"))delivery.setText(s("received"));
            else if(attempt>=6)delivery.setText(s("noAck"));
            else ui.postDelayed(()->receipt(id,attempt+1),1600);
        },"id",id);
    }
    private void buzz(){
        Vibrator v=(Vibrator)getSystemService(VIBRATOR_SERVICE);
        if(v!=null)v.vibrate(VibrationEffect.createOneShot(500,VibrationEffect.DEFAULT_AMPLITUDE));
    }
    private void monitor(){
        reset("monitor","monitor");
        if(session!=null)text(s("senior"),17,aqua);
        headline=text(s("noResult"),22,ink);
        headline.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE);
        status=text(s("one"),17,muted);
        clock=text("",17,aqua);
        meter=add(new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal));
        meter.setMax(100);meter.setProgressTintList(android.content.res.ColorStateList.valueOf(aqua));
        delivery=text("",17,aqua);
        transcript=panel("");transcript.setSaveEnabled(false);
        deviceSpeech=lang==0&&Build.VERSION.SDK_INT>=31?check(s("deviceSpeech")):null;
        consent=check(s("consent"));
        notify=session==null?null:check(s("notify"));
        control=button(s("start"),true,()->{
            if(running){finishListening();return;}
            if(!consent.isChecked()){status.setText(s("mic"));return;}
            if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)begin();
            else{permission=true;requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},81);}
        });
        marker=button(s("mark"),false,()->{cue=SystemClock.elapsedRealtime();marker.setVisibility(View.GONE);});
        marker.setVisibility(View.GONE);
        button(s("read"),false,()->speak(headline.getText().toString()));
        if(session!=null)forbiddenTest();
        text(s("regional"),16,muted);
    }
    @Override public void onRequestPermissionsResult(int code,String[] p,int[] granted){
        super.onRequestPermissionsResult(code,p,granted);permission=false;
        if(code!=81||!page.equals("monitor"))return;
        if(granted.length>0&&granted[0]==0&&consent.isChecked())begin();else status.setText(s("mic"));
    }
    private void begin(){
        if(running)return;
        revision++;ui.removeCallbacksAndMessages(null);
        finishing=false;
        if(deviceSpeech!=null)deviceSpeech.setVisibility(View.GONE);
        running=true;reviewed=false;peak=CallRisk.NONE;start=last=heard=cue=alert=0;previous="";
        sharing=notify!=null&&notify.isChecked();
        consent.setVisibility(View.GONE);if(notify!=null)notify.setVisibility(View.GONE);
        control.setText(s("stop"));control.setBackground(shape(red));
        headline.setText(s("noResult"));headline.setTextColor(ink);delivery.setText("");clock.setText("");
        status.setText(s("loading"));transcript.setText("");tts.stop();scroll.scrollTo(0,0);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if(deviceSpeech==null||!deviceSpeech.isChecked()){english=new VoiceEngine(this,this,lang);english.start();}
        else{regional=new LocalSpeech(this);regional.start(this,tags[lang]);}
        ui.postDelayed(()->{if(running&&start==0)ended("timeout");},60000);
    }
    public void ready(){
        if(!running||finishing||start!=0)return;
        start=SystemClock.elapsedRealtime();marker.setVisibility(View.VISIBLE);status.setText(s("listening"));tick();
    }
    private void tick(){
        if(!running||finishing)return;
        updateClock();if(SystemClock.elapsedRealtime()-Math.max(heard,start)>6000)status.setText(s("silence"));
        ui.postDelayed(this::tick,500);
    }
    private void updateClock(){
        if(start==0)return;
        long now=SystemClock.elapsedRealtime(),seconds=(now-start)/1000;
        String line=String.format(Locale.ROOT,"%02d:%02d / 10:00",seconds/60,seconds%60);
        if(cue>0)line+="\n"+s("timer")+"  "+((alert>0?alert:now)-cue)+" ms"+(alert>0?(alert-cue<=5000?"  ≤ 5s":"  > 5s"):"");
        clock.setText(line);
    }
    public void meter(int level){if(running)meter.setProgress(level);}
    public void speech(String words,boolean complete,long decoded){
        if(!running||words.trim().isEmpty())return;
        heard=SystemClock.elapsedRealtime();
        transcript.setText(words.substring(Math.max(0,words.length()-200)));
        status.setText(s(complete?"listening":"checking"));
        CallRisk risk=CallRisk.assess(heard-last<6000?previous:"",words);
        if(complete){previous=words.substring(Math.max(0,words.length()-120));last=heard;}
        if(reviewed&&risk.level<=peak.level)return;
        if(risk.level==0&&!complete){
            headline.setText(s("provisional"));
            return;
        }
        reviewed=true;peak=risk;headline.setText(result(risk));
        headline.setTextColor(risk.level==2?red:risk.level==1?amber:aqua);
        if(risk.level>0){scroll.smoothScrollTo(0,0);buzz();}
        if(risk.level==2)speak(result(risk));
        if(risk.level!=2)return;
        alert=SystemClock.elapsedRealtime();marker.setVisibility(View.GONE);updateClock();
        if(sharing&&session!=null)request("alert",r->{
            if(r==null||!r.has("id")){delivery.setText(s("noAck")+" "+failure(r));return;}
            delivery.setText(s("sent"));receipt(r.optString("id"),0);
        },"cue",risk.name());
    }
    private void finishListening(){
        finishing=true;control.setEnabled(false);status.setText(s("checking"));
        if(english!=null)english.finish();
        if(regional!=null)regional.finish();
        int current=revision;
        ui.postDelayed(()->{if(revision==current&&running&&finishing)stopNow();},3500);
    }
    private void stopNow(){
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if(!running)return;
        running=false;previous="";finishing=false;control.setEnabled(true);
        if(deviceSpeech!=null)deviceSpeech.setVisibility(View.VISIBLE);
        if(!reviewed)headline.setText(s(heard==0?"silence":"unclear"));
        if(english!=null)english.cancel();english=null;
        if(regional!=null)regional.close();regional=null;
        marker.setVisibility(View.GONE);meter.setProgress(0);
        transcript.setText("");status.setText(s("end"));
        control.setText(s("start"));control.setBackground(shape(aqua));consent.setChecked(false);
        consent.setVisibility(View.VISIBLE);if(notify!=null){notify.setChecked(false);notify.setVisibility(View.VISIBLE);}
    }
    public void ended(String error){
        if(!running)return;
        if(error!=null&&lang==0&&regional!=null&&!finishing){
            regional.close();regional=null;deviceSpeech.setChecked(false);
            status.setText(s("fallback"));english=new VoiceEngine(this,this,lang);english.start();return;
        }
        boolean retry=error!=null&&start==0&&!finishing;
        stopNow();
        if(retry){
            consent.setChecked(true);if(notify!=null)notify.setChecked(sharing);
            if(deviceSpeech!=null)deviceSpeech.setChecked(false);
            headline.setText(s("noResult"));
        }
        if(error!=null)status.setText(s("unavailable"));
    }
    @Override protected void onResume(){super.onResume();visible=true;}
    @Override protected void onPause(){
        visible=false;
        if(!permission){stopNow();if(session!=null)home();if(tts!=null)tts.stop();}
        super.onPause();
    }
    @Override public void onBackPressed(){if(page.equals("home"))super.onBackPressed();else home();}
    @Override protected void onDestroy(){
        stopNow();signOut();revision++;ui.removeCallbacksAndMessages(null);io.shutdown();
        if(tts!=null)tts.shutdown();super.onDestroy();
    }
}
