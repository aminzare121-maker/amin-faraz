package com.amin.v15.tunnelreview;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.speech.tts.UtteranceProgressListener;
import java.util.Set;
import java.util.function.Consumer;

/** Local preview only. Never routes speech into a phone call. */
final class SecretarySpeech implements AutoCloseable {
 private final Handler h=new Handler(Looper.getMainLooper());
 private final Consumer<String> status;
 private TextToSpeech tts;
 private boolean ready,closed;
 private Runnable afterDone;
 private final SpeechPlaybackGate playback=new SpeechPlaybackGate();
 SecretarySpeech(Activity a,Consumer<String> status){
  this.status=status;
  try{tts=new TextToSpeech(a.getApplicationContext(),code->h.post(()->initialized(code)));}
  catch(RuntimeException e){status.accept("موتور گفتار در دسترس نیست.");}
 }
 private void initialized(int code){
  if(closed||tts==null)return;
  if(code!=TextToSpeech.SUCCESS){status.accept("راه‌اندازی گفتار ناموفق بود.");return;}
  try{
   if(tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
    @Override public void onStart(String id){h.post(()->{if(!closed&&playback.started(id))status.accept("موتور محلی شروع پخش را گزارش کرد؛ تماس تلفنی برقرار نیست.");});}
    @Override public void onDone(String id){h.post(()->{if(!closed&&playback.done(id)){Runnable next=afterDone;afterDone=null;status.accept("موتور محلی پایان پخش را گزارش کرد؛ شنیده شدن صدا باید روی گوشی بررسی شود.");if(next!=null)next.run();}});}
    @Override public void onError(String id){h.post(()->{if(!closed&&playback.error(id)){afterDone=null;status.accept("موتور محلی خطای پخش را گزارش کرد.");}});}
   })!=TextToSpeech.SUCCESS){status.accept("ثبت نتیجه پخش ممکن نیست؛ صدای منشی تأیید نشد.");return;}
   Set<Voice> voices=tts.getVoices();Voice chosen=null;
   if(voices!=null)for(Voice v:voices){
    if(v==null||v.getLocale()==null||!"fa".equals(v.getLocale().getLanguage())||v.isNetworkConnectionRequired())continue;
    if(v.getFeatures()!=null&&v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))continue;
    if(chosen==null||v.getQuality()>chosen.getQuality())chosen=v;
   }
   if(chosen==null||tts.setVoice(chosen)!=TextToSpeech.SUCCESS){status.accept("صدای فارسی آفلاین نصب نیست؛ متن منشی قابل مشاهده است.");return;}
   Voice selected=tts.getVoice();
   ready=selected!=null&&!selected.isNetworkConnectionRequired()&&selected.getLocale()!=null&&"fa".equals(selected.getLocale().getLanguage())&&(selected.getFeatures()==null||!selected.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED));
   status.accept(ready?"صدای فارسی محلی انتخاب شد؛ پخش آزمایشی فقط از بلندگوی گوشی.":"صدای فارسی محلی تأیید نشد.");
  }catch(RuntimeException e){ready=false;status.accept("بررسی صدای محلی ناموفق بود.");}
 }
 void preview(boolean closing){play(SecretaryScript.preview(closing));}
 void approvedReply(String id,String kind,String replyId,String text){approvedReply(id,kind,replyId,text,null);}
 void approvedReply(String id,String kind,String replyId,String text,Runnable next){if(AssistantReplySpeech.valid(id,kind,replyId,text))play(text,next);else {stop();status.accept("پاسخ معتبر برای پخش وجود ندارد.");}}
 void rehearsal(String phrase){
  if(!java.util.Set.of(SecretaryScript.GREETING+" "+SecretaryScript.CONSENT,SecretaryScript.QUESTION,SecretaryScript.CLOSING,SecretaryScript.DECLINED).contains(phrase))return;
  play(phrase);
 }
 private void play(String phrase){play(phrase,null);}
 private void play(String phrase,Runnable next){
  stop();
  if(closed||!ready||tts==null){status.accept("پخش ممکن نیست؛ صدای محلی فارسی هنوز آماده نیست.");return;}
  final String id=playback.begin();afterDone=next;
  try{
   int result=tts.speak(phrase,TextToSpeech.QUEUE_FLUSH,null,id);
   if(result!=TextToSpeech.SUCCESS){playback.error(id);afterDone=null;status.accept("درخواست پخش ناموفق بود.");return;}
   status.accept("درخواست پخش آزمایشی ثبت شد؛ منتظر نتیجه موتور.");
   h.postDelayed(()->{if(!closed&&playback.error(id)){afterDone=null;try{tts.stop();}catch(RuntimeException ignored){}status.accept("مهلت پخش پایان یافت؛ نتیجه تأیید نشد.");}},45000L);
  }catch(RuntimeException e){playback.error(id);afterDone=null;status.accept("پخش آزمایشی ناموفق بود.");}
 }
 void stop(){afterDone=null;playback.cancel();if(tts!=null)try{tts.stop();}catch(RuntimeException ignored){}}
 @Override public void close(){closed=true;ready=false;stop();if(tts!=null){try{tts.shutdown();}catch(RuntimeException ignored){}tts=null;}}
}
