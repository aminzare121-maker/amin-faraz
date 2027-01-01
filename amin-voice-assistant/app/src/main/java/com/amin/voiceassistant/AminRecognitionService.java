package com.amin.voiceassistant.owner;
import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.AudioRecord;
import android.os.*;
import android.speech.*;
import java.util.*;
import java.util.concurrent.*;

/** Optional Android speech-recognition endpoint. Only a one-use, owner-initiated mic handoff
 * to the exact approved calling package may record. Never a generic/background recorder. */
public final class AminRecognitionService extends RecognitionService {
 private final ExecutorService worker=Executors.newSingleThreadExecutor();private final Handler main=new Handler(Looper.getMainLooper());
 private volatile AudioRecord recorder;private volatile boolean cancelled,stopRequested;private volatile boolean busy;private Callback current;
 @Override protected void onStartListening(Intent intent,Callback callback){
  if(busy||(VoiceCommandService.running&&!VoiceCommandService.handoff)||checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED ){safeError(callback,SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS);return;}
  String target=MicGrant.consume(this,callback.getCallingUid());if(target==null){safeError(callback,SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS);return;}busy=true;cancelled=stopRequested=false;current=callback;worker.execute(()->run(callback,target));
 }
 private void run(Callback cb,String target){VoiceEngine e=new VoiceEngine(this);short[] buf=new short[VoiceFrameGate.FRAME];VoiceFrameGate vad=new VoiceFrameGate();float[] audio=null,emb=null,ref=null;String out=null;int error=SpeechRecognizer.ERROR_NO_MATCH;AudioRecord r=null;
  try{if(cancelled||!VoiceCommandService.owner(this)||!ScreenControlService.targetActive(target))throw new IllegalStateException();r=VoiceEngine.newRecorder();recorder=r;r.startRecording();cb.readyForSpeech(new Bundle());cb.beginningOfSpeech();long deadline=SystemClock.elapsedRealtime()+10000,nextCheck=0;
   while(!cancelled&&!stopRequested&&VoiceCommandService.owner(this)&&SystemClock.elapsedRealtime()<deadline){long now=SystemClock.elapsedRealtime();if(now>=nextCheck){if(!ScreenControlService.targetActive(target))break;nextCheck=now+250;}int n=0;while(n<buf.length&&!cancelled&&!stopRequested){int k=r.read(buf,n,buf.length-n,AudioRecord.READ_BLOCKING);if(k<=0)throw new IllegalStateException("mic");n+=k;}if(n!=buf.length)break;audio=vad.consume(buf);if(audio!=null)break;}
   if(stopRequested&&!cancelled&&audio==null)audio=vad.finish();try{r.stop();}catch(Exception ignored){}r.release();r=null;recorder=null;cb.endOfSpeech();
   if(!cancelled&&VoiceCommandService.owner(this)&&ScreenControlService.targetActive(target)&&audio!=null){emb=e.embedding(audio);ref=e.load();if(SpeakerMath.accepts(ref,emb)){out=e.transcribe(audio).trim();if(out.isEmpty()||ScreenGate.sensitive(out))out=null;}}
  }catch(Exception|LinkageError ex){error=SpeechRecognizer.ERROR_AUDIO;}
  finally{if(r!=null){try{r.stop();}catch(Exception ignored){}r.release();}recorder=null;vad.reset();Arrays.fill(buf,(short)0);if(audio!=null)Arrays.fill(audio,0);if(emb!=null)Arrays.fill(emb,0);if(ref!=null)Arrays.fill(ref,0);e.close();}
  final String result=out;final int code=error;main.post(()->{if(current!=cb)return;current=null;busy=false;if(cancelled)return;if(result==null){safeError(cb,code);return;}try{Bundle b=new Bundle();ArrayList<String> list=new ArrayList<>();list.add(result);b.putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION,list);cb.results(b);}catch(Exception ignored){}});
 }
 private static void safeError(Callback c,int e){try{c.error(e);}catch(Exception ignored){}}
 @Override protected void onStopListening(Callback c){if(current==c)stopRequested=true;}
 @Override protected void onCancel(Callback c){if(current==c){cancelled=true;stopRequested=true;AudioRecord a=recorder;if(a!=null)try{a.stop();}catch(Exception ignored){}}}
 @Override public void onDestroy(){cancelled=true;stopRequested=true;AudioRecord a=recorder;if(a!=null)try{a.stop();}catch(Exception ignored){}worker.shutdown();super.onDestroy();}
}
