package com.amin.voiceassistant.owner;
import java.util.*;
public final class SpeechContextTest {
 static int n; static void ok(boolean b){n++;if(!b)throw new AssertionError("check "+n);}
 public static void main(String[] args){
  SpeechContextBuffer b=new SpeechContextBuffer();
  float[] stream=new float[180000];for(int i=0;i<stream.length;i++)stream[i]=(i%997)/997f;
  for(int i=0;i<stream.length;i+=320){float[] f=Arrays.copyOfRange(stream,i,Math.min(stream.length,i+320));b.append(f);}
  int[] starts={20000,20001,50000,150000,176800,179999};
  for(int start:starts){int size=Math.min(1500,stream.length-start);float[] seg=Arrays.copyOfRange(stream,start,start+size);float[] result=b.expand(start,seg);int lo=Math.max(20000,start-3200),hi=Math.min(stream.length,start+size+3200);ok(result.length==hi-lo);ok(Arrays.equals(result,Arrays.copyOfRange(stream,lo,hi)));ok(result!=seg);}
  float[] x={.11f,.22f};ok(Arrays.equals(b.expand(-1,x),x));ok(Arrays.equals(b.expand(100,x),x));ok(Arrays.equals(b.expand(180001,x),x));
  b.clear();float[] f={.5f,.6f,.7f};b.append(f);ok(Arrays.equals(b.expand(1,new float[]{.6f}),f));ok(Arrays.equals(b.expand(3,x),x));
  ok(Conversation.command("تایپ کن سلام").equals("بنویس سلام"));
  ok(Command.parse(Conversation.command("تایپ کن سلام")).kind==Command.Kind.SCREEN_DICTATE);
  ok(Command.parse(Conversation.command("تایپ کن انتقال پول")).kind==Command.Kind.BLOCKED);
  ok(Command.parse(Conversation.command("سلام")).kind==Command.Kind.UNKNOWN);
  ok(!Conversation.clarificationSafe("بنویس سلام"));
  ok(!SpeechTextGate.mayClarify("سلام",false)); 
  System.out.println("PASS "+n);
 }
}
