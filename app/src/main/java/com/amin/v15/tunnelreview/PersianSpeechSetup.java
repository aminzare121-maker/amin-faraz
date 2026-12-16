package com.amin.v15.tunnelreview;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.RecognitionSupport;
import android.speech.RecognitionSupportCallback;
import java.util.function.Consumer;

/** Framework-only offline language provisioning; never starts audio capture. */
final class PersianSpeechSetup {
 private final Activity owner;
 private final Handler h=new Handler(Looper.getMainLooper());
 private SpeechRecognizer recognizer;
 private long generation;
 private PersianModelPolicy.State state;
 PersianSpeechSetup(Activity owner){this.owner=owner;}
 static Intent request(){
  return new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
   .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
   .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"fa-IR")
   .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
   .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1);
 }
 boolean downloadable(){return state==PersianModelPolicy.State.DOWNLOADABLE&&recognizer!=null;}
 void close(){
  generation++;state=null;
  if(recognizer!=null){SpeechRecognizer old=recognizer;recognizer=null;try{old.destroy();}catch(RuntimeException ignored){}}
 }
 void check(Consumer<String> result){
  close();final long token=generation;
  if(Build.VERSION.SDK_INT<33){result.accept("بررسی رسمی مدل فارسی در Android ۱۳ و بالاتر موجود است؛ روی این نسخه نصب مدل تأیید نمی‌شود.");return;}
  try{
   if(!SpeechRecognizer.isOnDeviceRecognitionAvailable(owner)){result.accept("موتور تشخیص گفتار محلی موجود نیست؛ از ورودی متن استفاده کن.");return;}
   recognizer=SpeechRecognizer.createOnDeviceSpeechRecognizer(owner);
   result.accept("در حال بررسی مدل فارسی در موتور محلی...");
   recognizer.checkRecognitionSupport(request(),owner.getMainExecutor(),new RecognitionSupportCallback(){
    @Override public void onSupportResult(RecognitionSupport info){
     if(token!=generation)return;
     state=PersianModelPolicy.state(info.getInstalledOnDeviceLanguages(),info.getPendingOnDeviceLanguages(),info.getSupportedOnDeviceLanguages());
     switch(state){
      case INSTALLED:result.accept("موتور، مدل فارسی را نصب‌شده گزارش کرد؛ تشخیص گفتار واقعی هنوز آزمون نشده است.");break;
      case PENDING:result.accept("دریافت مدل فارسی در انتظار است؛ بعداً دوباره بررسی کن.");break;
      case DOWNLOADABLE:result.accept("موتور، مدل فارسی قابل دریافت گزارش کرد؛ دکمه دریافت مدل را بزن.");break;
      case UNAVAILABLE:result.accept("موتور محلی این درخواست فارسی را پشتیبانی‌شده گزارش نکرد؛ تشخیص ابری خودکار انجام نمی‌شود.");break;
     }
    }
    @Override public void onError(int error){
     if(token!=generation)return;close();result.accept("پشتیبانی مدل فارسی قابل تأیید نیست؛ خطای موتور: "+error);
    }
   });
   h.postDelayed(()->{if(token==generation&&state==null){close();result.accept("مهلت بررسی مدل پایان یافت؛ نتیجه تأیید نشد.");}},15000);
  }catch(RuntimeException e){close();result.accept("بررسی مدل فارسی ناموفق بود.");}
 }
 void download(Consumer<String> result){
  if(Build.VERSION.SDK_INT<33||!downloadable()){result.accept("ابتدا باید پشتیبانی رسمی مدل فارسی بررسی و قابل دریافت بودن آن تأیید شود.");return;}
  try{
   recognizer.triggerModelDownload(request());
   state=PersianModelPolicy.State.PENDING;
   result.accept("درخواست دریافت مدل به موتور رسمی تحویل داده شد؛ نصب هنوز تأیید نشده است. پس از پایان دانلود دوباره بررسی کن.");
  }catch(RuntimeException e){close();result.accept("درخواست دریافت مدل فارسی ناموفق بود.");}
 }
}
