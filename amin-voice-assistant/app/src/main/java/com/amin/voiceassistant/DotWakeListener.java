package com.amin.voiceassistant.owner;
import android.media.AudioRecord;
import android.media.AudioManager;
import android.os.*;
import java.util.Arrays;
/** Only a local explicit wake phrase. No audio is persisted or transmitted. */
final class DotWakeListener implements Runnable {
 private final RemoteArmService service;private final Object lock=new Object();private volatile boolean stop=false;private AudioRecord recorder;volatile String status="در حال آماده‌سازی شنیدن عبارت بیدارباش.";
 DotWakeListener(RemoteArmService service){this.service=service;}
 private boolean active(){return !stop&&service.active();}
 void stop(){stop=true;synchronized(lock){if(recorder!=null)try{recorder.stop();}catch(RuntimeException ignored){}}}
 private void release(){synchronized(lock){if(recorder!=null){try{recorder.stop();}catch(RuntimeException ignored){}recorder.release();recorder=null;}}}
 @Override public void run(){VoiceEngine engine=new VoiceEngine(service);NeuralSpeechGate gate=null;short[] buf=new short[VoiceFrameGate.FRAME];
  try{gate=new NeuralSpeechGate(service,true);if(active()){float[] silence=new float[16000];try{engine.transcribe(silence);}catch(Exception|LinkageError ignored){}finally{Arrays.fill(silence,0);}}while(active()){
   AudioManager manager=service.getSystemService(AudioManager.class);if(manager==null||manager.getMode()!=AudioManager.MODE_NORMAL){release();gate.reset();status="در حالت تماس؛ میکروفون آزاد است.";Thread.sleep(350);continue;}
   if(!ScreenControlService.dotCanListen()){release();gate.reset();status=ScreenControlService.dotStatus();Thread.sleep(350);continue;}
   synchronized(lock){if(recorder==null){recorder=VoiceEngine.newRecorder();recorder.startRecording();if(recorder.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IllegalStateException("mic");status="آماده شنیدن «بیدار شو»";}}
   AudioRecord r=recorder;int n=0;while(n<buf.length&&active()&&ScreenControlService.dotCanListen()){int k=r.read(buf,n,buf.length-n,AudioRecord.READ_BLOCKING);if(k<=0){if(!active())break;throw new IllegalStateException("mic");}n+=k;}
   if(n!=buf.length){release();gate.reset();continue;}
   float[] audio=gate.consume(buf);if(audio==null)continue;release();gate.reset();
   try{if(!active()||!ScreenControlService.dotCanListen())continue;String speech=engine.transcribe(audio);
    if(active()&&DotWakePolicy.wake(speech)&&ScreenControlService.requestDotHandoff()){status="فرمان بیدارباش دریافت شد؛ میکروفون آزاد.";Thread.sleep(350);}
   }catch(Exception|LinkageError ignored){}finally{Arrays.fill(audio,0);}
  }}catch(Exception|LinkageError e){if(active())status="شنیدن بیدارباش متوقف شد؛ بازوی اجرایی همچنان فعال است.";}
  finally{release();if(gate!=null)gate.close();engine.close();Arrays.fill(buf,(short)0);}
 }
}
