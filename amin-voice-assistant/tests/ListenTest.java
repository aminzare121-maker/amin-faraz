package com.amin.voiceassistant.owner;
import java.util.*;
public class ListenTest {
 static int n;static void check(boolean b){if(!b)throw new AssertionError("check "+n);n++;}
 public static void main(String[] args){
 check("باتری را بخوان".equals(VoiceFrameGate.wakeCommand("دستیار امین باتری را بخوان")));
 check("باتری را بخوان".equals(VoiceFrameGate.wakeCommand("دستیار امین، باتری را بخوان")));
 check(VoiceFrameGate.wakeCommand("باتری را بخوان")==null);
 check(VoiceFrameGate.wakeCommand("دستیار امینک باتری را بخوان")==null);
 check(VoiceFrameGate.wakeCommand("دستیار امین")==null);
 check(VoiceFrameGate.wakeCommand("بگو دستیار امین باتری را بخوان")==null);
 check(AppNames.matches("Telegram","org.telegram.messenger","تلگرام"));
 check(!AppNames.matches("Telegram","unrelated.example","تلگرام"));
 check(!AppNames.matches("بانک","bank.example","بانک"));
 check(AppNames.matches("Example","org.example","Example"));
 VoiceFrameGate g=new VoiceFrameGate();short[] silence=new short[VoiceFrameGate.FRAME],voice=new short[VoiceFrameGate.FRAME];Arrays.fill(voice,(short)3000);
 for(int i=0;i<40;i++)check(g.consume(silence)==null);
 check(!g.isActive());for(int i=0;i<3;i++)check(g.consume(voice)==null);check(g.isActive());
 for(int i=0;i<60;i++)g.consume(voice);float[] output=null;for(int i=0;i<25;i++){float[] v=g.consume(silence);if(v!=null)output=v;}
 check(output!=null&&output.length>=16000&&output.length<=VoiceFrameGate.MAX);check(!g.isActive());
 for(int i=0;i<450;i++)check(g.consume(voice)==null);for(int i=0;i<25;i++)check(g.consume(silence)==null);check(!g.isActive());
 check(g.consume(silence)==null);g.reset();check(!g.isActive());
 System.out.println("PASS "+n+" synthetic wake/VAD/app-name checks; not real speech acceptance");
 }
}
