package com.theunstoppables.scamshield;

import java.net.InetAddress;
import java.util.concurrent.*;

public class ReviewChecks {
    static void check(boolean value,String what){if(!value)throw new AssertionError(what);}
    public static void main(String[] args)throws Exception{
        CallMetrics metrics=new CallMetrics();
        for(int i=0;i<metrics.scores.length;i++){
            CallMetrics.Counts c=metrics.scores[i];
            System.out.println(CallMetrics.languages[i]+" "+c.summary());
            check(c.size()==(i==0?60:20)&&c.meets(),"benchmark");
        }
        System.out.print(metrics.errors);
        CallMetrics.Counts sample=new CallMetrics.Counts();
        sample.add(false,true);sample.add(false,false);
        check(sample.falseAlarms()==50&&!sample.meets(),"false alarms");
        SessionEvidence timer=new SessionEvidence();
        timer.start(100);
        for(int i=1;i<=3000;i++)timer.audio(100+200*i);
        timer.mark(595100);timer.warning(600100);
        check(timer.summary(600100).contains("10 min elapsed")&&timer.summary(600100).contains("within 5 s"),"timer boundary");
        timer=new SessionEvidence();timer.start(0);timer.mark(10);timer.warning(5011);
        check(timer.summary(5011).contains("over 5 s"),"late warning");
        String code=FamilyChannel.newCode();
        try(FamilyChannel receiver=new FamilyChannel(code)){
            int port=receiver.open(0);
            BlockingQueue<CallRisk> inbox=new LinkedBlockingQueue<>();
            Thread thread=new Thread(()->{
                try{receiver.receive(r->{CallHistory.add(r,"Received");inbox.add(r);});}
                catch(Exception e){if(!(e instanceof java.net.SocketException))throw new RuntimeException(e);}
            });
            thread.setDaemon(true);thread.start();
            FamilyChannel sender=new FamilyChannel(code);
            InetAddress loop=InetAddress.getByName("127.0.0.1");
            check(!sender.send(CallRisk.MONEY,port,loop),"caution must stay local");
            check(!new FamilyChannel(FamilyChannel.newCode()).send(CallRisk.OTP,port,loop),"wrong pairing");
            check(inbox.isEmpty(),"unauthorized delivery");
            check(sender.send(CallRisk.assess("","give me your otp"),port,loop),"no receipt");
            check(inbox.poll(1,TimeUnit.SECONDS)==CallRisk.OTP&&inbox.isEmpty(),"warning category");
            check(CallHistory.report().contains(CallRisk.OTP.reason)&&!CallHistory.report().contains("give me"),"history");
            CallHistory.clear();
            check(!CallHistory.report().contains(CallRisk.OTP.reason),"history clear");
        }
        System.out.println("PASS simulated clock, encrypted UDP loopback, wrong key, receipt and history");
    }
}
