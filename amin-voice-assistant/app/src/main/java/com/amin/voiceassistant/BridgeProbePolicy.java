package com.amin.voiceassistant.owner;
import java.util.regex.Pattern;
/** A single explicitly initiated, read-only test. Not a general remote command channel. */
final class BridgeProbePolicy {
 static final String PROTOCOL="amin-dot-mailbox-v1", ACTION="battery_read";
 static final long TTL=10*60*1000L;
 static boolean id(String s){return s!=null&&s.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");}
 static String requestName(String id){return "amin-dot-request-"+id+".json";}
 static String responseName(String id){return "amin-dot-response-"+id+".json";}
 static String receiptName(String id){return "amin-dot-receipt-"+id+".json";}
 static boolean reply(String id,String challenge,long created,long now,String responseId,String responseChallenge,String protocol,String action,long issued){
  return id(id)&&id(challenge)&&id.equals(responseId)&&challenge.equals(responseChallenge)&&PROTOCOL.equals(protocol)&&ACTION.equals(action)&&now>=created&&now-created<TTL&&issued>=created-30000&&issued<=now+30000&&issued-created<TTL;
 }
}
