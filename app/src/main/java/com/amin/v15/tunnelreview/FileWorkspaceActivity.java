package com.amin.v15.tunnelreview;
import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Owner-selected local Documents/Download subtree; no network, persistent grant,
 * deletion or overwrite. Edits are saved as a new verified copy. */
public final class FileWorkspaceActivity extends ProtectedReviewActivity {
 private static final int PICK=98;
 private boolean active,picking;
 private Uri tree,selected;
 private String treeId,selectedName;
 private byte[] selectedBytes;
 private final WorkspaceRules.Confirmation confirmation=new WorkspaceRules.Confirmation();
 private TextView status;
 private LinearLayout rows;
 private EditText name,text,filter;
 private boolean allowed(){
  KeyguardManager km=getSystemService(KeyguardManager.class);
  return active&&permitValid()&&!isFinishing()&&km!=null&&!km.isDeviceLocked()&&!km.isKeyguardLocked()&&tree!=null&&WorkspaceRules.allowedTree(treeId)&&checkUriPermission(tree,android.os.Process.myPid(),android.os.Process.myUid(),Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION)==android.content.pm.PackageManager.PERMISSION_GRANTED;
 }
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);if(!permitValid())return;
  ScrollView sc=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);sc.addView(l);setContentView(sc);
  TextView info=new TextView(this);info.setText("مدیریت محلی پوشه Documents یا Download؛ ساخت پوشه، ساخت و ویرایش نسخه جدید فایل متنی، کپی فایل و جستجو. فایل اصلی بازنویسی یا حذف نمی‌شود؛ خروج اطلاعات از گوشی وجود ندارد. فقط پوشه غیرحساس را انتخاب کن. فایل‌های متنی سورس نیز قابل خواندن و ساخت نسخه اصلاحی هستند؛ هیچ کدی اجرا نمی‌شود.");l.addView(info);
  status=new TextView(this);l.addView(status);
  button(l,"انتخاب پوشه با مجوز خواندن و نوشتن",()->{if(!active||!permitValid()||picking)return;clear();picking=true;try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION),PICK);}catch(RuntimeException e){picking=false;status.setText("انتخابگر در دسترس نیست.");}});
  filter=new EditText(this);filter.setSingleLine(true);filter.setHint("نام فایل برای جستجو");l.addView(filter);
  button(l,"جستجو / تازه‌سازی",this::list);
  rows=new LinearLayout(this);rows.setOrientation(1);l.addView(rows);
  name=new EditText(this);name.setSingleLine(true);name.setSaveEnabled(false);name.setHint("نام جدید");l.addView(name);
  text=new EditText(this);text.setMinLines(4);text.setSaveEnabled(false);text.setHint("متن فایل جدید یا نسخه ویرایش‌شده");l.addView(text);
  button(l,"ساخت پوشه",()->confirm("folder"));
  button(l,"ذخیره متن در فایل جدید",()->confirm("text"));
  button(l,"کپی فایل متنی انتخابی با نام جدید",()->confirm("copy"));
  button(l,"پایان مجوز و خروج",()->{clear();finish();});
 }
 private void button(LinearLayout l,String label,Runnable action){Button b=new Button(this);b.setText(label);l.addView(b);b.setOnClickListener(v->action.run());}
 private void clear(){confirmation.invalidate();tree=null;treeId=null;selected=null;selectedName=null;selectedBytes=null;if(rows!=null)rows.removeAllViews();if(name!=null)name.setText("");if(text!=null)text.setText("");}
 @Override protected void onActivityResult(int code,int result,Intent data){
  super.onActivityResult(code,result,data);if(code!=PICK||!picking)return;picking=false;
  if(result!=RESULT_OK||data==null||!permitValid())return;Uri u=data.getData();
  try{
   if(u==null||!FolderRules.localProvider(u.getScheme(),u.getAuthority(),DocumentsContract.isTreeUri(u))||(data.getFlags()&3)!=3)throw new SecurityException();
   String id=DocumentsContract.getTreeDocumentId(u);if(!WorkspaceRules.allowedTree(id))throw new SecurityException();
   tree=u;treeId=id;confirmation.invalidate();if(active)list();
  }catch(RuntimeException e){clear();status.setText("فقط پوشه محلی مجاز با دسترسی خواندن و نوشتن پذیرفته می‌شود.");}
 }
 private Uri root(){return DocumentsContract.buildDocumentUriUsingTree(tree,treeId);}
 private void list(){
  if(!allowed())return;confirmation.invalidate();rows.removeAllViews();selected=null;selectedName=null;selectedBytes=null;
  try(Cursor c=getContentResolver().query(DocumentsContract.buildChildDocumentsUriUsingTree(tree,treeId),new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null)){
   if(c==null)throw new IOException();int n=0,seen=0;String query=filter.getText().toString().toLowerCase(Locale.ROOT);
   while(c.moveToNext()&&seen++<FolderRules.LIMIT&&allowed()){
    String id=c.getString(0),label=c.getString(1),mime=c.getString(2);
    if(!WorkspaceRules.directChild(treeId,id)||!WorkspaceRules.validName(label)||!label.toLowerCase(Locale.ROOT).contains(query))continue;
    n++;final Uri item=DocumentsContract.buildDocumentUriUsingTree(tree,id);
    if(WorkspaceRules.textName(label)&&!DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)){
     button(rows,label,()->read(item,label));
    }else{TextView row=new TextView(this);row.setText(label);rows.addView(row);}
   }
   status.setText(n+" مورد در حداکثر ۲۰۰ ردیف؛ فقط متن‌های مجاز قابل ویرایش هستند.");
  }catch(Exception e){status.setText("خواندن پوشه تأیید نشد.");}
 }
 private byte[] readBytes(Uri uri)throws IOException{
  if(!allowed()||uri==null||!WorkspaceRules.directChild(treeId,DocumentsContract.getDocumentId(uri)))throw new IOException();
  try(InputStream in=getContentResolver().openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream()){
   if(in==null)throw new IOException();byte[] buffer=new byte[4096];int n;
   while((n=in.read(buffer))!=-1){if(!allowed()||out.size()+n>WorkspaceRules.MAX_BYTES)throw new IOException();out.write(buffer,0,n);}
   return out.toByteArray();
  }
 }
 private void read(Uri uri,String label){
  if(!allowed())return;
  try{
   confirmation.invalidate();
   byte[] data=readBytes(uri);String value=WorkspaceRules.decode(data);
   selected=uri;selectedName=label;selectedBytes=data.clone();text.setText(value);name.setText("copy-"+label);status.setText("متن محلی باز شد؛ ذخیره فقط با نام جدید و تأیید جداگانه.");
  }catch(Exception e){selected=null;selectedName=null;selectedBytes=null;status.setText("فایل UTF-8 معتبر یا در محدوده حجم نیست.");}
 }
 private boolean targetExists(String target)throws IOException{
  try(Cursor c=getContentResolver().query(DocumentsContract.buildChildDocumentsUriUsingTree(tree,treeId),new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)){
   if(c==null)throw new IOException();int checked=0;
   while(c.moveToNext()){
    if(!allowed()||++checked>2000)throw new IOException("cannot verify exact name");
    if(target.equalsIgnoreCase(c.getString(0)))return true;
   }
   return false;
  }
 }
 private void confirm(String op){
  if(!allowed())return;
  final String target=name.getText().toString(),value=text.getText().toString();final Uri source=selected;final byte[] preview=selectedBytes==null?null:selectedBytes.clone();
  if(!WorkspaceRules.validName(target)||(!"folder".equals(op)&&!WorkspaceRules.textName(target))||("text".equals(op)&&!WorkspaceRules.validText(value))||("copy".equals(op)&&(source==null||preview==null))){status.setText("نام، نوع یا محتوای فایل نامعتبر است.");return;}
  final long ticket=confirmation.issue();final Uri exactTree=tree;
  new AlertDialog.Builder(this).setTitle("تأیید عملیات محلی").setMessage(op+" | "+target+(source!=null&&"copy".equals(op)?" | منبع: "+selectedName:"")+"\nبدون بازنویسی فایل قبلی یا ارسال خارج از گوشی.").setNegativeButton("لغو",null).setPositiveButton("اجرای همین عملیات",(d,w)->{
   if(!confirmation.consume(ticket)||!allowed()||!exactTree.equals(tree)||!target.equals(name.getText().toString())||("text".equals(op)&&!value.equals(text.getText().toString()))||("copy".equals(op)&&(!java.util.Objects.equals(source,selected)||!Arrays.equals(preview,selectedBytes)))){status.setText("پیش‌نمایش یا مجوز تغییر کرده است؛ عملیات انجام نشد.");return;}
   try{
    byte[] bytes="folder".equals(op)?null:"copy".equals(op)?WorkspaceRules.confirmedCopy(preview,readBytes(source)):value.getBytes(StandardCharsets.UTF_8);
    if(!allowed()||targetExists(target))throw new IOException("name already exists or could not verify");
    Uri created=DocumentsContract.createDocument(getContentResolver(),root(),bytes==null?DocumentsContract.Document.MIME_TYPE_DIR:"text/plain",target);
    if(created==null||!WorkspaceRules.directChild(treeId,DocumentsContract.getDocumentId(created))||!DocumentsContract.getDocumentId(created).equals(treeId+"/"+target))throw new IOException("unexpected created name");
    if(bytes!=null){
     if(!allowed())throw new IOException();
     try(OutputStream out=getContentResolver().openOutputStream(created,"w")){if(out==null)throw new IOException();out.write(bytes);}
     if(!allowed()||!Arrays.equals(bytes,readBytes(created)))throw new IOException();
    }
    String hash=bytes==null?"": "\nSHA-256: "+GoalProject.digest(bytes);
    list();status.setText("ساخت مورد جدید تأیید شد؛ فایل اولیه تغییر نکرد."+hash);
   }catch(Exception e){status.setText("عملیات کامل تأیید نشد؛ ممکن است مورد جدید ناقص ایجاد شده باشد. فایل قبلی بازنویسی نشده.");}
  }).show();
 }
 @Override protected void onResume(){super.onResume();active=permitValid();if(active&&tree!=null)list();}
 @Override protected void onPause(){active=false;if(!picking)clear();super.onPause();}
 @Override protected void onStop(){if(!picking)finish();super.onStop();}
 @Override protected void onDestroy(){clear();super.onDestroy();}
}
