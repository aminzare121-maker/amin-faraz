package com.amin.v15.tunnelreview;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.view.View;
import android.widget.*;

/** Explicit foreground handoff to the official ChatGPT Android application.
 * No MCP transfer, background upload, stored grants, or arbitrary target. */
public final class FileShareActivity extends ProtectedReviewActivity {
 private static final int PICK=92;
 private boolean active,picking,registered;
 private Uri pending;
 private String mime,displayName;
 private long selectionGeneration;
 private TextView status;
 private Button release;
 private final BroadcastReceiver locked=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){if(Intent.ACTION_SCREEN_OFF.equals(i.getAction())){clear();finish();}}};
 private boolean unlocked(){
  KeyguardManager km=getSystemService(KeyguardManager.class);
  return permitValid()&&active&&!isFinishing()&&km!=null&&!km.isDeviceLocked()&&!km.isKeyguardLocked();
 }
 static Intent pickerIntent(){
  return new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
   .putExtra(Intent.EXTRA_MIME_TYPES,FileSharePolicy.TYPES.toArray(new String[0])).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
 }
 static Intent shareIntent(Uri uri,String type){
  if(uri==null||!FileSharePolicy.permits(uri.getScheme(),uri.getAuthority(),type,true))throw new IllegalArgumentException("invalid file");
  Intent intent=new Intent(Intent.ACTION_SEND).setPackage(FileSharePolicy.TARGET).setType(type)
   .putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
  intent.setClipData(ClipData.newRawUri("Selected document",uri));
  return intent;
 }
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);if(!permitValid())return;
  getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
  ScrollView scroll=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
  int pad=(int)(16*getResources().getDisplayMetrics().density);l.setPadding(pad,pad,pad,pad);scroll.addView(l);setContentView(scroll);
  TextView info=new TextView(this);info.setText("ارسال فایل یا عکس انتخابی به ChatGPT\nفقط فایل محلی را خودت انتخاب کن. پس از تأیید جداگانه، فایل با مجوز موقت خواندن به برنامه رسمی ChatGPT تحویل داده می‌شود. از داخل ChatGPT تصمیم نهایی ارسال را بگیر. اطلاعات بانکی، رمزها یا فایل دیگران بدون رضایت را انتخاب نکن. جارویس فایل را نمی‌خواند، ذخیره یا در پس‌زمینه ارسال نمی‌کند.");l.addView(info);
  Button choose=new Button(this);choose.setText("انتخاب یک فایل یا عکس");l.addView(choose);
  release=new Button(this);release.setText("تأیید جداگانه و تحویل به ChatGPT");release.setEnabled(false);l.addView(release);
  status=new TextView(this);status.setText("هیچ فایل انتخاب نشده است.");l.addView(status);
  Button cancel=new Button(this);cancel.setText("لغو و بازگشت");l.addView(cancel);cancel.setOnClickListener(v->{clear();finish();});
  choose.setOnClickListener(v->{if(!unlocked()||picking)return;clear();picking=true;try{startActivityForResult(pickerIntent(),PICK);}catch(RuntimeException e){picking=false;status.setText("فایل‌خوان رسمی در دسترس نیست.");}});
  release.setOnClickListener(v->{if(!unlocked()||pending==null)return;
   final Uri exact=pending;final String exactType=mime,exactName=displayName;final long ticket=selectionGeneration;
   new AlertDialog.Builder(this).setTitle("همین فایل انتخابی به ChatGPT تحویل داده شود؟").setMessage("نام فایل: "+displayName+"\nنوع فایل: "+exactType+"\nاین اقدام ممکن است فایل را برای ارسال در برنامه ChatGPT آماده کند. فقط با رضایت خودت ادامه بده.")
    .setNegativeButton("لغو",null).setPositiveButton("تأیید تحویل",(dialog,w)->handoff(exact,exactType,exactName,ticket)).show();
  });
  IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);
  if(Build.VERSION.SDK_INT>=33)registerReceiver(locked,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(locked,f);
  registered=true;
 }
 private void clear(){selectionGeneration++;pending=null;mime=null;displayName=null;picking=false;if(release!=null)release.setEnabled(false);}
 @Override protected void onActivityResult(int code,int result,Intent data){
  super.onActivityResult(code,result,data);
  if(code!=PICK||!picking)return;
  if(!permitValid()){clear();finish();return;}
  picking=false;
  Uri uri=result==RESULT_OK&&data!=null?data.getData():null;
  try{
   if(uri==null||!DocumentsContract.isDocumentUri(this,uri)||data==null||(data.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION)==0){clear();status.setText("فایل معتبر انتخاب نشد.");return;}
   String type=getContentResolver().getType(uri);
   if(!FileSharePolicy.permits(uri.getScheme(),uri.getAuthority(),type,true)){clear();status.setText("این منبع یا نوع فایل مجاز نیست.");return;}
   String name=selectedName(uri);
   if(name==null){clear();status.setText("نام فایل قابل بررسی نیست؛ تحویل انجام نمی‌شود.");return;}
   displayName=name;selectionGeneration++;
   pending=uri;mime=type;release.setEnabled(true);status.setText("فایل انتخاب‌شده: "+displayName+"\nنوع: "+type+"\nهنوز تحویل یا ارسال نشده است.");
  }catch(RuntimeException e){clear();status.setText("بررسی فایل ناموفق بود.");}
 }
 private String selectedName(Uri uri){
  try(android.database.Cursor row=getContentResolver().query(uri,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){
   if(row!=null&&row.moveToFirst()){String name=row.getString(0);if(name!=null&&!name.trim().isEmpty())return FolderRules.safeLabel(name);}
  }
  return null;
 }
 private void handoff(Uri selected,String type,String name,long ticket){
  if(!unlocked()||pending==null||ticket!=selectionGeneration||!selected.equals(pending)||!type.equals(mime)||!java.util.Objects.equals(name,displayName))return;
  clear();
  try{
   if(checkUriPermission(selected,android.os.Process.myPid(),android.os.Process.myUid(),Intent.FLAG_GRANT_READ_URI_PERMISSION)!=android.content.pm.PackageManager.PERMISSION_GRANTED)throw new SecurityException("read grant missing");
   if(!DocumentsContract.isDocumentUri(this,selected)||!FileSharePolicy.sameMetadata(type,name,getContentResolver().getType(selected),selectedName(selected))||!unlocked()){status.setText("مشخصات فایل یا مجوز تغییر کرده است؛ تحویل انجام نشد.");return;}
   startActivity(shareIntent(selected,type));status.setText("درخواست تحویل به برنامه رسمی ثبت شد؛ ارسال در گفتگو تأیید نشده است.");}
  catch(RuntimeException e){status.setText("ChatGPT این نوع اشتراک را نپذیرفت یا نصب نیست؛ فایل ارسال نشد.");}
 }
 @Override protected void onResume(){super.onResume();active=permitValid();}
 @Override protected void onPause(){active=false;if(!picking)clear();super.onPause();}
 @Override protected void onStop(){if(!picking)finish();super.onStop();}
 @Override protected void onDestroy(){active=false;clear();if(registered)unregisterReceiver(locked);super.onDestroy();}
}
