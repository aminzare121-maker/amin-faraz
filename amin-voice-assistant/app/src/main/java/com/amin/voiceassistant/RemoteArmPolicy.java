package com.amin.voiceassistant.owner;
/** Owner-selected private mailbox, explicit one-session, read-only battery scope. */
final class RemoteArmPolicy {
 static final long TTL=120000, CLOCK_SKEW=5000, PRESENCE=300000;
 static final String ACTION="battery_read";
 static boolean fresh(String session,String challenge,long started,long lastIssued,long now,String incomingSession,String incomingChallenge,String request,String action,long issued,long expires){
  return BridgeProbePolicy.id(session)&&BridgeProbePolicy.id(challenge)&&session.equals(incomingSession)&&challenge.equals(incomingChallenge)&&BridgeProbePolicy.id(request)&&ACTION.equals(action)
   &&started>0&&now>=started&&issued>=started-CLOCK_SKEW&&issued>lastIssued&&issued>0&&issued<=now+CLOCK_SKEW&&issued<=Long.MAX_VALUE-TTL&&expires==issued+TTL&&now<expires;
 }
 static boolean idle(String kind,long expiry,long now){return "idle".equals(kind)||"receipt".equals(kind)||"dot_receipt".equals(kind)||"dot_ready".equals(kind)||(("request".equals(kind)||"response".equals(kind)||"dot_request".equals(kind))&&expiry>0&&expiry<=now);}
}
