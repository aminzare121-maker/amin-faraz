package com.amin.v15.tunnelreview;
public final class SpeechPlaybackGateTest {
 static void check(boolean value){if(!value)throw new AssertionError();}
 public static void main(String[] args){
  SpeechPlaybackGate gate=new SpeechPlaybackGate();
  String a=gate.begin();check(gate.state()==SpeechPlaybackGate.State.REQUESTED);
  check(!gate.done(a));check(gate.started(a));check(gate.done(a));check(!gate.error(a));
  String b=gate.begin();check(!a.equals(b));check(!gate.started(a));check(gate.error(b));
  String c=gate.begin();gate.cancel();check(!gate.started(c));check(!gate.done(c));check(gate.state()==SpeechPlaybackGate.State.IDLE);
  String d=gate.begin();check(gate.started(d));check(gate.done(d));check(!gate.done(d));
  String e=gate.begin();gate.cancel();check(!gate.done(e));
  System.out.println("SPEECH_PLAYBACK_GATE_TESTS=15 PASS; callbacks only, not audible output");
 }
}
