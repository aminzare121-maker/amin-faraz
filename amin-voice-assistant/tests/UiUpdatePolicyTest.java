package com.amin.voiceassistant.owner;
final class UiUpdatePolicyTest {
 public static void main(String[] args){int n=0;
  for(int mask=0;mask<16;mask++)for(long dt:new long[]{-1,0,1,1999,2000,2001,6000}) {
   boolean visible=(mask&1)!=0,on=(mask&2)!=0,pending=(mask&4)!=0,busy=(mask&8)!=0;
   boolean actual=UiUpdatePolicy.shouldPoll(visible,on,pending,busy,10000+dt,10000);
   if(actual!=(visible&&on&&pending&&!busy&&dt>=2000))throw new AssertionError(mask+"/"+dt);n++;}
  if(!UiUpdatePolicy.shouldPoll(true,true,true,false,100,-1))throw new AssertionError("resume");n++;
  for(String a:new String[]{null,"","متصل","آزمون"})for(String b:new String[]{null,"","متصل","آزمون"}){if(UiUpdatePolicy.textChanged(a,b)==java.util.Objects.equals(a,b))throw new AssertionError();n++;}
  System.out.println("PASS "+n+" UI change/poll policy assertions");
 }
}
