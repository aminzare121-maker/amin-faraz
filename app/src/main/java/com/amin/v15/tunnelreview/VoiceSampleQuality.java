package com.amin.v15.tunnelreview;

/** Basic recording quality screening only. No speaker identification,
 * replay detection, speech transcription or authentication. */
final class VoiceSampleQuality {
 static final int RATE=16000, SECONDS=6, SAMPLES=RATE*SECONDS, FRAME=320;
 enum Result { OK, WRONG_LENGTH, TOO_QUIET, CLIPPED }
 static Result assess(short[] pcm){
  if(pcm==null||pcm.length!=SAMPLES)return Result.WRONG_LENGTH;
  int loudFrames=0,clipped=0;
  for(int i=0;i<pcm.length;i+=FRAME){
   long power=0;
   for(int j=i;j<i+FRAME;j++){
    int v=pcm[j];power+=(long)v*v;
    if(Math.abs(v)>=32000)clipped++;
   }
   if(power/FRAME>=350L*350L)loudFrames++;
  }
  if(clipped>pcm.length/100)return Result.CLIPPED;
  if(loudFrames<75)return Result.TOO_QUIET;
  return Result.OK;
 }
}
