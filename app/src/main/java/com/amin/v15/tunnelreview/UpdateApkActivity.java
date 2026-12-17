package com.amin.v15.tunnelreview;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.widget.*;
import java.io.*;

public final class UpdateApkActivity extends ProtectedReviewActivity {
 private static final int PICK=891;
 private static final long MAX_BYTES=512L*1024*1024;
 private TextView status;private Button install;
 private volatile boolean active;
 private File candidate;private String digest;
 private UpdateIdentity.Identity identity;
 private Thread worker;
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);if(!permitValid()||isFinishing())return;
  LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(20,20,20,20);l.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);
  ScrollView sc=new ScrollView(this);sc.addView(l);setContentView(sc);
  status=new TextView(this);status.setText("فقط APK به‌روزرسانی همین جارویس. نام بسته، امضای نسخه نصب‌شده و افزایش نسخه بررسی می‌شوند. هیچ APK دیگری نصب نمی‌شود.");l.addView(status);
  Button pick=new Button(this);pick.setText("انتخاب APK محلی");l.addView(pick);pick.setOnClickListener(v->{if(active&&permitValid()&&worker==null)startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/vnd.android.package-archive").addCategory(Intent.CATEGORY_OPENABLE),PICK);});
  install=new Button(this);install.setText("تحویل همین نسخه به نصب‌کننده رسمی اندروید");install.setEnabled(false);l.addView(install);install.setOnClickListener(v->confirm());
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request!=PICK||result!=RESULT_OK||data==null||data.getData()==null||!permitValid()||worker!=null)return;
  Uri uri=data.getData();if(!"content".equals(uri.getScheme()))return;
  if(candidate!=null)candidate.delete();candidate=null;digest=null;identity=null;install.setEnabled(false);
  status.setText("بررسی APK انتخابی در فضای خصوصی...");
  worker=new Thread(()->{
   File staged=null;
   try{
    File dir=new File(getCacheDir(),"verified-updates");if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException();
    staged=File.createTempFile("update-",".apk",dir);
    try(InputStream in=getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(staged)){
     if(in==null)throw new IOException();
     byte[] buf=new byte[65536];long total=0;int n;
     while((n=in.read(buf))!=-1){if(Thread.currentThread().isInterrupted()||!permitValid()||(total+=n)>MAX_BYTES)throw new IOException();out.write(buf,0,n);}
     out.getFD().sync();
    }
    var next=UpdateIdentity.validate(this,staged);String sha=UpdateIdentity.sha(staged);File ready=staged;
    runOnUiThread(()->{
     worker=null;if(!permitValid()||isFinishing()||isDestroyed()){ready.delete();return;}
     candidate=ready;digest=sha;identity=next;status.setText("بسته: "+next.pkg()+"\nنسخه: "+next.version()+"\nSHA-256: "+sha+"\nامضا با نسخه نصب‌شده مطابقت دارد؛ نصب هنوز انجام نشده.");install.setEnabled(true);
    });staged=null;
   }catch(Exception e){if(staged!=null)staged.delete();runOnUiThread(()->{worker=null;if(!isDestroyed()){status.setText("APK رد شد یا قابل بررسی نبود؛ بسته، امضا و نسخه باید منطبق باشند.");}});}
  },"jarvis-update-verify");worker.start();
 }
 private void confirm(){
  if(!active||!permitValid()||candidate==null||identity==null||digest==null||worker!=null)return;
  if(!getPackageManager().canRequestPackageInstalls()){
   status.setText("اندروید اجازه نصب از این برنامه را نداده است. در صورت تمایل مالک، مجوز نصب را از تنظیمات رسمی اندروید فعال کند یا فایل را دستی نصب کند. هیچ تنظیمی تغییر نکرده.");return;
  }
  final File exact=candidate;final String hash=digest;final UpdateIdentity.Identity next=identity;
  new AlertDialog.Builder(this).setTitle("تأیید همین APK").setMessage("نسخه "+next.version()+"\n"+hash+"\nفقط نصب‌کننده سیستم فایل را دریافت می‌کند. تأیید نهایی اندروید لازم است.").setNegativeButton("لغو",null).setPositiveButton("باز کردن نصب‌کننده",(d,w)->{
   if(!active||!permitValid()||candidate!=exact)return;install.setEnabled(false);
   worker=new Thread(()->{
    try{
     if(!hash.equals(UpdateIdentity.sha(exact))||!next.equals(UpdateIdentity.validate(this,exact)))throw new SecurityException();
     runOnUiThread(()->{worker=null;if(!active||!permitValid()||candidate!=exact)return;
      try{
       Intent probe=new Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("content://"+getPackageName()+".verifiedupdate/probe"),"application/vnd.android.package-archive");
       ResolveInfo chosen=null;
       for(ResolveInfo ri:getPackageManager().queryIntentActivities(probe,PackageManager.MATCH_DEFAULT_ONLY|PackageManager.MATCH_SYSTEM_ONLY)){
        if(ri.activityInfo!=null&&ri.activityInfo.exported&&(ri.activityInfo.applicationInfo.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))!=0){chosen=ri;break;}
       }
       if(chosen==null)throw new SecurityException();
       Uri u=UpdateApkProvider.stage(this,exact,chosen.activityInfo.applicationInfo.uid);
       Intent intent=new Intent(Intent.ACTION_VIEW).setDataAndType(u,"application/vnd.android.package-archive").setClassName(chosen.activityInfo.packageName,chosen.activityInfo.name).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
       intent.setClipData(ClipData.newRawUri("verified Jarvis APK",u));
       startActivity(intent);candidate=null;digest=null;identity=null;status.setText("درخواست نصب به اندروید تحویل داده شد؛ موفقیت نصب هنوز تأیید نشده.");
      }catch(Exception ex){UpdateApkProvider.revoke(this);candidate=null;digest=null;identity=null;status.setText("نصب‌کننده رسمی در دسترس نبود؛ نصب انجام نشد.");}
     });
    }catch(Exception e){runOnUiThread(()->{worker=null;if(!isDestroyed())status.setText("اعتبار APK تغییر کرده؛ نصب متوقف شد.");});}
   },"jarvis-update-recheck");worker.start();
  }).show();
 }
 @Override protected void onResume(){super.onResume();active=permitValid();}
 @Override protected void onPause(){active=false;super.onPause();}
 @Override protected void onDestroy(){active=false;if(worker!=null)worker.interrupt();if(candidate!=null)candidate.delete();super.onDestroy();}
}
