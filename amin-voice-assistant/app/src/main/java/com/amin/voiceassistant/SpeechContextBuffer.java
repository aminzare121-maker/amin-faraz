package com.amin.voiceassistant.owner;
import java.util.Arrays;
/** Bounded ephemeral PCM context for a detected speech segment; no storage or network. */
final class SpeechContextBuffer {
 static final int PAD=3200, CAP=160000;
 private final float[] data=new float[CAP];
 private long tail=0;
 void append(float[] frame){for(float v:frame){data[(int)(tail%CAP)]=v;tail++;}}
 float[] expand(long start,float[] segment){
  long end=start+segment.length;
  if(start<0||end<start||end>tail||start<Math.max(0,tail-CAP))return segment.clone();
  long lo=Math.max(Math.max(0,tail-CAP),start-PAD),hi=Math.min(tail,end+PAD);
  if(hi-lo>CAP)return segment.clone();
  float[] result=new float[(int)(hi-lo)];
  for(long k=lo;k<hi;k++)result[(int)(k-lo)]=data[(int)(k%CAP)];
  // Preserve exact detector samples within their original time interval.
  System.arraycopy(segment,0,result,(int)(start-lo),segment.length);
  return result;
 }
 void clear(){Arrays.fill(data,0);tail=0;}
}
