package com.theunstoppables.scamshield;

import java.util.Locale;

/** Elapsed times in milliseconds from the Android monotonic clock. */
public final class SessionEvidence {
    private long start=-1,last=-1,maxGap,marker=-1,warning=-1;
    private int updates;
    public void start(long now){if(start<0)start=last=now;}
    public void audio(long now){if(start>=0){maxGap=Math.max(maxGap,now-last);last=now;updates++;}}
    public void mark(long now){if(start>=0&&marker<0&&warning<0)marker=now;}
    public void warning(long now){if(warning<0)warning=now;}
    public String summary(long now){
        if(start<0)return "No microphone session";
        long duration=now-start,gap=Math.max(maxGap,now-last);
        String cue;
        if(marker<0)cue="Cue timing not measured";
        else if(warning<0)cue=now-marker>5000?"No high-risk warning within 5 s":"Waiting for high-risk warning";
        else cue="Marker to warning: "+(warning-marker)+" ms · "+(warning-marker<=5000?"within 5 s":"over 5 s");
        return String.format(Locale.ROOT,"%02d:%02d · %s\n%d input updates · longest gap %.1f s\n%s",
            duration/60000,duration/1000%60,duration>=600000?"10 min elapsed":"10 min target",
            updates,gap/1000.0,cue);
    }
}
