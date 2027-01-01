package com.amin.voiceassistant.owner;import android.content.*;import org.json.*;import java.util.*;
class FastArmIntegrationTest{
 static int n;static void ok(boolean b){n++;if(!b)throw new AssertionError(n);}
 static final String box="12345678-1234-1234-1234-123456789abc",sid=UUID.randomUUID().toString(),ch=UUID.randomUUID().toString();
 static JSONObject msg(String k){return new JSONObject().put("protocol",BridgeProbePolicy.PROTOCOL).put("mailbox_id",box).put("kind",k);}
 static JSONObject req(long t){return msg("dot_request").put("session_id",sid).put("session_challenge",ch).put("request_id",UUID.randomUUID().toString()).put("action","battery_read").put("issued_ms",t).put("expires_ms",t+120000);}
 static void put(Context c,JSONObject j){c.resolver.data=j.toString();}static JSONObject read(Context c){return new JSONObject(c.resolver.data);}
 public static void main(String[] args){Context c=new Context();long start=System.currentTimeMillis()-20000,t=System.currentTimeMillis()-1000;
 put(c,msg("idle"));FolderBridge.accept(c,new Intent("a"));FolderBridge.pollArm(c,sid,ch,start,()->true);ok(read(c).getString("kind").equals("dot_ready"));
 JSONObject a=req(t);FastCommand.value=a;FolderBridge.pollArm(c,sid,ch,start,()->true);JSONObject receipt=read(c);ok(receipt.getString("kind").equals("dot_receipt"));ok(receipt.getString("transport").equals("fast_doc"));ok(receipt.getString("request_id").equals(a.getString("request_id")));ok(receipt.getInt("battery_percent")==67);ok(c.battery.reads==1);
 FolderBridge.pollArm(c,sid,ch,start,()->true);ok(c.battery.reads==1);
 FastCommand.value=req(t+1).put("action","screen_read");FolderBridge.pollArm(c,sid,ch,start,()->true);ok(c.battery.reads==1);
 FastCommand.value=req(t+2).put("session_id",UUID.randomUUID().toString());FolderBridge.pollArm(c,sid,ch,start,()->true);ok(c.battery.reads==1);
 FastCommand.value=req(t+3).put("extra",true);FolderBridge.pollArm(c,sid,ch,start,()->true);ok(c.battery.reads==1);
 FastCommand.fail=true;FolderBridge.pollArm(c,sid,ch,start,()->true);ok(c.battery.reads==1);
 JSONObject raw=req(t+4);put(c,raw);FolderBridge.pollArm(c,sid,ch,start,()->true);ok(c.battery.reads==2);ok(read(c).getString("request_id").equals(raw.getString("request_id")));ok(!read(c).has("transport"));
 FastCommand.fail=false;FastCommand.value=req(t+5);FolderBridge.pollArm(c,sid,ch,start,()->false);ok(c.battery.reads==2);
 FolderBridge.pollArm(c,sid,ch,start,()->true);ok(c.battery.reads==3);ok(read(c).getString("transport").equals("fast_doc"));
 System.out.println("PASS "+n+" actual dual-channel bridge with fake Android provider; NOT physical device");
 }
}
