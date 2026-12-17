package com.amin.v15.tunnelreview;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.*;
import android.telecom.TelecomManager;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import org.json.JSONObject;

/** Local, owner-selected archive. Never answers, intercepts or records a cellular call.
 * No MCP access, no export, no contact or call-log permission.
 */
public final class SecretaryActivity extends ProtectedReviewActivity {
 private static final int PICK_AUDIO=501;
 private static final long LIMIT=25L*1024*1024;
 private static final int MAX_ITEMS=40;
 private File root;
 private LinearLayout entries;
 private TextView status;
 private EditText note;
 private Button add;
 private MediaPlayer player;
 private volatile long playbackGeneration;
 private SecretarySpeech speech;
 private SecretaryRehearsalPanel rehearsal;
 private ForwardedInboxPanel forwardedInbox;
 private volatile boolean closed=false,active=false;
 private Intent pendingAudio;
 private volatile boolean importing=false;
 private boolean pickerPending=false, registered=false;
 private final BroadcastReceiver lock=new BroadcastReceiver(){
  @Override public void onReceive(Context c,Intent i){if(Intent.ACTION_SCREEN_OFF.equals(i.getAction())){closed=true;stopPlayback();stopSpeech();finish();}}
 };
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);if(!permitValid())return;
  getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
  root=new File(getFilesDir(),"secretary-local");
  if(!root.isDirectory()&&!root.mkdirs()){finish();return;}
  ScrollView sc=new ScrollView(this);LinearLayout l=new LinearLayout(this);
  l.setOrientation(LinearLayout.VERTICAL);l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
  int p=(int)(16*getResources().getDisplayMetrics().density);l.setPadding(p,p,p,p);sc.addView(l);setContentView(sc);
  TextView head=new TextView(this);head.setText("منشی جارویس — آرشیو محلی");head.setTextSize(22);l.addView(head);
  TextView info=new TextView(this);info.setText("این بخش تماس را پاسخ نمی‌دهد و ضبط خودکار نمی‌کند. تنها فایل صوتی انتخاب‌شده توسط مالک، با رضایت تماس‌گیرنده، در فضای خصوصی برنامه ذخیره می‌شود. هیچ صوت، یادداشت یا فایل این بخش به MCP یا اینترنت ارسال نمی‌شود.");l.addView(info);
  TextView capabilities=new TextView(this);
  boolean telephony=getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEPHONY);
  boolean capture=checkSelfPermission("android.permission.CAPTURE_AUDIO_OUTPUT")==PackageManager.PERMISSION_GRANTED;
  capabilities.setText("تلفن سیم‌کارت: "+(telephony?"موجود":"تأیید نشده")+"\nمجوز سیستمی دریافت صدای تماس: "+(capture?"اعطا شده؛ مسیر صوتی همچنان آزمون نشده":"در اختیار برنامه نیست")+"\nپاسخ خودکار و مکالمه زنده: غیرفعال");l.addView(capabilities);
  TextView script=new TextView(this);script.setText("متن منشی:\n"+SecretaryScript.GREETING+"\n"+SecretaryScript.CONSENT+"\n"+SecretaryScript.QUESTION+"\n"+SecretaryScript.CLOSING+"\nدر صورت رد رضایت: "+SecretaryScript.DECLINED);l.addView(script);
  TextView speechStatus=new TextView(this);speechStatus.setText("آزمایش صدای منشی فقط روی گوشی؛ بدون نمونه صدای مالک، بدون تماس یا ضبط.");l.addView(speechStatus);
  speech=new SecretarySpeech(this,text->{if(!closed&&!isDestroyed())speechStatus.setText(text);});
  Button preview=new Button(this);preview.setText("پخش آزمایشی معرفی منشی");l.addView(preview);preview.setOnClickListener(v->{if(unlocked()){stopPlayback();speech.preview(false);}});
  Button closing=new Button(this);closing.setText("پخش آزمایشی پایان پیام");l.addView(closing);closing.setOnClickListener(v->{if(unlocked()){stopPlayback();speech.preview(true);}});
  Button voiceSettings=new Button(this);voiceSettings.setText("تنظیمات صدای فارسی آفلاین");l.addView(voiceSettings);voiceSettings.setOnClickListener(v->{if(unlocked()){stopSpeech();try{startActivity(new Intent(android.speech.tts.TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA));}catch(RuntimeException e){speechStatus.setText("مسیر رسمی نصب داده گفتار موجود نیست.");}}});
  Button stopVoice=new Button(this);stopVoice.setText("توقف صدای منشی");l.addView(stopVoice);stopVoice.setOnClickListener(v->stopSpeech());
  rehearsal=new SecretaryRehearsalPanel(this,this::unlocked,phrase->{if(unlocked()){stopPlayback();speech.rehearsal(phrase);}},this::stopSpeech);
  l.addView(rehearsal);
  forwardedInbox=new ForwardedInboxPanel(this,()->unlocked()&&!importing&&!pickerPending,root,this::refresh);l.addView(forwardedInbox);
  note=new EditText(this);note.setHint("نام تماس‌گیرنده، موضوع، درخواست، فوریت (اختیاری)");note.setSaveEnabled(false);l.addView(note);
  TextView policy=new TextView(this);policy.setText("سیاست منشی: فقط پس از پنج زنگ کامل و بدون پاسخ مالک. تماس خدماتی، تبلیغاتی یا مشکوک را جداگانه علامت‌گذاری کن؛ هیچ تماس یا پیامکی خودکار قطع یا ارسال نمی‌شود. شمارش واقعی زنگ و مسیر صوت تماس هنوز متصل نیست.");l.addView(policy);
  TextView tag=new TextView(this);l.addView(tag);
  Button classify=new Button(this);classify.setText("بررسی نوع تماس از روی یادداشت");l.addView(classify);
  classify.setOnClickListener(v->{if(unlocked())tag.setText(SecretaryPolicy.label(SecretaryPolicy.classify(note.getText().toString()))+" — تشخیص احتمالی از متن، نه تأیید هویت شماره.");});
  Button suggest=new Button(this);suggest.setText("پیشنهاد پاسخ از روی رویه‌های تأییدشده");l.addView(suggest);
  suggest.setOnClickListener(v->suggestProcedure());
  Button saveMessage=new Button(this);saveMessage.setText("ثبت پیام متنی تماس (بدون فایل صوتی)");l.addView(saveMessage);
  saveMessage.setOnClickListener(v->{
   if(!unlocked())return;
   final String text=note.getText().toString();
   new AlertDialog.Builder(this).setTitle("ثبت پیام محلی تماس؟").setMessage("فقط اطلاعاتی را ثبت کن که مجاز به نگهداری آنها هستی. رمز، کد تأیید یا اطلاعات حساس بانکی را وارد نکن. هیچ اطلاعاتی ارسال نمی‌شود.").setNegativeButton("لغو",null).setPositiveButton("ثبت",(dialog,w)->{
    if(!unlocked())return;
    try{CallMessageStore.add(getFilesDir(),text);status.setText("پیام متنی محلی ثبت شد.");if(text.equals(note.getText().toString()))note.setText("");}
    catch(Exception e){status.setText("ثبت پیام ناموفق بود؛ متن یا ظرفیت را بررسی کن.");}
   }).show();
  });
  Button messages=new Button(this);messages.setText("صندوق پیام‌ها و پیگیری تماس");l.addView(messages);messages.setOnClickListener(v->showMessages());
  Button procedures=new Button(this);procedures.setText("رویه‌های کاری و پاسخ‌های مورد تأیید مالک");l.addView(procedures);
  procedures.setOnClickListener(v->showProcedures());
  add=new Button(this);add.setText("افزودن ضبط موجود با رضایت تماس‌گیرنده");l.addView(add);
  add.setOnClickListener(v->choose());
  status=new TextView(this);l.addView(status);
  entries=new LinearLayout(this);entries.setOrientation(LinearLayout.VERTICAL);l.addView(entries);
  if(Build.VERSION.SDK_INT>=33)registerReceiver(lock,new IntentFilter(Intent.ACTION_SCREEN_OFF),Context.RECEIVER_NOT_EXPORTED);
  else registerReceiver(lock,new IntentFilter(Intent.ACTION_SCREEN_OFF));registered=true;
  refresh();
 }
 private void suggestProcedure(){
  if(!unlocked())return;
  String query=note.getText().toString();
  try{
   org.json.JSONArray a=ProcedureNotes.load(getFilesDir());
   ArrayList<ProcedureMatcher.Example> examples=new ArrayList<>();
   for(int i=0;i<a.length();i++){
    JSONObject j=a.getJSONObject(i);
    examples.add(new ProcedureMatcher.Example(j.optString("situation"),j.optString("reply")));
   }
   List<ProcedureMatcher.Match> found=ProcedureMatcher.find(query,examples);
   StringBuilder b=new StringBuilder("پیشنهاد از روی نمونه‌های ثبت‌شده مالک؛ نه تصمیم یا پاسخ خودکار. درصد شباهت، احتمال صحت پاسخ نیست.\n");
   if(ProcedureMatcher.requiresFinancialReview(query))b.append("\nهشدار: پرداخت، چک یا تحویل باید با شواهد مستقل بررسی شود. هیچ مجوزی صادر نشده است.\n");
   if(found.isEmpty())b.append("\nنمونه مرتبط کافی یافت نشد؛ پاسخ جدید باید توسط مالک تعیین شود.");
   for(ProcedureMatcher.Match m:found){
    b.append("\n\nنمونه با شباهت ").append(Math.round(m.score()*100)).append("٪\nموقعیت: ").append(m.example().situation()).append("\nپاسخ ثبت‌شده: ").append(m.example().reply());
    if(ProcedureMatcher.requiresFinancialReview(m.example().situation())||ProcedureMatcher.requiresFinancialReview(m.example().reply()))b.append("\nنیازمند بررسی مستقل؛ اجرا یا ارسال ممنوع تا تأیید.");
   }
   new AlertDialog.Builder(this).setTitle("پیشنهاد محلی جارویس").setMessage(b.toString()).setPositiveButton("بستن",null).show();
  }catch(Exception e){status.setText("بازیابی نمونه‌های کاری ناموفق بود.");}
 }
 private void showMessages(){
  if(!unlocked())return;
  LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(24,16,24,16);
  try{
   org.json.JSONArray a=CallMessageStore.load(getFilesDir());
   TextView count=new TextView(this);count.setText("پیام‌های ثبت‌شده: "+a.length()+" — همه توسط مالک وارد شده‌اند.");l.addView(count);
   for(int i=a.length()-1;i>=0;i--){
    JSONObject j=a.getJSONObject(i);String id=j.getString("id");boolean done=j.optBoolean("followed_up");
    String text=j.getString("note");
    TextView t=new TextView(this);t.setText(java.text.DateFormat.getDateTimeInstance().format(new Date(j.optLong("time")))+"\n"+SecretaryPolicy.label(SecretaryPolicy.classify(text))+"\n"+(done?"پیگیری‌شده":"در انتظار پیگیری")+"\n"+text);l.addView(t);
    Button toggle=new Button(this);toggle.setText(done?"بازگرداندن به پیگیری":"ثبت پیگیری انجام‌شده");l.addView(toggle);
    toggle.setOnClickListener(v->{if(unlocked())try{boolean changed=CallMessageStore.change(getFilesDir(),id,false,!done);toggle.setEnabled(false);status.setText(changed?"وضعیت ثبت شد؛ هیچ تماسی برقرار نشد.":"پیام یافت نشد.");}catch(Exception e){status.setText("تغییر وضعیت ناموفق.");}});
    Button delete=new Button(this);delete.setText("حذف پیام");l.addView(delete);
    delete.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("حذف همین پیام؟").setPositiveButton("حذف",(dialog,w)->{
     if(unlocked())try{boolean changed=CallMessageStore.change(getFilesDir(),id,true,false);if(changed){t.setText("حذف شد");toggle.setEnabled(false);delete.setEnabled(false);}status.setText(changed?"پیام حذف شد.":"پیام یافت نشد.");}catch(Exception e){status.setText("حذف ناموفق.");}
    }).setNegativeButton("لغو",null).show());
   }
  }catch(Exception e){status.setText("خواندن صندوق پیام‌ها ناموفق بود.");return;}
  ScrollView sc=new ScrollView(this);sc.addView(l);new AlertDialog.Builder(this).setTitle("صندوق محلی پیام‌ها").setView(sc).setPositiveButton("بستن",null).show();
 }
 private void showProcedures(){
  if(!unlocked())return;
  LinearLayout fields=new LinearLayout(this);fields.setOrientation(LinearLayout.VERTICAL);
  TextView info=new TextView(this);info.setText("نمونه پاسخ مورد تأیید خودت را ثبت کن. از درج شماره کارت، رمز، کد تأیید یا اطلاعات حساس مشتری خودداری کن. این یادداشت‌ها مجوز پرداخت یا تحویل نیستند و خودکار از تماس‌ها استخراج نمی‌شوند.");fields.addView(info);
  EditText situation=new EditText(this);situation.setHint("موقعیت کاری، بدون اطلاعات حساس");situation.setSaveEnabled(false);fields.addView(situation);
  EditText reply=new EditText(this);reply.setHint("پاسخ یا رویه مورد تأیید مالک");reply.setSaveEnabled(false);fields.addView(reply);
  TextView saved=new TextView(this);
  try{
   org.json.JSONArray rows=ProcedureNotes.load(getFilesDir());StringBuilder text=new StringBuilder("نمونه‌های ثبت‌شده: "+rows.length());
   for(int i=rows.length()-1;i>=Math.max(0,rows.length()-5);i--){
    org.json.JSONObject j=rows.getJSONObject(i);
    text.append("\n\n").append(j.optString("situation")).append("\n").append(j.optString("reply"));
   }
   saved.setText(text.toString());
  }catch(Exception e){saved.setText("خواندن نمونه‌ها ممکن نشد.");}
  fields.addView(saved);
  ScrollView sc=new ScrollView(this);sc.addView(fields);
  new AlertDialog.Builder(this).setTitle("دفتر رویه‌های کاری محلی").setView(sc)
   .setPositiveButton("ثبت نمونه",(d,w)->{
    if(!unlocked())return;
    try{ProcedureNotes.append(getFilesDir(),situation.getText().toString(),reply.getText().toString());status.setText("نمونه رویه محلی ثبت شد؛ یادگیری خودکار یا اجرای واقعی انجام نشد.");}
    catch(Exception e){status.setText("ثبت نمونه انجام نشد.");}
   }).setNeutralButton("حذف همه",(d,w)->new AlertDialog.Builder(this).setTitle("تمام نمونه‌های کاری حذف شوند؟").setPositiveButton("حذف",(dd,ww)->{
    if(unlocked())status.setText(ProcedureNotes.clear(getFilesDir())?"نمونه‌ها حذف شدند.":"حذف ناموفق.");
   }).setNegativeButton("لغو",null).show()).setNegativeButton("بستن",null).show();
 }
 private boolean unlocked(){
  KeyguardManager km=getSystemService(KeyguardManager.class);
  return permitValid()&&active&&!closed&&!isFinishing()&&km!=null&&!km.isDeviceLocked()&&!km.isKeyguardLocked();
 }
 private void choose(){
  if(!unlocked()||importing||pickerPending)return;
  if(forwardedInbox!=null)forwardedInbox.clear();
  new AlertDialog.Builder(this).setTitle("رضایت تماس‌گیرنده")
   .setMessage("فقط اگر تماس‌گیرنده از ضبط و نگهداری این مکالمه مطلع بوده و رضایت داده است، فایل صوتی آن را انتخاب کن. حداکثر ۲۵ مگابایت برای هر فایل.")
   .setPositiveButton("رضایت وجود دارد؛ انتخاب فایل",(d,w)->{
    if(!unlocked())return;
    Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE);
    try{pickerPending=true;startActivityForResult(i,PICK_AUDIO);}catch(Exception e){pickerPending=false;status.setText("انتخابگر فایل در دسترس نیست.");}
   }).setNegativeButton("لغو",null).show();
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request!=PICK_AUDIO||!pickerPending)return;pickerPending=false;
  if(!permitValid()){closed=true;finish();return;}
  if(result!=RESULT_OK||data==null||data.getData()==null)return;
  pendingAudio=data;if(active)consumeAudio();
 }
 private void consumeAudio(){
  Intent data=pendingAudio;pendingAudio=null;
  if(data==null||!unlocked()||importing)return;
  final Uri uri=data.getData();
  final String mime=getContentResolver().getType(uri);
  if(mime==null||!mime.startsWith("audio/")){status.setText("نوع فایل صوتی تأیید نشد.");return;}
  final String label=note.getText().toString().trim();
  if(label.getBytes(StandardCharsets.UTF_8).length>4096){status.setText("یادداشت بیش از حد طولانی است.");return;}
  importing=true;add.setEnabled(false);status.setText("در حال ذخیره محلی فایل انتخاب‌شده…");
  new Thread(()->{
   File tmp=new File(root,".pending-"+UUID.randomUUID());File target=new File(root,UUID.randomUUID().toString());
   boolean ok=false;
   try{
    File[] existing=root.listFiles(f->f.isDirectory()&&!f.getName().startsWith("."));
    if(existing==null||existing.length>=MAX_ITEMS||!tmp.mkdir())throw new IOException("archive limit");
    long size=0;
    java.security.MessageDigest digest=java.security.MessageDigest.getInstance("SHA-256");
    try(InputStream in=getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(new File(tmp,"audio"))){
     if(in==null)throw new IOException("no stream");
     byte[] buf=new byte[32768];int n;
     while((n=in.read(buf))!=-1){if(closed||!active||!permitValid()||size+n>LIMIT)throw new IOException("cancelled or too large");out.write(buf,0,n);digest.update(buf,0,n);size+=n;}
     out.getFD().sync();
    }
    if(size==0||closed||!active||!permitValid())throw new IOException("empty or cancelled");
    JSONObject j=new JSONObject().put("note",label).put("time",System.currentTimeMillis()).put("bytes",size).put("audio_sha256",SecretaryArchiveIntegrity.hex(digest.digest())).put("consent_owner_attested",true);
    try(FileOutputStream out=new FileOutputStream(new File(tmp,"record.json"))){out.write(j.toString().getBytes(StandardCharsets.UTF_8));out.getFD().sync();}
    if(closed||!active||!permitValid()||!tmp.renameTo(target))throw new IOException("cancelled or archive commit failed");
    ok=true;
   }catch(Exception ignored){}finally{remove(tmp);importing=false;}
   final boolean saved=ok;
   runOnUiThread(()->{if(unlocked()&&!isDestroyed()){add.setEnabled(true);status.setText(saved?"فایل محلی ذخیره شد؛ هیچ فایلی ارسال نشد.":"ذخیره انجام نشد (حجم، ظرفیت، لغو یا خطای فایل).");if(saved)note.setText("");refresh();}});
  },"secretary-local-import").start();
 }
 private void refresh(){
  entries.removeAllViews();
  File[] list=root.listFiles(f->f.isDirectory()&&!f.getName().startsWith("."));
  if(list==null||list.length==0){TextView t=new TextView(this);t.setText("آرشیو خالی است.");entries.addView(t);return;}
  Arrays.sort(list,Comparator.comparingLong(File::lastModified).reversed());
  for(File f:list){
   try{
    File m=new File(f,"record.json"),audio=new File(f,"audio");
    if(m.length()>8192||!audio.isFile())continue;
    JSONObject j=new JSONObject(new String(Files.readAllBytes(m.toPath()),StandardCharsets.UTF_8));
    if(!j.optBoolean("consent_owner_attested"))continue;
    boolean sip="forwarded_sip".equals(j.optString("source"));
    String label=j.optString("note","");
    String category=sip&&!j.optBoolean("note_reviewed")?"طبقه‌بندی نشده؛ پیام را گوش کنید":SecretaryPolicy.label(SecretaryPolicy.classify(label));
    TextView t=new TextView(this);t.setText(java.text.DateFormat.getDateTimeInstance().format(new Date(j.optLong("time")))+"\n"+label+"\n"+category+"\n"+(sip?"منبع SIP؛ رضایت با کلید ۱؛ هویت تماس‌گیرنده تأیید نشده است.\n":"")+(j.optBoolean("followed_up")?"پیگیری‌شده":"در انتظار پیگیری")+"\n"+j.optLong("bytes")+" bytes");entries.addView(t);
    Button play=new Button(this);play.setText("پخش ضبط محلی");entries.addView(play);play.setOnClickListener(v->play(audio,j.optLong("bytes",-1),j.optString("audio_sha256",""),sip));
    Button edit=new Button(this);edit.setText("ثبت موضوع و وضعیت پیگیری همین ضبط");entries.addView(edit);
    edit.setOnClickListener(v->editArchiveNote(f,j));
    Button del=new Button(this);del.setText("حذف این ضبط");entries.addView(del);del.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("حذف همین ضبط و یادداشت؟").setPositiveButton("حذف",(d,w)->{if(unlocked()){stopPlayback();remove(f);refresh();}}).setNegativeButton("لغو",null).show());
   }catch(Exception ignored){}
  }
  Button stop=new Button(this);stop.setText("توقف پخش");entries.addView(stop);stop.setOnClickListener(v->stopPlayback());
 }
 /** Only modifies local notes; consent, audio hash, source and timestamps remain unchanged. */
 static synchronized void updateArchiveNote(File recordDir,String value,boolean followed,java.util.function.BooleanSupplier permitted)throws Exception{
  if(permitted==null||!permitted.getAsBoolean())throw new IOException("not authorized");
  if(value==null||value.trim().isEmpty()||value.trim().getBytes(StandardCharsets.UTF_8).length>4096)throw new IOException("invalid note");
  File record=new File(recordDir,"record.json"),audio=new File(recordDir,"audio");
  if(!record.isFile()||!audio.isFile()||record.length()<=0||record.length()>8192)throw new IOException("invalid archive entry");
  JSONObject current=new JSONObject(new String(Files.readAllBytes(record.toPath()),StandardCharsets.UTF_8));
  if(!current.optBoolean("consent_owner_attested"))throw new IOException("consent missing");
  current.put("note",value.trim()).put("note_reviewed",true).put("followed_up",followed);
  byte[] bytes=current.toString().getBytes(StandardCharsets.UTF_8);
  if(bytes.length>8192)throw new IOException("metadata size");
  File tmp=File.createTempFile(".note-",".tmp",recordDir);
  try{
   try(FileOutputStream out=new FileOutputStream(tmp)){out.write(bytes);out.getFD().sync();}
   if(!permitted.getAsBoolean())throw new IOException("revoked");
   Files.move(tmp.toPath(),record.toPath(),java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
  }finally{tmp.delete();}
 }
 private void editArchiveNote(File dir,JSONObject entry){
  if(!unlocked())return;
  LinearLayout fields=new LinearLayout(this);fields.setOrientation(1);fields.setPadding(24,16,24,16);
  TextView info=new TextView(this);info.setText("یادداشت فقط روی گوشی ذخیره می‌شود. از ثبت رمز، کد تأیید یا اطلاعات حساس بانکی خودداری کن. این یادداشت تأیید هویت یا اجازه اقدام مالی نیست.");fields.addView(info);
  EditText label=new EditText(this);label.setSaveEnabled(false);label.setHint("نام، موضوع، فوریت و درخواست");
  if(!"forwarded_sip".equals(entry.optString("source"))||entry.optBoolean("note_reviewed"))label.setText(entry.optString("note",""));
  fields.addView(label);
  CheckBox done=new CheckBox(this);done.setText("پیگیری این پیام انجام شده");done.setChecked(entry.optBoolean("followed_up"));fields.addView(done);
  new AlertDialog.Builder(this).setTitle("موضوع و پیگیری ضبط محلی").setView(fields).setNegativeButton("لغو",null)
   .setPositiveButton("ذخیره",(d,w)->{
    if(!unlocked())return;
    try{updateArchiveNote(dir,label.getText().toString(),done.isChecked(),this::unlocked);status.setText("یادداشت و وضعیت پیگیری ذخیره شد؛ صوت و شواهد رضایت تغییر نکرد.");refresh();}
    catch(Exception e){status.setText("ذخیره یادداشت انجام نشد.");}
   }).show();
 }
 private void play(File f,long bytes,String sha,boolean sip){
  if(!unlocked())return;stopPlayback();stopSpeech();
  final long ticket=playbackGeneration;
  status.setText("بررسی سلامت فایل صوتی محلی...");
  new Thread(()->{
   try{
    var state=SecretaryArchiveIntegrity.verify(f,bytes,sha,sip,()->unlocked()&&ticket==playbackGeneration);
    runOnUiThread(()->{
     if(!unlocked()||ticket!=playbackGeneration)return;
     try{
      MediaPlayer p=new MediaPlayer();player=p;p.setDataSource(f.getAbsolutePath());
      p.setOnPreparedListener(x->{if(player==x&&ticket==playbackGeneration&&unlocked()){status.setText(state==SecretaryArchiveIntegrity.State.VERIFIED?"هش فایل صوتی تأیید شد؛ در حال پخش محلی.":"ضبط قدیمی: فقط حجم فایل بررسی شد؛ هش اولیه موجود نیست.");x.start();}else if(player==x)stopPlayback();});
      p.setOnCompletionListener(x->{if(player==x)stopPlayback();});
      p.setOnErrorListener((x,what,extra)->{if(player==x){stopPlayback();status.setText("فرمت صوتی قابل پخش نیست.");}return true;});
      p.prepareAsync();
     }catch(Exception e){stopPlayback();status.setText("پخش فایل ممکن نشد.");}
    });
   }catch(Exception e){runOnUiThread(()->{if(unlocked()&&ticket==playbackGeneration)status.setText("سلامت فایل صوتی تأیید نشد؛ پخش انجام نشد.");});}
  },"secretary-archive-integrity").start();
 }
 private void stopPlayback(){playbackGeneration++;if(player!=null){try{player.release();}catch(Exception ignored){}player=null;}}
 private static void remove(File f){
  if(f.isDirectory()){File[] a=f.listFiles();if(a!=null)for(File c:a)c.delete();}
  f.delete();
 }
 private void stopSpeech(){if(speech!=null)speech.stop();}
 @Override protected void onResume(){super.onResume();active=permitValid();if(active)consumeAudio();}
 @Override protected void onPause(){active=false;if(forwardedInbox!=null)forwardedInbox.clear();if(rehearsal!=null)rehearsal.cancel();stopPlayback();stopSpeech();super.onPause();}
 @Override protected void onStop(){stopPlayback();stopSpeech();if(!pickerPending){closed=true;pendingAudio=null;finish();}super.onStop();}
 @Override protected void onDestroy(){closed=true;stopPlayback();if(speech!=null){speech.close();speech=null;}if(registered)unregisterReceiver(lock);super.onDestroy();}
}
