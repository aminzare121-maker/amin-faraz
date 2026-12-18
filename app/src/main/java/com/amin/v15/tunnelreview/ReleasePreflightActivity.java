package com.amin.v15.tunnelreview;

import android.app.KeyguardManager;
import android.os.Bundle;
import android.view.View;
import android.widget.*;

/** Explicit owner-started group of local diagnostics for the staged install. */
public final class ReleasePreflightActivity extends ProtectedReviewActivity {
 private volatile boolean active;
 private volatile Thread worker;
 private volatile PreflightRunGate currentRun;
 private void cancelRun(){PreflightRunGate gate=currentRun;if(gate!=null)gate.cancel();Thread t=worker;if(t!=null)t.interrupt();}
 private boolean current(PreflightRunGate gate){return gate==currentRun&&gate.active()&&permitted();}
 private TextView status,report;
 private Button run;
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);if(!permitValid()||isFinishing())return;
  ScrollView sc=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(20,20,20,20);l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);sc.addView(l);setContentView(sc);
  TextView title=new TextView(this);title.setText("GOAL تکمیل پس از نصب");title.setTextSize(22);l.addView(title);
  status=new TextView(this);status.setText("پیش‌آزمون گروهی فقط محلی، بدون انتقال داده، تماس، پرداخت یا روشن کردن میکروفون. خروج از صفحه آزمون را متوقف می‌کند؛ هدف اصلی و رسید قبلی محفوظ‌اند.");l.addView(status);
  run=new Button(this);run.setText("اجرای گروهی پیش‌آزمون‌ها");l.addView(run);run.setOnClickListener(v->execute(false));
  Button restore=new Button(this);restore.setText("بازیابی رسید همین نسخه");l.addView(restore);restore.setOnClickListener(v->execute(true));
  Button stop=new Button(this);stop.setText("توقف پیش‌آزمون");l.addView(stop);stop.setOnClickListener(v->{cancelRun();status.setText("توقف درخواست شد؛ رسید قبلی در صورت اعتبار محفوظ است.");});
  Button back=new Button(this);back.setText("بازگشت به بخش‌های اجرایی جارویس");l.addView(back);back.setOnClickListener(v->finish());
  report=new TextView(this);report.setText(ReleaseCompletionPlan.remainingText());l.addView(report);
 }
 private boolean permitted(){KeyguardManager k=getSystemService(KeyguardManager.class);return active&&permitValid()&&!isFinishing()&&k!=null&&!k.isDeviceLocked()&&!k.isKeyguardLocked()&&!Thread.currentThread().isInterrupted();}
 private void execute(boolean restore){
  if(!permitted()||worker!=null)return;
  final PreflightRunGate gate=new PreflightRunGate();currentRun=gate;
  run.setEnabled(false);status.setText("در حال بررسی نسخه نصب‌شده...");
  worker=new Thread(()->{
   try{
    String result=restore?ReleasePreflight.previous(this):ReleasePreflight.run(this,()->current(gate),msg->runOnUiThread(()->{if(current(gate))status.setText(msg);}));
    String view=ReleasePreflight.render(result);
    runOnUiThread(()->{if(current(gate)){report.setText(view);status.setText(result.isEmpty()?"رسید معتبر همین نسخه موجود نیست.":"رسید محلی؛ پذیرش نهایی هنوز باز است.");}});
   }catch(Exception e){runOnUiThread(()->{if(current(gate))status.setText("آزمون کامل نشد؛ نتیجه قبلی در صورت اعتبار محفوظ است.");});}
   finally{runOnUiThread(()->{if(currentRun==gate){currentRun=null;worker=null;if(active&&permitValid())run.setEnabled(true);}});}
  },"jarvis-release-preflight");worker.start();
 }
 @Override protected void onResume(){super.onResume();active=permitValid();if(run!=null)run.setEnabled(active&&worker==null);}
 @Override protected void onPause(){active=false;cancelRun();super.onPause();}
 @Override protected void onDestroy(){active=false;cancelRun();super.onDestroy();}
}
