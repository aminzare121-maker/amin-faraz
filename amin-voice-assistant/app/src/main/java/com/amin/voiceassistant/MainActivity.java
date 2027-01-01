package com.amin.voiceassistant;

import android.Manifest;
import android.app.*;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.media.AudioRecord;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

public final class MainActivity extends Activity {
 static volatile boolean visible=false;
 private static final String PREF="owner_setup",APPS="allowed_app_packages";
 private static final int OWNER=81,PERMISSIONS=82,ENROLL_OWNER=83,ASSISTANT_ROLE=84;
 private VoiceEngine engine;private TextView state,status,names;private Button toggle;private EditText appName;private LinearLayout setup;
 private final Handler ui=new Handler(Looper.getMainLooper());private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private volatile boolean destroyed=false,enrolling=false;private boolean pendingEnrollment=false;private volatile int generation=0;private volatile AudioRecord activeRecord;private final Object recordLock=new Object();
 private final Runnable refreshTick=new Runnable(){public void run(){if(visible&&!destroyed){refresh();ui.postDelayed(this,1000);}}};
 @Override public void onCreate(Bundle s){super.onCreate(s);engine=new VoiceEngine(this);getWindow().setStatusBarColor(Color.rgb(13,35,72));ScrollView scroll=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(28,32,28,32);l.setBackgroundColor(Color.rgb(241,246,255));scroll.addView(l);
  TextView title=new TextView(this);title.setText("دستیار صوتی امین");title.setTextSize(27);title.setTextColor(Color.rgb(13,57,112));title.setGravity(Gravity.CENTER);l.addView(title);
  state=new TextView(this);state.setTextSize(19);state.setGravity(Gravity.CENTER);state.setPadding(0,18,0,18);l.addView(state);
  toggle=button(l,"اتصال روشن",v->toggle());
  TextView hint=new TextView(this);hint.setText("در حالت روشن بگو: «دستیار امین، باتری را بخوان». شنیدن فقط با اعلان روشن و دستگاه باز، محلی و بدون ذخیره صدا.");hint.setTextSize(15);l.addView(hint);
  appName=new EditText(this);appName.setHint("نام برنامه نصب‌شده، مثلاً تلگرام");appName.setSingleLine(true);l.addView(appName);
  button(l,"افزودن برنامه",v->changeApp(true));button(l,"حذف نام برنامه از فهرست",v->changeApp(false));names=new TextView(this);l.addView(names);
  status=new TextView(this);status.setTextSize(15);status.setPadding(0,15,0,15);l.addView(status);
  button(l,"راه‌اندازی یک‌باره و مجوزهای مالک",v->setup.setVisibility(setup.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE));
  setup=new LinearLayout(this);setup.setOrientation(LinearLayout.VERTICAL);setup.setBackgroundColor(Color.rgb(223,235,251));setup.setPadding(12,12,12,12);l.addView(setup);
  TextView disclosure=new TextView(this);disclosure.setText("را‌ه‌اندازی: هویت مالک با قفل خود گوشی؛ مجوزهای میکروفون، مخاطبان، پیامک و چراغ‌قوه اختیاری به جز میکروفون. کنترل صفحه محدود به برنامه‌های تعیین‌شده و فرمان صریح تو است؛ صفحات مالی، ورود، رمزها، امنیت و تأییدها ممنوع‌اند. هیچ صدا/مخاطب/متن صفحه به سرور ارسال نمی‌شود. مجوز امنیتی سیستم را فقط خودت می‌توانی فعال کنی. تشخیص گوینده آزمایشی است و جعل یا بازپخش هنوز اعتبارسنجی نشده.");disclosure.setTextSize(14);setup.addView(disclosure);
  button(setup,"تأیید یک‌باره مالک",v->authenticate(OWNER));
  button(setup,"درخواست مجوزهای موردنیاز",v->requestAll());
  button(setup,"ثبت صدای من (چهار نمونه، یک‌بار)",v->startEnrollmentRequest());
  button(setup,"فعال‌سازی کنترل صفحه و نوشتن چت",v->screenConsent());
  button(setup,"انتخاب دستیار پیش‌فرض اندروید (اختیاری)",v->requestAssistantRole());
  button(setup,"پاک کردن نمونه صدا و غیرفعال کردن",v->resetOwner());
  setup.setVisibility(View.GONE);setContentView(scroll);refresh();}
 private Button button(LinearLayout l,String s,View.OnClickListener f){Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setOnClickListener(f);l.addView(b);return b;}
 private void note(String s){status.setText(s);}
 private boolean authenticated(){KeyguardManager k=getSystemService(KeyguardManager.class);return getPreferences(0).getBoolean(PREF,false)&&k!=null&&k.isDeviceSecure()&&!k.isDeviceLocked();}
 private void refresh(){boolean on=VoiceCommandService.running;state.setText(on?"🟢 متصل • شنیدن فعال":"⚪ قطع • شنیدن متوقف");toggle.setText(on?"اتصال خاموش":"اتصال روشن");toggle.setEnabled(!enrolling);Set<String> allowed=new HashSet<>(getPreferences(0).getStringSet(APPS,Collections.emptySet()));List<String> appLabels=new ArrayList<>();for(ResolveInfo r:apps())if(allowed.contains(r.activityInfo.packageName))appLabels.add(r.loadLabel(getPackageManager()).toString());names.setText("برنامه‌های مجاز: "+String.join("، ",appLabels));}
 @Override protected void onResume(){super.onResume();visible=true;refresh();if(pendingEnrollment){pendingEnrollment=false;ui.post(this::recordEnrollment);}ui.post(refreshTick);}
 @Override protected void onPause(){super.onPause();visible=false;ui.removeCallbacks(refreshTick);if(enrolling){generation++;enrolling=false;stopRecording();}}
 @Override protected void onDestroy(){destroyed=true;generation++;stopRecording();ui.removeCallbacksAndMessages(null);worker.execute(()->engine.close());worker.shutdown();super.onDestroy();}
 private void toggle(){if(VoiceCommandService.running){stopService(new Intent(this,VoiceCommandService.class));note("دستیار خاموش شد.");refresh();return;}
  if(!authenticated()||!engine.enrolled()||checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED||!getSystemService(NotificationManager.class).areNotificationsEnabled()){setup.setVisibility(View.VISIBLE);note("راه‌اندازی یک‌باره و ثبت صدا را کامل کن. اعلان روشن بودن لازم است.");return;}
  try{startForegroundService(new Intent(this,VoiceCommandService.class).setAction(VoiceCommandService.ON));setup.setVisibility(View.GONE);note("درخواست فعال‌سازی ارسال شد؛ وضعیت روشن باید تأیید شود.");}catch(RuntimeException e){note("اندروید شروع دستیار را نپذیرفت.");}}
 private void requestAssistantRole(){if(!authenticated()){note("ابتدا مالک را تأیید کن.");return;}if(Build.VERSION.SDK_INT<29){note("نقش دستیار در این نسخه پشتیبانی نشده است.");return;}RoleManager r=getSystemService(RoleManager.class);if(r==null||!r.isRoleAvailable(RoleManager.ROLE_ASSISTANT)){note("نقش دستیار در گوشی موجود نیست.");return;}if(r.isRoleHeld(RoleManager.ROLE_ASSISTANT)){note("دستیار پیش‌فرض قبلاً انتخاب شده است.");return;}new AlertDialog.Builder(this).setTitle("انتخاب دستیار پیش‌فرض").setMessage("برای باز کردن اپ با فرمان از پس‌زمینه، می‌توانی دستیار امین را در گزینه رسمی اندروید جایگزین دستیار پیش‌فرض فعلی کنی؛ قابل لغو است. هیچ داده صفحه یا اسکرین‌شات به این نقش درخواست نمی‌شود.").setPositiveButton("انتخاب از اندروید",(d,w)->startActivityForResult(r.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT),ASSISTANT_ROLE)).setNegativeButton("لغو",null).show();}
 private void authenticate(int code){if(VoiceCommandService.running){note("برای تغییر تنظیمات مالک ابتدا اتصال را خاموش کن.");return;}KeyguardManager k=getSystemService(KeyguardManager.class);if(k==null||!k.isDeviceSecure()){note("ابتدا قفل امن گوشی را فعال کن.");return;}Intent i=k.createConfirmDeviceCredentialIntent("مالک دستیار امین","تأیید رسمی قفل گوشی");if(i!=null)startActivityForResult(i,code);}
 @Override protected void onActivityResult(int req,int res,Intent data){super.onActivityResult(req,res,data);if(res!=RESULT_OK){note("تأیید انجام نشد.");return;}if(req==ASSISTANT_ROLE){note("نقش دستیار توسط اندروید تأیید شد؛ عملکرد باز کردن از بیرون نیازمند آزمون است.");return;}if(req==OWNER){getPreferences(0).edit().putBoolean(PREF,true).apply();note("مالک تأیید شد.");}if(req==ENROLL_OWNER&&authenticated()){pendingEnrollment=true;if(visible){pendingEnrollment=false;ui.post(this::recordEnrollment);}}}
 private void requestAll(){if(!authenticated()){note("ابتدا مالک را تأیید کن.");return;}List<String> p=new ArrayList<>();for(String s:new String[]{Manifest.permission.RECORD_AUDIO,Manifest.permission.CAMERA,Manifest.permission.READ_CONTACTS,Manifest.permission.SEND_SMS,"android.permission.POST_NOTIFICATIONS"})if(!s.equals("android.permission.POST_NOTIFICATIONS")||Build.VERSION.SDK_INT>=33)if(checkSelfPermission(s)!=PackageManager.PERMISSION_GRANTED)p.add(s);
  if(p.isEmpty()){note("مجوزهای موردنیاز قبلاً تأیید شده‌اند.");return;}requestPermissions(p.toArray(new String[0]),PERMISSIONS);}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] grants){super.onRequestPermissionsResult(r,p,grants);int n=0;for(int x:grants)if(x==PackageManager.PERMISSION_GRANTED)n++;note(n+" مجوز صادر شد؛ قابلیت‌های مجوزنداشته غیرفعال می‌مانند.");}
 private void screenConsent(){if(!authenticated()){note("ابتدا مالک را تأیید کن.");return;}new AlertDialog.Builder(this).setTitle("اجازه کنترل محدود صفحه").setMessage("در حالت روشن و پس از شنیدن فرمان خودت، فقط صفحه برنامه‌ای که انتخاب کرده‌ای بررسی می‌شود. پیمایش، نوشتن متن در کادر گفت‌وگوی فعال، دکمه‌های ناوبری مجاز، کنترل میکروفون آشکار و خواندن شماره موبایل متنی قابل مشاهده. هیچ پیام چتی خودکار ارسال نمی‌شود. صفحه حساس، رمز، پرداخت و مجوزهای امنیتی ممنوع؛ داده‌ای خارج گوشی نمی‌رود. هر زمان می‌توانی سرویس را لغو کنی.")
  .setPositiveButton("موافقم، فعال‌سازی رسمی",(d,w)->{getPreferences(0).edit().putBoolean(ScreenControlService.OPT,true).apply();startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));})
  .setNegativeButton("لغو",null).setNeutralButton("غیرفعال کردن",(d,w)->{getPreferences(0).edit().remove(ScreenControlService.OPT).apply();ScreenControlService.updateScope();}).show();}
 private List<ResolveInfo> apps(){List<ResolveInfo> list=new ArrayList<>();PackageManager pm=getPackageManager();for(ResolveInfo r:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0))if(r.activityInfo!=null&&!r.activityInfo.packageName.equals(getPackageName())&&!Command.financial(Command.normalize(r.loadLabel(pm).toString()+" "+r.activityInfo.packageName)))list.add(r);return list;}
 private void changeApp(boolean add){if(!authenticated()){note("ابتدا مالک را تأیید کن.");return;}String name=Command.normalize(appName.getText().toString());List<ResolveInfo> m=new ArrayList<>();Set<String> found=new HashSet<>();PackageManager pm=getPackageManager();for(ResolveInfo r:apps())if(AppNames.matches(r.loadLabel(pm).toString(),r.activityInfo.packageName,name)&&found.add(r.activityInfo.packageName))m.add(r);
  if(m.isEmpty()){note("اپ نصب‌شده‌ای با این نام دقیق یافت نشد.");return;}if(m.size()==1){saveApp(m.get(0),add);return;}String[] labels=new String[m.size()];for(int i=0;i<m.size();i++)labels[i]=m.get(i).loadLabel(pm)+" ("+m.get(i).activityInfo.packageName+")";new AlertDialog.Builder(this).setTitle("نام مبهم؛ اپ دقیق را انتخاب کن").setItems(labels,(d,i)->saveApp(m.get(i),add)).show();}
 private void saveApp(ResolveInfo r,boolean add){if(!authenticated())return;Set<String> set=new HashSet<>(getPreferences(0).getStringSet(APPS,Collections.emptySet()));if(add)set.add(r.activityInfo.packageName);else set.remove(r.activityInfo.packageName);getPreferences(0).edit().putStringSet(APPS,set).commit();ScreenControlService.updateScope();appName.setText("");note(add?"برنامه مجاز شد؛ مجوزهای داخلی خود برنامه جداگانه‌اند.":"برنامه از فهرست حذف شد.");refresh();}
 private void startEnrollmentRequest(){if(!authenticated()||VoiceCommandService.running){note("مالک تأیید و اتصال خاموش باشد.");return;}if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){note("ابتدا مجوز میکروفون را صادر کن.");return;}if(engine.enrolled()){authenticate(ENROLL_OWNER);return;}recordEnrollment();}
 private void recordEnrollment(){if(enrolling||!authenticated()||!visible||VoiceCommandService.running)return;enrolling=true;int ticket=++generation;refresh();String[] prompts={"من امین هستم و با صدای خودم فرمان می‌دهم","امروز می‌خواهم باتری گوشی را بررسی کنم","دستیار امین، صدای مرا بشناس","لطفاً برنامه را آماده کن"};
  worker.execute(()->{List<float[]> samples=new ArrayList<>();float[] center=null,test=null;String outcome="ثبت صدا تأیید نشد؛ در محیط آرام دوباره کوشش کن.";
   try{for(int j=0;j<4;j++){if(!visible||destroyed||ticket!=generation)throw new IllegalStateException();final int index=j;ui.post(()->{if(ticket==generation)note("نمونه "+(index+1)+" از ۴؛ عبارت را پس از دو ثانیه بگو:\n"+prompts[index]);});Thread.sleep(2000);
      AudioRecord r=null;float[] audio=null;try{synchronized(recordLock){if(!visible||destroyed||ticket!=generation)throw new IllegalStateException();r=VoiceEngine.newRecorder();activeRecord=r;r.startRecording();}audio=VoiceEngine.recordStarted(r,()->visible&&!destroyed&&ticket==generation);float[] v=engine.embedding(audio);if(j<3)samples.add(v);else test=v;}finally{if(audio!=null)Arrays.fill(audio,0);synchronized(recordLock){activeRecord=null;if(r!=null)r.release();}}}
    center=SpeakerMath.enroll(samples);if(!SpeakerMath.accepts(center,test))throw new IllegalArgumentException();if(!visible||ticket!=generation||!authenticated())throw new IllegalStateException();engine.save(center);outcome="صدای مالک ثبت و نمونه چهارم با الگو مطابقت داشت. اکنون اتصال را روشن کن.";
   }catch(Exception|LinkageError e){}finally{for(float[] v:samples)Arrays.fill(v,0);if(center!=null)Arrays.fill(center,0);if(test!=null)Arrays.fill(test,0);}
   final String result=outcome;ui.post(()->{if(ticket==generation&&!destroyed){enrolling=false;note(result);refresh();}});});}
 private void stopRecording(){synchronized(recordLock){if(activeRecord!=null)try{activeRecord.stop();}catch(Exception ignored){}}}
 private void resetOwner(){MicGrant.clear();stopService(new Intent(this,VoiceCommandService.class));generation++;enrolling=false;stopRecording();getPreferences(0).edit().remove(PREF).remove(APPS).remove(ScreenControlService.OPT).commit();ScreenControlService.cancelAll();ScreenControlService.updateScope();worker.execute(()->engine.erase());note("دستیار غیرفعال و نمونه صوتی داخلی پاک شد.");refresh();}
}
