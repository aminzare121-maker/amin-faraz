package com.amin.v15.tunnelreview;
import android.app.*;
import android.os.*;
import android.widget.*;
import java.util.*;

public final class PhoneGoalActivity extends ProtectedReviewActivity {
 private TextView status;private EditText plan;
 private Button start,resume,project,projectResume;
 private EditText projectSpec,goalText;
 private Button planner,viewProject,reviseProject;
 private CheckBox testJs;
 private boolean active;
 private final Handler h=new Handler(Looper.getMainLooper());
 private final Runnable refresh=new Runnable(){public void run(){render();if(active)h.postDelayed(this,500L);}};
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);if(!permitValid())return;
  ScrollView sc=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(1);sc.addView(l);setContentView(sc);
  TextView info=new TextView(this);info.setText("GOAL محلی V15: یک مجوز برای همه مراحل خواندنی انتخابی، اجرای موازی و تلاش مجدد. سرویس با اعلان و دکمه توقف هنگام ترک این صفحه ادامه دارد؛ بدون سقف زمانی ثابت، تا پایان هدف یا توقف مالک. با خاموش شدن نمایشگر فقط ساخت فایل‌های خصوصی و آزمون محلی منطق ادامه دارد؛ ارتباط بیرونی و بررسی اطلاعات گوشی متوقف می‌شود. رسید هر مرحله در حافظه خصوصی ذخیره می‌شود. پروژه محلی در صورت توقف سیستمی یا روشن‌شدن گوشی از وضعیت معتبر بازیابی می‌شود؛ توقف مالک اجرای خودکار را لغو می‌کند. ارتباط بیرونی نیازمند نشست مجاز است. بدون بانک، ارسال فایل، عکس، فیلم یا فرمان آزاد ChatGPT.");l.addView(info);
  plan=new EditText(this);plan.setSaveEnabled(false);plan.setText("DEVICE,BATTERY,STORAGE,NETWORK,APPS");l.addView(plan);
  status=new TextView(this);l.addView(status);
  start=new Button(this);start.setText("GOAL جدید — اجرای همه مراحل");l.addView(start);start.setOnClickListener(v->launch(false));
  resume=new Button(this);resume.setText("ادامه آخرین هدف ناتمام");l.addView(resume);resume.setOnClickListener(v->launch(true));
  TextView pi=new TextView(this);pi.setText("هدف پروژه محلی: فهرست فایل‌ها و محتوای مورد تأیید مالک را وارد کنید. ساخت و بازخوانی موازی فایل‌های جدید و گزارش SHA-256؛ بدون اجرای کد یا انتقال داده.");l.addView(pi);
  projectSpec=new EditText(this);projectSpec.setSaveEnabled(false);projectSpec.setMinLines(4);projectSpec.setHint("=== README.md ===\nمتن پروژه\n=== Main.java ===\nکد مورد تأیید");l.addView(projectSpec);
  testJs=new CheckBox(this);testJs.setText("اجرای آزمون منطق JS در فرایند جداگانه — main.js + goal-tests.json");testJs.setChecked(false);l.addView(testJs);
  project=new Button(this);project.setText("اجرای کامل پروژه محلی");l.addView(project);project.setOnClickListener(v->launchProject());
  TextView ai=new TextView(this);ai.setText("هدف آزاد کوچک: متن غیرحساس را برای طرح فایل‌ها به نشست GOAL در مرورگر داخلی بفرست. دریافت طرح معتبر، ایجاد و بررسی فایل‌ها خودکار است. ابتدا یک بار نشست GOAL پروژه را در گفتگوی مجاز مرورگر فعال کن.");l.addView(ai);
  goalText=new EditText(this);goalText.setSaveEnabled(false);goalText.setHint("مثلاً ساخت یک برنامه محاسبه‌گر ساده با توضیح");l.addView(goalText);
  Button restore=new Button(this);restore.setText("بازیابی متن هدف ناتمام");l.addView(restore);restore.setOnClickListener(v->{
   if(!active||!permitValid()||PhoneGoalService.active())return;
   var prior=PhoneGoalService.pendingObjective(this);
   if(prior!=null){goalText.setText(prior.text());testJs.setChecked(prior.testJs());status.setText("هدف محفوظ بازیابی شد؛ همان نشست مجاز را متصل کنید.");}
  });
  planner=new Button(this);planner.setText("GOAL از یک دستور — ساخت پروژه متنی");l.addView(planner);planner.setOnClickListener(v->launchPlanner());
  projectResume=new Button(this);projectResume.setText("ادامه پروژه محلی ناتمام با همان فایل‌ها");l.addView(projectResume);projectResume.setOnClickListener(v->resumeProject());
  reviseProject=new Button(this);reviseProject.setText("اصلاح کد پروژه ناموفق و آزمون مجدد همان معیارها");l.addView(reviseProject);reviseProject.setOnClickListener(v->revisePending());
  viewProject=new Button(this);viewProject.setText("مشاهده آخرین پروژه تأییدشده در گوشی");l.addView(viewProject);viewProject.setOnClickListener(v->reviewProject());
  Button stop=new Button(this);stop.setText("توقف فوری GOAL");l.addView(stop);stop.setOnClickListener(v->{PhoneGoalService.cancel(this);render();});
 }
 private void render(){
  if(!active||!permitValid())return;
  GoalCheckpoint.Saved saved=PhoneGoalService.checkpoint(this);
  boolean running=PhoneGoalService.active();
  var unfinished=PhoneGoalService.pendingProject(this);
  viewProject.setEnabled(!running&&!PhoneGoalService.lastProject(this).isEmpty());planner.setEnabled(!running&&unfinished==null);project.setEnabled(!running&&unfinished==null);projectResume.setEnabled(!running&&unfinished!=null);reviseProject.setEnabled(!running&&unfinished!=null&&unfinished.testJs()&&GoalProject.fileText(unfinished,"goal-tests.json")!=null);start.setEnabled(!running);resume.setEnabled(!running&&saved!=null&&saved.phase()!=GoalCheckpoint.Phase.COMPLETE);
  StringBuilder s=new StringBuilder(PhoneGoalService.status());
  if(ProjectBilling.enabled(this)&&!ProjectBilling.allows(this))s.append("\\nاعتبار روزانه پروژه فعال نیست؛ فایل‌ها و هدف حذف نمی‌شوند.");
  String reason=PhoneGoalService.repairDecision(this);if(!reason.isEmpty())s.append("\\nمسیر آخر خوداصلاحی: ").append(reason);
  var objective=PhoneGoalService.pendingObjective(this);
  if(objective!=null&&unfinished==null&&!running)s.append("\\nهدف متنی ناتمام محفوظ است؛ بازیابی نشست مجاز برای ارسال دوباره لازم است.");
  if(unfinished!=null)s.append("\nپروژه محلی ناتمام: ").append(unfinished.id()).append(" | ").append(unfinished.files().size()).append(" فایل");
  if(saved!=null){
   s.append("\nشناسه: ").append(saved.id()).append("\nرسید معتبر: ").append(saved.verified().size()).append(" / ").append(saved.plan().size());
   for(var step:saved.plan()){
    s.append("\n").append(step).append(saved.verified().contains(step)?" | تأیید شده":" | باقی مانده");
    String detail=PhoneGoalService.detail(saved.id(),step);if(!detail.isEmpty())s.append("\n").append(detail);
   }
   s.append("\n").append(saved.phase()==GoalCheckpoint.Phase.COMPLETE?"تمام بررسی‌ها ثبت شده‌اند؛ نه اثبات رفع خرابی.":running?"در حال اجرا":"ناتمام؛ مجوز اجرا ذخیره نشده است.");
  }
  status.setText(s.toString());
 }
 private void reviewProject(){
  if(!active||!permitValid()||PhoneGoalService.active())return;
  try{
   String id=PhoneGoalService.lastProject(this);
   String pin=PhoneGoalService.lastManifest(this,id);
   String report=GoalProject.review(new java.io.File(getFilesDir(),"goal-projects").toPath(),id,pin.isEmpty()?null:pin);
   if(pin.isEmpty())report="رسید هش مستقل برای این خروجی قدیمی ثبت نشده است.\n"+report;
   String receipt=PhoneGoalService.lastTestReceipt(this,id);
   report="رسید آزمون منطق: "+(receipt.isEmpty()?"ثبت نشده":receipt)+"\n"+report;
   if(!active||!permitValid())return;
   TextView preview=new TextView(this);preview.setText(report);preview.setTextIsSelectable(false);
   ScrollView sc=new ScrollView(this);sc.addView(preview);
   var dialog=new AlertDialog.Builder(this).setTitle("خروجی محلی — هش فایل‌ها مجدداً بررسی شد").setView(sc).setPositiveButton("بستن",null).create();
   dialog.show();if(dialog.getWindow()!=null)dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
  }catch(Exception e){new AlertDialog.Builder(this).setMessage("صحت خروجی تأیید نشد؛ نمایش داده نشد.").setPositiveButton("بستن",null).show();}
 }
 private void launchPlanner(){
  if(!active||!permitValid()||PhoneGoalService.active()||PhoneGoalService.pendingProject(this)!=null)return;
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},91);return;}
  final boolean runTests=testJs.isChecked();
  final String input=goalText.getText().toString();
  final String exact=runTests&&!input.contains("goal-tests.json با cases شامل args و expected")?input+"\nبرای آزمون محلی منطق، main.js با تابع solve و goal-tests.json با cases شامل args و expected (مقادیر ساده JSON) بساز. در صورت نیاز main.alt1.js و main.alt2.js را برای رفع خطای منطق با همان تابع و معیارها اضافه کن. بدون I/O و دسترسی خارجی.":input;
  if(input.isBlank()||exact.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>2048){status.setText("هدف متنی نامعتبر است.");return;}
  if(!PhoneGoalService.hasBoundGoal()){status.setText("ابتدا نشست GOAL را در گفتگوی مشخص مرورگر داخلی فعال کن.");return;}
  new AlertDialog.Builder(this).setTitle("مجوز یک‌باره همین هدف").setMessage("متن زیر به ChatGPT در گفتگوی مجاز ارسال می‌شود:\n"+exact+"\nبدون اطلاعات بانکی یا رمز. فقط ساخت فایل‌های خصوصی"+(runTests?" و آزمون منطق JS و انتخاب خودکار نسخه جایگزین مجاز در محیط جداگانه بدون دسترسی خارجی":"؛ بدون اجرای کد")+"؛ پس از دریافت طرح، پردازش محلی می‌تواند با نمایشگر خاموش ادامه یابد. بدون نصب یا خروج فایل و عکس.").setNegativeButton("لغو",null).setPositiveButton("اجرای هدف",(d,w)->{
   if(!active||!permitValid()||!input.equals(goalText.getText().toString())||runTests!=testJs.isChecked())return;
   boolean launched=false;
   try{
    PhoneGoalService.launchPlanner(this,exact,runTests);launched=true;
    startActivity(new android.content.Intent().setClassName(this,"com.amin.jarvis.browserreview.BrowserActivity").addFlags(android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
   }catch(Exception e){status.setText(launched?"باز کردن مرورگر تأیید نشد؛ هدف در انتظار همان گفتگو محفوظ است.":"شروع هدف تأیید نشد؛ وضعیت قبلی تغییر نکرد.");}
  }).show();
 }
 private void revisePending(){
  if(!active||!permitValid()||PhoneGoalService.active())return;
  var prior=PhoneGoalService.pendingProject(this);
  if(prior==null||!prior.testJs())return;
  String source=GoalProject.fileText(prior,"main.js");
  if(GoalProject.fileText(prior,"goal-tests.json")==null)return;
  if(source==null)source="";
  EditText edit=new EditText(this);edit.setSaveEnabled(false);edit.setMinLines(5);edit.setText(source);
  new AlertDialog.Builder(this).setTitle("اصلاح محلی کد، بدون تغییر آزمون‌های قبلی").setMessage("فقط main.js اصلاح می‌شود؛ همه فایل‌های قبلی و معیارهای پذیرش در نسخه قبلی محفوظ‌اند. هیچ داده‌ای خارج نمی‌شود.").setView(edit).setNegativeButton("لغو",null).setPositiveButton("اصلاح و آزمون",(d,w)->{
   if(!active||!permitValid()||PhoneGoalService.active())return;
   if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},91);return;}
   try{
    var next=PhoneGoalService.revisePending(this,prior.id(),edit.getText().toString());
    PhoneGoalService.launchProject(this,next);
   }catch(Exception e){status.setText("اصلاح یا شروع آزمون تأیید نشد؛ وضعیت قبلی یا نسخه جدید قابل ادامه محفوظ است.");}
  }).show();
 }
 private void resumeProject(){
  if(!active||!permitValid()||PhoneGoalService.active())return;
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},91);return;}
  var spec=PhoneGoalService.pendingProject(this);if(spec==null)return;
  try{PhoneGoalService.launchProject(this,spec);}catch(RuntimeException e){status.setText("ادامه پروژه تأیید نشد.");}
 }
 private void launchProject(){
  if(!active||!permitValid()||PhoneGoalService.active()||PhoneGoalService.pendingProject(this)!=null)return;
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},91);return;}
  try{
   final var spec=GoalProject.parse(UUID.randomUUID().toString(),projectSpec.getText().toString(),testJs.isChecked());
   new AlertDialog.Builder(this).setTitle("مجوز یک‌باره ساخت پروژه محلی").setMessage(spec.files().size()+" فایل جدید در فضای خصوصی جارویس؛ این پردازش محلی غیرحساس حتی با خاموش‌شدن نمایشگر می‌تواند ادامه یابد. مشخصات پروژه تا پایان برای بازیابی در حافظه خصوصی ذخیره می‌شود. رمز یا اطلاعات بانکی وارد نکنید. بدون ارسال فایل و عکس. "+(spec.testJs()?"آزمون محدود منطق JS در محیط جداگانه انجام می‌شود.":"اجرای کد انجام نمی‌شود.")+"").setNegativeButton("لغو",null).setPositiveButton("اجرای تمام مراحل",(d,w)->{
    if(!active||!permitValid())return;
    try{PhoneGoalService.launchProject(this,spec);status.setText("شروع پروژه درخواست شد؛ منتظر رسید.");}catch(RuntimeException e){status.setText("شروع تأیید نشد.");}
   }).show();
  }catch(RuntimeException e){status.setText("طرح پروژه معتبر نیست.");}
 }
 private void launch(boolean continuing){
  if(!active||!permitValid()||PhoneGoalService.active())return;
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},91);status.setText("برای اجرای سرویس قابل توقف، مجوز اعلان اندروید لازم است.");return;}
  try{
   GoalCheckpoint.Saved saved=PhoneGoalService.checkpoint(this);
   List<OwnerRecipe.Step> exact=continuing&&saved!=null?saved.plan():OwnerRecipe.parse(plan.getText().toString());
   if(continuing&&(saved==null||saved.phase()==GoalCheckpoint.Phase.COMPLETE))throw new IllegalStateException();
   if(!continuing&&saved!=null&&saved.phase()!=GoalCheckpoint.Phase.COMPLETE){
    new AlertDialog.Builder(this).setTitle("هدف قبلی ناتمام است").setMessage("هدف جدید جایگزین رسیدهای قبلی می‌شود؛ برای حفظ آن‌ها از ادامه هدف استفاده کن.").setNegativeButton("لغو",null).setPositiveButton("شروع هدف جدید",(d,w)->startExact(exact,false)).show();
   }else startExact(exact,continuing);
  }catch(Exception e){status.setText("هدف معتبر نیست یا شروع نشد.");}
 }
 private void startExact(List<OwnerRecipe.Step> steps,boolean continuing){
  if(!active||!permitValid())return;
  try{PhoneGoalService.launch(this,steps,continuing);status.setText("درخواست شروع سرویس ثبت شد؛ منتظر رسید واقعی.");}catch(RuntimeException e){status.setText("سرویس شروع نشد؛ هدف تأیید نشده است.");}
 }
 @Override protected void onResume(){super.onResume();active=permitValid();h.post(refresh);}
 @Override protected void onPause(){active=false;h.removeCallbacks(refresh);super.onPause();}
 @Override protected void onDestroy(){h.removeCallbacks(refresh);super.onDestroy();}
}
