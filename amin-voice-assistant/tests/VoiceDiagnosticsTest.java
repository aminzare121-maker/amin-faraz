package com.amin.voiceassistant;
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
  System.out.println("PASS "+n+" diagnostics and rejection checks");
 }
}
