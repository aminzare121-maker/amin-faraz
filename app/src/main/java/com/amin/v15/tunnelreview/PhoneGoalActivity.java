package com.amin.v15.tunnelreview;
import android.app.*;
import android.os.*;
import android.widget.*;
import java.util.*;

public final class PhoneGoalActivity extends ProtectedReviewActivity {
 private TextView status;private EditText plan;
 private Button start,resume;
 private boolean active;
 private final Handler h=new Handler(Looper.getMainLooper());
 private final Runnable refresh=new Runnable(){public void run(){render();if(active)h.postDelayed(this,500L);}};
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);if(!permitValid())return;
  ScrollView sc=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(1);sc.addView(l);setContentView(sc);
  TextView info=new TextView(this);info.setText("GOAL محلی V15: یک مجوز برای همه مراحل خواندنی انتخابی، اجرای موازی و تلاش مجدد. سرویس با اعلان و دکمه توقف هنگام ترک این صفحه ادامه دارد؛ بدون سقف زمانی ثابت، تا پایان هدف، قفل یا توقف مالک. رسید هر مرحله در حافظه خصوصی ذخیره می‌شود. بعد از قطع کامل فرایند یا لغو مجوز، فقط با انتخاب ادامه و مجوز معتبر مراحل باقی‌مانده اجرا می‌شوند. بدون بانک، ارسال فایل، عکس، فیلم یا فرمان آزاد ChatGPT.");l.addView(info);
  plan=new EditText(this);plan.setSaveEnabled(false);plan.setText("DEVICE,BATTERY,STORAGE,NETWORK,APPS");l.addView(plan);
  status=new TextView(this);l.addView(status);
  start=new Button(this);start.setText("GOAL جدید — اجرای همه مراحل");l.addView(start);start.setOnClickListener(v->launch(false));
  resume=new Button(this);resume.setText("ادامه آخرین هدف ناتمام");l.addView(resume);resume.setOnClickListener(v->launch(true));
  Button stop=new Button(this);stop.setText("توقف فوری GOAL");l.addView(stop);stop.setOnClickListener(v->{PhoneGoalService.cancel(this);render();});
 }
 private void render(){
  if(!active||!permitValid())return;
  GoalCheckpoint.Saved saved=PhoneGoalService.checkpoint(this);
  boolean running=PhoneGoalService.active();
  start.setEnabled(!running);resume.setEnabled(!running&&saved!=null&&saved.phase()!=GoalCheckpoint.Phase.COMPLETE);
  StringBuilder s=new StringBuilder(PhoneGoalService.status());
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
