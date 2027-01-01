package com.amin.voiceassistant.owner;import android.content.*;import org.json.*;import java.util.*;
public class BridgeIntegrationFakeTest {
 static int n; static void ok(boolean x){n++;if(!x)throw new AssertionError("check "+n);}static final String box="12345678-1234-1234-1234-123456789abc",sid=UUID.randomUUID().toString(),ch=UUID.randomUUID().toString();
 static JSONObject msg(String kind){return new JSONObject().put("protocol",BridgeProbePolicy.PROTOCOL).put("mailbox_id",box).put("kind",kind);}
 static JSONObject command(String action,long issued){return msg("dot_request").put("session_id",sid).put("session_challenge",ch).put("request_id",UUID.randomUUID().toString()).put("action",action).put("issued_ms",issued).put("expires_ms",issued+RemoteArmPolicy.TTL);}
 static JSONObject read(Context c){return new JSONObject(c.resolver.data);}
 static void put(Context c,JSONObject j){c.resolver.data=j.toString();}
 public static void main(String[] args){
 Context c=new Context();long start=System.currentTimeMillis()-20000;put(c,msg("idle"));
 ok(FolderBridge.accept(c,new Intent("a")).contains("انتخاب شد"));ok(FolderBridge.selected(c));ok(c.battery.reads==0);
 FolderBridge.pollArm(c,sid,ch,start,()->true);JSONObject ready=read(c);ok(ready.getString("kind").equals("dot_ready"));ok(ready.getString("session_id").equals(sid));ok(ready.getString("session_challenge").equals(ch));ok(c.battery.reads==0);
 long t=System.currentTimeMillis()-1000;JSONObject req=command("battery_read",t);put(c,req);FolderBridge.pollArm(c,sid,ch,start,()->true);
 JSONObject receipt=read(c);ok(receipt.getString("kind").equals("dot_receipt"));ok(receipt.getString("request_id").equals(req.getString("request_id")));ok(receipt.getInt("battery_percent")==67);ok(receipt.getBoolean("ok"));ok(c.battery.reads==1);
 int writes=c.resolver.writes;FolderBridge.pollArm(c,sid,ch,start,()->true);ok(c.resolver.writes==writes);ok(c.battery.reads==1);
 put(c,req);FolderBridge.pollArm(c,sid,ch,start,()->true);ok(c.battery.reads==1);ok(read(c).getString("kind").equals("dot_request"));
 JSONObject invalid=command("screen_read",t+1);put(c,invalid);FolderBridge.pollArm(c,sid,ch,start,()->true);ok(c.battery.reads==1);
 put(c,command("battery_read",t+2).put("session_challenge",UUID.randomUUID().toString()));FolderBridge.pollArm(c,sid,ch,start,()->true);ok(c.battery.reads==1);
 put(c,command("battery_read",t+3).put("extra","bad"));FolderBridge.pollArm(c,sid,ch,start,()->true);ok(c.battery.reads==1);
 put(c,command("battery_read",t+4));FolderBridge.pollArm(c,sid,ch,start,()->false);ok(c.battery.reads==1);
 RemoteArmService.unlocked=false;FolderBridge.pollArm(c,sid,ch,start,()->true);ok(c.battery.reads==1);RemoteArmService.unlocked=true;
 JSONObject fail=command("battery_read",t+5);put(c,fail);c.resolver.failWrite=true;FolderBridge.pollArm(c,sid,ch,start,()->true);ok(c.battery.reads==2);c.resolver.failWrite=false;FolderBridge.pollArm(c,sid,ch,start,()->true);ok(c.battery.reads==2);ok(read(c).getString("kind").equals("dot_request"));
 put(c,command("battery_read",t+6));FolderBridge.pollArm(c,sid,ch,start,()->true);ok(c.battery.reads==3);ok(read(c).getString("kind").equals("dot_receipt"));
 System.out.println("PASS "+n+" actual FolderBridge with fake Android provider; NOT device proof");
 }
}
