package com.amin.v15.tunnelreview;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.Arrays;
import java.util.UUID;

/** Foreground enrollment only. Explicit record tap; no microphone in background,
 * no cloud transfer, no command authorization based on recorded samples.
 */
public final class VoiceEnrollmentActivity extends Activity {
 private static String permit;
 private static long permitDeadline;
 static synchronized void open(Activity owner){
  permit=UUID.randomUUID().toString();permitDeadline=SystemClock.elapsedRealtime()+15000L;
  try{owner.startActivity(new Intent(owner,VoiceEnrollmentActivity.class).putExtra("permit",permit));}
  catch(Exception e){permit=null;throw e;}
 }
 private static synchronized boolean consume(String given){
  boolean valid=permit!=null&&permit.equals(given)&&SystemClock.elapsedRealtime()<permitDeadline;
  permit=null;permitDeadline=0;return valid;
 }
 private static final String[] PHRASES={
  "جارویس، من مالک این گوشی هستم. برای شروع آماده باش.",
  "جارویس، پیام‌های امروز را بررسی کن و نتیجه را به من بگو.",
  "امروز می‌خواهم کارهای روزمره‌ام را با دستیار گوشی انجام دهم.",
  "اگر هویت من مشخص نبود، از من تأیید اثر انگشت بخواه.",
  "جارویس، درخواست من را بشنو و پس از پایان کار گزارش بده."
 };
 private VoiceSampleStore store;
 private TextView prompt,status,countdown;
 private Button record,cancel,erase,challengeButton,assessButton,trialButton;
 private TextView challengeText;
 private final VoicePhraseChallenge phraseGate=new VoicePhraseChallenge();
 private android.speech.SpeechRecognizer challengeRecognizer;
 private int slot;
 private boolean busy,authorized,lockReceiverRegistered;
 private long expiresAt;
 private final BroadcastReceiver screenOff=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){if(Intent.ACTION_SCREEN_OFF.equals(i.getAction()))revoke();}};
 private void revoke(){authorized=false;active=false;abort=true;cancelChallenge();finish();}
 private volatile boolean active=false,abort=false;
 private final Handler h=new Handler(Looper.getMainLooper());
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);
  authorized=consume(getIntent().getStringExtra("permit"));
  if(!authorized){finish();return;}
  expiresAt=SystemClock.elapsedRealtime()+600000L;
  IntentFilter filter=new IntentFilter(Intent.ACTION_SCREEN_OFF);
  if(Build.VERSION.SDK_INT>=33)registerReceiver(screenOff,filter,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(screenOff,filter);
  lockReceiverRegistered=true;h.postDelayed(this::revoke,600000L);
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE|WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  try{store=new VoiceSampleStore(getFilesDir());}
  catch(Exception e){finish();return;}
  ScrollView sc=new ScrollView(this);LinearLayout l=new LinearLayout(this);
  l.setOrientation(1);l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
  int padding=(int)(16*getResources().getDisplayMetrics().density);l.setPadding(padding,padding,padding,padding);
  sc.addView(l);setContentView(sc);
  TextView title=new TextView(this);title.setText("ثبت محلی نمونه صدای مالک");title.setTextSize(22);l.addView(title);
  TextView info=new TextView(this);info.setText("پنج نمونه شش‌ثانیه‌ای را با صدای طبیعی خودت ضبط کن. فایل‌ها با کلید اختصاصی اندروید رمزگذاری می‌شوند. هیچ صوتی ارسال نمی‌شود. آزمون فعلی فقط کیفیت ضبط را می‌سنجد؛ ثبت نمونه هنوز به معنای تشخیص هویت نیست و اثر انگشت حذف نمی‌شود.");l.addView(info);
  prompt=new TextView(this);prompt.setTextSize(20);l.addView(prompt);
  countdown=new TextView(this);l.addView(countdown);
  status=new TextView(this);l.addView(status);
  record=new Button(this);record.setText("شروع ضبط ۶ ثانیه");l.addView(record);record.setOnClickListener(v->record());
  cancel=new Button(this);cancel.setText("لغو ضبط جاری");l.addView(cancel);cancel.setOnClickListener(v->{abort=true;status.setText("ضبط لغو شد؛ نمونه ذخیره نمی‌شود.");});
  erase=new Button(this);erase.setText("حذف تمام نمونه‌های صدا");l.addView(erase);
  erase.setOnClickListener(v->{
   if(!unlocked()||busy)return;
   new AlertDialog.Builder(this).setTitle("تمام نمونه‌ها و کلید محلی حذف شوند؟").setPositiveButton("حذف",(d,w)->{
    if(unlocked()&&!busy){status.setText(store.erase()?"نمونه‌ها حذف شدند.":"حذف کامل تأیید نشد.");refresh();}
   }).setNegativeButton("لغو",null).show();
  });
  challengeText=new TextView(this);challengeText.setText("آزمون عبارت یک‌بارمصرف؛ بدون ثبت نمونه یا اعطای مجوز.");l.addView(challengeText);
  challengeButton=new Button(this);challengeButton.setText("آزمون عبارت تصادفی فارسی");l.addView(challengeButton);
  challengeButton.setOnClickListener(v->startChallenge());
  Button stopChallenge=new Button(this);stopChallenge.setText("لغو آزمون عبارت");l.addView(stopChallenge);stopChallenge.setOnClickListener(v->{cancelChallenge();challengeText.setText("آزمون لغو شد.");refresh();});
  assessButton=new Button(this);assessButton.setText("بررسی شباهت پنج نمونه با مدل عصبی محلی");l.addView(assessButton);assessButton.setOnClickListener(v->assessSamples());
  trialButton=new Button(this);trialButton.setText("مقایسه ضبط تازه با پنج نمونه (آزمایشی)");l.addView(trialButton);trialButton.setOnClickListener(v->startTrial());
  if(!NeuralVoiceAssessment.available()){assessButton.setVisibility(View.GONE);trialButton.setVisibility(View.GONE);}
  refresh();
 }
 private void startTrial(){
  if(!unlocked()||busy||challengeRecognizer!=null||slot>=0||!NeuralVoiceAssessment.available())return;
  new AlertDialog.Builder(this).setTitle("آزمون صدای تازه").setMessage("فقط با رضایت گوینده، شش ثانیه صدای تازه ضبط و با پنج نمونه مقایسه می‌شود. هیچ نمونه جدید ذخیره نمی‌شود و نتیجه مجوز اجرای فرمان نیست.").setNegativeButton("لغو",null).setPositiveButton("شروع ضبط",(dialog,w)->{
   if(!unlocked()||busy||challengeRecognizer!=null||slot>=0||checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)return;
   busy=true;abort=false;refresh();
   status.setText("گوینده با صدای طبیعی صحبت کند؛ ضبط موقت شش ثانیه‌ای.");
   new Thread(()->capture(-1),"jarvis-voice-trial").start();
  }).show();
 }
 private void assessSamples(){
  if(!unlocked()||busy||challengeRecognizer!=null||slot>=0||!NeuralVoiceAssessment.available())return;
  busy=true;abort=false;refresh();
  status.setText("بررسی محلی نمونه‌ها؛ بدون ارسال صوت یا اعطای مجوز...");
  new Thread(()->{
   String text;
   try{
    var summary=NeuralVoiceAssessment.assess(getApplicationContext(),store,()->active&&!abort&&SystemClock.elapsedRealtime()<expiresAt);
    text=String.format(java.util.Locale.ROOT,"۵ نمونه، ۱۰ مقایسه؛ حداقل %.3f، میانه %.3f، حداکثر %.3f. این اعداد فقط شباهت‌اند؛ هویت یا ضدبازپخش تأیید نشده است.",summary.min(),summary.median(),summary.max());
   }catch(Exception|LinkageError e){text="بررسی مدل محلی ناموفق یا لغو شد؛ هیچ مجوزی صادر نشده است.";}
   final String result=text;
   h.post(()->{busy=false;if(unlocked()&&!abort)status.setText(result);if(!isFinishing())refresh();});
  },"jarvis-local-speaker-assessment").start();
 }
 private void cancelChallenge(){
  phraseGate.cancel();
  if(challengeRecognizer!=null){var old=challengeRecognizer;challengeRecognizer=null;try{old.destroy();}catch(RuntimeException ignored){}}
 }
 private void startChallenge(){
  if(!unlocked()||busy)return;
  cancelChallenge();
  if(Build.VERSION.SDK_INT<31||checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){challengeText.setText("موتور محلی و مجوز میکروفون لازم است.");return;}
  try{
   if(!android.speech.SpeechRecognizer.isOnDeviceRecognitionAvailable(this)){challengeText.setText("موتور محلی در دسترس نیست.");return;}
   var p=phraseGate.issue(SystemClock.elapsedRealtime());
   challengeRecognizer=android.speech.SpeechRecognizer.createOnDeviceSpeechRecognizer(this);
   final var current=challengeRecognizer;
   challengeText.setText("این عبارت جدید را بخوان:\n"+p.phrase()+"\nاین آزمون فقط متن را بررسی می‌کند.");
   record.setEnabled(false);erase.setEnabled(false);if(assessButton!=null)assessButton.setEnabled(false);if(trialButton!=null)trialButton.setEnabled(false);
   current.setRecognitionListener(new android.speech.RecognitionListener(){
    public void onReadyForSpeech(Bundle b){} public void onBeginningOfSpeech(){} public void onRmsChanged(float v){} public void onBufferReceived(byte[] b){}
    public void onEndOfSpeech(){} public void onPartialResults(Bundle b){} public void onEvent(int t,Bundle b){}
    public void onError(int e){
     if(challengeRecognizer!=current)return;
     cancelChallenge();challengeText.setText("آزمون گفتار محلی ناموفق: "+e);refresh();
    }
    public void onResults(Bundle b){
     if(challengeRecognizer!=current)return;
     var words=b.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION);
     var result=unlocked()?phraseGate.consume(p.id(),SystemClock.elapsedRealtime(),words==null||words.isEmpty()?null:words.get(0)):VoicePhraseChallenge.Result.INVALID;
     cancelChallenge();
     challengeText.setText(result==VoicePhraseChallenge.Result.MATCHED?"عبارت تازه درست تشخیص داده شد؛ هویت یا زنده بودن صدا تأیید نشده است.":result==VoicePhraseChallenge.Result.DIFFERENT?"عبارت متفاوت بود؛ آزمون مردود.":"آزمون منقضی یا لغو شد.");
     refresh();
    }
   });
   current.startListening(PersianSpeechSetup.request());
   h.postDelayed(()->{if(challengeRecognizer==current){cancelChallenge();challengeText.setText("مهلت عبارت پایان یافت؛ آزمون پذیرفته نشد.");refresh();}},VoicePhraseChallenge.TTL_MS);
  }catch(RuntimeException e){cancelChallenge();challengeText.setText("آزمون محلی قابل اجرا نبود.");refresh();}
 }
 private boolean unlocked(){
  KeyguardManager km=getSystemService(KeyguardManager.class);
  return authorized&&active&&SystemClock.elapsedRealtime()<expiresAt&&!isFinishing()&&km!=null&&!km.isDeviceLocked()&&!km.isKeyguardLocked();
 }
 private void refresh(){
  if(store==null||record==null)return;
  int count=0;slot=-1;
  for(int i=0;i<VoiceSampleStore.COUNT;i++){if(store.valid(i))count++;else if(slot<0)slot=i;}
  prompt.setText(count+" از ۵ نمونه دارای کیفیت اولیه\n"+(slot<0?"نمونه‌گیری کامل شد؛ تشخیص هویت و ضد بازپخش هنوز نیازمند مدل و آزمون است.":PHRASES[slot]));
  record.setEnabled(!busy&&challengeRecognizer==null&&slot>=0);erase.setEnabled(!busy&&challengeRecognizer==null);cancel.setEnabled(busy);if(challengeButton!=null)challengeButton.setEnabled(!busy);if(assessButton!=null)assessButton.setEnabled(!busy&&challengeRecognizer==null&&slot<0&&NeuralVoiceAssessment.available());if(trialButton!=null)trialButton.setEnabled(!busy&&challengeRecognizer==null&&slot<0&&NeuralVoiceAssessment.available());
 }
 private void record(){
  if(!unlocked()||busy||challengeRecognizer!=null||slot<0)return;
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
   status.setText("مجوز میکروفون موجود نیست؛ از صفحه اصلی دوباره وارد شوید.");return;
  }
  final int target=slot;
  busy=true;abort=false;record.setEnabled(false);erase.setEnabled(false);cancel.setEnabled(true);
  status.setText("ضبط محلی شروع می‌شود؛ فقط همین جمله را بخوان.");
  new Thread(()->capture(target),"jarvis-voice-enrollment").start();
 }
 private void capture(int target){
  short[] pcm=new short[VoiceSampleQuality.SAMPLES];
  AudioRecord r=null;int pos=0;String error=null;
  try{
   if(abort||!active)throw new IllegalStateException("cancelled");
   int min=AudioRecord.getMinBufferSize(VoiceSampleQuality.RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
   if(min<=0)throw new IllegalStateException("audio config");
   r=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,VoiceSampleQuality.RATE,
     AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min*2,6400));
   if(r.getState()!=AudioRecord.STATE_INITIALIZED)throw new IllegalStateException("not initialized");
   if(abort||!active)throw new IllegalStateException("cancelled");
   r.startRecording();
   if(r.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IllegalStateException("not recording");
   long deadline=SystemClock.elapsedRealtime()+9000L;
   int last=-1;
   while(pos<pcm.length&&!abort&&active&&SystemClock.elapsedRealtime()<deadline){
    int n=r.read(pcm,pos,Math.min(3200,pcm.length-pos),AudioRecord.READ_NON_BLOCKING);
    if(n<0)throw new IllegalStateException("audio read");
    if(n==0){Thread.sleep(20);continue;}
    pos+=n;
    int seconds=(pcm.length-pos+VoiceSampleQuality.RATE-1)/VoiceSampleQuality.RATE;
    if(seconds!=last){last=seconds;final int left=seconds;h.post(()->{if(active&&busy&&!abort)countdown.setText("زمان باقی‌مانده: "+left+" ثانیه");});}
   }
   if(pos!=pcm.length||abort||!active)error="ضبط کامل نشد یا لغو شد.";
  }catch(Exception e){error="دسترسی یا ضبط میکروفون ناموفق بود.";}
  finally{if(r!=null){try{r.stop();}catch(Exception ignored){}try{r.release();}catch(Exception ignored){}}}
  final String failure=error;
  if(target==-1){
   String report;
   try{
    if(failure!=null||abort||!active||SystemClock.elapsedRealtime()>=expiresAt)throw new IllegalStateException("cancelled");
    var result=NeuralVoiceAssessment.compareFresh(getApplicationContext(),store,pcm,()->active&&!abort&&SystemClock.elapsedRealtime()<expiresAt);
    report=String.format(java.util.Locale.ROOT,"۵ مقایسه: کمترین %.3f، میانه %.3f، بیشترین %.3f. فقط اندازه شباهت؛ نه تأیید هویت، نه ضدبازپخش و نه مجوز اجرا.",result.min(),result.median(),result.max());
   }catch(Exception|LinkageError e){report="مقایسه انجام نشد؛ کیفیت ضبط، لغو یا مدل در دسترس نبود.";}
   finally{Arrays.fill(pcm,(short)0);}
   final String text=report;
   h.post(()->{busy=false;if(unlocked()&&!abort)status.setText(text);if(!isFinishing()){countdown.setText("");refresh();}});
   return;
  }
  h.post(()->{
   try{
    if(!unlocked()||abort){if(!isFinishing())status.setText("ضبط لغو شد؛ ذخیره نشد.");return;}
    if(failure!=null){status.setText(failure);return;}
    VoiceSampleQuality.Result quality=VoiceSampleQuality.assess(pcm);
    if(quality!=VoiceSampleQuality.Result.OK){
     status.setText(quality==VoiceSampleQuality.Result.TOO_QUIET?"صدا کم یا سکوت طولانی است؛ دوباره ضبط کن.":"کیفیت ضبط مناسب نیست؛ فاصله از میکروفون را تنظیم کن.");return;
    }
    store.save(target,pcm);
    status.setText(store.valid(target)?"نمونه با رمزگذاری محلی ثبت و دوباره خوانده شد.":"ذخیره معتبر تأیید نشد.");
   }catch(Exception e){status.setText("ذخیره رمزگذاری‌شده ناموفق بود؛ نمونه پذیرفته نشد.");}
   finally{Arrays.fill(pcm,(short)0);busy=false;if(!isFinishing()){countdown.setText("");refresh();}}
  });
 }
 @Override protected void onResume(){super.onResume();active=authorized;}
 @Override protected void onPause(){active=false;abort=true;cancelChallenge();super.onPause();}
 @Override protected void onStop(){authorized=false;abort=true;finish();super.onStop();}
 @Override protected void onDestroy(){authorized=false;active=false;abort=true;cancelChallenge();if(lockReceiverRegistered){unregisterReceiver(screenOff);lockReceiverRegistered=false;}super.onDestroy();}
}
