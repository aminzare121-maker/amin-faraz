package com.amin.v15.tunnelreview;
import android.app.*;
import android.os.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
public final class PhoneGoalActivity extends ProtectedReviewActivity {
 private volatile boolean active;
 private final AtomicBoolean running=new AtomicBoolean();
 private volatile Thread worker;
 private TextView status;private EditText plan;
 private final Handler h=new Handler(Looper.getMainLooper());
 private volatile long generation;
 private boolean permitted(){KeyguardManager k=getSystemService(KeyguardManager.class);return active&&running.get()&&permitValid()&&!isFinishing()&&k!=null&&!k.isDeviceLocked()&&!k.isKeyguardLocked();}
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);if(!permitValid())return;
  ScrollView sc=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(1);sc.addView(l);setContentView(sc);
  TextView info=new TextView(this);info.setText("GOAL محلی V15: یک فرمان برای تمام بررسی‌های مجاز؛ اجرای موازی، حداکثر دو تلاش برای مرحله خواندنی، بدون ارسال فایل، عکس، فیلم یا دسترسی بانکی. این نسخه تنها مراحل تشخیصی مشخص را اجرا می‌کند، نه پروژه آزاد ChatGPT. هنگام خروج یا قفل متوقف می‌شود.");l.addView(info);
  plan=new EditText(this);plan.setText("DEVICE,BATTERY,STORAGE,NETWORK,APPS");l.addView(plan);
  status=new TextView(this);status.setText("آماده اجرای هدف");l.addView(status);
  Button start=new Button(this);start.setText("GOAL اجرا — همه مراحل");l.addView(start);start.setOnClickListener(v->startGoal());
  Button stop=new Button(this);stop.setText("توقف فوری GOAL");l.addView(stop);stop.setOnClickListener(v->stopGoal());
 }
 private void startGoal(){
  if(!active||!permitValid()||running.get())return;
  final List<OwnerRecipe.Step> steps;
  try{steps=OwnerRecipe.parse(plan.getText().toString());}catch(Exception e){status.setText("مراحل نامعتبر");return;}
  if(!running.compareAndSet(false,true))return;
  final long ticket=++generation;
  status.setText("هدف فعال؛ "+steps.size()+" مرحله مستقل");
  worker=new Thread(()->{
   try{
    var receipts=PhoneGoal.run(steps,()->ticket==generation&&permitted(),s->switch(s){
     case DEVICE->PhoneActions.status(this);
     case BATTERY->{String value=PhoneActions.battery(this);if(!value.matches("شارژ باتری: (?:100|[1-9]?[0-9])٪"))throw new IllegalStateException();yield value;}
     case STORAGE->PhoneActions.storage(this);
     case NETWORK->PhoneActions.connection(this);
     case APPS->PhoneActions.appState(this,SetupPlan.Dependency.CHATGPT)+" / "+PhoneActions.appState(this,SetupPlan.Dependency.GITHUB);
    },r->h.post(()->{if(ticket==generation&&permitted())status.append("\n"+r.step()+" | "+r.state()+" | "+r.attempts()+"\n"+r.value());}));
    h.post(()->{if(ticket!=generation)return;if(permitted())status.append(PhoneGoal.complete(steps,receipts)?"\nتمام بررسی‌های این هدف انجام شدند؛ رفع خرابی یا اتصال زنده اثبات نشده.":"\nهدف مسدود یا متوقف است؛ نتیجه کامل نیست.");running.set(false);worker=null;});
   }catch(Exception e){h.post(()->{if(ticket==generation){running.set(false);worker=null;status.append("\nهدف کامل تأیید نشد.");}});}
  },"jarvis-phone-goal");worker.start();
 }
 private void stopGoal(){generation++;running.set(false);Thread t=worker;worker=null;if(t!=null)t.interrupt();if(status!=null)status.setText("هدف متوقف شد؛ عملیات جدید مجاز نیست.");}
 @Override protected void onResume(){super.onResume();active=permitValid();}
 @Override protected void onPause(){active=false;stopGoal();super.onPause();}
 @Override protected void onDestroy(){stopGoal();super.onDestroy();}
}
