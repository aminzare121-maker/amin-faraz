package com.amin.v15.tunnelreview;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.text.TextWatcher;
import android.text.Editable;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.CancellationSignal;
import android.os.SystemClock;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.app.KeyguardManager;
import android.text.InputType;
import android.speech.SpeechRecognizer;
import android.speech.RecognizerIntent;
import android.speech.RecognitionListener;
import java.util.ArrayList;
import android.view.View;
import android.widget.*;

public final class MainActivity extends Activity {
 private EditText id,key,utterance; private TextView status,voiceStatus,queueStatus; private CheckBox autoQueue,longTunnel;
 private SpeechRecognizer recognizer;
 private SecretarySpeech replySpeech;
 private TextView replySpeechStatus;
 private String speakingReplyId;
 private final OwnerAuthGate ownerGate=new OwnerAuthGate();
 private final OwnerSession ownerSession=new OwnerSession();
 private TextView sessionStatus,subscriptionStatus,projectBillingStatus,actionStatus,probeStatus;
 private RoundTripProbe.Challenge probe,localProbe;
 private TextView localProbeStatus;
 private Button approveAction,declineAction;
 private boolean voiceOrigin=false,settingVoiceText=false,receiverRegistered=false;
 private static final int PICK_LOCAL_FILE=74;
 private final LocalReadGate localReadGate=new LocalReadGate();
 private boolean filePickerPending=false;
 private android.net.Uri pendingDigest;
 private volatile boolean resumed=false;
 private void cancelLocalRead(){localReadGate.cancel();filePickerPending=false;pendingDigest=null;}
 private final BroadcastReceiver screenLock=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){if(Intent.ACTION_SCREEN_OFF.equals(i.getAction())){DownloadUpdateEntryActivity.revoke();stopReplySpeech();cancelLocalRead();ownerSession.revoke();ProtectedReviewActivity.revokeAll();cancelOwnerAuth();destroyRecognizer();JarvisQueue.clear(getFilesDir());updateSessionStatus();}}};
 private CancellationSignal authSignal;
 private boolean foreground=false;
 private Runnable authTimeout;
 private final Handler h=new Handler(Looper.getMainLooper());
 private TextView simpleStatus,updateReceiptStatus;
 private Thread updateReceiptWorker;
 private void refreshUpdateReceipt(){
  if(updateReceiptStatus==null||updateReceiptWorker!=null)return;
  updateReceiptWorker=new Thread(()->{
   String result;
   try{result=UpdateReceiptStore.current(this);}catch(Exception e){result="رسید به‌روزرسانی قابل تأیید نیست.";}
   final String text=result;
   h.post(()->{updateReceiptWorker=null;if(!isDestroyed()&&updateReceiptStatus!=null){updateReceiptStatus.setText(text);updateReceiptStatus.setVisibility(text.isEmpty()?View.GONE:View.VISIBLE);}});
  },"jarvis-update-receipt");updateReceiptWorker.start();
 }
 private boolean simpleMode;
 private boolean setupProbePending;
 private void setupEvidence(String state){
  long now=System.currentTimeMillis();
  getSharedPreferences("jarvis_setup_entry",MODE_PRIVATE).edit().putString("probe_state",state).putLong("probe_recorded_at",now).commit();
  if(state.startsWith("local_failed_")||state.equals("blocked_queue")||state.equals("invalid_battery_receipt")){
   try{
    org.json.JSONObject report=new org.json.JSONObject();
    report.put("schema",1);report.put("stage","local_connection_probe");report.put("failure",state);report.put("recorded_at_ms",now);report.put("android_api",Build.VERSION.SDK_INT);
    report.put("version",getPackageManager().getPackageInfo(getPackageName(),0).versionName);
    android.util.AtomicFile file=new android.util.AtomicFile(new java.io.File(getFilesDir(),"setup_repair_report.json"));
    java.io.FileOutputStream out=file.startWrite();
    try{out.write(report.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));file.finishWrite(out);}catch(Exception e){file.failWrite(out);throw e;}
   }catch(Exception e){getSharedPreferences("jarvis_setup_entry",MODE_PRIVATE).edit().putBoolean("repair_report_write_failed",true).commit();}
  }
 }
 private void advanceSetupProbe(){
  if(!setupProbePending&&"awaiting_authorized_peer".equals(getSharedPreferences("jarvis_setup_entry",MODE_PRIVATE).getString("probe_state","")))setupProbePending=true;
  if(!setupProbePending||!foreground||!deviceUnlocked()||!TunnelService.ordinaryDiagnosticsEnabled()||!TunnelService.hasLocalPeer())return;
  if(localProbe!=null||!getSharedPreferences("jarvis_setup_entry",MODE_PRIVATE).getString("probe_id","").isEmpty())return;
  setupProbePending=false;
  setupEvidence("attempted");
  startLocalSelfTest();
 }

 private boolean unifiedHome(){return getPackageName().equals("com.amin.v15.jarvisreview.unified")||getPackageName().equals("com.amin.v15.jarvisreview.unified.owner31")||getPackageName().endsWith(".unified.emulatortest");}
 private void simpleConnection(){
  if(!foreground||!deviceUnlocked())return;
  if(!TunnelService.active){confirmLocalBridge();return;}
  if(TunnelService.hasLocalPeer()){openApprovedBrowser(null);return;}
  String address=TunnelService.recoveryAddress();
  if(address!=null){openApprovedBrowser(address);return;}
  if(simpleStatus!=null)simpleStatus.setText("اتصال هنوز آماده نیست؛ در صورت توقف، دوباره اتصال را بزنید.");
 }
 private void openApprovedBrowser(String address){
  if(!foreground||!deviceUnlocked()||isFinishing())return;
  if(address!=null&&!address.equals(TunnelService.recoveryAddress()))return;
  Intent launch=new Intent().setClassName(getPackageName(),"com.amin.jarvis.browserreview.BrowserActivity").addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
  if(launch.resolveActivity(getPackageManager())==null){Toast.makeText(this,"مرورگر داخلی در دسترس نیست.",Toast.LENGTH_LONG).show();return;}
  if(address!=null)launch.putExtra("jarvis.internal.pair_address",address);
  startActivity(launch);
 }
 private void awaitLocalBrowser(String address,long deadline){
  if(!foreground||!deviceUnlocked()||isFinishing())return;
  if(address.equals(TunnelService.recoveryAddress())){openApprovedBrowser(address);return;}
  if(android.os.SystemClock.elapsedRealtime()<deadline){h.postDelayed(()->awaitLocalBrowser(address,deadline),300L);return;}
  if(simpleStatus!=null)simpleStatus.setText("راه‌اندازی اتصال کامل نشد. از امکانات بیشتر، وضعیت اتصال را بررسی کنید.");
 }
 private final Runnable refresh=new Runnable(){public void run(){status.setText(TunnelService.state);if(simpleStatus!=null)simpleStatus.setText(TunnelService.hasLocalPeer()?"پل گوشی متصل است؛ اتصال همین گفتگو جداگانه بررسی می‌شود.":TunnelService.active?"در حال آماده‌سازی یا بازیابی اتصال گوشی…":"اتصال گوشی برقرار نیست.");refreshQueue();refreshAction();updateSessionStatus();updateSubscriptionStatus();advanceSetupProbe();h.postDelayed(this,800);}};
 @Override public void onCreate(Bundle b){super.onCreate(b);
  ScrollView sc=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
  int p=(int)(16*getResources().getDisplayMetrics().density);l.setPadding(p,p,p,p);simpleMode=unifiedHome();
  if(simpleMode){
   LinearLayout shell=new LinearLayout(this);shell.setOrientation(1);shell.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);shell.setPadding(p,p,p,p);l.setPadding(0,0,0,0);sc.addView(shell);
   TextView heading=new TextView(this);heading.setText("JARVIS AMIN");heading.setTextSize(26);heading.setTypeface(null,android.graphics.Typeface.BOLD);heading.setTextDirection(View.TEXT_DIRECTION_LTR);shell.addView(heading);
   simpleStatus=new TextView(this);simpleStatus.setTag("jarvis-simple-status");simpleStatus.setText("آماده اتصال");shell.addView(simpleStatus);
   updateReceiptStatus=new TextView(this);updateReceiptStatus.setTextIsSelectable(true);updateReceiptStatus.setVisibility(View.GONE);shell.addView(updateReceiptStatus);
   Button connect=new Button(this);connect.setTag("jarvis-simple-connect");connect.setText("شروع گفتگو و اتصال");shell.addView(connect);connect.setOnClickListener(v->simpleConnection());
   Button project=new Button(this);project.setText("پروژه‌ها و GOAL");shell.addView(project);project.setOnClickListener(v->openPrivateCommand(PhoneGoalActivity.class,false,"مجوز هدف محلی"));
   Button secretaryHome=new Button(this);secretaryHome.setText("منشی تلفنی");shell.addView(secretaryHome);secretaryHome.setOnClickListener(v->openPrivateCommand(SecretaryActivity.class,false,"باز کردن آرشیو خصوصی منشی"));
   Button stopHome=new Button(this);stopHome.setText("قطع اتصال");shell.addView(stopHome);stopHome.setOnClickListener(v->stopTunnel());
   Button advanced=new Button(this);advanced.setTag("jarvis-advanced");advanced.setText("امکانات بیشتر");shell.addView(advanced);shell.addView(l);l.setVisibility(View.GONE);
   advanced.setOnClickListener(v->{boolean show=l.getVisibility()!=View.VISIBLE;l.setVisibility(show?View.VISIBLE:View.GONE);advanced.setText(show?"بستن امکانات بیشتر":"امکانات بیشتر");});
  }else{sc.addView(l);updateReceiptStatus=new TextView(this);updateReceiptStatus.setTextIsSelectable(true);updateReceiptStatus.setVisibility(View.GONE);l.addView(updateReceiptStatus);}
  setContentView(sc);
  TextView title=new TextView(this);title.setText("JARVIS AMIN — امکانات بیشتر");title.setTextSize(22);l.addView(title);
  TextView info=new TextView(this);info.setText("نسخه جداگانه آزمایش اتصال رسمی MCP. گفتار محلی فارسی، تشخیص نوع درخواست و صف متن MCP. فرمان‌های محلی محدود برای وضعیت گوشی، تنظیمات و هش فایل انتخابی؛ بدون کنترل خودکار صفحه یا VPN؛ نصب‌کننده هوشمند مسیرهای رسمی نصب و ورود را راهنمایی می‌کند. اتصال ۱۰ دقیقه یا تا ۲۴ ساعت در اندروید ۱۴ و پایین‌تر با انتخاب مالک؛ مجوز فرمان نوشتاری همچنان ۱۰ دقیقه، با اعلان و دکمه توقف. شناسه و کلید مخصوص تونل جدید را فقط اینجا وارد کنید؛ در چت نفرستید. کلید ذخیره نمی‌شود.");l.addView(info);
  Button guide=new Button(this);guide.setText("قابلیت‌ها و راهنمای استفاده");l.addView(guide);guide.setOnClickListener(v->startActivity(new Intent(this,CapabilityGuideActivity.class)));
  Button manage=new Button(this);manage.setText("مدیریت برنامه‌های گوشی");l.addView(manage);manage.setOnClickListener(v->openPrivateCommand(AppManagerActivity.class,false,"مدیریت محلی برنامه‌های انتخابی"));
  Button diagnosticImage=new Button(this);diagnosticImage.setText("تصویر امن عیب‌یابی — بدون ضبط صفحه گوشی");l.addView(diagnosticImage);diagnosticImage.setOnClickListener(v->openPrivateCommand(DiagnosticImageActivity.class,false,"مشاهده تصویر داخلی عیب‌یابی"));
  Button workspace=new Button(this);workspace.setText("مدیریت و ویرایش فایل‌های محلی");l.addView(workspace);workspace.setOnClickListener(v->openPrivateCommand(FileWorkspaceActivity.class,false,"عملیات فایل در پوشه انتخابی مالک"));
  Button completion=new Button(this);completion.setText("GOAL تکمیل پس از نصب — ۱۲ معیار");l.addView(completion);completion.setOnClickListener(v->openPrivateCommand(ReleasePreflightActivity.class,false,"پیش‌آزمون محلی گروهی نسخه نصب‌شده"));
  Button goal=new Button(this);goal.setText("GOAL V15 — اجرای موازی هدف");l.addView(goal);goal.setOnClickListener(v->openPrivateCommand(PhoneGoalActivity.class,false,"مجوز یک هدف تشخیصی محلی با اجرای موازی"));
  Button recipes=new Button(this);recipes.setText("آموزش و اجرای رویه چندمرحله‌ای محلی");l.addView(recipes);recipes.setOnClickListener(v->openPrivateCommand(RecipeActivity.class,false,"رویه محلی مالک"));
  Button folders=new Button(this);folders.setText("بررسی پوشه و فایل‌های گوشی");l.addView(folders);folders.setOnClickListener(v->openPrivateCommand(FolderReviewActivity.class,false,"بررسی محلی پوشه انتخابی"));
  Button share=new Button(this);share.setText("تحویل فایل یا عکس انتخابی به ChatGPT");l.addView(share);share.setOnClickListener(v->authorizeOwner("انتخاب و تحویل جداگانه فایل یا عکس",()->openPrivateReview(FileShareActivity.class,OwnerSession.TTL_MS)));
  Button updateApk=new Button(this);updateApk.setText("به‌روزرسانی جارویس با بررسی امضای APK");l.addView(updateApk);updateApk.setOnClickListener(v->openPrivateCommand(UpdateApkActivity.class,false,"بررسی APK انتخابی مالک برای همین برنامه"));
  Button setup=new Button(this);setup.setText("نصب‌کننده هوشمند — بررسی و تکمیل پیش‌نیازها");l.addView(setup);setup.setOnClickListener(v->startActivity(new Intent(this,SmartSetupActivity.class)));
  id=new EditText(this);id.setSingleLine(true);id.setHint("Tunnel ID");id.setSaveEnabled(false);id.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);l.addView(id);
  key=new EditText(this);key.setSingleLine(true);key.setHint("Runtime key (private)");key.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);key.setSaveEnabled(false);key.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);l.addView(key);
  longTunnel=new CheckBox(this);longTunnel.setText("ارتباط تا ۲۴ ساعت (پل محلی با قفل یا خروج کامل قطع می‌شود)");longTunnel.setEnabled(Build.VERSION.SDK_INT<35);if(simpleMode)longTunnel.setChecked(Build.VERSION.SDK_INT<35);l.addView(longTunnel);
  Button start=new Button(this);start.setText("شروع نشست آزمایشی");l.addView(start);start.setOnClickListener(v->confirmStart());
  Button localBridge=new Button(this);localBridge.setText("شروع پل محلی مشابه V15 — بدون کلید OpenAI");l.addView(localBridge);localBridge.setOnClickListener(v->confirmLocalBridge());
  Button recover=new Button(this);recover.setText("بازیابی اتصال داخلی — بدون تکرار فرمان قبلی");l.addView(recover);recover.setOnClickListener(v->runOrdinary("بازیابی اتصال همان نشست محلی",false,this::recoverLocalBrowser));
  Button stop=new Button(this);stop.setText("قطع کامل تونل");l.addView(stop);stop.setOnClickListener(v->{stopTunnel();});
  status=new TextView(this);status.setTextIsSelectable(true);l.addView(status);
  Button testConnection=new Button(this);testConnection.setText("آزمون رفت‌وبرگشت واقعی اتصال");l.addView(testConnection);
  testConnection.setOnClickListener(v->runOrdinary("آزمون اتصال با کد تصادفی؛ بدون ارسال اطلاعات خصوصی",false,this::startProbe));
  probeStatus=new TextView(this);probeStatus.setText("آزمون رفت‌وبرگشت هنوز انجام نشده است.");l.addView(probeStatus);
  Button internalTest=new Button(this);internalTest.setText("آزمون داخلی واقعی گوشی و پل مرورگر (بدون اینترنت)");l.addView(internalTest);
  internalTest.setOnClickListener(v->runOrdinary("آزمون داخلی با کد تصادفی و خواندن باتری؛ بدون ارسال به اینترنت",false,this::startLocalSelfTest));
  localProbeStatus=new TextView(this);localProbeStatus.setText("آزمون داخلی هنوز اجرا نشده است.");l.addView(localProbeStatus);
  Button repairReport=new Button(this);repairReport.setText("ارسال گزارش خطای راه‌اندازی برای بررسی");l.addView(repairReport);
  repairReport.setOnClickListener(v->{
   if(!foreground||!deviceUnlocked())return;
   org.json.JSONObject report=JarvisQueue.read(new java.io.File(getFilesDir(),"setup_repair_report.json"));
   if(report==null){Toast.makeText(this,"گزارش خطای ثبت‌شده وجود ندارد.",Toast.LENGTH_LONG).show();return;}
   String failure=report.optString("failure");
   if(!failure.matches("blocked_queue|invalid_battery_receipt|local_failed_[A-Z_]{1,40}"))return;
   String body="گزارش خطای جارویس: "+failure+"؛ نسخه "+report.optString("version").replaceAll("[^0-9.a-zA-Z_-]","")+"؛ API "+report.optInt("android_api");
   new android.app.AlertDialog.Builder(this).setTitle("اشتراک گزارش غیرمحرمانه").setMessage(body).setNegativeButton("لغو",null).setPositiveButton("اشتراک",(d,w)->{
    if(!foreground||!deviceUnlocked())return;
    Intent repairShare=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,body);
    startActivity(Intent.createChooser(repairShare,"انتخاب مسیر بررسی خطا"));
   }).show();
  });
  Button testSecretary=new Button(this);testSecretary.setText("آزمون اتصال منشی به ChatGPT — متن فرضی");l.addView(testSecretary);
  testSecretary.setOnClickListener(v->runOrdinary("آزمون منشی با متن فرضی؛ بدون تماس و داده شخصی",false,this::startSecretaryProbe));
  sessionStatus=new TextView(this);l.addView(sessionStatus);
  Button grant=new Button(this);grant.setText("فعال‌سازی نشست مالک (۱۰ دقیقه)");l.addView(grant);
  grant.setOnClickListener(v->authorizeOwner("فعال‌سازی نشست نوشتاری مالک؛ حداکثر ۱۰ دقیقه",this::grantOwnerSession));
  Button revoke=new Button(this);revoke.setText("پایان مجوز مالک و لغو درخواست");l.addView(revoke);
  revoke.setOnClickListener(v->{PhoneGoalService.cancel(this);stopReplySpeech();TunnelService.revokeOrdinaryDiagnostics();cancelLocalRead();ownerSession.revoke();ProtectedReviewActivity.revokeAll();cancelOwnerAuth();JarvisQueue.clear(getFilesDir());updateSessionStatus();refreshQueue();});
  updateSessionStatus();
  TextView voiceInfo=new TextView(this);voiceInfo.setText("پس از یک تأیید زیست‌سنجی، دستورهای نوشتاری عادی در نشست حداکثر ۱۰ دقیقه‌ای بدون تأیید تکراری ثبت می‌شوند. تا تکمیل تشخیص صدای مالک، هر فرمان گفتاری به تأیید هویت نیاز دارد. فایل و عکس فقط از بخش انتخاب و تحویل جداگانه به برنامه رسمی ChatGPT آماده می‌شوند؛ ارسال خودکار وجود ندارد. میکروفون فقط با زدن دکمه یا انتخاب صریح یک نوبت گفتار بعد از پخش و در همین صفحه روشن می‌شود. بگویید «جارویس، بیا صحبت کنیم» یا «جارویس، پروژه رادار را بررسی کن». تشخیص گفتار فقط روی دستگاه، اگر فارسی پشتیبانی شود. صف MCP پیام جدید چت را به خودی خود شروع نمی‌کند.");l.addView(voiceInfo);
  Button enrollment=new Button(this);enrollment.setText("ثبت امن صدای مالک (۵ نمونه)");l.addView(enrollment);
  enrollment.setOnClickListener(v->prepareEnrollment());
  Button listen=new Button(this);listen.setText("گوش کن، جارویس (محلی)");l.addView(listen);listen.setOnClickListener(v->listen());
  utterance=new EditText(this);utterance.setHint("گفتار تشخیص داده‌شده یا متن با نام جارویس");utterance.setSaveEnabled(false);l.addView(utterance);
  utterance.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){} public void onTextChanged(CharSequence s,int start,int before,int count){if(!settingVoiceText&&s.length()==0)voiceOrigin=false;} public void afterTextChanged(Editable e){}});
  voiceStatus=new TextView(this);l.addView(voiceStatus);
  autoQueue=new CheckBox(this);autoQueue.setText("پردازش مستقیم فرمان صوتی (با احراز هویت)");autoQueue.setChecked(true);l.addView(autoQueue);
  TextView localHelp=new TextView(this);localHelp.setText("فرمان‌های مستقل از اینترنت: جارویس، وضعیت گوشی / شارژ باتری / فضای خالی گوشی / عیب یابی گوشی / تنظیمات وای فای را باز کن / تنظیمات جارویس را باز کن / اتصال اینترنت را بررسی کن / هش فایل را بررسی کن. نتیجه فقط روی گوشی نمایش داده می‌شود.");l.addView(localHelp);
  Button route=new Button(this);route.setText("اجرای دستور جارویس");l.addView(route);route.setOnClickListener(v->route(false));
  Button submit=new Button(this);submit.setText("ارسال دستور متنی");l.addView(submit);submit.setOnClickListener(v->confirmTask());
  Button talk=new Button(this);talk.setText("باز کردن برنامه رسمی ChatGPT برای گفتگو");l.addView(talk);talk.setOnClickListener(v->runOrdinary("باز کردن ChatGPT",false,this::openChatGPT));
  Intent builtInBrowser=new Intent().setClassName(this,"com.amin.jarvis.browserreview.BrowserActivity").addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
  if(builtInBrowser.resolveActivity(getPackageManager())!=null){Button integrated=new Button(this);integrated.setText("گفتگو در JARVIS AMIN");l.addView(integrated);integrated.setOnClickListener(v->runOrdinary("باز کردن مرورگر داخلی جارویس",false,()->startActivity(builtInBrowser)));}
  Button optionalApi=new Button(this);optionalApi.setText("دستیار متنی مستقل API — مسیر اختیاری");l.addView(optionalApi);
  optionalApi.setOnClickListener(v->authorizeOwner("ورود به مسیر اختیاری و جداگانه API",()->openPrivateReview(ApiAssistantActivity.class,OwnerSession.TTL_MS)));
  Button secretary=new Button(this);secretary.setText("منشی تلفنی — آرشیو محلی");l.addView(secretary);
  secretary.setOnClickListener(v->openPrivateCommand(SecretaryActivity.class,false,"باز کردن آرشیو خصوصی منشی"));
  Button messenger=new Button(this);messenger.setText("بله و روبیکا — اتصال مستقیم ربات‌ها");l.addView(messenger);
  messenger.setOnClickListener(v->authorizeOwner("مدیریت خصوصی ارتباط با پیام‌رسان‌ها",()->MessengerActivity.open(this)));
  Button ledger=new Button(this);ledger.setText("دفتر مشتریان و سفارش‌ها — مستقل از اتصال پیام‌رسان");l.addView(ledger);
  ledger.setOnClickListener(v->authorizeOwner("باز کردن دفتر خصوصی مشتریان",()->MerchantActivity.open(this)));
  subscriptionStatus=new TextView(this);l.addView(subscriptionStatus);
  Button importSubscription=new Button(this);importSubscription.setText("فعال‌سازی یا تمدید اشتراک با مجوز امضاشده");l.addView(importSubscription);
  importSubscription.setOnClickListener(v->runOrdinary("ثبت مجوز اشتراک",false,this::showSubscriptionImport));
  projectBillingStatus=new TextView(this);l.addView(projectBillingStatus);
  Button projectAccess=new Button(this);projectAccess.setText("فعال‌سازی یا تمدید اعتبار روزانه پروژه");l.addView(projectAccess);projectAccess.setOnClickListener(v->runOrdinary("ثبت مجوز امضاشده پروژه",false,this::showProjectAccessImport));
  Button notificationPermission=new Button(this);notificationPermission.setText("اجازه اعلان پایان اشتراک");l.addView(notificationPermission);
  notificationPermission.setOnClickListener(v->{if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},15);else{SubscriptionNotice.check(this);updateSubscriptionStatus();}});
  queueStatus=new TextView(this);queueStatus.setTextIsSelectable(true);l.addView(queueStatus);
  replySpeechStatus=new TextView(this);replySpeechStatus.setText("پخش پاسخ صوتی محلی؛ فقط پاسخ انتخابی مالک.");l.addView(replySpeechStatus);
  Button prepareSpeech=new Button(this);prepareSpeech.setText("آماده‌سازی صدای فارسی پاسخ دستیار");l.addView(prepareSpeech);prepareSpeech.setOnClickListener(v->{if(resumed&&deviceUnlocked()&&replySpeech==null){replySpeech=new SecretarySpeech(this,t->{if(resumed&&replySpeechStatus!=null)replySpeechStatus.setText(t);});}});
  Button speakReply=new Button(this);speakReply.setText("خواندن صوتی پاسخ همین درخواست");l.addView(speakReply);speakReply.setOnClickListener(v->confirmSpeakReply(false));
  Button followup=new Button(this);followup.setText("خواندن پاسخ و شنیدن نوبت بعدی (محلی)");l.addView(followup);followup.setOnClickListener(v->confirmSpeakReply(true));
  Button stopReply=new Button(this);stopReply.setText("توقف پخش و گفتار محلی");l.addView(stopReply);stopReply.setOnClickListener(v->{stopReplySpeech();destroyRecognizer();});
  actionStatus=new TextView(this);l.addView(actionStatus);
  approveAction=new Button(this);approveAction.setText("تأیید اجرای فرمان مشخص و ارسال همین نتیجه");l.addView(approveAction);approveAction.setOnClickListener(v->reviewDeviceAction(true));
  declineAction=new Button(this);declineAction.setText("رد درخواست اجرای گوشی");l.addView(declineAction);declineAction.setOnClickListener(v->reviewDeviceAction(false));
  if(simpleMode){LinearLayout shell=(LinearLayout)l.getParent();for(View action:new View[]{actionStatus,approveAction,declineAction}){l.removeView(action);shell.addView(action,shell.indexOfChild(l));}}
  refreshAction();
  Button clear=new Button(this);clear.setText("لغو درخواست متنی و پاک کردن پاسخ");l.addView(clear);clear.setOnClickListener(v->{stopReplySpeech();cancelOwnerAuth();JarvisQueue.clear(getFilesDir());refreshQueue();});
  IntentFilter filter=new IntentFilter(Intent.ACTION_SCREEN_OFF);if(Build.VERSION.SDK_INT>=33)registerReceiver(screenLock,filter,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(screenLock,filter);receiverRegistered=true;
 }
 private void updateSubscriptionStatus(){
  if(subscriptionStatus==null)return;
  if(projectBillingStatus!=null)projectBillingStatus.setText("خدمات پروژه: ۵ دلار / ۲۴ ساعت | "+ProjectBilling.status(this));
  SubscriptionWindow w=SubscriptionNotice.current(this);
  long now=System.currentTimeMillis();
  if(w==null){subscriptionStatus.setText("اشتراک پایه: ۴ دلار / ۳۰ روز؛ خدمات مستمر پروژه: ۵ دلار / ۲۴ ساعت. پرداخت تومانی با نرخ فروش آبان‌تتر یا USDT روی BSC (BEP20). پرداخت واقعی هنوز فعال نیست.");return;}
  if(w.expired(now)){subscriptionStatus.setText("اعتبار اشتراک پایان یافته است — برای تمدید اقدام کنید.");return;}
  if(!w.active(now)){subscriptionStatus.setText("اعتبار اشتراک هنوز آغاز نشده است.");return;}
  subscriptionStatus.setText("روزهای باقی‌مانده اشتراک: "+w.daysLeft(now)+"\nتاریخ پایان: "+java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(w.expires)));
 }
 private void showProjectAccessImport(){
  EditText token=new EditText(this);token.setHint("مجوز روزانه امضاشده");token.setSaveEnabled(false);
  LinearLayout fields=new LinearLayout(this);fields.setOrientation(1);TextView info=new TextView(this);
  try{info.setText("شناسه همین نصب برای صدور اعتبار پروژه:\n"+SubscriptionNotice.installation(this));}catch(Exception e){info.setText("شناسه نصب در دسترس نیست.");}
  info.setTextIsSelectable(true);fields.addView(info);fields.addView(token);
  new AlertDialog.Builder(this).setTitle("ثبت اعتبار روزانه پروژه").setView(fields).setNegativeButton("لغو",null).setPositiveButton("ثبت",(d,w)->{
   if(!foreground||!deviceUnlocked())return;
   boolean accepted=ProjectBilling.importSigned(this,token.getText().toString());
   voiceStatus.setText(accepted?"اعتبار پروژه ثبت شد. ادامه کار فقط با مجوز اصلی معتبر.":"مجوز رد شد؛ هیچ پرداختی تأیید نشده است.");
   updateSubscriptionStatus();if(accepted)PhoneGoalService.creditRenewed(this);
  }).show();
 }
 private void showSubscriptionImport(){
  EditText token=new EditText(this);token.setHint("مجوز امضاشده از صادرکننده");token.setSaveEnabled(false);
  LinearLayout fields=new LinearLayout(this);fields.setOrientation(1);
  TextView info=new TextView(this);try{info.setText("شناسه تصادفی همین نصب (برای صدور مجوز نسخه جدید):\n"+SubscriptionNotice.installation(this));}catch(Exception e){info.setText("شناسه نصب قابل بازیابی نیست؛ مجوز جدید تأیید نمی‌شود.");}info.setTextIsSelectable(true);fields.addView(info);fields.addView(token);
  new AlertDialog.Builder(this).setTitle("ثبت مجوز اشتراک").setView(fields).setPositiveButton("ثبت",(d,w)->{
   boolean accepted=SubscriptionNotice.importSigned(this,token.getText().toString());
   voiceStatus.setText(accepted?"مجوز معتبر ثبت شد.":"مجوز رد شد یا کلید رسمی صادرکننده هنوز تنظیم نشده است.");
   updateSubscriptionStatus();
  }).setNegativeButton("لغو",null).show();
 }
 @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
  super.onRequestPermissionsResult(code,permissions,results);
  if(code==15){SubscriptionNotice.check(this);updateSubscriptionStatus();}
  if(code==1&&simpleMode&&results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)h.postDelayed(()->{if(foreground&&deviceUnlocked()&&!TunnelService.active)confirmLocalBridge();},300L);
  if(code==71&&voiceStatus!=null)voiceStatus.setText(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED?"مجوز میکروفون داده شد؛ دوباره ثبت امن صدای مالک را بزنید و اثر انگشت را تأیید کنید.":"مجوز میکروفون رد شد؛ ثبت صدا انجام نمی‌شود.");
 }
 private void prepareEnrollment(){
  cancelOwnerAuth();destroyRecognizer();
  if(!foreground||!deviceUnlocked())return;
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
   requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},71);return;
  }
  authorizeOwner("ثبت یا حذف نمونه صدای مالک",()->VoiceEnrollmentActivity.open(this));
 }
 private void recoverLocalBrowser(){
  if(!foreground||!deviceUnlocked())return;
  String address=TunnelService.recoveryAddress();
  if(address==null){voiceStatus.setText("نشست محلی مجاز آماده نیست؛ شروع مجدد پل از صفحه اصلی لازم است.");return;}
  if(TunnelService.hasLocalPeer()){voiceStatus.setText("مرورگر به پل متصل است؛ اگر پاسخ نمی‌رسد، آزمون داخلی یا آزمون گفتگوی واقعی را اجرا کنید.");return;}
  new AlertDialog.Builder(this).setTitle("بازیابی همان اتصال محلی؟").setMessage("فرمان‌های قبلی اجرا یا تکرار نمی‌شوند؛ فقط مرورگر داخلی دوباره به همان نشست مجاز متصل می‌شود.").setNegativeButton("لغو",null).setPositiveButton("باز کردن مرورگر",(dialog,which)->{
   if(!foreground||!deviceUnlocked()||!address.equals(TunnelService.recoveryAddress())||TunnelService.hasLocalPeer())return;
   Intent launch=new Intent().setClassName(this,"com.amin.jarvis.browserreview.BrowserActivity").addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
   if(launch.resolveActivity(getPackageManager())==null){voiceStatus.setText("مرورگر داخلی موجود نیست.");return;}
   JarvisQueue.clear(getFilesDir());startActivity(launch.putExtra("jarvis.internal.pair_address",address));
  }).show();
 }
 private void confirmLocalBridge(){
  if(!foreground||!deviceUnlocked()||TunnelService.active)return;
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},1);return;}
  final int localMinutes=TunnelLifetime.minutes(Build.VERSION.SDK_INT,longTunnel.isChecked());
  new AlertDialog.Builder(this).setTitle("مجوز یکپارچه پل محلی جارویس").setMessage("فقط مرورگر سازگار و افزونه مورد اعتماد مالک روی همین گوشی؛ بدون شبکه عمومی، بدون کلید OpenAI. مدت ارتباط "+localMinutes+" دقیقه است و با خاموش شدن صفحه یا توقف دستی قطع می‌شود. با همین تأیید، برای وظیفه ثبت‌شده، وضعیت گوشی، باتری، فضای آزاد و وضعیت عمومی اتصال بدون تأیید تکراری خوانده و به همان نشست تحویل داده می‌شود. هیچ مجوز تازه‌ای برای فایل، حساب، دوربین، میکروفون یا کنترل گوشی اعطا نمی‌شود.").setNegativeButton("لغو",null).setPositiveButton(simpleMode?"اتصال":"تأیید و ایجاد کد اتصال",(d,w)->authorizeOwner("فعال کردن پل محلی گوشی",()->{
   if(!foreground||!deviceUnlocked()||TunnelService.active)return;
   byte[] random=new byte[32];new java.security.SecureRandom().nextBytes(random);
   StringBuilder buf=new StringBuilder();for(byte x:random)buf.append(String.format(java.util.Locale.ROOT,"%02x",x&255));java.util.Arrays.fill(random,(byte)0);
   String token=buf.toString();
   Intent i=new Intent(this,TunnelService.class).putExtra("id","").putExtra("key",token).putExtra("mode","local_ws").putExtra("minutes",localMinutes).putExtra("ordinary_diagnostics",true);
   try{
    startForegroundService(i);grantOwnerSession();
    final String address="ws://127.0.0.1:18765/?token="+token;
    if(simpleMode){awaitLocalBrowser(address,android.os.SystemClock.elapsedRealtime()+20000L);return;}
    AlertDialog dialog=new AlertDialog.Builder(this)
      .setTitle("نشانی خصوصی اتصال افزونه")
      .setMessage("روی کپی نشانی بزنید و فقط در مرورگر مورد اعتماد جارویس روی همین گوشی جای‌گذاری کنید. نشانی را در چت نفرستید. کد با پایان نشست نامعتبر می‌شود.\n"+address)
      .setNegativeButton("بستن",null)
      .setNeutralButton("باز کردن مرورگر داخلی",(browserDialog,browserWhich)->{
       if(!foreground||!deviceUnlocked()||!TunnelService.active)return;
       Intent launch=new Intent().setClassName(this,"com.amin.jarvis.browserreview.BrowserActivity").addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
       if(launch.resolveActivity(getPackageManager())==null){Toast.makeText(this,"مرورگر داخلی در این بسته موجود نیست؛ از مسیر کپی نشانی استفاده کنید.",Toast.LENGTH_LONG).show();return;}
       // The token is passed only to the non-exported activity in this APK, never via an external intent or clipboard.
       startActivity(launch.putExtra("jarvis.internal.pair_address",address));
      })
      .setPositiveButton("کپی نشانی",null).create();
    dialog.setOnShowListener(unused->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
     if(!foreground||!deviceUnlocked()||!TunnelService.active){Toast.makeText(this,"نشست فعال نیست؛ دوباره پل را شروع کنید.",Toast.LENGTH_SHORT).show();return;}
     try{
      android.content.ClipboardManager clipboard=(android.content.ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
      if(clipboard==null)throw new IllegalStateException("clipboard unavailable");
      android.content.ClipData clip=android.content.ClipData.newPlainText("Jarvis local session",address);
      if(Build.VERSION.SDK_INT>=24){
       android.os.PersistableBundle extras=new android.os.PersistableBundle();
       extras.putBoolean("android.content.extra.IS_SENSITIVE",true);
       clip.getDescription().setExtras(extras);
      }
      clipboard.setPrimaryClip(clip);
      Toast.makeText(this,"نشانی کپی شد؛ در مرورگر جارویس جای‌گذاری کنید.",Toast.LENGTH_LONG).show();
      dialog.dismiss();
     }catch(RuntimeException ex){Toast.makeText(this,"کپی نشانی ناموفق بود؛ دوباره امتحان کنید.",Toast.LENGTH_SHORT).show();}
    }));
    if(dialog.getWindow()!=null)dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
    dialog.show();
   }catch(Exception e){ownerSession.revoke();updateSessionStatus();stopService(new Intent(this,TunnelService.class));voiceStatus.setText("شروع پل محلی ناموفق بود.");}
  })).show();
 }
 private void confirmStart(){
  if(TunnelService.active){voiceStatus.setText("تونل فعال است؛ ابتدا آن را قطع کنید.");return;}
  final int minutes=TunnelLifetime.minutes(Build.VERSION.SDK_INT,longTunnel.isChecked());
  if(!id.getText().toString().trim().matches("tunnel_(?:[a-z0-9]{4}_|_)?[a-z0-9]{32}")||key.length()<10||key.length()>512){status.setText("شناسه یا کلید نامعتبر");return;}
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},1);return;}
  final String approvedId=id.getText().toString().trim(), approvedKey=key.getText().toString();
  new AlertDialog.Builder(this).setTitle("اجازه شروع تونل آزمایشی؟").setMessage("ابزار echo و خواندن/پاسخ به متن تأییدشده روی تونل جدید؛ اتصال حداکثر "+minutes+" دقیقه فعال و قابل توقف است. فقط اگر حالت ۲۴ ساعته را انتخاب کرده باشی، بستن صفحه لزوماً تونل را قطع نمی‌کند؛ توقف از اعلان ممکن است و فرمان‌های قبلی لغو می‌شوند. مجوز اجرای فرمان طولانی نمی‌شود. کلید به سرویس رسمی OpenAI ارسال می‌شود. تأیید اثر انگشت لازم است.").setPositiveButton("شروع",(d,w)->authorizeOwner("شروع تونل جدید",()->{
   if(!approvedId.equals(id.getText().toString().trim())||!approvedKey.equals(key.getText().toString())){voiceStatus.setText("تنظیمات تغییر کرده است؛ دوباره تأیید کنید.");return;}
   Intent i=new Intent(this,TunnelService.class).putExtra("id",approvedId).putExtra("key",approvedKey).putExtra("minutes",minutes);
   key.setText("");try{startForegroundService(i);grantOwnerSession();}catch(Exception e){ownerSession.revoke();updateSessionStatus();voiceStatus.setText("شروع سرویس ناموفق");}
  })).setNegativeButton("لغو",null).show();
 }
 private void stopTunnel(){PhoneGoalService.cancel(this);stopReplySpeech();TunnelService.revokeOrdinaryDiagnostics();cancelLocalRead();ownerSession.revoke();ProtectedReviewActivity.revokeAll();cancelOwnerAuth();updateSessionStatus();key.setText("");destroyRecognizer();JarvisQueue.clear(getFilesDir());stopService(new Intent(this,TunnelService.class));}
 private void refreshAction(){
  if(actionStatus==null||approveAction==null||declineAction==null)return;
  DeviceActionBridge.Proposal p=TunnelService.isReady()&&deviceUnlocked()?DeviceActionBridge.current(getFilesDir()):null;
  actionStatus.setText(p==null?"درخواست اجرایی مجاز از ChatGPT در انتظار نیست.":"درخواست ChatGPT برای همان وظیفه تأییدشده: "+DeviceActionBridge.label(p.action())+(DeviceActionBridge.readOnly(p.action())&&TunnelService.ordinaryDiagnosticsEnabled()?"\nاین فرمان فقط‌خواندنی در مجوز نشست محلی قرار دارد؛ تأیید مجدد لازم نیست.":"\nاین فرمان فقط با تأیید همین درخواست در دستیار اجرا می‌شود."));
  approveAction.setEnabled(p!=null);declineAction.setEnabled(p!=null);if(simpleMode){int v=p!=null?View.VISIBLE:View.GONE;actionStatus.setVisibility(v);approveAction.setVisibility(v);declineAction.setVisibility(v);}
 }
 private void reviewDeviceAction(boolean approve){
  if(!foreground||!deviceUnlocked()||!TunnelService.isReady())return;
  final DeviceActionBridge.Proposal p=DeviceActionBridge.current(getFilesDir());
  if(p==null){refreshAction();return;}
  if(!approve){finishDeviceAction(p,false);return;}
  if(!DeviceActionBridge.readOnly(p.action())){
   new AlertDialog.Builder(this).setTitle("اجرای همین فرمان روی گوشی؟").setMessage(DeviceActionBridge.label(p.action())+"؛ هیچ تنظیمی خودکار تغییر نمی‌کند.").setNegativeButton("لغو",null).setPositiveButton("اجرای فرمان",(dialog,which)->runOrdinary("اجرای فرمان مشخص گوشی",false,()->finishDeviceAction(p,true))).show();return;
  }
  runOrdinary("اجرای همین فرمان فقط‌خواندنی و ارسال نتیجه",false,()->finishDeviceAction(p,true));
 }
 private void finishDeviceAction(DeviceActionBridge.Proposal p,boolean approve){
  if(!foreground||!deviceUnlocked()||!TunnelService.isReady()||!p.equals(DeviceActionBridge.current(getFilesDir())))return;
  String state="declined",result="";
  if(approve){
   try{
    switch(p.action()){
     case "status":result=PhoneActions.status(this);break;
     case "battery":result=PhoneActions.battery(this);break;
     case "storage":result=PhoneActions.storage(this);break;
     case "connection":result=PhoneActions.connection(this);break;
     case "open_wifi_settings":result=PhoneActions.openSettings(this,LocalCommand.Action.WIFI_SETTINGS);break;
     case "open_jarvis_settings":result=PhoneActions.openSettings(this,LocalCommand.Action.APP_SETTINGS);break;
     case "open_chatgpt":result=PhoneActions.openOfficialApp(this,SetupPlan.Dependency.CHATGPT,false);break;
     case "open_github":result=PhoneActions.openOfficialApp(this,SetupPlan.Dependency.GITHUB,false);break;
     case "store_chatgpt":result=PhoneActions.openOfficialApp(this,SetupPlan.Dependency.CHATGPT,true);break;
     case "store_github":result=PhoneActions.openOfficialApp(this,SetupPlan.Dependency.GITHUB,true);break;
     case "diagnose":{var report=PhoneActions.diagnose(this,()->foreground&&deviceUnlocked()&&TunnelService.isReady()&&p.equals(DeviceActionBridge.current(getFilesDir())));result=report.text();if(!report.complete())state="failed";break;}
     default:return;
    }
    if(!"failed".equals(state))state="completed";
   }catch(Exception e){state="failed";result="عملیات محلی ناموفق بود.";}
  }
  try{
   if(DeviceActionBridge.complete(getFilesDir(),p,state,result))voiceStatus.setText(approve?"نتیجه محلی ثبت شد؛ ChatGPT باید آن را از MCP دریافت کند.\n"+result:"درخواست رد شد.");
   else voiceStatus.setText("درخواست منقضی یا لغو شد؛ نتیجه ارسال نشد.");
  }catch(Exception e){voiceStatus.setText("ثبت نتیجه تأیید نشد.");}
  refreshAction();
 }
 private void startSecretaryProbe(){
  if(!foreground||!deviceUnlocked()||!TunnelService.ordinaryDiagnosticsEnabled()){voiceStatus.setText("ابتدا نشست پل محلی V15 را فعال کن.");return;}
  try{
   JarvisQueue.publishSecretaryReview(getFilesDir());
   voiceStatus.setText("متن فرضی منشی در صف ۶۰ ثانیه‌ای ثبت شد؛ نشست مستقل آزمون منشی را در مرورگر جارویس باز کن. هنوز تماس واقعی یا پاسخ ChatGPT تأیید نشده است.");
   refreshQueue();
  }catch(Exception e){voiceStatus.setText("ثبت آزمون منشی انجام نشد؛ صف قبلی یا وضعیت تونل را بررسی کن.");}
 }
 private void startLocalSelfTest(){
  if(localProbe!=null||!getSharedPreferences("jarvis_setup_entry",MODE_PRIVATE).getString("probe_id","").isEmpty()){updateLocalSelfTest();return;}
  if(!foreground||!deviceUnlocked()||!TunnelService.ordinaryDiagnosticsEnabled()||!TunnelService.hasLocalPeer()){
   localProbeStatus.setText("آزمون متوقف: ابتدا پل محلی را شروع و مرورگر را متصل کنید. این پیام به معنی خرابی اینترنت یا حساب نیست.");return;
  }
  Intent browser=new Intent().setClassName(this,"com.amin.jarvis.browserreview.BrowserActivity").addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
  if(browser.resolveActivity(getPackageManager())==null){localProbeStatus.setText("مرورگر داخلی در این بسته موجود نیست.");return;}
  try{
   String nonce=RoundTripProbe.nonce();String id=JarvisQueue.publishLocalSelfTest(getFilesDir(),nonce);
   org.json.JSONObject q=JarvisQueue.current(getFilesDir());
   if(q==null||!id.equals(q.optString("id")))throw new IllegalStateException();
   localProbe=new RoundTripProbe.Challenge(id,nonce,q.optLong("expires_at_ms"));
   if(!getSharedPreferences("jarvis_setup_entry",MODE_PRIVATE).edit().putString("probe_id",id).putString("probe_nonce",nonce).putLong("probe_expiry",q.optLong("expires_at_ms")).commit())throw new IllegalStateException("probe persistence");
   localProbeStatus.setText("آزمون آغاز شد؛ در انتظار اجرای واقعی باتری و بازگشت شناسه.");
   startActivity(browser.putExtra("jarvis.internal.self_test_id",id));
  }catch(Exception e){setupEvidence("blocked_queue");localProbeStatus.setText("آزمون آغاز نشد؛ درخواست دیگری ممکن است در صف باشد.");}
 }
 private void clearLocalProbe(){localProbe=null;getSharedPreferences("jarvis_setup_entry",MODE_PRIVATE).edit().remove("probe_id").remove("probe_nonce").remove("probe_expiry").commit();}
 private void updateLocalSelfTest(){
  if(localProbe==null){
   android.content.SharedPreferences saved=getSharedPreferences("jarvis_setup_entry",MODE_PRIVATE);
   String id=saved.getString("probe_id",""),nonce=saved.getString("probe_nonce","");long expiry=saved.getLong("probe_expiry",0);
   if(!id.isEmpty()&&!nonce.isEmpty()&&expiry>0)localProbe=new RoundTripProbe.Challenge(id,nonce,expiry);
  }
  if(localProbeStatus==null||localProbe==null)return;
  // Read only the already committed receipt for this exact in-memory challenge.
  // Expiry still blocks every new action; this is not evidence of live ChatGPT.
  org.json.JSONObject receipt=JarvisQueue.read(new java.io.File(getFilesDir(),JarvisQueue.REPLY));
  if(receipt!=null&&RoundTripProbe.historicalLocalReceipt(localProbe,System.currentTimeMillis(),receipt.optString("id"),receipt.optString("text"),receipt.optString("receipt_kind"),receipt.optString("battery"),receipt.optLong("recorded_at_ms",-1))){
   setupEvidence("local_verified");
   localProbeStatus.setText("آزمون داخلی موفق در زمان اجرا: "+receipt.optString("battery")+"\nرسید همان آزمون؛ اتصال زنده ChatGPT هنوز تأیید نشده است.");
   clearLocalProbe();return;
  }
  org.json.JSONObject q=JarvisQueue.current(getFilesDir()),r=JarvisQueue.reply(getFilesDir(),q);
  var state=RoundTripProbe.evaluate(localProbe,TunnelService.hasLocalPeer(),System.currentTimeMillis(),q==null?null:q.optString("id"),r==null?null:r.optString("id"),r==null?null:r.optString("text"));
  if(state==RoundTripProbe.State.MATCHED){
   org.json.JSONObject a=JarvisQueue.read(new java.io.File(getFilesDir(),DeviceActionBridge.RESULT));
   boolean exact=a!=null&&localProbe.taskId().equals(a.optString("id"))&&"battery".equals(a.optString("action"))&&"completed".equals(a.optString("state"))&&a.optString("text").matches("شارژ باتری: (?:100|[1-9]?[0-9])٪");
   setupEvidence(exact?"local_verified":"invalid_battery_receipt");
   localProbeStatus.setText(exact?"آزمون داخلی موفق: مرورگر، پل MCP، خواندن باتری و برگشت کد همین درخواست. "+a.optString("text")+" | "+localProbe.taskId()+"\nاین نتیجه آزمون ChatGPT واقعی نیست.":"آزمون مردود: رسید معتبر باتری وجود ندارد.");
   clearLocalProbe();
  }else if(state==RoundTripProbe.State.WAITING)localProbeStatus.setText("آزمون داخلی: منتظر نتیجه همین درخواست.");
  else if(state!=RoundTripProbe.State.NONE){setupEvidence("local_failed_"+state.name());localProbeStatus.setText("آزمون داخلی ناموفق یا منقضی؛ نتیجه کامل تأیید نشد.");clearLocalProbe();}
 }
 private void startProbe(){
  if(!foreground||!deviceUnlocked()||!TunnelService.isReady()){voiceStatus.setText("تونل باید فعال باشد؛ آزمون انجام نشد.");return;}
  if(probe!=null&&JarvisQueue.current(getFilesDir())!=null&&JarvisQueue.reply(getFilesDir(),JarvisQueue.current(getFilesDir()))==null){voiceStatus.setText("درخواست قبلی هنوز منتظر پاسخ است.");return;}
  try{
   String nonce=RoundTripProbe.nonce();
   String task=JarvisQueue.publish(getFilesDir(),RoundTripProbe.message(nonce));
   org.json.JSONObject q=JarvisQueue.current(getFilesDir());
   if(q==null||!task.equals(q.optString("id")))throw new IllegalStateException("no current probe");
   probe=new RoundTripProbe.Challenge(task,nonce,q.optLong("expires_at_ms"));
   voiceStatus.setText("کد تصادفی در صف ثبت شد. در ChatGPT مجاز، ابزار read_request و سپس reply_request را برای همین وظیفه فراخوانی کن. هیچ اطلاعات خصوصی لازم نیست.");
   refreshQueue();
  }catch(Exception e){voiceStatus.setText("آزمون ثبت نشد؛ صف قبلی یا وضعیت تونل را بررسی کن.");}
 }
 private void updateProbe(){
  if(probeStatus==null)return;
  org.json.JSONObject q=JarvisQueue.current(getFilesDir()),r=JarvisQueue.reply(getFilesDir(),q);
  RoundTripProbe.State state=RoundTripProbe.evaluate(probe,TunnelService.isReady(),System.currentTimeMillis(),q==null?null:q.optString("id"),r==null?null:r.optString("id"),r==null?null:r.optString("text"));
  switch(state){
   case NONE:probeStatus.setText("آزمون رفت‌وبرگشت هنوز انجام نشده است.");break;
   case WAITING:probeStatus.setText("آزمون در انتظار دریافت همان کد تصادفی از ابزار پاسخ است.");break;
   case MATCHED:probeStatus.setText("کد صحیح در همان وظیفه دریافت شد. برای پذیرش واقعی، پاسخ را با گفتگوی ChatGPT و گوشی مستقل تطبیق بده.");break;
   case WRONG_REPLY:probeStatus.setText("پاسخ رسید اما کد صحیح نیست؛ آزمون مردود.");break;
   case INVALID:probeStatus.setText("آزمون منقضی یا لغو شد؛ اتصال فعلی تأیید نشده است.");break;
  }
 }
 private void stopReplySpeech(){speakingReplyId=null;if(replySpeech!=null)replySpeech.stop();}
 private void closeReplySpeech(){stopReplySpeech();if(replySpeech!=null){replySpeech.close();replySpeech=null;}}
 private void confirmSpeakReply(boolean followup){
  if(!resumed||!deviceUnlocked()||!TunnelService.isReady()||replySpeech==null)return;
  org.json.JSONObject q=JarvisQueue.current(getFilesDir()),r=JarvisQueue.reply(getFilesDir(),q);
  if(q==null||r==null||!AssistantReplySpeech.valid(q.optString("id"),q.optString("kind"),r.optString("id"),r.optString("text"))){replySpeechStatus.setText("پاسخ معتبر و جاری برای پخش وجود ندارد.");return;}
  final String id=q.optString("id"),kind=q.optString("kind"),exact=r.optString("text");
  new AlertDialog.Builder(this).setTitle(followup?"پخش پاسخ و یک نوبت گفتار محلی بعد از آن؟":"پاسخ همین گفتگو از بلندگوی گوشی خوانده شود؟").setMessage("پاسخ به موتور گفتار فارسی آفلاین گوشی داده می‌شود. مطمئن شوید افراد اطراف اجازه شنیدن آن را دارند. هیچ فرمانی از محتوای پاسخ اجرا نمی‌شود."+(followup?" پس از گزارش پایان واقعی پخش، فقط در همین صفحه و با مجوز میکروفون، یک نوبت گفتار محلی به متن تبدیل می‌شود. ارسال یا اجرای آن خودکار نیست.":"")).setNegativeButton("لغو",null).setPositiveButton("پخش همین پاسخ",(d,w)->{
   if(!resumed||!deviceUnlocked()||replySpeech==null||!TunnelService.isReady())return;
   var current=JarvisQueue.current(getFilesDir());var reply=JarvisQueue.reply(getFilesDir(),current);
   if(current==null||reply==null||!id.equals(current.optString("id"))||!exact.equals(reply.optString("text"))||!AssistantReplySpeech.valid(id,current.optString("kind"),reply.optString("id"),exact))return;
   destroyRecognizer();speakingReplyId=id;
   replySpeech.approvedReply(id,kind,reply.optString("id"),exact,followup?()->{
    var q2=JarvisQueue.current(getFilesDir());var r2=JarvisQueue.reply(getFilesDir(),q2);
    if(!resumed||!deviceUnlocked()||!TunnelService.isReady()||!id.equals(speakingReplyId)||q2==null||r2==null||!id.equals(q2.optString("id"))||!exact.equals(r2.optString("text")))return;
    if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){replySpeechStatus.setText("برای نوبت گفتار بعدی مجوز میکروفون لازم است؛ ضبط آغاز نشد.");return;}
    listen(true);
   }:null);
  }).show();
 }
 private void refreshQueue(){
  if(speakingReplyId!=null){
   var current=JarvisQueue.current(getFilesDir());
   if(!resumed||!deviceUnlocked()||!TunnelService.isReady()||current==null||!speakingReplyId.equals(current.optString("id")))stopReplySpeech();
  }
  updateProbe();updateLocalSelfTest();
  if(!TunnelService.isReady()){queueStatus.setText("تونل آماده نیست؛ هیچ درخواست متنی در دسترس نیست.");return;}
  org.json.JSONObject q=JarvisQueue.current(getFilesDir());
  if(q==null){queueStatus.setText("صف خالی یا منقضی؛ تونل آماده گزارش شده است.");return;}
  org.json.JSONObject r=JarvisQueue.reply(getFilesDir(),q);
  queueStatus.setText("شناسه: "+q.optString("id")+"\nدرخواست: "+q.optString("text")+(r==null?"\nمنتظر فراخوانی read_request از ChatGPT؛ هنوز ارسال به گفتگو تأیید نشده.":"\nپاسخ دریافت‌شده:\n"+r.optString("text")));
 }
 private void publish(String text){
  if(!TunnelService.isReady()){voiceStatus.setText("ابتدا تونل واقعی باید آماده شود؛ درخواست ارسال نشد.");return;}
  try{JarvisQueue.publish(getFilesDir(),text);voiceStatus.setText("در صف خصوصی ثبت شد؛ این به معنی ارسال یا اجرای کار نیست.");refreshQueue();}
  catch(Exception e){voiceStatus.setText("درخواست ثبت نشد؛ شاید درخواست قبلی هنوز در انتظار باشد.");}
 }
 private void confirmTask(){
  JarvisIntent.Decision d=JarvisIntent.classify(utterance.getText().toString());
  if(d.kind()!=JarvisIntent.Kind.TASK){voiceStatus.setText("متن باید فرمان مشخص با نام جارویس باشد.");return;}
  // Explicit Send, unlike the local Execute button, sends these four
  // read-only requests to the owner-bound bridge so ChatGPT can use the
  // result. Other local/private operations keep their original gates.
  LocalCommand.Action local=LocalCommand.parse(d.text());
  if(local==LocalCommand.Action.STATUS||local==LocalCommand.Action.BATTERY||
     local==LocalCommand.Action.STORAGE||local==LocalCommand.Action.CONNECTION||local==LocalCommand.Action.WIFI_SETTINGS||local==LocalCommand.Action.APP_SETTINGS||local==LocalCommand.Action.DIAGNOSE||local==LocalCommand.Action.OPEN_CHATGPT||local==LocalCommand.Action.OPEN_GITHUB||local==LocalCommand.Action.STORE_CHATGPT||local==LocalCommand.Action.STORE_GITHUB){
   if(!TunnelService.isReady()||!TunnelService.hasLocalPeer()){
    voiceStatus.setText("مرورگر هنوز به پل محلی متصل نیست؛ برای اجرای مستقل از دکمه اجرای دستور جارویس استفاده کنید.");return;
   }
   final String exact=d.text();
   boolean readOnly=local==LocalCommand.Action.STATUS||local==LocalCommand.Action.BATTERY||local==LocalCommand.Action.STORAGE||local==LocalCommand.Action.CONNECTION||local==LocalCommand.Action.DIAGNOSE;
   if(readOnly&&!voiceOrigin&&foreground&&deviceUnlocked()&&TunnelService.ordinaryDiagnosticsEnabled()){publish(exact);return;}
   runOrdinary("ارسال درخواست مشخص به گفتگوی مجاز",voiceOrigin,()->publish(exact));return;
  }
  authorizeTask(d.text(),voiceOrigin);
 }
 private void openChatGPT(){
  destroyRecognizer();
  Intent i=getPackageManager().getLaunchIntentForPackage("com.openai.chatgpt");
  if(i==null){voiceStatus.setText("برنامه رسمی ChatGPT یافت نشد.");return;}
  voiceStatus.setText("برنامه باز می‌شود؛ شروع Voice به تنظیمات یا اقدام داخل ChatGPT وابسته است.");
  try{startActivity(i);}catch(Exception e){voiceStatus.setText("بازکردن برنامه ناموفق بود.");}
 }
 private void route(boolean speech){
  JarvisIntent.Decision d=JarvisIntent.classify(utterance.getText().toString());
  switch(d.kind()){
   case STOP:stopTunnel();voiceStatus.setText("درخواست قطع اجرا شد.");break;
   case TALK:runOrdinary("شروع گفتگو با ChatGPT",speech||voiceOrigin,this::openChatGPT);break;
   case TASK:if(!speech||autoQueue.isChecked())authorizeTask(d.text(),speech||voiceOrigin);else voiceStatus.setText("فرمان اجرایی تشخیص داده شد؛ دکمه ارسال را بزنید.");break;
   case BLOCKED:voiceStatus.setText("فرمان حساس یا خارج از محدوده رد شد.");break;
   case NEED_COMMAND:voiceStatus.setText("نام جارویس شنیده شد؛ فرمان کامل را بگویید.");break;
   case AMBIGUOUS:voiceStatus.setText("نوع درخواست روشن نیست؛ گفت‌وگو یا فرمان مشخص را انتخاب کن.");break;
   default:voiceStatus.setText("نام جارویس در ابتدای گفتار تشخیص داده نشد.");
  }
 }
 private void listen(){listen(false);}
 private void listen(boolean draftOnly){
  stopReplySpeech();cancelOwnerAuth();
  if(!resumed||!deviceUnlocked())return;
  if(Build.VERSION.SDK_INT<31||!SpeechRecognizer.isOnDeviceRecognitionAvailable(this)){voiceStatus.setText("تشخیص گفتار محلی در این گوشی در دسترس نیست؛ از ورودی متن استفاده کنید. ضبط ابری انجام نمی‌شود.");return;}
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},2);return;}
  destroyRecognizer();
  try{
   recognizer=SpeechRecognizer.createOnDeviceSpeechRecognizer(this);
   final SpeechRecognizer current=recognizer;
   current.setRecognitionListener(new RecognitionListener(){
    private boolean valid(){return recognizer==current&&resumed&&deviceUnlocked()&&!isFinishing()&&!isDestroyed();}
    public void onReadyForSpeech(Bundle p){if(valid())voiceStatus.setText(draftOnly?"نوبت گفتار محلی؛ متن برای بررسی شما ثبت می‌شود.":"در حال گوش دادن محلی؛ نام جارویس و درخواست را بگویید.");}
    public void onBeginningOfSpeech(){} public void onRmsChanged(float v){} public void onBufferReceived(byte[] b){}
    public void onEndOfSpeech(){} public void onPartialResults(Bundle b){} public void onEvent(int t,Bundle b){}
    public void onError(int e){if(!valid())return;voiceStatus.setText("تشخیص محلی ناموفق: "+e+"؛ مدل فارسی ممکن است در دسترس نباشد.");destroyRecognizer();}
    public void onResults(Bundle b){
     if(!valid())return;
     ArrayList<String> r=b==null?null:b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
     destroyRecognizer();
     if(r!=null&&!r.isEmpty()&&r.get(0)!=null){settingVoiceText=true;try{utterance.setText(r.get(0));voiceOrigin=true;}finally{settingVoiceText=false;}if(draftOnly)voiceStatus.setText("متن نوبت بعدی آماده است؛ برای ارسال یا اجرا جداگانه اقدام کنید.");else route(true);}
     else voiceStatus.setText("گفتار مشخص نشد.");
    }
   });
   Intent i=PersianSpeechSetup.request();
   recognizer.startListening(i);
  }catch(Exception e){destroyRecognizer();voiceStatus.setText("موتور محلی گفتار قابل اجرا نبود.");}
 }
 private void destroyRecognizer(){if(recognizer!=null){SpeechRecognizer old=recognizer;recognizer=null;try{old.destroy();}catch(RuntimeException ignored){}}}
 private void authorizeTask(String text,boolean fromVoice){
  LocalCommand.Action local=LocalCommand.parse(text);
  if(local!=LocalCommand.Action.NONE){
   // A local command can open an owner-scoped screen, but never chooses a
   // file, launches another app, answers a call or releases data by itself.
   switch(local){
    case MANAGE_APPS:openPrivateCommand(AppManagerActivity.class,fromVoice,"مدیریت محلی برنامه‌های انتخابی");return;
    case REVIEW_FOLDER:openPrivateCommand(FolderReviewActivity.class,fromVoice,"بررسی محلی پوشه انتخابی");return;
    case SECRETARY:openPrivateCommand(SecretaryActivity.class,fromVoice,"باز کردن آرشیو خصوصی منشی");return;
    case SHARE_FILE:
     authorizeOwner("انتخاب و تحویل جداگانه فایل یا عکس",()->openPrivateReview(FileShareActivity.class,OwnerSession.TTL_MS));return;
    default:runOrdinary("اجرای فرمان محلی مشخص",fromVoice,()->runLocal(local,fromVoice));return;
   }
  }
  if(!TunnelService.isReady()){voiceStatus.setText("تونل آماده نیست؛ فرمان اجرا نشد.");return;}
  final String exact=text;
  runOrdinary("ثبت همین دستور در صف جارویس",fromVoice,()->publish(exact));
 }
 private void runLocal(LocalCommand.Action action,boolean fromVoice){
  if(!foreground||!deviceUnlocked())return;
  try{
   switch(action){
    case STATUS:voiceStatus.setText(PhoneActions.status(this));break;
    case BATTERY:voiceStatus.setText(PhoneActions.battery(this));break;
    case STORAGE:voiceStatus.setText(PhoneActions.storage(this));break;
    case CONNECTION:voiceStatus.setText(PhoneActions.connection(this));break;
    case WIFI_SETTINGS:case APP_SETTINGS:voiceStatus.setText(PhoneActions.openSettings(this,action));break;
    case DIAGNOSE:voiceStatus.setText(PhoneActions.diagnose(this,()->foreground&&deviceUnlocked()).text());break;
    case OPEN_CHATGPT:case OPEN_GITHUB:case STORE_CHATGPT:case STORE_GITHUB:
     final SetupPlan.Dependency dependency=(action==LocalCommand.Action.OPEN_CHATGPT||action==LocalCommand.Action.STORE_CHATGPT)?SetupPlan.Dependency.CHATGPT:SetupPlan.Dependency.GITHUB;
     final boolean store=action==LocalCommand.Action.STORE_CHATGPT||action==LocalCommand.Action.STORE_GITHUB;
     new AlertDialog.Builder(this).setTitle(store?"باز کردن صفحه رسمی نصب/به‌روزرسانی؟":"باز کردن برنامه رسمی؟").setMessage(dependency.label+"؛ هیچ نصب یا ورود خودکار تأیید نمی‌شود.").setNegativeButton("لغو",null).setPositiveButton("باز کردن",(d,w)->{if(foreground&&deviceUnlocked())try{voiceStatus.setText(PhoneActions.openOfficialApp(this,dependency,store));}catch(RuntimeException e){voiceStatus.setText("باز کردن صفحه ناموفق بود.");}}).show();break;
    case PICK_FILE:
     if(filePickerPending){voiceStatus.setText("انتخاب فایل در انتظار است.");return;}
     long now=SystemClock.elapsedRealtime();
     if(!localReadGate.begin(now,fromVoice?OwnerSession.TTL_MS:ownerSession.remaining(now))){voiceStatus.setText("مجوز خواندن فایل منقضی شده است.");return;}
     pendingDigest=null;
     Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
     filePickerPending=true;
     try{startActivityForResult(i,PICK_LOCAL_FILE);}
     catch(Exception e){cancelLocalRead();throw e;}
     voiceStatus.setText("یک فایل را خودت انتخاب کن؛ فقط هش و حجم محلی، بدون ارسال.");break;
    default:voiceStatus.setText("فرمان محلی ناشناخته است.");
   }
  }catch(Exception e){voiceStatus.setText("عملیات محلی ناموفق بود؛ موفقیت تأیید نشد.");}
 }
 @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
  super.onActivityResult(requestCode,resultCode,data);
  if(requestCode!=PICK_LOCAL_FILE)return;
  boolean pending=filePickerPending;filePickerPending=false;
  if(!pending||!localReadGate.awaiting(SystemClock.elapsedRealtime())||resultCode!=RESULT_OK||data==null||data.getData()==null||!deviceUnlocked()){cancelLocalRead();return;}
  final android.net.Uri selected=data.getData();
  if(!"content".equals(selected.getScheme())||!android.provider.DocumentsContract.isDocumentUri(this,selected)||(data.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION)==0){cancelLocalRead();voiceStatus.setText("مجوز خواندن فایل تأیید نشد.");return;}
  pendingDigest=selected;
  if(resumed)consumeDigest();
 }
 private void consumeDigest(){
  final android.net.Uri selected=pendingDigest;pendingDigest=null;
  if(selected==null)return;
  if(!resumed||!deviceUnlocked()){cancelLocalRead();return;}
  final long ticket=localReadGate.consume(SystemClock.elapsedRealtime());
  if(ticket<0){voiceStatus.setText("مهلت بررسی فایل پایان یافت.");return;}
  voiceStatus.setText("در حال بررسی فایل انتخابی (حداکثر ۱۶ مگابایت)...");
  new Thread(()->{
   String output;
   try{
    if(!readAllowed(ticket))throw new java.io.InterruptedIOException("cancelled");
    try(java.io.InputStream in=getContentResolver().openInputStream(selected)){
     LocalFileDigest.Result result=LocalFileDigest.calculate(in,LocalFileDigest.LIMIT,()->!readAllowed(ticket));
     output="حجم خوانده شده: "+result.bytes()+" بایت\nSHA-256: "+result.sha256();
    }
   }catch(Exception e){output="خواندن فایل لغو شد، ناموفق بود یا حجم آن بیشتر از ۱۶ مگابایت است.";}
   final String exact=output;
   h.post(()->{
    try{if(readAllowed(ticket)&&!isFinishing()&&!isDestroyed())voiceStatus.setText(exact);}
    finally{localReadGate.finish(ticket);}
   });
  },"jarvis-local-file-digest").start();
 }
 private boolean readAllowed(long ticket){return resumed&&localReadGate.allows(ticket,SystemClock.elapsedRealtime())&&deviceUnlocked();}
 private boolean deviceUnlocked(){
  KeyguardManager km=getSystemService(KeyguardManager.class);
  return km!=null&&!km.isDeviceLocked()&&!km.isKeyguardLocked();
 }
 private void grantOwnerSession(){
  if(!foreground||!deviceUnlocked())return;
  ownerSession.grant(SystemClock.elapsedRealtime());updateSessionStatus();
  voiceStatus.setText("نشست نوشتاری فعال است؛ دستور عادی دیگر تأیید تکراری نمی‌خواهد.");
 }
 private void updateSessionStatus(){
  if(sessionStatus==null)return;
  if(!deviceUnlocked()){ownerSession.revoke();ProtectedReviewActivity.revokeAll();}
  long left=ownerSession.remaining(SystemClock.elapsedRealtime());
  sessionStatus.setText(left>0?"نشست نوشتاری مالک فعال؛ "+((left+999)/1000)+" ثانیه مانده. قفل گوشی، پایان زمان یا لغو، مجوز را قطع می‌کند.":"نشست نوشتاری غیرفعال؛ برای آغاز یک بار احراز هویت کنید.");
 }
 private void openPrivateCommand(Class<? extends ProtectedReviewActivity> screen,boolean fromVoice,String reason){
  if(fromVoice){
   // Do not turn a voice-originated request into a reusable typed grant.
   authorizeOwner(reason,()->openPrivateReview(screen,OwnerSession.TTL_MS));
  }else runOrdinary(reason,false,()->openPrivateReview(screen,ownerSession.remaining(SystemClock.elapsedRealtime())));
 }
 private void openPrivateReview(Class<? extends ProtectedReviewActivity> screen,long remaining){
  if(!foreground||!deviceUnlocked()||remaining<=0){voiceStatus.setText("مهلت دسترسی خصوصی پایان یافته است.");return;}
  try{startActivity(ProtectedReviewActivity.permittedIntent(this,screen,remaining));}
  catch(RuntimeException e){ProtectedReviewActivity.revokeAll();voiceStatus.setText("باز کردن صفحه خصوصی ناموفق بود.");}
 }
 private void runOrdinary(String reason,boolean fromVoice,Runnable action){
  if(ownerSession.allowsTyped(SystemClock.elapsedRealtime(),deviceUnlocked(),foreground,fromVoice)){
   action.run();return;
  }
  if(fromVoice){
   voiceStatus.setText("هویت صدای گوینده هنوز تأییدشدنی نیست؛ اثر انگشت لازم است.");
   authorizeOwner(reason,action);return;
  }
  authorizeOwner(reason,()->{grantOwnerSession();action.run();});
 }
 private void cancelOwnerAuth(){
  ownerGate.cancel();
  if(authTimeout!=null){h.removeCallbacks(authTimeout);authTimeout=null;}
  if(authSignal!=null){CancellationSignal old=authSignal;authSignal=null;old.cancel();}
 }
 private void authorizeOwner(String reason,Runnable action){
  cancelOwnerAuth();destroyRecognizer();
  if(!foreground||Build.VERSION.SDK_INT<30){
   voiceStatus.setText("احراز هویت قوی اندروید در این حالت در دسترس نیست؛ عملیات رد شد.");return;
  }
  BiometricManager manager=getSystemService(BiometricManager.class);
  if(manager==null||manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)!=BiometricManager.BIOMETRIC_SUCCESS){
   voiceStatus.setText("اثر انگشت یا زیست‌سنجی قوی ثبت‌شده لازم است؛ عملیات انجام نشد.");return;
  }
  final long ticket=ownerGate.begin(SystemClock.elapsedRealtime());
  final CancellationSignal signal=new CancellationSignal();authSignal=signal;
  authTimeout=()->{if(ownerGate.isPending(ticket)){cancelOwnerAuth();voiceStatus.setText("مهلت تأیید هویت پایان یافت؛ عملیات رد شد.");}};
  h.postDelayed(authTimeout,OwnerAuthGate.TTL_MS);
  voiceStatus.setText("هویت گوینده از روی صدا تأیید نشده است. لطفاً اثر انگشت مالک را تأیید کنید.");
  try{
   BiometricPrompt prompt=new BiometricPrompt.Builder(this)
    .setTitle("جارویس — تأیید هویت مالک")
    .setSubtitle(reason)
    .setDescription("فقط زیست‌سنجی قوی ثبت‌شده در گوشی؛ بدون تأیید، هیچ عملی انجام نمی‌شود.")
    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
    .setConfirmationRequired(true)
    .setNegativeButton("لغو",getMainExecutor(),(d,w)->{if(ownerGate.isPending(ticket)){cancelOwnerAuth();voiceStatus.setText("تأیید لغو شد؛ عملیات رد شد.");}})
    .build();
   prompt.authenticate(signal,getMainExecutor(),new BiometricPrompt.AuthenticationCallback(){
    @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result){
     if(!ownerGate.consumeSuccess(ticket,SystemClock.elapsedRealtime()))return;
     cancelOwnerAuth();
     KeyguardManager km=getSystemService(KeyguardManager.class);
     if(!foreground||isFinishing()||isDestroyed()||km==null||km.isDeviceLocked()||
         result.getAuthenticationType()!=BiometricPrompt.AUTHENTICATION_RESULT_TYPE_BIOMETRIC){
      voiceStatus.setText("تأیید معتبر نیست؛ عملیات رد شد.");return;
     }
     voiceStatus.setText("زیست‌سنجی دستگاه تأیید شد.");
     action.run();
    }
    @Override public void onAuthenticationFailed(){if(ownerGate.isPending(ticket)){voiceStatus.setText("هویت تأیید نشد؛ عملیات هنوز مجاز نیست.");}}
    @Override public void onAuthenticationError(int code,CharSequence err){if(ownerGate.isPending(ticket)){cancelOwnerAuth();voiceStatus.setText("تأیید هویت کامل نشد؛ عملیات رد شد.");}}
   });
  }catch(Exception e){cancelOwnerAuth();voiceStatus.setText("خطای احراز هویت؛ عملیات رد شد.");}
 }
 @Override protected void onStart(){super.onStart();foreground=true;}
 @Override protected void onStop(){foreground=false;resumed=false;if(!filePickerPending&&pendingDigest==null)cancelLocalRead();cancelOwnerAuth();super.onStop();}
 @Override protected void onDestroy(){closeReplySpeech();TunnelService.revokeOrdinaryDiagnostics();cancelLocalRead();ownerSession.revoke();ProtectedReviewActivity.revokeAll();JarvisQueue.clear(getFilesDir());cancelOwnerAuth();destroyRecognizer();if(receiverRegistered){unregisterReceiver(screenLock);receiverRegistered=false;}super.onDestroy();}
 @Override protected void onResume(){super.onResume();resumed=true;refreshUpdateReceipt();PhoneGoalService.recoverLocal(this);updateSessionStatus();consumeDigest();SubscriptionNotice.check(this);updateSubscriptionStatus();h.post(refresh);}
 @Override protected void onNewIntent(Intent incoming){super.onNewIntent(incoming);setIntent(incoming);}
 @Override protected void onPostResume(){
  super.onPostResume();
  // Only an in-memory ticket issued by the non-exported same-app download entry can start this route.
  if(getIntent()!=null&&getIntent().hasExtra(DownloadUpdateEntryActivity.TICKET)){
   String token=getIntent().getStringExtra(DownloadUpdateEntryActivity.TICKET);getIntent().removeExtra(DownloadUpdateEntryActivity.TICKET);
   var download=DownloadUpdateEntryActivity.take(token);
   if(download!=null&&foreground&&deviceUnlocked()&&!isFinishing()){
    h.post(()->runOrdinary("بررسی همان APK دانلودشده، بدون انتخاب مجدد فایل",false,()->{
     long remaining=ownerSession.remaining(SystemClock.elapsedRealtime());
     if(!download.valid()||remaining<=0||!foreground||!deviceUnlocked()||isFinishing())return;
     try{
      Intent update=ProtectedReviewActivity.permittedIntent(this,UpdateApkActivity.class,remaining);
      update.putExtra(DownloadUpdateEntryActivity.URI,download.uri()).putExtra(DownloadUpdateEntryActivity.SHA,download.sha());
      startActivity(update);
     }catch(RuntimeException e){ProtectedReviewActivity.revokeAll();Toast.makeText(this,"باز کردن بررسی APK ناموفق بود.",Toast.LENGTH_LONG).show();}
    }));
    return;
   }
  }
  // Prompt once on first use; skipping is not a readiness or account attestation.
  var prefs=getSharedPreferences("jarvis_setup_entry",MODE_PRIVATE);
  if(!getPackageName().endsWith(".emulatortest")&&!prefs.getBoolean("auto_setup_offered_v32",false)&&foreground&&deviceUnlocked()&&!isFinishing()){
   prefs.edit().putBoolean("auto_setup_offered_v32",true).commit();
   startActivity(new Intent(this,SmartSetupActivity.class).putExtra("auto_setup",true));return;
  }
  if(simpleMode){
   if(getIntent()!=null&&getIntent().getBooleanExtra("jarvis.internal.connect_requested",false)){
    getIntent().removeExtra("jarvis.internal.connect_requested");
    setupProbePending=true;
    setupEvidence("awaiting_authorized_peer");
    h.post(()->{if(foreground&&deviceUnlocked()&&!isFinishing())simpleConnection();});return;
   }
   if(!getPackageName().endsWith(".emulatortest")&&!prefs.getBoolean("simple_offered_v22",false)&&!isFinishing()){
    prefs.edit().putBoolean("simple_offered_v22",true).apply();
    h.post(()->{if(foreground&&deviceUnlocked()&&!isFinishing())simpleConnection();});
   }
   return;
  }
  if(!prefs.getBoolean("offered",false)&&!isFinishing()){
   prefs.edit().putBoolean("offered",true).apply();
   new AlertDialog.Builder(this).setTitle("راه‌اندازی اولیه جارویس").setMessage("پیش‌نیازهای گوشی، برنامه‌های لازم و مسیر رسمی ورود به حساب‌ها را بررسی کن. هنوز هیچ اتصال یا نصب تأیید نشده است.").setPositiveButton("شروع راه‌انداز",(d,w)->{
    if(foreground&&!isFinishing()&&deviceUnlocked())startActivity(new Intent(this,SmartSetupActivity.class));
   }).setNegativeButton("بعداً",null).show();
  }
 }
 @Override protected void onPause(){resumed=false;closeReplySpeech();if(!filePickerPending)cancelLocalRead();h.removeCallbacks(refresh);destroyRecognizer();super.onPause();}
}
