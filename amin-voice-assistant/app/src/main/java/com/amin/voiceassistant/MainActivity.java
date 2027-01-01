package com.amin.voiceassistant.owner;

import android.Manifest;
import android.app.*;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.media.AudioRecord;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.view.accessibility.AccessibilityManager;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.net.Uri;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

public final class MainActivity extends Activity {
 static volatile boolean visible=false;
 private static final String PREF="owner_setup",APPS="allowed_app_packages";
 private static final int OWNER=81,PERMISSIONS=82,ASSISTANT_ROLE=84,SCREEN_SETTINGS=85,BRIDGE_FOLDER=86,SCREEN_REVIEW=87,FAST_FOLDER=88;
 private VoiceEngine engine;private TextView state,status,names,voiceStatus,bridgeStatus;private volatile boolean bridgeChecking;private long bridgeLast=-1;private Button toggle,registerVoice;private TextView unlink,screenStatus;private boolean appScanBusy;private int appListTicket;private AlertDialog clarificationDialog;private boolean submittingClarification;private EditText appName;private TextView disclosure;
 private boolean setupRunning=false,permissionAttempted=false,advancePending=false,waitingForSystem=false;
 private static final String VOICE_TRIED="voice_setup_attempt_v11";
 private static final String OPTIONAL="setup_permissions_once_v6",SCREEN_TRIED="setup_screen_once_v6",ROLE_TRIED="setup_role_once_v6";
 private final Handler ui=new Handler(Looper.getMainLooper());private final ExecutorService worker=Executors.newSingleThreadExecutor();private final ExecutorService bridgeWorker=Executors.newSingleThreadExecutor();private final ExecutorService appWorker=Executors.newSingleThreadExecutor();
 private volatile boolean destroyed=false,enrolling=false;private volatile int generation=0;private volatile AudioRecord activeRecord;private final Object recordLock=new Object();
 private final Runnable refreshTick=new Runnable(){public void run(){if(visible&&!destroyed){refresh();ui.postDelayed(this,1000);}}};
 private final Runnable bridgeTick=new Runnable(){public void run(){if(!visible||destroyed)return;if(UiUpdatePolicy.shouldPoll(visible,VoiceCommandService.running,FolderBridge.pending(MainActivity.this),bridgeChecking,SystemClock.elapsedRealtime(),bridgeLast))runBridge(false);ui.postDelayed(this,500);}};
 @Override public void onCreate(Bundle s){super.onCreate(s);engine=new VoiceEngine(this);getWindow().setStatusBarColor(Color.rgb(13,35,72));ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);LinearLayout l=new LinearLayout(this);l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(28,32,28,32);l.setBackgroundColor(Color.rgb(241,246,255));scroll.addView(l);
  TextView title=new TextView(this);title.setText("دستیار صوتی امین جدید");title.setTextSize(27);title.setTextColor(Color.rgb(13,57,112));title.setGravity(Gravity.CENTER);l.addView(title);
  state=new TextView(this);state.setTextSize(19);state.setGravity(Gravity.CENTER);state.setPadding(0,18,0,18);l.addView(state);
  toggle=button(l,"اتصال روشن",v->toggle());
  toggle.setOnLongClickListener(v->{if(RemoteArmService.running||VoiceCommandService.running||setupRunning)return false;pressFeedback(v);setupRunning=true;permissionAttempted=false;advanceSetup();return true;});
  voiceStatus=new TextView(this);voiceStatus.setTextSize(15);voiceStatus.setGravity(Gravity.CENTER);voiceStatus.setPadding(0,6,0,14);l.addView(voiceStatus);
  TextView hint=new TextView(this);hint.setText("اتصال روشن: آماده‌باش «بیدار شو» و بازوی اجرایی Dot. بعد از شروع تماس، میکروفون دستیار آزاد می‌ماند؛ فرمان اصلی را به Dot بگو. فعلاً فقط اجرای خواندن باتری از مخزن خصوصی اثبات شده. برای حالت شنیدن محلی قدیمی، همین کلید را در حالت خاموش نگه دار. پس از تشخیص صدای انسان، گفتار را مدل تخصصی فارسی می‌شنود و مدل معنا جداگانه توضیح را می‌فهمد. در حالت روشن و گوشی باز عادی حرف بزن: «شارژ گوشیم چقدره؟» یا «تلگرام رو باز کن». برای درخواست باز کردن قفل، صفحه را روشن کن و بگو «امین گوشی را باز کن». تطبیق صدا فقط برای قفل است؛ تأیید امن اندروید همچنان لازم است.");hint.setTextSize(15);l.addView(hint);
  registerVoice=button(l,"ثبت صدای مخصوص قفل گوشی",v->{if(VoiceCommandService.running||RemoteArmService.running){note("ابتدا اتصال را خاموش کن و سپس ثبت صدا را بزن.");return;}if(!authenticated()||!essential()){note("ابتدا اتصال روشن را بزن تا اجازه‌های لازم از اندروید دریافت شود.");return;}setupRunning=true;recordEnrollment();});
  button(l,"مخزن مشترک (Drive)",v->{if(!authenticated()){note("ابتدا تأیید مالک و گوشی باز لازم است.");return;}Intent folder=SharedRepository.intent(this);if(folder==null){note("مخزن مشترک تنظیم نشده است.");return;}try{startActivity(folder);}catch(ActivityNotFoundException ex){note("برنامه Drive یا مرورگر در دسترس نیست.");}});
  Button bridge=button(l,"اتصال دوطرفه مخزن و آزمون باتری",v->{if(!authenticated()||(!VoiceCommandService.running&&!RemoteArmService.running)){note("ابتدا اتصال دستیار را روشن کن.");return;}if(!FolderBridge.selected(this)){try{startActivityForResult(FolderBridge.picker(),BRIDGE_FOLDER);}catch(RuntimeException e){note("انتخاب فایل اختصاصی Drive در این گوشی در دسترس نیست.");}}else if(RemoteArmService.running)note(RemoteArmService.status);else runBridge(true);});
  unlink=new TextView(this);unlink.setText("قطع پیوند مخزن");unlink.setTextColor(Color.rgb(13,57,112));unlink.setPadding(12,18,12,18);unlink.setGravity(Gravity.CENTER);unlink.setMinHeight((int)(48*getResources().getDisplayMetrics().density));unlink.setOnClickListener(v->{if(!authenticated()||bridgeChecking)return;new AlertDialog.Builder(this).setTitle("قطع پیوند مخزن مشترک؟").setMessage("فقط مجوز فایل اختصاصی این برنامه لغو می‌شود؛ فایل Drive حذف نمی‌شود.").setPositiveButton("قطع پیوند",(d,w)->{bridgeChecking=true;bridgeWorker.execute(()->{FolderBridge.clear(this);ui.post(()->{bridgeChecking=false;if(!destroyed)refresh();});});}).setNegativeButton("لغو",null).show();});l.addView(unlink);
  button(l,"اتصال مسیر سریع (یک‌بار)",v->{if(!authenticated()||!RemoteArmService.running){note("ابتدا کلید اتصال روشن را بزن.");return;}try{startActivityForResult(FastCommand.picker(),FAST_FOLDER);}catch(RuntimeException e){note("انتخاب سند مسیر سریع در دسترس نیست.");}});
  bridgeStatus=new TextView(this);bridgeStatus.setTextSize(13);l.addView(bridgeStatus);
  appName=new EditText(this);appName.setHint("نام برنامه نصب‌شده، مثلاً تلگرام");appName.setSingleLine(true);l.addView(appName);
  button(l,"افزودن نام برنامه",v->changeApp(true));TextView hintRemove=new TextView(this);hintRemove.setText("حذف نام برنامه");hintRemove.setTextColor(Color.rgb(13,57,112));hintRemove.setGravity(Gravity.CENTER);hintRemove.setMinHeight((int)(48*getResources().getDisplayMetrics().density));hintRemove.setOnClickListener(v->changeApp(false));l.addView(hintRemove);names=new TextView(this);l.addView(names);screenStatus=new TextView(this);screenStatus.setTextColor(Color.rgb(13,57,112));screenStatus.setPadding(10,14,10,14);screenStatus.setMinHeight((int)(48*getResources().getDisplayMetrics().density));screenStatus.setOnClickListener(v->{if(!authenticated()){note("ابتدا مالک را تأیید کن.");return;}try{startActivityForResult(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),SCREEN_REVIEW);}catch(RuntimeException e){note("تنظیم رسمی دسترسی در دسترس نیست.");}});l.addView(screenStatus);
  status=new TextView(this);status.setTextSize(15);status.setPadding(0,15,0,15);l.addView(status);
  disclosure=new TextView(this);disclosure.setText("راه‌اندازی فقط بار اول با همین کلید انجام می‌شود: قفل گوشی، مجوز میکروفون و اعلان؛ مجوز مخاطبان، پیامک و چراغ‌قوه اختیاری است. ثبت چهار نمونه صدا فقط برای درخواست باز کردن قفل است. اگر ثبت ناموفق باشد فرمان‌های معمولی قابل استفاده می‌مانند. وقتی صفحه گوشی خاموش باشد میکروفون دستیار متوقف است؛ پس از روشن شدن صفحه قفل فقط جمله مخصوص قفل بررسی می‌شود. کنترل صفحه فقط اپ‌های انتخابی و فرمان صریح در حالت گوشی باز، بدون ارسال داده یا دورزدن صفحه امن؛ نقش دستیار پیش‌فرض اندروید اختیاری است و جایگزین دستیار فعلی می‌شود. برای این دو اجازه فقط پنجره رسمی سیستم باز خواهد شد. عملیات مالی ممنوع است. تشخیص گوینده آزمایشی است.");disclosure.setTextSize(13);disclosure.setPadding(0,8,0,8);l.addView(disclosure);
  TextView reset=new TextView(this);reset.setText("بازنشانی اطلاعات مالک");reset.setTextColor(Color.rgb(13,57,112));reset.setPadding(0,18,0,18);reset.setOnClickListener(v->{v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);new AlertDialog.Builder(this).setTitle("پاک کردن صدای ثبت‌شده و مجوز داخلی؟").setPositiveButton("پاک کردن",(d,w)->resetOwner()).setNegativeButton("لغو",null).show();});l.addView(reset);
  setContentView(scroll);refresh();}
 private GradientDrawable buttonFill(int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(8*getResources().getDisplayMetrics().density);return d;}
 private void pressFeedback(View v){v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);}
 private Button button(LinearLayout l,String s,View.OnClickListener f){
  Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setMinHeight((int)(56*getResources().getDisplayMetrics().density));
  int[][] states={{-android.R.attr.state_enabled},{android.R.attr.state_pressed},{android.R.attr.state_focused},{}};
  StateListDrawable bg=new StateListDrawable();for(int i=0;i<states.length;i++)bg.addState(states[i],buttonFill(new int[]{0xffe2e4e8,0xff174a92,0xffd1e2ff,0xffd7e5fa}[i]));
  b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),bg,buttonFill(Color.WHITE)));
  b.setTextColor(new ColorStateList(states,new int[]{0xff626a77,Color.WHITE,0xff102b57,0xff102b57}));b.setHapticFeedbackEnabled(true);
  b.setOnTouchListener((v,event)->{if(event.getActionMasked()==MotionEvent.ACTION_DOWN&&v.isEnabled()){v.setPressed(true);pressFeedback(v);}return false;});
  b.setOnClickListener(f);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,8,0,8);l.addView(b,lp);return b;}
 private static void setText(TextView v,String s){if(v!=null&&UiUpdatePolicy.textChanged(v.getText(),s))v.setText(s);}
 private static void setEnabled(View v,boolean b){if(v!=null&&v.isEnabled()!=b)v.setEnabled(b);}
 private static void setVisibility(View v,int x){if(v!=null&&v.getVisibility()!=x)v.setVisibility(x);}
 private void showClarification(){String said=VoiceCommandService.pendingClarification();
  if(said==null){if(clarificationDialog!=null){clarificationDialog.dismiss();clarificationDialog=null;}return;}
  if(!visible||!authenticated()||clarificationDialog!=null)return;
  EditText input=new EditText(this);input.setHint("با زبان خودت توضیح بده چه می‌خواهی");input.setSingleLine(false);
  LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(24,12,24,12);TextView label=new TextView(this);label.setText(said.isEmpty()?"فرمان تشخیص داده نشد. منظورت چیست؟":"شنیدم: «"+said+"»\nمنظورت چه کاری بود؟ اصلاح کارهای ساده در خود گوشی یاد گرفته می‌شود.");panel.addView(label);panel.addView(input);
  LinearLayout options=new LinearLayout(this);options.setOrientation(LinearLayout.VERTICAL);panel.addView(options);
  ScrollView sc=new ScrollView(this);sc.addView(panel);
  AlertDialog d=new AlertDialog.Builder(this).setTitle("توضیح فرمان").setView(sc).setPositiveButton("انجام بده",null).setNegativeButton("لغو",(a,b)->VoiceCommandService.clearClarification()).create();
  clarificationDialog=d;d.setOnDismissListener(x->{clarificationDialog=null;if(!submittingClarification)VoiceCommandService.clearClarification();});d.show();
  fillSuggestions(options,VoiceCommandService.choices(),d);
  d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{pressFeedback(v);String text=input.getText().toString();
   if(VoiceCommandService.corrected(this,text)){dismissCorrection(d);return;}
   if(SemanticRank.prohibited(text)){input.setError("این کار مجاز نیست یا نیاز به فرمان روشن‌تری دارد.");return;}
   v.setEnabled(false);label.setText("در حال فهم معنای توضیحت…");
   worker.execute(()->{List<SemanticRank.Candidate> suggestions=SemanticModel.suggest(this,text);ui.post(()->{
    if(clarificationDialog!=d||!visible||!authenticated()||VoiceCommandService.pendingClarification()==null)return;
    v.setEnabled(true);String exact=SemanticRank.direct(text,suggestions);if(exact!=null&&VoiceCommandService.corrected(this,exact)){dismissCorrection(d);return;}label.setText(suggestions.isEmpty()?"هنوز منظور روشن نیست؛ دوباره توضیح بده یا از گزینه‌های مجاز انتخاب کن.":"منظورت یکی از این کارهاست؟");
    // A typed correction was submitted explicitly. The suggested meaning is displayed before execution,
    // rather than silently running a guessed action.
    fillSuggestions(options,suggestions,d);
   });});
  });
 }
 private void dismissCorrection(AlertDialog d){submittingClarification=true;d.dismiss();submittingClarification=false;}
 private void fillSuggestions(LinearLayout panel,List<SemanticRank.Candidate> values,AlertDialog d){
  panel.removeAllViews();for(SemanticRank.Candidate candidate:values)button(panel,"منظورم: "+candidate.canonical,v->{if(VoiceCommandService.corrected(this,candidate.canonical))dismissCorrection(d);});
  if(values.isEmpty()){
   Button pick=button(panel,"انتخاب از کارهای ممکن",v->{String[] choices={"باتری را بخوان","چراغ قوه را روشن کن","چراغ قوه را خاموش کن","صدا را زیاد کن","صدا را کم کن","تنظیمات گوشی را باز کن","تنظیمات وای فای را باز کن","دوربین را باز کن"};
     panel.removeAllViews();for(String choice:choices)button(panel,choice,x->{if(VoiceCommandService.corrected(this,choice))dismissCorrection(d);});});
  }
 }
 private void runBridge(boolean start){if(!visible||destroyed||!authenticated()||!VoiceCommandService.running)return;if(bridgeChecking){if(start)note("در حال بررسی ارتباط؛ منتظر نتیجه بمان.");return;}
  bridgeChecking=true;bridgeLast=SystemClock.elapsedRealtime();if(start)note("درخواست آزمون در حال بررسی است…");
  bridgeWorker.execute(()->{String r=start?FolderBridge.start(this):FolderBridge.check(this);ui.post(()->{bridgeChecking=false;if(!destroyed){setText(bridgeStatus,r);if(start)note(r);}});});}
 private void note(String s){setText(status,s);}
 private boolean authenticated(){KeyguardManager k=getSystemService(KeyguardManager.class);return getPreferences(0).getBoolean(PREF,false)&&k!=null&&k.isDeviceSecure()&&!k.isDeviceLocked();}
 private void refresh(){boolean on=VoiceCommandService.running||RemoteArmService.running;setText(state,on?(VoiceCommandService.phase==VoiceDiagnostics.Phase.STARTING?"🟡 در حال راه‌اندازی":VoiceCommandService.phase==VoiceDiagnostics.Phase.CHECKING_OWNER||VoiceCommandService.phase==VoiceDiagnostics.Phase.DECODING||VoiceCommandService.phase==VoiceDiagnostics.Phase.SEMANTIC||VoiceCommandService.phase==VoiceDiagnostics.Phase.DISPATCHING?"🟡 در حال پردازش":"🟢 متصل"):"⚪ قطع • شنیدن متوقف");setText(voiceStatus,RemoteArmService.running?RemoteArmService.wakeStatus():VoiceCommandService.phase.label);setText(toggle,setupRunning?"لغو راه‌اندازی":on?"اتصال خاموش":"اتصال روشن");setEnabled(toggle,true);
  if(bridgeStatus!=null)setText(bridgeStatus,RemoteArmService.running?RemoteArmService.status:FolderBridge.status(this));setVisibility(unlink,FolderBridge.selected(this)?View.VISIBLE:View.GONE);setText(screenStatus,ScreenControlService.status(this));
  boolean enrolled=engine.enrolled();setVisibility(registerVoice,enrolled?View.GONE:View.VISIBLE);setEnabled(registerVoice,!setupRunning&&!enrolling);showClarification();setVisibility(disclosure,enrolled&&getPreferences(0).getBoolean(OPTIONAL,false)?View.GONE:View.VISIBLE);}
 private void refreshAllowedLabels(){final int ticket=++appListTicket;final Set<String> allowed=new HashSet<>(getPreferences(0).getStringSet(APPS,Collections.emptySet()));appWorker.execute(()->{
  List<String> labels=new ArrayList<>();PackageManager pm=getPackageManager();try{for(ResolveInfo r:apps())if(allowed.contains(r.activityInfo.packageName))labels.add(r.loadLabel(pm).toString());}catch(RuntimeException ex){}
  String text="برنامه‌های مجاز: "+String.join("، ",labels);ui.post(()->{if(!destroyed&&ticket==appListTicket)setText(names,text);});});}
 @Override protected void onResume(){super.onResume();visible=true;refresh();refreshAllowedLabels();if(advancePending){advancePending=false;ui.post(this::advanceSetup);}ui.removeCallbacks(refreshTick);ui.post(refreshTick);bridgeLast=-1;ui.removeCallbacks(bridgeTick);ui.post(bridgeTick);}
 @Override protected void onPause(){super.onPause();visible=false;if(clarificationDialog!=null)clarificationDialog.dismiss();ui.removeCallbacks(refreshTick);ui.removeCallbacks(bridgeTick);if(enrolling){generation++;enrolling=false;setupRunning=false;stopRecording();}}
 @Override protected void onDestroy(){destroyed=true;generation++;stopRecording();ui.removeCallbacksAndMessages(null);worker.execute(()->engine.close());worker.shutdown();bridgeWorker.shutdown();appWorker.shutdown();super.onDestroy();}
 private boolean essential(){return checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED&&getSystemService(NotificationManager.class).areNotificationsEnabled()&&(Build.VERSION.SDK_INT<33||checkSelfPermission("android.permission.POST_NOTIFICATIONS")==PackageManager.PERMISSION_GRANTED);}
 private boolean screenEnabled(){AccessibilityManager m=getSystemService(AccessibilityManager.class);if(m==null)return false;String ours=getPackageName()+"/.ScreenControlService";String full=getPackageName()+"/"+ScreenControlService.class.getName();for(AccessibilityServiceInfo i:m.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)){if(ours.equals(i.getId())||full.equals(i.getId()))return true;}return false;}
 private RoleManager role(){return Build.VERSION.SDK_INT>=29?getSystemService(RoleManager.class):null;}
 private void toggle(){if(RemoteArmService.running){RemoteArmService.stopNow(this);note("بازوی Dot خاموش شد.");refresh();return;}if(VoiceCommandService.running){MicGrant.clear();VoiceCommandService.phase=VoiceDiagnostics.Phase.OFF;stopService(new Intent(this,VoiceCommandService.class));note("دستیار خاموش شد.");refresh();return;}
  if(setupRunning){generation++;enrolling=false;stopRecording();failSetup("راه‌اندازی لغو شد.");return;}if(authenticated()&&getSystemService(NotificationManager.class).areNotificationsEnabled()){startForegroundService(new Intent(this,RemoteArmService.class).setAction(RemoteArmService.ON));note("بازوی Dot و آماده‌باش صوتی در صورت مجوز روشن می‌شوند.");refresh();return;}setupRunning=true;permissionAttempted=false;refresh();advanceSetup();}
 private void failSetup(String reason){setupRunning=false;waitingForSystem=false;advancePending=false;note(reason);refresh();}
 private void nextWhenVisible(){waitingForSystem=false;if(visible)ui.post(this::advanceSetup);else advancePending=true;}
 private void advanceSetup(){if(destroyed||!setupRunning||waitingForSystem||enrolling)return;if(!visible){advancePending=true;return;}
  RoleManager rm=role();boolean roleAvailable=rm!=null&&rm.isRoleAvailable(RoleManager.ROLE_ASSISTANT)&&!rm.isRoleHeld(RoleManager.ROLE_ASSISTANT);
  boolean screenAvailable=!screenEnabled()||!getPreferences(0).getBoolean(ScreenControlService.OPT,false);
  SetupFlow.Step step=SetupFlow.next(authenticated(),essential(),getPreferences(0).getBoolean(OPTIONAL,false),permissionAttempted,engine.enrolled()||getPreferences(0).getBoolean(VOICE_TRIED,false),screenAvailable,getPreferences(0).getBoolean(SCREEN_TRIED,false),roleAvailable,getPreferences(0).getBoolean(ROLE_TRIED,false));
  try{switch(step){
   case OWNER:KeyguardManager k=getSystemService(KeyguardManager.class);if(k==null||!k.isDeviceSecure()){failSetup("ابتدا قفل امن گوشی را فعال کن.");return;}Intent id=k.createConfirmDeviceCredentialIntent("مالک دستیار امین","تأیید یک‌باره قفل گوشی");if(id==null){failSetup("تأیید مالک در دسترس نیست.");return;}waitingForSystem=true;startActivityForResult(id,OWNER);break;
   case PERMISSIONS:permissionAttempted=true;List<String> list=new ArrayList<>();for(String p:new String[]{Manifest.permission.RECORD_AUDIO,Manifest.permission.CAMERA,Manifest.permission.READ_CONTACTS,Manifest.permission.SEND_SMS,"android.permission.POST_NOTIFICATIONS"})if(!p.equals("android.permission.POST_NOTIFICATIONS")||Build.VERSION.SDK_INT>=33)if(checkSelfPermission(p)!=PackageManager.PERMISSION_GRANTED)list.add(p);
    if(list.isEmpty()){getPreferences(0).edit().putBoolean(OPTIONAL,true).apply();nextWhenVisible();return;}waitingForSystem=true;requestPermissions(list.toArray(new String[0]),PERMISSIONS);break;
   case VOICE:getPreferences(0).edit().putBoolean(VOICE_TRIED,true).apply();recordEnrollment();break;
   case SCREEN: // Prominent disclosure is on main screen before the owner presses the setup key.
    getPreferences(0).edit().putBoolean(SCREEN_TRIED,true).apply();
    // The OS remains the only authority enabling the actual service.
    if(screenEnabled()){getPreferences(0).edit().putBoolean(ScreenControlService.OPT,true).apply();ScreenControlService.updateScope();nextWhenVisible();return;}
    note("در تنظیمات رسمی، «کنترل صفحه به فرمان امین» را فقط در صورت موافقت فعال کن و برگرد.");
    waitingForSystem=true;startActivityForResult(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),SCREEN_SETTINGS);break;
   case ASSISTANT:getPreferences(0).edit().putBoolean(ROLE_TRIED,true).apply();if(rm==null){nextWhenVisible();return;}note("انتخاب پیش‌فرض اختیاری است؛ اگر نمی‌خواهی دستیار فعلی تغییر کند رد کن.");waitingForSystem=true;startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT),ASSISTANT_ROLE);break;
   case START:setupRunning=false;startForegroundService(new Intent(this,VoiceCommandService.class).setAction(VoiceCommandService.ON));note("درخواست روشن شدن ثبت شد. وضعیت بالای صفحه را ببین.");refresh();break;
   case BLOCKED:failSetup("میکروفون و اعلان برای اتصال لازم‌اند. فعلاً اتصال روشن نشده است.");break;
  }}catch(RuntimeException ex){failSetup("اندروید این مرحله را نپذیرفت؛ چیزی خودکار تأیید نشده است.");}}
 @Override protected void onActivityResult(int req,int res,Intent data){super.onActivityResult(req,res,data);if(req==FAST_FOLDER){if(res!=RESULT_OK||data==null){note("مسیر قبلی برقرار است.");return;}if(!RemoteArmService.running||!authenticated()){note("ابتدا بازو را روشن کن.");return;}bridgeWorker.execute(()->{String result;try{result=FastCommand.accept(this,data,FolderBridge.mailbox(this));}catch(Exception e){result="سند سریع در دسترس نیست؛ مسیر قبلی برقرار است.";}final String r=result;ui.post(()->{if(!destroyed){note(r);refresh();}});});return;}if(req==SCREEN_REVIEW){getPreferences(0).edit().putBoolean(ScreenControlService.OPT,screenEnabled()).apply();ScreenControlService.updateScope();refresh();return;}if(req==BRIDGE_FOLDER){if(res!=RESULT_OK||data==null){note("فایل اختصاصی انتخاب نشد؛ اتصال دوطرفه برقرار نشده.");return;}if((!VoiceCommandService.running&&!RemoteArmService.running)||!authenticated()){note("ابتدا دستیار باید روشن باشد.");return;}bridgeChecking=true;note("در حال بررسی و اتصال فایل…");bridgeWorker.execute(()->{String r=FolderBridge.accept(this,data);ui.post(()->{bridgeChecking=false;if(!destroyed){note(r);refresh();}});});return;}if(!setupRunning)return;
  if(req==OWNER){if(res!=RESULT_OK){failSetup("تأیید مالک انجام نشد.");return;}getPreferences(0).edit().putBoolean(PREF,true).apply();nextWhenVisible();return;}
  if(req==SCREEN_SETTINGS){getPreferences(0).edit().putBoolean(ScreenControlService.OPT,screenEnabled()).apply();ScreenControlService.updateScope();nextWhenVisible();return;}
  if(req==ASSISTANT_ROLE){nextWhenVisible();}}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] grants){super.onRequestPermissionsResult(r,p,grants);if(r!=PERMISSIONS||!setupRunning)return;getPreferences(0).edit().putBoolean(OPTIONAL,true).apply();nextWhenVisible();}
 private List<ResolveInfo> apps(){List<ResolveInfo> list=new ArrayList<>();PackageManager pm=getPackageManager();for(ResolveInfo r:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0))if(r.activityInfo!=null&&!r.activityInfo.packageName.equals(getPackageName())&&!r.activityInfo.packageName.equals("com.amin.voiceassistant")&&!Command.financial(Command.normalize(r.loadLabel(pm).toString()+" "+r.activityInfo.packageName)))list.add(r);return list;}
 private void changeApp(boolean add){if(!authenticated()){note("ابتدا مالک را تأیید کن.");return;}if(appScanBusy){note("در حال یافتن برنامه…");return;}final String name=Command.normalize(appName.getText().toString());appScanBusy=true;note("در حال یافتن برنامه…");
  appWorker.execute(()->{List<ResolveInfo> m=new ArrayList<>();List<String> labels=new ArrayList<>();Set<String> found=new HashSet<>();PackageManager pm=getPackageManager();try{for(ResolveInfo r:apps())if(AppNames.matches(r.loadLabel(pm).toString(),r.activityInfo.packageName,name)&&found.add(r.activityInfo.packageName)){m.add(r);labels.add(r.loadLabel(pm)+" ("+r.activityInfo.packageName+")");}}catch(RuntimeException ex){}
   ui.post(()->{appScanBusy=false;if(destroyed||!visible||!authenticated()||!name.equals(Command.normalize(appName.getText().toString())))return;if(m.isEmpty()){note("اپ نصب‌شده‌ای با این نام دقیق یافت نشد.");return;}if(m.size()==1){saveApp(m.get(0),add);return;}new AlertDialog.Builder(this).setTitle("نام مبهم؛ اپ دقیق را انتخاب کن").setItems(labels.toArray(new String[0]),(d,i)->saveApp(m.get(i),add)).show();});});}
 private void saveApp(ResolveInfo r,boolean add){if(!authenticated())return;Set<String> set=new HashSet<>(getPreferences(0).getStringSet(APPS,Collections.emptySet()));if(add)set.add(r.activityInfo.packageName);else set.remove(r.activityInfo.packageName);getPreferences(0).edit().putStringSet(APPS,set).commit();ScreenControlService.updateScope();appName.setText("");note(add?"برنامه مجاز شد؛ مجوزهای داخلی خود برنامه جداگانه‌اند.":"برنامه از فهرست حذف شد.");refreshAllowedLabels();refresh();}
 private void recordEnrollment(){if(enrolling||!authenticated()||!visible||VoiceCommandService.running){failSetup("ثبت صدا در این وضعیت ممکن نیست.");return;}getPreferences(0).edit().putBoolean(VOICE_TRIED,true).apply();enrolling=true;int ticket=++generation;refresh();String[] prompts={"امین گوشی را باز کن","من امین هستم و این گوشی من است","امین قفل گوشی را باز کن","امین گوشی را باز کن"};
  worker.execute(()->{List<float[]> samples=new ArrayList<>();float[] center=null,test=null;boolean heldOutCommand=false;String outcome="ثبت صدا تأیید نشد؛ در محیط آرام دوباره کوشش کن.";boolean success=false;
   try{for(int j=0;j<4;j++){if(!visible||destroyed||ticket!=generation)throw new IllegalStateException();final int index=j;ui.post(()->{if(ticket==generation)note("نمونه "+(index+1)+" از ۴؛ عبارت را پس از دو ثانیه بگو:\n"+prompts[index]);});Thread.sleep(2000);ui.post(()->{if(ticket==generation)note("در حال ضبط نمونه "+(index+1)+" از ۴؛ واضح صحبت کن:\n"+prompts[index]);});
      AudioRecord r=null;float[] audio=null,segment=null;try{synchronized(recordLock){if(!visible||destroyed||ticket!=generation)throw new IllegalStateException();r=VoiceEngine.newRecorder();activeRecord=r;r.startRecording();}audio=VoiceEngine.recordStarted(r,()->visible&&!destroyed&&ticket==generation);try{segment=NeuralSpeechGate.uniqueSegment(this,audio);}catch(IllegalArgumentException e){outcome="نمونه "+(j+1)+" واضح یا یکپارچه نبود؛ در محیط آرام یک عبارت کامل بگو و مکث کن.";throw e;}float[] v=engine.embedding(segment);if(j<3)samples.add(v);else{test=v;try{heldOutCommand=Conversation.unlock(engine.transcribe(segment));}catch(Exception|LinkageError e){outcome="مدل تبدیل گفتار کار نکرد؛ ثبت صدا انجام نشد.";throw e;}}}finally{if(audio!=null)Arrays.fill(audio,0);if(segment!=null)Arrays.fill(segment,0);synchronized(recordLock){activeRecord=null;if(r!=null)r.release();}}}
    center=SpeakerMath.enroll(samples);if(!SpeakerMath.accepts(center,test)){outcome="نمونه چهارم با صدای مالک مطابقت نداشت؛ ثبت انجام نشد.";throw new IllegalArgumentException();}if(!heldOutCommand){outcome="صدای نمونه چهارم تشخیص داده شد اما عبارت باز کردن قفل شناخته نشد؛ ثبت انجام نشد.";throw new IllegalArgumentException();}if(!visible||ticket!=generation||!authenticated())throw new IllegalStateException();engine.save(center);success=true;outcome="صدای مالک ثبت شد؛ مرحله بعد ادامه پیدا می‌کند.";
   }catch(Exception|LinkageError e){}finally{for(float[] v:samples)Arrays.fill(v,0);if(center!=null)Arrays.fill(center,0);if(test!=null)Arrays.fill(test,0);}
   final String result=outcome;final boolean passed=success;ui.post(()->{if(ticket==generation&&!destroyed){enrolling=false;if(passed){note(result);nextWhenVisible();}else{note(result+" فرمان‌های معمولی فعال می‌شوند؛ بعداً می‌توانی ثبت صدا را دوباره انجام دهی.");nextWhenVisible();}}});});}
 private void stopRecording(){synchronized(recordLock){if(activeRecord!=null)try{activeRecord.stop();}catch(Exception ignored){}}}
 private void resetOwner(){RemoteArmService.stopNow(this);setupRunning=false;advancePending=false;waitingForSystem=false;MicGrant.clear();stopService(new Intent(this,VoiceCommandService.class));generation++;enrolling=false;stopRecording();getPreferences(0).edit().remove(PREF).remove(APPS).remove(ScreenControlService.OPT).remove(OPTIONAL).remove(SCREEN_TRIED).remove(ROLE_TRIED).remove(VOICE_TRIED).commit();ScreenControlService.cancelAll();ScreenControlService.updateScope();CorrectionMemory.clear(this);bridgeWorker.execute(()->{FolderBridge.clear(this);ui.post(()->{if(!destroyed)refresh();});});worker.execute(()->engine.erase());refreshAllowedLabels();note("دستیار غیرفعال و نمونه صوتی داخلی پاک شد.");refresh();}
}


