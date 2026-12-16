package com.amin.v15.tunnelreview;
import java.util.Arrays;
public final class VoiceSampleQualityTest {
 static int n;
 static void check(boolean b){if(!b)throw new AssertionError("case "+(n+1));n++;}
 public static void main(String[] args){
  check(VoiceSampleQuality.assess(null)==VoiceSampleQuality.Result.WRONG_LENGTH);
  check(VoiceSampleQuality.assess(new short[1])==VoiceSampleQuality.Result.WRONG_LENGTH);
  short[] pcm=new short[VoiceSampleQuality.SAMPLES];
  check(VoiceSampleQuality.assess(pcm)==VoiceSampleQuality.Result.TOO_QUIET);
  Arrays.fill(pcm,(short)100);
  check(VoiceSampleQuality.assess(pcm)==VoiceSampleQuality.Result.TOO_QUIET);
  for(int i=0;i<pcm.length;i++)pcm[i]=(short)(1200*Math.sin(i*0.1));
  check(VoiceSampleQuality.assess(pcm)==VoiceSampleQuality.Result.OK);
  Arrays.fill(pcm,(short)32767);
  check(VoiceSampleQuality.assess(pcm)==VoiceSampleQuality.Result.CLIPPED);
  Arrays.fill(pcm,(short)0);
  Arrays.fill(pcm,0,3200,(short)1000);
  check(VoiceSampleQuality.assess(pcm)==VoiceSampleQuality.Result.TOO_QUIET);
  System.out.println("VOICE_SAMPLE_QUALITY_TESTS="+n+"; synthetic signal quality ONLY, not speaker recognition, real microphone, Keystore or Android lifecycle");
 }
}
