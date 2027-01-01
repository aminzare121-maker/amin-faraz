package com.amin.voiceassistant.owner;
import android.content.Context;
import com.k2fsa.sherpa.onnx.*;
import java.util.Arrays;

/** Streaming Silero VAD. Mechanical noise, rustling and silence do not enter
 * the ASR/intent pipeline unless the learned speech model actually detects voice. */
final class NeuralSpeechGate implements AutoCloseable {
 static final float THRESHOLD=.50f, MIN_SPEECH=.32f, MIN_SILENCE=.60f;
 static final int FRAME=320, RATE=16000, MIN_SAMPLES=4800, MAX_SAMPLES=128000;
 private Vad vad;private final float[] frame=new float[FRAME];private final SpeechContextBuffer context;
 NeuralSpeechGate(Context c){this(c,false);}
 NeuralSpeechGate(Context c,boolean preserveContext){
  context=preserveContext?new SpeechContextBuffer():null;
  SileroVadModelConfig silero=new SileroVadModelConfig();
  silero.setModel("models/silero_vad.onnx");silero.setThreshold(THRESHOLD);silero.setWindowSize(512);silero.setMinSpeechDuration(MIN_SPEECH);silero.setMinSilenceDuration(MIN_SILENCE);silero.setMaxSpeechDuration(8f);
  VadModelConfig cfg=new VadModelConfig();cfg.setSileroVadModelConfig(silero);cfg.setSampleRate(RATE);cfg.setNumThreads(1);cfg.setProvider("cpu");vad=new Vad(c.getAssets(),cfg);
 }
 boolean isActive(){return vad!=null&&vad.isSpeechDetected();}
 float[] consume(short[] pcm){if(vad==null||pcm.length!=FRAME)throw new IllegalArgumentException("frame");
  for(int i=0;i<FRAME;i++)frame[i]=pcm[i]/32768f;
  try{if(context!=null)context.append(frame);vad.acceptWaveform(frame);return take();}finally{Arrays.fill(frame,0);}
 }
 private float[] take(){if(vad==null)return null;float[] candidate=null;boolean multiple=false;while(!vad.empty()){
   SpeechSegment segment=vad.front();float[] sample=segment.getSamples();vad.pop();
   if(sample==null)continue;if(sample.length>=MIN_SAMPLES&&sample.length<MAX_SAMPLES){
    if(candidate==null&&!multiple){if(context==null)candidate=sample;else{candidate=context.expand(segment.getStart(),sample);Arrays.fill(sample,0);}}else{Arrays.fill(sample,0);if(candidate!=null)Arrays.fill(candidate,0);candidate=null;multiple=true;}
   }else Arrays.fill(sample,0);
  }return candidate;
 }
 float[] finish(){if(vad==null)return null;vad.flush();return take();}
 void reset(){if(vad!=null)vad.reset();if(context!=null)context.clear();Arrays.fill(frame,0);}
 @Override public void close(){if(vad!=null){try{vad.reset();vad.release();}finally{vad=null;}}if(context!=null)context.clear();Arrays.fill(frame,0);}
 /** Enrollment uses exactly the runtime voice gate, requires one complete utterance. */
 static float[] uniqueSegment(Context c,float[] sample){
  if(sample==null||sample.length!=VoiceFrameGate.MAX)throw new IllegalArgumentException("length");
  short[] chunk=new short[FRAME];float[] result=null;boolean valid=false;
  try(NeuralSpeechGate gate=new NeuralSpeechGate(c)){
   for(int k=0;k<sample.length;k+=FRAME){for(int i=0;i<FRAME;i++){float f=sample[k+i];if(!Float.isFinite(f)||Math.abs(f)>1f)throw new IllegalArgumentException("invalid");chunk[i]=(short)Math.max(-32768,Math.min(32767,Math.round(f*32768f)));}
    float[] s=gate.consume(chunk);if(s!=null){if(result!=null){Arrays.fill(s,0);throw new IllegalArgumentException("multiple");}result=s;}
   }
   if(gate.isActive()||result==null)throw new IllegalArgumentException("incomplete or non speech");valid=true;return result;
  }finally{Arrays.fill(chunk,(short)0);if(!valid&&result!=null)Arrays.fill(result,0);}
 }
}
