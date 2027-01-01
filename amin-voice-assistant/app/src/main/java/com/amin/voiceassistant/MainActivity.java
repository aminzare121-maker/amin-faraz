package com.amin.voiceassistant;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.telephony.SmsManager;
import android.telephony.SubscriptionManager;
import android.graphics.Color;
import android.hardware.camera2.*;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.media.AudioRecord;
import java.util.concurrent.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class MainActivity extends Activity {
 private static final int OWNER=81,CAMERA=83,MIC=84,ENROLL=85,CONTACTS=86,SMS_PERMISSION=87;
 private static final String PREF="owner_setup", APPS="allowed_app_packages";
 private TextView status,mode; private Button listen; private VoiceEngine engine;
 private final ExecutorService worker=Executors.newSingleThreadExecutor(); private volatile AudioRecord activeRecord; private final Object recordLock=new Object(); private final ArrayList<float[]> pendingVoice=new ArrayList<>(); private boolean enrolling=false; private volatile boolean resumed=false,destroyed=false; private volatile int generation=0;
 private boolean awaitingVoice=false, executing=false; private final SmsGate smsGate=new SmsGate(); private ScreenControlService.Ticket screenTicket; private boolean startScreenVoice=false;
 private final String HELP="باتری را بخوان\nچراغ قوه را روشن کن / خاموش کن\nصدا را زیاد کن / کم کن / بی صدا کن\nتنظیمات وای فای را باز کن\nبرنامه تلگرام را باز کن (پس از انتخاب در فهرست مالک)\nتایمر ۵ دقیقه تنظیم کن\nزنگ ساعت ۰۷:۳۰ بگذار\nشماره ۰۹۱۲۳۴۵۶۷۸۹ را بگیر (فقط شماره گیر)\nپیامک به ۰۹۱۲۳۴۵۶۷۸۹ متن سلام (فقط پیش نویس)\nجستجو کن آب و هوا\nمسیر شیراز\nدوربین را باز کن\nشماره مخاطب علی را بخوان\nارسال پیامک به ۰۹۱۲۳۴۵۶۷۸۹ متن سلام (پس از بازخوانی، بگو ارسال را تایید کن)\nصدا را کم کن سپس باتری را بخوان\nکنترل صفحه: پایین برو، بالا برو، برگرد، برو خانه، دکمه بعدی را بزن، شماره صفحه را بخوان";
 @Override public void onCreate(Bundle saved){super.onCreate(saved);engine=new VoiceEngine(this);screenTicket=ScreenControlService.claim(getIntent().getStringExtra(ScreenControlService.TOKEN));startScreenVoice=screenTicket!=null;getWindow().setStatusBarColor(Color.rgb(13,35,72));
  ScrollView scroll=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(24,30,24,30);l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);l.setBackgroundColor(Color.rgb(240,245,253));scroll.addView(l);
  TextView title=new TextView(this);title.setText("دستیار صوتی امین");title.setTextSize(26);title.setTextColor(Color.rgb(13,57,112));title.setGravity(Gravity.CENTER);l.addView(title);
  mode=new TextView(this);mode.setTextSize(15);mode.setPadding(0,14,0,14);l.addView(mode);
  button(l,"راه‌اندازی اولیه / تأیید مالک",v->enable());
  button(l,"برنامه‌های مجاز مالک",v->chooseApps());
  button(l,"مجوز چراغ‌قوه (اختیاری)",v->cameraPermission());
  button(l,"مجوز میکروفون (یک بار)",v->microphone());
  button(l,"مجوز خواندن شماره مخاطبان",v->requestOptional(Manifest.permission.READ_CONTACTS,CONTACTS));
  button(l,"مجوز ارسال مستقیم پیامک",v->requestOptional(Manifest.permission.SEND_SMS,SMS_PERMISSION));
  button(l,"راه‌اندازی کنترل محدود صفحه",v->screenConsent());
  button(l,"ثبت یا تغییر نمونه صدای مالک",v->beginEnrollment());
  button(l,"ضبط گام ثبت صدای مالک",v->recordSample(true));
  listen=button(l,"🎙 فرمان صوتی فارسی با تشخیص گوینده",v->recordSample(false));
  button(l,"راهنمای فرمان‌ها",v->setStatus(HELP));
  button(l,"غیرفعال کردن دستیار و پاک کردن مجوزهای داخلی",v->{generation++;stopRecording();clearEnrollment();getPreferences(0).edit().remove(PREF).remove(APPS).remove(ScreenControlService.OPT).apply();smsGate.clear();ScreenControlService.updateScope();worker.execute(()->engine.erase());awaitingVoice=false;setStatus("دستیار غیرفعال شد. مجوزهای سیستم را می‌توان در تنظیمات برنامه لغو کرد.");refresh();});
  status=new TextView(this);status.setTextSize(16);status.setPadding(8,20,8,20);l.addView(status);
  TextView trust=new TextView(this);trust.setText("تشخیص گفتار فارسی و گوینده روی خود گوشی انجام می‌شود؛ نمونه صوتی خام ذخیره نمی‌شود. تشخیص هویت آزمایشی است و جایگزین قفل دستگاه نیست؛ مقاومت در برابر صدای ضبط‌شده اثبات نشده. عملیات بانکی، انتقال وجه و رمزارز پشتیبانی نمی‌شود.");trust.setTextSize(13);l.addView(trust);setContentView(scroll);refresh();
 }
 private Button button(LinearLayout l,String s,View.OnClickListener f){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setOnClickListener(f);l.addView(b);return b;}
 private void setStatus(String s){status.setText(s);}
 private boolean owner(){KeyguardManager k=getSystemService(KeyguardManager.class);return getPreferences(0).getBoolean(PREF,false)&&k!=null&&k.isDeviceSecure()&&!k.isDeviceLocked();}
 private void refresh(){if(mode!=null)mode.setText(owner()?(engine.enrolled()?"اجرای صوتی فعال • فقط وقتی گوشی باز است":"مالک تأیید شد • ثبت صدای مالک لازم است"):"اجرای صوتی غیرفعال • ابتدا مالک تأیید کند");if(listen!=null)listen.setEnabled(owner()&&!awaitingVoice&&engine.enrolled()&&!enrolling);}
 @Override protected void onResume(){super.onResume();resumed=true;refresh();if(startScreenVoice){startScreenVoice=false;status.post(()->{if(resumed&&screenTicket!=null)recordSample(false);});}}
 @Override protected void onPause(){super.onPause();resumed=false;generation++;smsGate.clear();stopRecording();awaitingVoice=false;if(enrolling)clearEnrollment();refresh();}
 @Override protected void onDestroy(){destroyed=true;generation++;smsGate.clear();ScreenControlService.cancel(screenTicket);stopRecording();clearEnrollment();worker.execute(()->engine.close());worker.shutdown();super.onDestroy();}
 private void stopRecording(){synchronized(recordLock){AudioRecord r=activeRecord;if(r!=null)try{r.stop();}catch(Exception ignored){}}}
 private void clearEnrollment(){for(float[] f:pendingVoice)Arrays.fill(f,0);pendingVoice.clear();enrolling=false;}
 private void enable(){KeyguardManager k=getSystemService(KeyguardManager.class);
  if(k==null||!k.isDeviceSecure()){setStatus("ابتدا قفل صفحه امن گوشی را فعال کن.");return;}
  Intent i=k.createConfirmDeviceCredentialIntent("فعال‌سازی دستیار امین","فقط یک بار برای مجوز اجرای فرمان‌های عادی");if(i==null){setStatus("روش تأیید دستگاه در دسترس نیست.");return;}startActivityForResult(i,OWNER);
 }
 private void cameraPermission(){if(!owner()){setStatus("ابتدا راه‌اندازی مالک را انجام بده.");return;}if(checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED){setStatus("مجوز چراغ‌قوه قبلاً صادر شده است.");return;}requestPermissions(new String[]{Manifest.permission.CAMERA},CAMERA);}
 @Override public void onRequestPermissionsResult(int code,String[] p,int[] g){super.onRequestPermissionsResult(code,p,g);if(code==CONTACTS||code==SMS_PERMISSION){setStatus(g.length==1&&g[0]==PackageManager.PERMISSION_GRANTED?"مجوز انتخاب‌شده صادر شد.":"مجوز صادر نشد؛ برنامه محدودیت سیستم را رعایت می‌کند.");return;}if(code==MIC){setStatus(g.length==1&&g[0]==PackageManager.PERMISSION_GRANTED?"مجوز میکروفون صادر شد؛ ثبت صدا را شروع کن.":"مجوز میکروفون صادر نشد.");return;}if(code==CAMERA)setStatus(g.length==1&&g[0]==PackageManager.PERMISSION_GRANTED?"مجوز چراغ‌قوه فعال است. فرمان روشن کردن را بگو.":"مجوز دوربین صادر نشد.");}
 private void microphone(){if(!owner()){setStatus("ابتدا راه‌اندازی مالک را انجام بده.");return;}if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED){setStatus("مجوز میکروفون برقرار است.");return;}requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},MIC);}
 private void beginEnrollment(){if(!owner()||awaitingVoice)return;KeyguardManager k=getSystemService(KeyguardManager.class);Intent i=k.createConfirmDeviceCredentialIntent("ثبت صدای مالک","برای تغییر نمونه صدای مالک، قفل دستگاه را تأیید کن.");if(i!=null)startActivityForResult(i,ENROLL);}
 @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);
  if(req==OWNER){if(result==RESULT_OK){getPreferences(0).edit().putBoolean(PREF,true).apply();setStatus("مالک تأیید شد. ابتدا مجوز میکروفون و سپس ثبت صدای خود را انجام بده.");}else setStatus("تأیید مالک انجام نشد.");refresh();return;}
  if(req==ENROLL&&result==RESULT_OK&&owner()){clearEnrollment();enrolling=true;setStatus("صدای خودت را ثبت کن؛ چهار بار با عبارت‌های متفاوت حرف بزن. هر ضبط ۸ ثانیه است. سه نمونه ثبت و چهارمی جداگانه بررسی می‌شود.");refresh();}
 }
 private void recordSample(boolean enrollment){if(!owner()||awaitingVoice||!resumed||enrollment!=enrolling||(!enrollment&&!engine.enrolled())){setStatus("ثبت صدای مالک و فعال‌سازی لازم است.");return;}
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){setStatus("ابتدا مجوز میکروفون را صادر کن.");return;}
  awaitingVoice=true;int ticket=++generation;refresh();setStatus("در حال ضبط ۸ ثانیه؛ واضح صحبت کن. میکروفون فقط در همین لحظه فعال است.");
  worker.execute(()->{float[] audio=null,embedding=null,reference=null;String text=null,error=null;double score=-1;AudioRecord recorder=null;
   try{synchronized(recordLock){if(destroyed||!resumed||ticket!=generation)return;recorder=VoiceEngine.newRecorder();activeRecord=recorder;recorder.startRecording();}audio=VoiceEngine.recordStarted(recorder,()->resumed&&!destroyed&&ticket==generation);synchronized(recordLock){activeRecord=null;recorder.release();recorder=null;}if(!resumed||destroyed||ticket!=generation)return;embedding=engine.embedding(audio);if(!enrollment){reference=engine.load();score=SpeakerMath.similarity(reference,embedding);if(score>=SpeakerMath.LIMIT)text=engine.transcribe(audio);}}
   catch(Exception|LinkageError e){error="پردازش صدا یا مدل ناموفق بود؛ هیچ فرمانی اجرا نشد.";}
   finally{synchronized(recordLock){activeRecord=null;if(recorder!=null)recorder.release();}if(reference!=null)Arrays.fill(reference,0);if(audio!=null)Arrays.fill(audio,0);}
   final float[] vector=embedding;final String recognized=text,problem=error;final double resultScore=score;
   runOnUiThread(()->{if(destroyed||ticket!=generation||!resumed||!owner()){if(vector!=null)Arrays.fill(vector,0);return;}awaitingVoice=false;refresh();
    if(problem!=null||vector==null){smsGate.clear();if(vector!=null)Arrays.fill(vector,0);setStatus(problem==null?"نمونه صدا معتبر نیست.":problem);return;}
    if(enrollment){if(!enrolling){Arrays.fill(vector,0);return;}if(pendingVoice.size()<3){pendingVoice.add(vector);setStatus("نمونه "+pendingVoice.size()+" از ۳ ثبت شد. عبارت متفاوتی بگو و گام بعدی را ضبط کن.");return;}
      try{float[] center=SpeakerMath.enroll(pendingVoice);boolean ok=SpeakerMath.accepts(center,vector);if(!ok){Arrays.fill(center,0);throw new IllegalArgumentException("mismatch");}engine.save(center);Arrays.fill(center,0);setStatus("نمونه صدای مالک ثبت شد؛ نمونه مستقل چهارم با آستانه آزمایشی مطابقت داشت. این تشخیص قطعی هویت نیست.");}
      catch(Exception ex){setStatus("نمونه چهارم یا سازگاری نمونه‌ها تأیید نشد؛ ثبت دوباره لازم است.");}finally{Arrays.fill(vector,0);clearEnrollment();refresh();}return;}
    Arrays.fill(vector,0);if(resultScore<SpeakerMath.LIMIT||recognized==null){smsGate.clear();setStatus("صدای گوینده با الگوی مالک مطابقت کافی ندارد؛ هیچ اقدام انجام نشد.");return;}
    setStatus("فرمان تشخیص داده شد: "+recognized+"\n");dispatch(recognized);
   });
  });
 }
 private List<ResolveInfo> candidates(){List<ResolveInfo> result=new ArrayList<>();Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
  for(ResolveInfo r:getPackageManager().queryIntentActivities(i,0)){if(r.activityInfo==null)continue;String label=r.loadLabel(getPackageManager()).toString(),pkg=r.activityInfo.packageName;if(pkg.equals(getPackageName()))continue;
   // Financial apps are excluded; user chooses exact packages, never automatic broad access.
   if(Command.financial(Command.normalize(label+" "+pkg)))continue;result.add(r);}
  result.sort(Comparator.comparing(x->x.loadLabel(getPackageManager()).toString()));return result;}
 private Set<String> allowed(){return new HashSet<>(getPreferences(0).getStringSet(APPS,Collections.emptySet()));}
 private void chooseApps(){if(!owner()){setStatus("ابتدا راه‌اندازی مالک را انجام بده.");return;}
  List<ResolveInfo> items=candidates();Set<String> prior=allowed(),chosen=new HashSet<>();String[] labels=new String[items.size()];boolean[] checked=new boolean[items.size()];
  for(int n=0;n<items.size();n++){ResolveInfo r=items.get(n);String pkg=r.activityInfo.packageName;labels[n]=r.loadLabel(getPackageManager())+" ("+pkg+")";checked[n]=prior.contains(pkg);if(checked[n])chosen.add(pkg);}
  new AlertDialog.Builder(this).setTitle("فقط برنامه‌های غیرمالی مورد تأیید مالک").setMultiChoiceItems(labels,checked,(d,n,yes)->{String p=items.get(n).activityInfo.packageName;if(yes)chosen.add(p);else chosen.remove(p);})
  .setPositiveButton("ذخیره انتخاب مالک",(d,w)->{if(owner()){getPreferences(0).edit().putStringSet(APPS,new HashSet<>(chosen)).apply();ScreenControlService.updateScope();setStatus("فهرست برنامه‌های مجاز ذخیره شد.");}}).setNegativeButton("لغو",null).show();}
 private void dispatch(String raw){if(!owner()||!engine.enrolled()||executing){setStatus("اجرا متوقف است؛ گوشی باید باز و دستیار فعال باشد.");return;}executing=true;
  try{Command c=Command.parse(raw);
   if(screenTicket!=null){if(!ScreenGate.screenCommand(c.kind)){setStatus("این میانبر فقط برای کنترل مستقیم صفحه است.");return;}if(ScreenControlService.queue(screenTicket,c)){screenTicket=null;finish();}else setStatus("نشست صفحه منقضی شده یا معتبر نیست.");return;}
   if(c.kind!=Command.Kind.SMS_APPROVE)smsGate.clear();
   List<Command> plan=RoutinePlan.parse(raw);if(!plan.isEmpty()){runRoutine(plan);return;}
   switch(c.kind){
   case BATTERY: BatteryManager b=getSystemService(BatteryManager.class);int p=b==null?-1:b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);setStatus(p>=0&&p<=100?"شارژ واقعی باتری: "+p+"٪":"مقدار باتری در دسترس نیست.");break;
   case TORCH_ON: case TORCH_OFF:torch(c.kind==Command.Kind.TORCH_ON);break;
   case VOLUME_UP:case VOLUME_DOWN:case MUTE:case UNMUTE:volume(c.kind);break;
   case SETTINGS:open(new Intent(Settings.ACTION_SETTINGS),"تنظیمات گوشی");break;
   case WIFI:open(new Intent(Settings.ACTION_WIFI_SETTINGS),"تنظیمات وای فای");break;
   case BLUETOOTH:open(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS),"تنظیمات بلوتوث");break;
   case DISPLAY:open(new Intent(Settings.ACTION_DISPLAY_SETTINGS),"تنظیمات نمایشگر");break;
   case SOUND:open(new Intent(Settings.ACTION_SOUND_SETTINGS),"تنظیمات صدا");break;
   case CAMERA:open(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),"دوربین");break;
   case CLOCK:open(new Intent(AlarmClock.ACTION_SHOW_ALARMS),"ساعت");break;
   case OPEN_APP:launchAllowed(c.value);break;
   case SEARCH:open(new Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY,c.value),"جستجو");break;
   case MAP:open(new Intent(Intent.ACTION_VIEW,Uri.parse("geo:0,0?q="+Uri.encode(c.value))),"نقشه");break;
   case TIMER:open(new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH,c.number).putExtra(AlarmClock.EXTRA_SKIP_UI,false),"تنظیم تایمر");break;
   case ALARM:open(new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR,c.number/60).putExtra(AlarmClock.EXTRA_MINUTES,c.number%60).putExtra(AlarmClock.EXTRA_SKIP_UI,false),"تنظیم زنگ");break;
   case DIAL:open(new Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",c.value,null)),"شماره‌گیر؛ تماس برقرار نشده");break;
   case SMS:open(new Intent(Intent.ACTION_SENDTO,Uri.fromParts("smsto",c.value,null)).putExtra("sms_body",c.extra),"پیش‌نویس پیامک؛ ارسال نشده");break;
   case CONTACT:readContact(c.value);break;
   case SMS_DIRECT:stageSms(c);break;
   case SMS_APPROVE:sendSms();break;
   case SMS_CANCEL:smsGate.clear();setStatus("ارسال پیام لغو شد.");break;
   case SCREEN_UP:case SCREEN_DOWN:case SCREEN_BACK:case SCREEN_HOME:case SCREEN_CLICK:case SCREEN_NUMBER:setStatus("از میانبر رسمی کنترل صفحه در برنامه مجاز استفاده کن.");break;
   case HELP:setStatus(HELP);break;
   case BLOCKED:setStatus("دستور خارج از محدوده مجاز است: هیچ اقدام انجام نشد.");break;
   default:setStatus("فرمان شناخته نشد؛ هیچ اقدام انجام نشد. راهنما را ببین.");
  }}catch(RuntimeException e){setStatus("گوشی اجرای این فرمان را نپذیرفت؛ عملیات تأیید نشده.");}finally{executing=false;refresh();}
 }
 private void open(Intent i,String what){if(!owner())return;try{startActivity(i);setStatus(what+" به رابط اندروید تحویل شد.");}catch(ActivityNotFoundException|SecurityException e){setStatus("برنامه مناسب یا مجوز لازم در دسترس نیست.");}}
 private void launchAllowed(String name){List<ResolveInfo> matches=new ArrayList<>();Set<String> allow=allowed();for(ResolveInfo r:candidates()){
  String label=Command.normalize(r.loadLabel(getPackageManager()).toString());if(label.equals(name)&&allow.contains(r.activityInfo.packageName))matches.add(r);}
  if(matches.size()!=1){setStatus("برنامه مجاز با این نام دقیقاً یکی نیست؛ فهرست برنامه‌های مالک را بررسی کن.");return;}
  ResolveInfo r=matches.get(0);Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(r.activityInfo.packageName,r.activityInfo.name);open(i,r.loadLabel(getPackageManager()).toString());}
 private boolean volume(Command.Kind k){AudioManager a=getSystemService(AudioManager.class);if(a==null){setStatus("سرویس صدا در دسترس نیست.");return false;}
  int d=k==Command.Kind.VOLUME_UP?AudioManager.ADJUST_RAISE:k==Command.Kind.VOLUME_DOWN?AudioManager.ADJUST_LOWER:k==Command.Kind.MUTE?AudioManager.ADJUST_MUTE:AudioManager.ADJUST_UNMUTE;
  a.adjustStreamVolume(AudioManager.STREAM_MUSIC,d,AudioManager.FLAG_SHOW_UI);setStatus("سطح فعلی صدای رسانه: "+a.getStreamVolume(AudioManager.STREAM_MUSIC)+" / "+a.getStreamMaxVolume(AudioManager.STREAM_MUSIC));return true;}
 private boolean torch(boolean enabled){if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){setStatus("مجوز اختیاری چراغ‌قوه را از بخش راه‌اندازی صادر کن.");return false;}
  CameraManager m=getSystemService(CameraManager.class);if(m==null){setStatus("چراغ‌قوه موجود نیست.");return false;}try{for(String id:m.getCameraIdList()){CameraCharacteristics c=m.getCameraCharacteristics(id);if(Boolean.TRUE.equals(c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE))){m.setTorchMode(id,enabled);setStatus(enabled?"درخواست روشن کردن چراغ‌قوه پذیرفته شد.":"درخواست خاموش کردن چراغ‌قوه پذیرفته شد.");return true;}}setStatus("چراغ‌قوه موجود نیست.");}catch(CameraAccessException|SecurityException e){setStatus("چراغ‌قوه در دسترس نیست.");}return false;}

 private void requestOptional(String p,int code){if(!owner()){setStatus("ابتدا مالک تأیید شود.");return;}if(checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED){setStatus("مجوز از قبل صادر شده است.");return;}requestPermissions(new String[]{p},code);}
 private void screenConsent(){if(!owner()){setStatus("ابتدا مالک تأیید شود.");return;}
  new AlertDialog.Builder(this).setTitle("رضایت صریح برای کنترل صفحه").setMessage("فقط وقتی خودت میانبر کنترل صفحه را در یکی از برنامه‌های انتخاب‌شده بزنی، دستیار با فرمان صوتی تو صفحه آن برنامه را بررسی می‌کند؛ فقط پیمایش، دکمه‌های ناوبری مجاز و یک شماره موبایل آشکار. متن صفحه یا تصویر ذخیره یا ارسال نمی‌شود. صفحه مالی، ورود، رمز و تأیید امنیتی ممنوع است. می‌توانی سرویس را هر زمان در تنظیمات خاموش کنی.")
  .setPositiveButton("موافقم، تنظیمات اندروید",(d,w)->{if(owner()){getPreferences(0).edit().putBoolean(ScreenControlService.OPT,true).apply();open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),"تنظیمات کنترل صفحه؛ سرویس را خودت فعال کن");}})
  .setNegativeButton("لغو",null).setNeutralButton("لغو اجازه قبلی",(d,w)->{getPreferences(0).edit().remove(ScreenControlService.OPT).apply();ScreenControlService.updateScope();}).show();}
 private void readContact(String name){if(checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED){setStatus("ابتدا مجوز خواندن مخاطبان را صادر کن.");return;}
  String[] cols={ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,ContactsContract.CommonDataKinds.Phone.NUMBER};
  Set<String> nums=new LinkedHashSet<>();try(Cursor c=getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,cols,ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME+" = ? COLLATE NOCASE",new String[]{name},null)){
   if(c==null){setStatus("دفترچه مخاطبان در دسترس نیست.");return;}
   while(c.moveToNext()){String n=c.getString(0),v=c.getString(1);if(!Command.normalize(n).equals(name)||v==null)continue;String phone=android.telephony.PhoneNumberUtils.normalizeNumber(v);if(phone.matches("[+]?[0-9]{7,15}"))nums.add(phone);if(nums.size()>8){setStatus("مخاطب مبهم است؛ انتخاب دقیق لازم است.");return;}}
  }catch(SecurityException e){setStatus("مجوز یا دسترسی مخاطبان تأیید نشد.");return;}
  if(nums.isEmpty()){setStatus("مخاطب دقیق با شماره یافت نشد.");return;}setStatus((nums.size()>1?"چند شماره یافت شد؛ هیچ تماس یا پیامی آغاز نشد:\n":"شماره مخاطب:\n")+String.join("\n",nums));
 }
 private void stageSms(Command c){if(checkSelfPermission(Manifest.permission.SEND_SMS)!=PackageManager.PERMISSION_GRANTED){setStatus("ابتدا مجوز ارسال پیامک را از بخش مالک صادر کن.");return;}if(!smsGate.stage(c,SystemClock.elapsedRealtime())){setStatus("شماره یا متن خارج از محدوده مجاز یا فاصله ارسال کم است.");return;}
  setStatus("پیام آماده ارسال است، هنوز فرستاده نشده.\nشماره: "+c.value+"\nمتن: "+c.extra+"\nاگر دقیقاً درست است، دوباره با صدای خودت بگو: ارسال را تایید کن.");
 }
 private void sendSms(){if(checkSelfPermission(Manifest.permission.SEND_SMS)!=PackageManager.PERMISSION_GRANTED){smsGate.clear();setStatus("مجوز ارسال پیامک وجود ندارد.");return;}
  SmsGate.Request p=smsGate.take(SystemClock.elapsedRealtime(),true,owner());if(p==null){setStatus("پیام تأییدشده و تازه موجود نیست؛ چیزی ارسال نشد.");return;}
  try{int sub=SubscriptionManager.getDefaultSmsSubscriptionId();if(!SubscriptionManager.isValidSubscriptionId(sub)){setStatus("سیم‌کارت پیش‌فرض پیامک مشخص نیست؛ ارسال نشد.");return;}
   SmsManager sm=Build.VERSION.SDK_INT>=31?getSystemService(SmsManager.class).createForSubscriptionId(sub):SmsManager.getSmsManagerForSubscriptionId(sub);if(sm==null||sm.divideMessage(p.body).size()!=1){setStatus("پیام از حد یک پیامک طولانی‌تر یا سرویس نامعتبر است؛ ارسال نشد.");return;}
   Intent receipt=new Intent(this,SmsReceiptReceiver.class).setAction("com.amin.voiceassistant.SMS_SENT").setData(Uri.parse("aminvoice://receipt/"+UUID.randomUUID()));
   PendingIntent sent=PendingIntent.getBroadcast(this,0,receipt,PendingIntent.FLAG_ONE_SHOT|PendingIntent.FLAG_IMMUTABLE);
   sm.sendTextMessage(p.number,null,p.body,sent,null);setStatus("پیامک به سرویس ارسال اندروید تحویل شد؛ منتظر نتیجه اپراتور.");
  }catch(RuntimeException e){setStatus("ارسال پیامک تأیید نشد؛ به‌صورت خودکار تکرار نمی‌شود.");}
 }
 private void runRoutine(List<Command> plan){
  for(Command c:plan){if((c.kind==Command.Kind.TORCH_ON||c.kind==Command.Kind.TORCH_OFF)&&checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){setStatus("مجوز چراغ‌قوه کم است؛ هیچ مرحله آغاز نشد.");return;}}
  ArrayList<String> receipts=new ArrayList<>();for(Command c:plan){if(!owner()){receipts.add("مالک یا نشست نامعتبر؛ متوقف شد.");break;}boolean ok;
    switch(c.kind){case BATTERY:BatteryManager b=getSystemService(BatteryManager.class);int p=b==null?-1:b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);ok=p>=0&&p<=100;setStatus(ok?"شارژ واقعی باتری: "+p+"٪":"باتری در دسترس نیست.");break;case TORCH_ON:case TORCH_OFF:ok=torch(c.kind==Command.Kind.TORCH_ON);break;case VOLUME_UP:case VOLUME_DOWN:case MUTE:case UNMUTE:ok=volume(c.kind);break;default:ok=false;setStatus("مرحله خارج از محدوده");}
    receipts.add(status.getText().toString());if(!ok){receipts.add("در اولین خطا متوقف شد؛ مرحله دیگری اجرا نشد.");break;}}
  setStatus(String.join("\n",receipts));
 }
}
