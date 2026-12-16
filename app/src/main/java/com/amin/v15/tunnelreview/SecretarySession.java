package com.amin.v15.tunnelreview;

/** Provider-independent state machine. An authorized media adapter must supply
 * genuine ring, answer, consent and disconnect events, never timer guesses.
 * The engine never opens a microphone, answers or disconnects a telephone call.
 */
final class SecretarySession {
 enum State { RINGING, ELIGIBLE, AWAITING_CONSENT, AWAITING_MESSAGE, COMPLETE, STOPPED, UNAVAILABLE }
 interface Sink { void save(String text)throws Exception; }
 private final Sink sink;
 private State state;
 private int rings;
 private boolean enabled;
 SecretarySession(boolean enabled,boolean incoming,Sink sink){
  if(sink==null)throw new IllegalArgumentException("sink");
  this.sink=sink;this.enabled=enabled;state=enabled&&incoming?State.RINGING:State.STOPPED;
 }
 synchronized State state(){return state;}
 synchronized int rings(){return rings;}
 // An adapter reports a strictly increasing, contiguous completed-ring sequence.
 // Duplicate, missing and out-of-order events never advance the count.
 synchronized boolean completedRing(int sequence,boolean approvedAudioRouteReady){
  if(!enabled||state!=State.RINGING||sequence!=rings+1)return false;
  rings++;
  if(rings==SecretaryPolicy.RINGS_REQUIRED)
   state=approvedAudioRouteReady?State.ELIGIBLE:State.UNAVAILABLE;
  return true;
 }
 synchronized String mediaAccepted(boolean stillRinging,boolean routeReady){
  if(state!=State.ELIGIBLE||!enabled)return "";
  if(!stillRinging){state=State.STOPPED;return "";}
  if(!routeReady){state=State.UNAVAILABLE;return "";}
  state=State.AWAITING_CONSENT;
  return SecretaryScript.GREETING+" "+SecretaryScript.CONSENT;
 }
 synchronized String consent(boolean accepted){
  if(state!=State.AWAITING_CONSENT)return "";
  if(!accepted){state=State.STOPPED;return SecretaryScript.DECLINED;}
  state=State.AWAITING_MESSAGE;return SecretaryScript.QUESTION;
 }
 synchronized String message(String text)throws Exception{
  if(state!=State.AWAITING_MESSAGE||!enabled)throw new IllegalStateException("no active consented call");
  if(text==null||text.trim().isEmpty()||text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>4096)
   throw new IllegalArgumentException("invalid message");
  // Only successful persistence allows the closing acknowledgement.
  try{sink.save(text.trim());}
  catch(Exception e){state=State.STOPPED;throw e;}
  state=State.COMPLETE;return SecretaryScript.CLOSING;
 }
 synchronized void stop(){enabled=false;state=State.STOPPED;}
}
