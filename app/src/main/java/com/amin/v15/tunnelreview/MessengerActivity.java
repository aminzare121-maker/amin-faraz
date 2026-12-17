package com.amin.v15.tunnelreview;

import android.app.*;
import android.content.*;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

/** Private, foreground-only operator panel. No unattended sending, no persisted token. */
public final class MessengerActivity extends Activity {
 private static String permit;private static long deadline;
 static synchronized void open(Activity owner){
  permit=UUID.randomUUID().toString();deadline=SystemClock.elapsedRealtime()+15000;
  owner.startActivity(new Intent(owner,MessengerActivity.class).putExtra("permit",permit));
 }
 private static synchronized boolean take(String s){
  boolean valid=permit!=null&&permit.equals(s)&&SystemClock.elapsedRealtime()<deadline;
  permit=null;deadline=0;return valid;
 }
 private final Handler h=new Handler(Looper.getMainLooper());
 private final EnumMap<MessengerProtocol.Provider,Session> sessions=new EnumMap<>(MessengerProtocol.Provider.class);
 private final ArrayList<Inquiry> inbox=new ArrayList<>();
 private EditText bale,rubika;
 private TextView status;private LinearLayout list;
 private volatile boolean active=false,authorized=false;
 private boolean busy,registered;private long expires;
 private MessengerApi inFlight;
 private final BroadcastReceiver locked=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){if(Intent.ACTION_SCREEN_OFF.equals(i.getAction()))revoke();}};
 private static final class Session{
  final MessengerApi api;final String identity;String offset="";
  Session(MessengerApi api,String identity){this.api=api;this.identity=identity;}
 }
 private record Inquiry(MessengerProtocol.Provider p,Session s,MessengerApi.Inbound data){}
 private boolean allowed(){
  KeyguardManager km=getSystemService(KeyguardManager.class);
  return active&&authorized&&!isFinishing()&&SystemClock.elapsedRealtime()<expires&&km!=null&&!km.isDeviceLocked()&&!km.isKeyguardLocked();
 }
 private void closeConnections(){
  if(inFlight!=null){inFlight.close();inFlight=null;}
  for(Session s:sessions.values())s.api.close();
  sessions.clear();inbox.clear();
  if(list!=null)render();
 }
 private void revoke(){
  authorized=false;active=false;closeConnections();
  if(bale!=null)bale.setText("");if(rubika!=null)rubika.setText("");finish();
 }
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);authorized=take(getIntent().getStringExtra("permit"));if(!authorized){finish();return;}
  expires=SystemClock.elapsedRealtime()+600000;
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);
  if(Build.VERSION.SDK_INT>=33)registerReceiver(locked,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(locked,f);
  registered=true;h.postDelayed(this::revoke,600000);
  ScrollView sc=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
  int pad=(int)(16*getResources().getDisplayMetrics().density);l.setPadding(pad,pad,pad,pad);sc.addView(l);setContentView(sc);
  TextView info=new TextView(this);info.setText("اتصال مستقیم بله و روبیکا — توکن رسمی ربات هر پیام‌رسان را فقط در این صفحه وارد کن. توکن ذخیره نمی‌شود. نام کاربری مالک در هر دو: @Aminzare121؛ نام ربات ممکن است متفاوت باشد. دریافت درخواست‌های معرفی و ثبت‌نام فقط از چت خصوصی. ثبت متقاضی در دفتر مشترک با شماره مستقل تأییدشده؛ ارسال پاسخ آزمایشی فقط با انتخاب و تأیید مالک. سفارش پولی هنوز غیرفعال.");l.addView(info);
  bale=field(l,"توکن بازوی بله");button(l,"اتصال و بررسی هویت بازوی بله",()->connect(MessengerProtocol.Provider.BALE,bale));
  rubika=field(l,"توکن ربات روبیکا");button(l,"اتصال و بررسی هویت ربات روبیکا",()->connect(MessengerProtocol.Provider.RUBIKA,rubika));
  button(l,"دریافت درخواست‌های معرفی بله",()->poll(MessengerProtocol.Provider.BALE));
  button(l,"دریافت درخواست‌های معرفی روبیکا",()->poll(MessengerProtocol.Provider.RUBIKA));
  status=new TextView(this);status.setText("هنوز هیچ اتصال واقعی تأیید نشده است.");l.addView(status);
  list=new LinearLayout(this);list.setOrientation(1);l.addView(list);
  button(l,"دفتر مشترک مشتریان و سفارش‌های آزمایشی",()->{if(allowed()&&!busy)MerchantActivity.open(this);});
  button(l,"خروج و قطع دسترسی پیام‌رسان‌ها",this::revoke);
 }
 private EditText field(LinearLayout l,String hint){
  EditText e=new EditText(this);e.setSingleLine(true);e.setSaveEnabled(false);e.setHint(hint);
  e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);e.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);l.addView(e);return e;
 }
 private void button(LinearLayout l,String label,Runnable action){Button b=new Button(this);b.setText(label);l.addView(b);b.setOnClickListener(v->action.run());}
 private void connect(MessengerProtocol.Provider p,EditText field){
  if(!allowed()||busy)return;
  String t=field.getText().toString().trim();field.setText("");
  final MessengerApi api;
  try{api=new MessengerApi(p,t,this::allowed);}catch(Exception e){status.setText("فرمت توکن نامعتبر است.");return;}
  Session old=sessions.remove(p);if(old!=null)old.api.close();inbox.removeIf(x->x.p()==p);render();busy=true;inFlight=api;status.setText("در حال بررسی هویت از API رسمی...");
  new Thread(()->{
   try{String identity=api.identity();h.post(()->{if(inFlight==api&&allowed()){sessions.put(p,new Session(api,identity));status.setText(p+" — هویت واقعی ربات: "+identity);}else api.close();if(inFlight==api)inFlight=null;busy=false;});}
   catch(Exception e){api.close();h.post(()->{if(inFlight==api){inFlight=null;if(allowed())status.setText("اتصال تأیید نشد؛ توکن، دسترسی شبکه یا پاسخ سرویس را بررسی کن.");}busy=false;});}
  },"jarvis-bot-connect").start();
 }
 private void poll(MessengerProtocol.Provider p){
  if(!allowed()||busy)return;Session s=sessions.get(p);
  if(s==null){status.setText("ابتدا هویت ربات را بررسی کن.");return;}
  if(inbox.size()>30){status.setText("صندوق پر است؛ ابتدا درخواست‌ها را بررسی کن.");return;}
  busy=true;status.setText("در حال دریافت درخواست‌های معرفی...");
  new Thread(()->{
   try{MessengerApi.Batch batch=s.api.poll(s.offset);
    h.post(()->{if(allowed()&&sessions.get(p)==s){
     for(MessengerApi.Inbound m:batch.inquiries())if(inbox.stream().noneMatch(x->x.p()==p&&x.data().chat().equals(m.chat())&&x.data().message().equals(m.message())))inbox.add(new Inquiry(p,s,m));
     s.offset=batch.nextOffset();render();status.setText("دریافت از API انجام شد؛ درخواست‌های معرفی جدید: "+batch.inquiries().size());
    }busy=false;});
   }catch(Exception e){h.post(()->{if(allowed())status.setText("دریافت ناموفق؛ هیچ دریافت یا ارسالی تأیید نشد.");busy=false;});}
  },"jarvis-bot-poll").start();
 }
 private void render(){
  list.removeAllViews();
  for(Inquiry i:inbox){
   TextView t=new TextView(this);t.setText(i.p()+" | درخواست: "+i.data().text());list.addView(t);
   button(list,"بررسی و پاسخ به همین درخواست",()->confirm(i));
   if(MessengerProtocol.inquiryKind(i.data().text())==MessengerProtocol.InquiryKind.REGISTRATION)
    button(list,"ثبت همین متقاضی در دفتر مشترک",()->registerInquiry(i));
   button(list,"حذف از فهرست محلی",()->{if(!busy){inbox.remove(i);render();} });
  }
 }
 private void registerInquiry(Inquiry i){
  if(!allowed()||busy||sessions.get(i.p())!=i.s()||!inbox.contains(i)||MessengerProtocol.inquiryKind(i.data().text())!=MessengerProtocol.InquiryKind.REGISTRATION)return;
  LinearLayout fields=new LinearLayout(this);fields.setOrientation(1);fields.setPadding(24,12,24,12);
  EditText number=new EditText(this);number.setHint("شماره مستقل تأییدشده مشتری");number.setInputType(InputType.TYPE_CLASS_PHONE);number.setSaveEnabled(false);fields.addView(number);
  EditText name=new EditText(this);name.setHint("نام مشتری (اختیاری)");name.setSaveEnabled(false);fields.addView(name);
  CheckBox verified=new CheckBox(this);verified.setText("شماره مشتری را مستقل بررسی کرده‌ام؛ شناسه چت شماره تلفن نیست");fields.addView(verified);
  new AlertDialog.Builder(this).setTitle("ثبت محلی متقاضی — بدون دریافت وجه").setView(fields).setNegativeButton("لغو",null).setPositiveButton("ثبت",(dialog,w)->{
   if(!allowed()||busy||sessions.get(i.p())!=i.s()||!inbox.contains(i)||!verified.isChecked())return;
   try(MerchantLedger ledger=new MerchantLedger(this)){
    ledger.register(number.getText().toString(),name.getText().toString(),i.p()==MessengerProtocol.Provider.BALE?"bale":"rubika",true,true);
    status.setText("متقاضی در دفتر مشترک ثبت یا سابقه موجود بازیابی شد؛ پرداخت و ارسال پیام انجام نشد.");
   }catch(Exception e){status.setText("ثبت مشتری ناموفق؛ شماره یا وضعیت دفتر معتبر نیست.");}
  }).show();
 }
 private String dedupe(Inquiry i)throws Exception{
  String key=i.p()+"|"+i.s().identity+"|"+i.data().chat()+"|"+i.data().message();
  byte[] digest=MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
  StringBuilder out=new StringBuilder();for(byte b:digest)out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();
 }
 private void confirm(Inquiry i){
  if(!allowed()||busy||sessions.get(i.p())!=i.s()||!inbox.contains(i))return;
  new AlertDialog.Builder(this).setTitle("ارسال پاسخ فقط به همین متقاضی؟").setMessage(MessengerProtocol.replyText(i.data().text()))
   .setPositiveButton("ارسال پاسخ آزمایشی",(d,w)->send(i)).setNegativeButton("لغو",null).show();
 }
 private void send(Inquiry i){
  if(!allowed()||busy||sessions.get(i.p())!=i.s()||!inbox.contains(i))return;
  try{
   String key=dedupe(i);
   var prefs=getSharedPreferences("bot_review_attempts",MODE_PRIVATE);
   if(prefs.contains(key)){status.setText("برای این درخواست قبلاً ارسال تلاش شده؛ ارسال تکراری مسدود شد.");return;}
   if(prefs.getAll().size()>=2000){status.setText("سقف ثبت تلاش‌ها پر شده؛ ارسال غیرفعال است.");return;}
   // Mark before network send. An uncertain result is not retried automatically.
   if(!prefs.edit().putBoolean(key,true).commit())throw new IllegalStateException("dedupe persistence");
  }catch(Exception e){status.setText("کنترل ارسال تکراری ناموفق؛ ارسال انجام نشد.");return;}
  busy=true;
  new Thread(()->{
   try{
    if(!authorized||!active)throw new IllegalStateException("revoked");
    i.s().api.reply(i.data());
    h.post(()->{if(allowed()){inbox.remove(i);render();status.setText("API پیام‌رسان پذیرش ارسال پاسخ را تأیید کرد؛ خوانده‌شدن پیام تأیید نشده.");}busy=false;});
   }catch(Exception e){h.post(()->{if(allowed())status.setText("نتیجه ارسال تأیید نشد؛ تکرار خودکار مسدود است.");busy=false;});}
  },"jarvis-bot-reply").start();
 }
 @Override protected void onResume(){super.onResume();active=authorized;}
 @Override protected void onPause(){active=false;closeConnections();super.onPause();}
 @Override protected void onStop(){revoke();super.onStop();}
 @Override protected void onDestroy(){authorized=false;active=false;closeConnections();h.removeCallbacksAndMessages(null);if(registered)unregisterReceiver(locked);super.onDestroy();}
}
