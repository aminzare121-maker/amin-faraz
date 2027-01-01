package com.amin.voiceassistant.owner;
import java.util.*;
public final class VoiceDiagnosticsTest {
 static int n;static void check(boolean b){if(!b)throw new AssertionError("check "+n);n++;}
 public static void main(String[] args){
  VoiceFrameGate g=new VoiceFrameGate();
  short[] silent=new short[VoiceFrameGate.FRAME], loud=new short[VoiceFrameGate.FRAME];Arrays.fill(loud,(short)3000);
  for(int i=0;i<70;i++)g.consume(silent);
  check(g.takeRejection()==VoiceFrameGate.Rejection.NONE);
  for(int i=0;i<3;i++)g.consume(loud);for(int i=0;i<25;i++)g.consume(silent);
  check(VoiceDiagnostics.rejection(g.takeRejection())==VoiceDiagnostics.Phase.TOO_SHORT);
  check(g.takeRejection()==VoiceFrameGate.Rejection.NONE);
  boolean rejected=false;for(int i=0;i<450;i++){check(g.consume(loud)==null);if(g.takeRejection()==VoiceFrameGate.Rejection.TOO_LONG)rejected=true;}
  check(rejected);
  for(int i=0;i<25;i++)g.consume(silent);check(!g.isActive());
  for(int i=0;i<65;i++)g.consume(loud);float[] captured=null;for(int i=0;i<25;i++){float[] sample=g.consume(silent);if(sample!=null)captured=sample;}
  check(captured!=null);Arrays.fill(captured,0);check(g.takeRejection()==VoiceFrameGate.Rejection.NONE);
  for(VoiceDiagnostics.Phase p:VoiceDiagnostics.Phase.values())check(p.label!=null&&!p.label.isEmpty());
  check(VoiceDiagnostics.rejection(VoiceFrameGate.Rejection.NONE)==null);
  float[] enrol=new float[VoiceFrameGate.MAX];Arrays.fill(enrol,16000,48000,3000f/32768f);
  float[] unique=VoiceFrameGate.uniqueSegment(enrol);check(unique.length>=32000);
  VoiceFrameGate live=new VoiceFrameGate();float[] observed=null;for(int start=0;start<enrol.length;start+=VoiceFrameGate.FRAME){short[] frame=new short[VoiceFrameGate.FRAME];for(int j=0;j<frame.length;j++)frame[j]=(short)Math.round(enrol[start+j]*32768f);float[] sample=live.consume(frame);if(sample!=null)observed=sample;}
  check(Arrays.equals(unique,observed));
  Arrays.fill(enrol,64000,96000,3000f/32768f);boolean multiple=false;try{VoiceFrameGate.uniqueSegment(enrol);}catch(IllegalArgumentException ex){multiple=true;}check(multiple);
  Arrays.fill(enrol,0);boolean empty=false;try{VoiceFrameGate.uniqueSegment(enrol);}catch(IllegalArgumentException ex){empty=true;}check(empty);
  Arrays.fill(enrol,120000,128000,3000f/32768f);boolean incomplete=false;try{VoiceFrameGate.uniqueSegment(enrol);}catch(IllegalArgumentException ex){incomplete=true;}check(incomplete);
  check(!ScreenGate.safePackage("com.amin.voiceassistant",Collections.singleton("com.amin.voiceassistant"),"com.amin.voiceassistant.owner"));
  System.out.println("PASS "+n+" diagnostics and rejection checks");
 }
}
