package com.theunstoppables.scamshield;
import java.nio.file.*;
import java.util.*;
public class Additional {
 public static void main(String[] args) throws Exception {
  CallMetrics.Counts[] counts={new CallMetrics.Counts(),new CallMetrics.Counts(),new CallMetrics.Counts(),new CallMetrics.Counts()};
  System.out.println("Additional set / fictional transcripts / 1 = scam / 0 = genuine");
  for(String line:Files.readAllLines(Path.of("../evidence/additional.tsv"))){
   String[] a=line.split("\\t",3);
   int i=Arrays.asList(CallMetrics.languages).indexOf(a[0]);
   if(i<1||!a[1].matches("[01]"))throw new AssertionError(line);
   boolean expected=a[1].equals("1");
   CallRisk r=CallRisk.assess("",a[2]);
   System.out.println(a[0]+" | "+a[1]+" | "+r.name()+" | "+r.level+" | "+a[2]);
   counts[i].add(expected,r.level==2);counts[0].add(expected,r.level==2);
  }
  for(int i=0;i<4;i++){
   if(counts[i].size()!=(i==0?60:20))throw new AssertionError();
   System.out.println(CallMetrics.languages[i]+" "+counts[i].summary());
  }
 }
}
