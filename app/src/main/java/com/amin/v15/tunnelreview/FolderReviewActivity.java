package com.amin.v15.tunnelreview;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;

/** Read-only, foreground, non-recursive local folder inspection. Never persist URI grants
 * or expose the listing to MCP. The owner selects every folder through Android.
 */
public final class FolderReviewActivity extends ProtectedReviewActivity {
 private static final int PICK=91;
 private final Handler h=new Handler(Looper.getMainLooper());
 private TextView status,listing;
 private boolean active,pickerPending,registered;
 private Uri pending;
 private volatile long generation;
 private CancellationSignal queryCancellation;
 private final BroadcastReceiver locked=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){if(Intent.ACTION_SCREEN_OFF.equals(i.getAction())){clear();finish();}}};
 private boolean unlocked(){
  KeyguardManager km=getSystemService(KeyguardManager.class);
  return permitValid()&&active&&!isFinishing()&&km!=null&&!km.isDeviceLocked()&&!km.isKeyguardLocked();
 }
 static Intent pickerIntent(){
  return new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
 }
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);if(!permitValid())return;
  getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
  ScrollView sc=new ScrollView(this);LinearLayout l=new LinearLayout(this);
  l.setOrientation(1);l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
  int pad=(int)(16*getResources().getDisplayMetrics().density);l.setPadding(pad,pad,pad,pad);sc.addView(l);setContentView(sc);
  TextView title=new TextView(this);title.setText("بررسی پوشه و فایل‌های گوشی");title.setTextSize(22);l.addView(title);
  TextView info=new TextView(this);info.setText("پوشه‌ای از حافظه محلی گوشی را خودت انتخاب کن. نام، نوع و حجم موارد داخل همان پوشه (تا ۲۰۰ مورد) فقط در این صفحه نمایش داده می‌شود. بدون خواندن محتوای فایل، بدون حذف، بدون ارسال به ChatGPT و بدون ذخیره مجوز دائمی. پوشه‌های محافظت‌شده اندروید خارج از دسترس هستند.");l.addView(info);
  Button choose=new Button(this);choose.setText("انتخاب پوشه با فایل‌خوان اندروید");l.addView(choose);
  choose.setOnClickListener(v->{if(!unlocked()||pickerPending)return;clear();pickerPending=true;try{startActivityForResult(pickerIntent(),PICK);}catch(RuntimeException e){pickerPending=false;status.setText("فایل‌خوان رسمی در دسترس نیست.");}});
  Button revoke=new Button(this);revoke.setText("پایان بررسی و پاک کردن فهرست");l.addView(revoke);revoke.setOnClickListener(v->clear());
  status=new TextView(this);status.setText("هنوز پوشه‌ای انتخاب نشده است.");l.addView(status);
  listing=new TextView(this);listing.setTextSize(16);l.addView(listing);
  Button back=new Button(this);back.setText("بازگشت");l.addView(back);back.setOnClickListener(v->finish());
  IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);
  if(Build.VERSION.SDK_INT>=33)registerReceiver(locked,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(locked,f);
  registered=true;
 }
 private void clear(){
  generation++;pending=null;pickerPending=false;
  if(queryCancellation!=null){queryCancellation.cancel();queryCancellation=null;}
  if(listing!=null)listing.setText("");
  if(status!=null)status.setText("فهرست پاک شد؛ برای بررسی دوباره پوشه را انتخاب کن.");
 }
 @Override protected void onActivityResult(int code,int result,Intent data){
  super.onActivityResult(code,result,data);
  if(code!=PICK||!pickerPending)return;
  if(!permitValid()){clear();finish();return;}
  pickerPending=false;
  Uri uri=result==RESULT_OK&&data!=null?data.getData():null;
  if(uri==null||!FolderRules.localProvider(uri.getScheme(),uri.getAuthority(),DocumentsContract.isTreeUri(uri))||(data.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION)==0){
   status.setText("پوشه محلی معتبر با مجوز خواندن انتخاب نشد.");return;
  }
  pending=uri;if(active)consume();
 }
 private void consume(){
  if(!unlocked()||pending==null)return;
  Uri tree=pending;pending=null;
  long ticket=++generation;
  if(queryCancellation!=null)queryCancellation.cancel();
  CancellationSignal cancellation=new CancellationSignal();queryCancellation=cancellation;
  listing.setText("");status.setText("در حال بررسی پوشه انتخابی...");
  new Thread(()->{
   ArrayList<String> lines=new ArrayList<>();boolean more=false;String failure=null;
   try{
    String documentId=DocumentsContract.getTreeDocumentId(tree);
    Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,documentId);
    String[] cols={DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE,DocumentsContract.Document.COLUMN_SIZE};
    try(Cursor cursor=getContentResolver().query(children,cols,null,null,null,cancellation)){
     if(cursor==null)throw new IllegalStateException("no cursor");
     while(!cancellation.isCanceled()&&cursor.moveToNext()){
      if(lines.size()>=FolderRules.LIMIT){more=true;break;}
      String name=FolderRules.safeLabel(cursor.getString(0));
      boolean directory=DocumentsContract.Document.MIME_TYPE_DIR.equals(cursor.getString(1));
      long size=cursor.isNull(2)?-1:cursor.getLong(2);
      lines.add((directory?"پوشه: ":"فایل: ")+name+(directory?"":size>=0?" | "+size+" بایت":" | حجم نامشخص"));
     }
    }
   }catch(Exception e){failure="خواندن فهرست ناموفق یا لغو شد.";}
   final String error=failure;final boolean truncated=more;
   h.post(()->{
    if(generation!=ticket||!unlocked()||cancellation.isCanceled())return;
    if(error!=null){status.setText(error);return;}
    status.setText(lines.size()+" مورد"+(truncated?"؛ فهرست محدود شده است.":" در پوشه انتخابی."));
    listing.setText(String.join("\n",lines));
   });
  },"jarvis-local-folder-list").start();
 }
 @Override protected void onResume(){super.onResume();active=permitValid();if(active)consume();}
 @Override protected void onPause(){active=false;if(!pickerPending)clear();super.onPause();}
 @Override protected void onStop(){if(!pickerPending)finish();super.onStop();}
 @Override protected void onDestroy(){active=false;clear();if(registered)unregisterReceiver(locked);super.onDestroy();}
}
