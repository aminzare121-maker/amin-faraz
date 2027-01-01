package com.amin.voiceassistant.owner;
import java.util.UUID;
final class RemoteArmPolicyTest {
 static int n;static void ok(boolean b){n++;if(!b)throw new AssertionError("check "+n);}
 public static void main(String[] args){
 String s=UUID.randomUUID().toString(),c=UUID.randomUUID().toString(),r=UUID.randomUUID().toString(),other=UUID.randomUUID().toString();
 long now=1798845000000L,start=now-2000,issued=now-1000,exp=issued+RemoteArmPolicy.TTL;
 ok(RemoteArmPolicy.fresh(s,c,start,0,now,s,c,r,"battery_read",issued,exp));
 for(int mask=0;mask<128;mask++){
 boolean a=RemoteArmPolicy.fresh(s,c,start,(mask&1)!=0?issued:0,now,(mask&2)!=0?other:s,(mask&4)!=0?other:c,(mask&8)!=0?"invalid":r,(mask&16)!=0?"screen_read":"battery_read",(mask&32)!=0?now+6000:issued,(mask&64)!=0?exp+1:exp);
 ok(a==(mask==0));
 }
 ok(!RemoteArmPolicy.fresh(s,c,start,0,exp,s,c,r,"battery_read",issued,exp));
 ok(!RemoteArmPolicy.fresh(s,c,start,0,now,s,c,r,"battery_read",start-6000,start-6000+RemoteArmPolicy.TTL));
 ok(!RemoteArmPolicy.fresh(s,c,start,0,start-1,s,c,r,"battery_read",issued,exp));
 for(String k:new String[]{"request","response","dot_request"}){ok(!RemoteArmPolicy.idle(k,now+1,now));ok(RemoteArmPolicy.idle(k,now,now));ok(!RemoteArmPolicy.idle(k,0,now));}
 for(String k:new String[]{"idle","receipt","dot_receipt","dot_ready"})ok(RemoteArmPolicy.idle(k,0,now));
 ok(!RemoteArmPolicy.idle("unknown",0,now));System.out.println("PASS "+n+" scoped arm and freshness checks");
 }
}
