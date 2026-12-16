package com.amin.v15.tunnelreview;

/** Ignore stale callbacks after stop/replacement; a successful request is not playback. */
final class SpeechPlaybackGate {
 enum State { IDLE, REQUESTED, STARTED, DONE, ERROR }
 private long generation;
 private String id;
 private State state=State.IDLE;
 String begin(){id="secretary-preview-"+(++generation);state=State.REQUESTED;return id;}
 boolean started(String token){if(!matches(token)||state!=State.REQUESTED)return false;state=State.STARTED;return true;}
 boolean done(String token){if(!matches(token)||state!=State.STARTED)return false;state=State.DONE;return true;}
 boolean error(String token){if(!matches(token)||(state!=State.REQUESTED&&state!=State.STARTED))return false;state=State.ERROR;return true;}
 void cancel(){id=null;generation++;state=State.IDLE;}
 State state(){return state;}
 private boolean matches(String token){return id!=null&&id.equals(token);}
}
