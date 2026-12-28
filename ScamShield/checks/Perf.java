package com.theunstoppables.scamshield;

import java.util.Arrays;

public class Perf {
    public static void main(String[] args) {
        long[] times=new long[600];
        for(int i=0;i<times.length;i++){
            String sample=CallMetrics.scripts[i%20][1+(i/20)%3];
            long start=System.nanoTime();
            CallRisk.assess("",sample);
            times[i]=System.nanoTime()-start;
        }
        Arrays.sort(times);
        System.out.printf("600 classification checks, milliseconds: p95 %.3f, worst %.3f. Excludes microphone, speech recognition and UI.%n",times[569]/1e6,times[599]/1e6);
    }
}
