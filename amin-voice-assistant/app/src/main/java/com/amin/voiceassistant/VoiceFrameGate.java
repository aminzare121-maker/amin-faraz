package com.amin.voiceassistant.owner;
import java.util.*;
final class VoiceFrameGate {
 static final int FRAME=320, RATE=16000, MAX=8*RATE, END_FRAMES=25, START_FRAMES=3;
 enum Rejection { NONE, TOO_SHORT, TOO_LONG }
 private Rejection rejection=Rejection.NONE;
 Rejection takeRejection(){Rejection value=rejection;rejection=Rejection.NONE;return value;}
 private final float[] pre=new float[FRAME*10], speech=new float[MAX];private int cursor=0,count=0,len=0,loud=0,quiet=0;private boolean active=false,drop=false;
 static String wakeCommand(String raw){String s=Command.normalize(raw);String wake="دستیار امین";if(!s.startsWith(wake)||s.length()==wake.length())return null;char sep=s.charAt(wake.length());if(sep!=' '&&sep!='،'&&sep!=',')return null;String command=s.substring(wake.length()+1).trim();return command.isEmpty()?null:command;}
 /** Same segmentation for the one-time owner samples and normal command listening.
     Reject ambiguous multi-utterance enrolment; never keep source audio. */
 static float[] uniqueSegment(float[] sample){
  if(sample==null||sample.length!=MAX)throw new IllegalArgumentException("length");
  VoiceFrameGate gate=new VoiceFrameGate();short[] frame=new short[FRAME];float[] result=null;
  boolean accepted=false;try{for(int start=0;start<sample.length;start+=FRAME){
    for(int j=0;j<FRAME;j++){float f=sample[start+j];if(!Float.isFinite(f)||Math.abs(f)>1f)throw new IllegalArgumentException("invalid");frame[j]=(short)Math.max(-32768,Math.min(32767,Math.round(f*32768f)));}
    float[] segment=gate.consume(frame);Rejection rejected=gate.takeRejection();
    if(rejected!=Rejection.NONE){if(segment!=null)Arrays.fill(segment,0);throw new IllegalArgumentException("segment_rejected");}
    if(segment!=null){if(result!=null){Arrays.fill(segment,0);throw new IllegalArgumentException("multiple_segments");}result=segment;}
   }
   if(gate.isActive()||result==null)throw new IllegalArgumentException("incomplete_or_missing");
   accepted=true;return result;
  }finally{gate.reset();Arrays.fill(frame,(short)0);if(!accepted&&result!=null)Arrays.fill(result,0);}
 }
 boolean isActive(){return active;}
 float[] consume(short[] pcm){
  if(pcm.length!=FRAME)throw new IllegalArgumentException();
  double e=0;int clipped=0;for(short x:pcm){float v=x/32768f;e+=v*v;if(Math.abs(v)>.98)clipped++;}
  boolean voiced=Math.sqrt(e/FRAME)>=.012&&clipped<FRAME/20;
  if(drop){quiet=voiced?0:quiet+1;if(quiet>=END_FRAMES)reset();return null;}
  if(!active){for(short x:pcm){pre[cursor]=x/32768f;cursor=(cursor+1)%pre.length;count=Math.min(pre.length,count+1);}loud=voiced?loud+1:0;if(loud<START_FRAMES)return null;active=true;quiet=0;len=0;int start=(cursor-count+pre.length)%pre.length;for(int i=0;i<count;i++)speech[len++]=pre[(start+i)%pre.length];return null;}
  if(len+FRAME>speech.length){reset();drop=true;rejection=Rejection.TOO_LONG;return null;}for(short x:pcm)speech[len++]=x/32768f;
  quiet=voiced?0:quiet+1;if(quiet<END_FRAMES)return null;
  float[] result=len>=RATE?Arrays.copyOf(speech,len):null;reset();if(result==null)rejection=Rejection.TOO_SHORT;return result;
 }
 float[] finish(){float[] out=active&&len>=RATE&&!drop?Arrays.copyOf(speech,len):null;reset();return out;}
 void reset(){Arrays.fill(pre,0);Arrays.fill(speech,0);cursor=count=len=loud=quiet=0;active=drop=false;rejection=Rejection.NONE;}
}
