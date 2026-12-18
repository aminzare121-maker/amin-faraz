package com.amin.v15.tunnelreview;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.speech.SpeechRecognizer;
import android.view.View;
import android.widget.*;

/** Guided first-run and repair assistant. Uses official stores and external
 * sign-in pages; never collects email, passwords, codes or other app tokens.
 */
public final class SmartSetupActivity extends Activity {
 private LinearLayout details;
 private CheckBox githubTasks;
 private TextView result,speechModel;
 private Button downloadModel;
 private PersianSpeechSetup speechSetup;
 private boolean active;
 private boolean autoRunning;
 private boolean installDialogOpen;
 private String pendingKey(SetupPlan.Dependency d){return "setup_pending_"+d.name();}
 private void advanceSetup(){
  if(!active||!autoRunning)return;
  for(SetupPlan.Dependency d:SetupPlan.Dependency.values()){
   if(!SetupPlan.required(d,githubTasks.isChecked()))continue;
   if(launchable(this,d)){getPreferences(MODE_PRIVATE).edit().remove(pendingKey(d)).apply();continue;}
   String state=getPreferences(MODE_PRIVATE).getString(pendingKey(d),"new");
   if(state.equals("new")||state.equals("waiting")&&!installDialogOpen){install(d);return;}
   if(state.equals("waiting")||state.equals("attempted")){result.setText("در انتظار تکمیل نصب رسمی "+d.label+"؛ پس از بازگشت دوباره بررسی می‌شود.");continue;}
  }
  boolean missing=false;for(SetupPlan.Dependency d:SetupPlan.Dependency.values())if(SetupPlan.required(d,githubTasks.isChecked())&&!launchable(this,d))missing=true;
  result.setText(missing?"پیش‌نیاز ناقص یا منتظر تأیید مالک؛ راه‌اندازی کامل نیست.":"بررسی خودکار پیش‌نیازهای نصب پایان یافت؛ اتصال واقعی حساب‌ها هنوز نیازمند آزمون است.");
  if(!missing&&!getSharedPreferences("jarvis_setup_entry",MODE_PRIVATE).getString("probe_state","").equals("local_verified")){
   if(!getPreferences(MODE_PRIVATE).edit().putLong("connection_handoff_requested_at",System.currentTimeMillis()).commit()){result.setText("ذخیره مرحله اتصال ناموفق؛ ادامه خودکار متوقف شد.");return;}
   autoRunning=false;
   startActivity(new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("jarvis.internal.connect_requested",true));
   finish();
  }
 }
 private static final String STORE="com.android.vending";
 static boolean launchable(Context c,SetupPlan.Dependency d){
  try{return c.getPackageManager().getLaunchIntentForPackage(d.pkg)!=null;}
  catch(RuntimeException e){return false;}
 }
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);
  if(getIntent().getBooleanExtra("auto_setup",false))getPreferences(MODE_PRIVATE).edit().putBoolean("auto_setup",true).commit();
  ScrollView scroll=new ScrollView(this);LinearLayout root=new LinearLayout(this);
  root.setOrientation(1);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
  int pad=(int)(16*getResources().getDisplayMetrics().density);root.setPadding(pad,pad,pad,pad);scroll.addView(root);setContentView(scroll);
  TextView title=new TextView(this);title.setText("نصب‌کننده و راه‌انداز هوشمند جارویس");title.setTextSize(22);root.addView(title);
  label(root,"جارویس فقط برنامه‌های لازم برای قابلیت انتخابی را بررسی می‌کند. نصب و ورود از مسیر رسمی همان سرویس، با تأیید خود صاحب گوشی انجام می‌شود. هیچ رمز، کد تأیید یا اطلاعات حساب در جارویس دریافت یا ذخیره نمی‌شود.");
  githubTasks=new CheckBox(this);githubTasks.setText("قابلیت کار با مخزن و پروژه‌های GitHub را می‌خواهم");
  githubTasks.setChecked(getPreferences(MODE_PRIVATE).getBoolean("github_tasks",false));root.addView(githubTasks);
  githubTasks.setOnCheckedChangeListener((v,checked)->{getPreferences(MODE_PRIVATE).edit().putBoolean("github_tasks",checked).apply();refresh();});
  details=new LinearLayout(this);details.setOrientation(1);root.addView(details);
  result=new TextView(this);root.addView(result);
  speechSetup=new PersianSpeechSetup(this);
  speechModel=new TextView(this);speechModel.setText("مدل فارسی هنوز بررسی نشده است.");root.addView(speechModel);
  Button checkModel=new Button(this);checkModel.setText("بررسی مدل فارسی آفلاین");root.addView(checkModel);checkModel.setOnClickListener(v->{if(active)speechSetup.check(this::modelResult);});
  downloadModel=new Button(this);downloadModel.setText("دریافت مدل فارسی از موتور رسمی");downloadModel.setEnabled(false);root.addView(downloadModel);
  downloadModel.setOnClickListener(v->{if(!active||!speechSetup.downloadable())return;new AlertDialog.Builder(this).setTitle("دریافت مدل فارسی آفلاین؟").setMessage("موتور رسمی اندروید ممکن است برای دریافت مدل از اینترنت و فضای حافظه استفاده کند. در این مرحله میکروفون روشن نمی‌شود.").setNegativeButton("لغو",null).setPositiveButton("درخواست دریافت",(dialog,w)->{if(active)speechSetup.download(this::modelResult);}).show();});
  button(root,"نصب داده صدای منشی از موتور گفتار اندروید",()->launch(new Intent(android.speech.tts.TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)));
  label(root,"برای اتصال رسمی مستقل، شناسه تونل، کلید محدود Runtime و مجوز استفاده در حساب OpenAI لازم است. نصب ChatGPT به تنهایی کافی نیست. این تونل خصوصی برای اتصال آزمایشی است و مسیر انتشار عمومی نیست.");
  button(root,"راهنمای رسمی اتصال تونل OpenAI",()->officialPage("https://developers.openai.com/api/docs/guides/secure-mcp-tunnels"));
  label(root,"طبق راهنمای رسمی OpenAI، ایجاد اتصال MCP سفارشی در محیط وب و برای حساب کاری دارای مجوز Business یا Enterprise/Edu انجام می‌شود. نصب ChatGPT یا Plus به تنهایی این مجوز را ثابت نمی‌کند. برای جارویس تجاری، ورود با ChatGPT و استفاده از سهمیه در برنامه دیگر نیازمند پذیرش مسیر رسمی شریک تجاری و ثبت OAuth است. این مسیر پاسخ متنی API را فراهم می‌کند، نه دسترسی خودکار به گفتگوها یا حافظه حساب. تا احراز صلاحیت، هیچ ورود یا مصرف اعتبار انجام نمی‌شود.");
  button(root,"شرایط رسمی مجوز MCP سفارشی",()->officialPage("https://help.openai.com/en/articles/12584461-connecting-custom-mcp-servers-in-chatgpt"));
  button(root,"مسیر رسمی ثبت برنامه تجاری و ورود با ChatGPT",()->officialPage("https://developers.openai.com/siwc/request-client-id"));
  button(root,"شروع یا ادامه راه‌اندازی خودکار",()->{autoRunning=true;getPreferences(MODE_PRIVATE).edit().putBoolean("auto_setup",true).apply();refresh();advanceSetup();});
  button(root,"بررسی دوباره پس از نصب یا ورود",this::refresh);
  button(root,"باز کردن تنظیمات مجوزهای جارویس",()->launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.fromParts("package",getPackageName(),null))));
  button(root,"بازگشت به جارویس",this::finish);
 }
 private void label(LinearLayout l,String text){TextView v=new TextView(this);v.setText(text);l.addView(v);}
 private void button(LinearLayout l,String text,Runnable run){Button v=new Button(this);v.setText(text);l.addView(v);v.setOnClickListener(x->{if(active)run.run();});}
 private void launch(Intent i){if(!active)return;try{startActivity(i);}catch(ActivityNotFoundException|SecurityException e){result.setText("مسیر رسمی در این گوشی در دسترس نیست؛ عملیات انجام نشد.");}}
 private void officialPage(String url){launch(new Intent(Intent.ACTION_VIEW,Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE));}
 private void install(SetupPlan.Dependency d){
  if(installDialogOpen)return;
  installDialogOpen=true;
  if(!active)return;
  getPreferences(MODE_PRIVATE).edit().putString(pendingKey(d),"waiting").commit();
  new AlertDialog.Builder(this).setTitle("نصب یا به‌روزرسانی "+d.label).setMessage("صفحه رسمی Google Play باز می‌شود. صاحب گوشی نصب را تأیید می‌کند. پس از بازگشت، جارویس وجود برنامه را دوباره بررسی می‌کند.").setNegativeButton("لغو",(dialog,w)->{installDialogOpen=false;getPreferences(MODE_PRIVATE).edit().putString(pendingKey(d),"denied").apply();advanceSetup();}).setOnCancelListener(dialog->{installDialogOpen=false;getPreferences(MODE_PRIVATE).edit().putString(pendingKey(d),"denied").apply();advanceSetup();}).setPositiveButton("باز کردن فروشگاه",(dialog,w)->{
   installDialogOpen=false;
   if(!active)return;
   getPreferences(MODE_PRIVATE).edit().putString(pendingKey(d),"attempted").commit();
   try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(d.market())).setPackage(STORE));}
   catch(ActivityNotFoundException|SecurityException e){officialPage(d.store());}
  }).show();
 }
 private void openApp(SetupPlan.Dependency d){
  Intent i=getPackageManager().getLaunchIntentForPackage(d.pkg);
  if(i==null){refresh();return;}launch(i);
 }
 private void refresh(){
  if(details==null||githubTasks==null)return;
  details.removeAllViews();
  boolean arm=java.util.Arrays.asList(Build.SUPPORTED_ABIS).contains("arm64-v8a");
  label(details,"اندروید: "+Build.VERSION.RELEASE+" / API "+Build.VERSION.SDK_INT+" | ARM64: "+(arm?"دارد":"ندارد")+"\n"+PhoneActions.storage(this));
  label(details,PhoneActions.connection(this));
  boolean speech=false;
  try{speech=Build.VERSION.SDK_INT>=31&&SpeechRecognizer.isOnDeviceRecognitionAvailable(this);}catch(RuntimeException ignored){}
  label(details,"تشخیص گفتار روی دستگاه: "+(speech?"موتور موجود؛ فارسی و عملکرد هنوز آزمون نشده":"موتور محلی موجود نیست"));
  label(details,"مجوز میکروفون: "+(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED?"اعطا شده":"اعطا نشده"));
  if(Build.VERSION.SDK_INT>=33)label(details,"مجوز اعلان: "+(checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED?"اعطا شده":"اعطا نشده"));
  for(SetupPlan.Dependency d:SetupPlan.Dependency.values()){
   boolean installed=launchable(this,d);
   SetupPlan.Status st=SetupPlan.status(d,githubTasks.isChecked(),installed,false,false);
   if(st==SetupPlan.Status.NOT_REQUIRED){label(details,d.label+": برای قابلیت فعلی اجباری نیست.");continue;}
   label(details,"\n"+d.label+": "+(installed?"برنامه قابل اجراست؛ ورود و مجوز سرویس هنوز تأیید نشده":"برنامه پیدا نشد یا قابل اجرا نیست"));
   button(details,installed?"بررسی به‌روزرسانی "+d.label:"نصب رسمی "+d.label,()->install(d));
   if(installed)button(details,"باز کردن "+d.label,()->openApp(d));
   button(details,"ورود به حساب "+d.label,()->officialPage(d.login));
   if(d==SetupPlan.Dependency.GITHUB){
    label(details,"اگر حساب GitHub ندارد، در صفحه رسمی ثبت‌نام، Continue with Google را انتخاب کند و حساب گوگل خودش را تأیید کند. ورود به حساب به تنهایی مجوز دسترسی به مخازن نیست. در ChatGPT از Settings > Plugins > GitHub اتصال را تأیید و فقط مخازن لازم را انتخاب کن. افزونه عادی GitHub برای خواندن است؛ تغییر کد و ارسال به مخزن نیازمند ابزار اجرایی مجاز مانند Codex و آزمون جداگانه است.");
    button(details,"ساخت حساب GitHub با Google یا ایمیل",()->officialPage(d.signup));
    button(details,"راهنمای اتصال GitHub به ChatGPT",()->officialPage("https://help.openai.com/en/articles/11145903-connecting-github-to-chatgpt"));
   }
  }
  if(result!=null)result.setText("بررسی محلی انجام شد. هیچ نصب، ثبت‌نام، اتصال حساب یا آزمون سرویس واقعی از روی وجود برنامه تأیید نمی‌شود. آزمون نهایی دسترسی هنوز لازم است.");
 }
 private void modelResult(String text){
  if(!active)return;
  speechModel.setText(text);downloadModel.setEnabled(speechSetup.downloadable());
 }
 @Override protected void onResume(){super.onResume();active=true;autoRunning=getPreferences(MODE_PRIVATE).getBoolean("auto_setup",false);refresh();speechSetup.check(this::modelResult);advanceSetup();}
 @Override protected void onPause(){active=false;speechSetup.close();downloadModel.setEnabled(false);super.onPause();}
 @Override protected void onDestroy(){speechSetup.close();super.onDestroy();}
}
