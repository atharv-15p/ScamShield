package com.theunstoppables.scamshield;

import java.text.DateFormat;
import java.util.*;

final class CallHistory {
    // Only category, delivery state and local time, never speech or pairing material.
    private static final LinkedList<CallHistory> events=new LinkedList<>();
    private final long time=System.currentTimeMillis();
    private final CallRisk risk;
    volatile String delivery;
    private CallHistory(CallRisk risk,String delivery){this.risk=risk;this.delivery=delivery;}
    static synchronized CallHistory add(CallRisk category,String status){
        CallHistory item=new CallHistory(category,status);
        events.addFirst(item);
        if(events.size()>30)events.removeLast();
        return item;
    }
    static synchronized void clear(){events.clear();}
    static synchronized String report(){
        if(events.isEmpty())return "No high-risk call alerts in memory.";
        StringBuilder text=new StringBuilder();
        for(CallHistory entry:events){
            text.append(DateFormat.getDateTimeInstance().format(new Date(entry.time)))
                .append("\n").append(entry.risk.reason).append("\n").append(entry.delivery).append("\n\n");
        }
        return text.toString();
    }
}
