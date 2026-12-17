package com.amin.v15.tunnelreview;
import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class MerchantActivity extends Activity {
 private static String permit;private static long permitDeadline;
 static synchronized void open(Activity owner){
  permit=UUID.randomUUID().toString();permitDeadline=SystemClock.elapsedRealtime()+15000;
  owner.startActivity(new Intent(owner,MerchantActivity.class).putExtra("permit",permit));
 }
 private static synchronized boolean take(String p){
  boolean valid=permit!=null&&permit.equals(p)&&SystemClock.elapsedRealtime()<permitDeadline;
  permit=null;permitDeadline=0;return valid;
 }
 private final Handler h=new Handler(Looper.getMainLooper());
 private boolean active,authorized,registered;private long expires;
 private volatile boolean loadingRate;private Thread rateWorker;
 private MerchantLedger ledger;private LinearLayout root,entries;private TextView status;
 private final BroadcastReceiver locked=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){if(Intent.ACTION_SCREEN_OFF.equals(i.getAction()))revoke();}};
 private void revoke(){authorized=false;active=false;finish();}
 private boolean allowed(){
  KeyguardManager km=getSystemService(KeyguardManager.class);
  return authorized&&active&&!isFinishing()&&SystemClock.elapsedRealtime()<expires&&km!=null&&!km.isDeviceLocked()&&!km.isKeyguardLocked();
 }
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);authorized=take(getIntent().getStringExtra("permit"));if(!authorized){finish();return;}
  expires=SystemClock.elapsedRealtime()+600000;getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);
  if(Build.VERSION.SDK_INT>=33)registerReceiver(locked,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(locked,f);
  registered=true;h.postDelayed(this::revoke,600000);
  ledger=new MerchantLedger(this);
  ScrollView sc=new ScrollView(this);root=new LinearLayout(this);root.setOrientation(1);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
  int pad=(int)(16*getResources().getDisplayMetrics().density);root.setPadding(pad,pad,pad,pad);sc.addView(root);setContentView(sc);
  label(root,"دفتر مشترک مشتریان جارویس — آزمایشی\nثبت محلی درخواست‌های واقعی با تأیید مالک؛ بله و روبیکا در یک دفتر. اشتراک پایه ۴ دلار برای ۳۰ روز؛ خدمات مستمر پروژه/GOAL جداگانه ۵ دلار برای هر ۲۴ ساعت خریداری‌شده. مبلغ تومان از نرخ فروش تتر آبان‌تتر به خریدار در زمان استعلام؛ بدون نرخ دستی یا حدسی. خرید و پرداخت واقعی غیرفعال است.");
  status=label(root,"");
  button(root,"تنظیم خصوصی مقصد پرداخت پروژه توسط مالک",this::paymentSettings);
  button(root,"ثبت مشتری متقاضی",this::register);
  entries=new LinearLayout(this);entries.setOrientation(1);root.addView(entries);
  button(root,"خروج و قفل دفتر",this::revoke);
 }
 private TextView label(LinearLayout l,String text){TextView t=new TextView(this);t.setText(text);l.addView(t);return t;}
 private void button(LinearLayout l,String text,Runnable r){Button b=new Button(this);b.setText(text);l.addView(b);b.setOnClickListener(v->{if(allowed())r.run();});}
 private EditText field(LinearLayout l,String hint,int type){EditText e=new EditText(this);e.setHint(hint);e.setSingleLine(true);e.setSaveEnabled(false);e.setInputType(type);l.addView(e);return e;}
 private CheckBox check(LinearLayout l,String text){CheckBox c=new CheckBox(this);c.setText(text);l.addView(c);return c;}
 private LinearLayout form(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(24,12,24,12);return l;}
 private void safe(Runnable r){
  if(!allowed())return;
  try{r.run();refresh();}catch(Exception e){status.setText("عملیات انجام نشد؛ ورودی، مجوز یا وضعیت سفارش معتبر نیست.");}
 }
 private void register(){
  LinearLayout l=form();EditText phone=field(l,"شماره تأییدشده مشتری",InputType.TYPE_CLASS_PHONE),name=field(l,"نام (اختیاری)",InputType.TYPE_CLASS_TEXT);
  Spinner source=new Spinner(this);source.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"بله","روبیکا","تلفن","مراجعه مستقیم"}));l.addView(source);
  CheckBox requested=check(l,"مشتری خودش درخواست خدمات داده است"),confirmed=check(l,"مالک شماره را مستقل بررسی کرده است");
  new AlertDialog.Builder(this).setTitle("ثبت محلی متقاضی").setView(l).setNegativeButton("لغو",null).setPositiveButton("ثبت",(d,w)->safe(()->{
   String[] sources={"bale","rubika","phone","direct"};
   ledger.register(phone.getText().toString(),name.getText().toString(),sources[source.getSelectedItemPosition()],requested.isChecked(),confirmed.isChecked());
   status.setText("مشتری ثبت شد یا سابقه موجود بدون تکرار بازیابی شد.");
  })).show();
 }
 private void refresh(){
  if(!allowed()||entries==null)return;entries.removeAllViews();
  try(Cursor c=ledger.customers()){
   while(c.moveToNext()){
    final String id=c.getString(0);String phone=c.getString(1),name=c.getString(2),source=c.getString(3);boolean opted=c.getInt(4)==1;
    label(entries,name+" | "+phone+" | "+source+"\\nرضایت معرفی محصولات آینده: "+(opted?"دارد":"ندارد"));
    button(entries,"سفارش آزمایشی جدید",()->quote(id));
    button(entries,"مشاهده سفارش‌ها",()->showQuotes(id));
    button(entries,"پیش‌فاکتور خدمات مستمر پروژه — روزانه ۵ دلار",()->projectQuote(id));
    button(entries,"مشاهده پیش‌فاکتورهای پروژه",()->showProjects(id));
    button(entries,opted?"لغو رضایت معرفی":"ثبت رضایت مستقل معرفی",()->new AlertDialog.Builder(this).setTitle(opted?"لغو رضایت؟":"آیا مشتری صریحاً درخواست دریافت معرفی محصولات آینده را داده است؟").setNegativeButton("لغو",null).setPositiveButton("تأیید",(d,w)->safe(()->ledger.updates(id,!opted,!opted))).show());
    button(entries,"حذف مشتری و سفارش‌های آزمایشی",()->new AlertDialog.Builder(this).setTitle("حذف دائمی این مشتری و سفارش‌های آزمایشی؟").setNegativeButton("لغو",null).setPositiveButton("حذف",(d,w)->safe(()->ledger.remove(id))).show());
   }
  }catch(Exception e){status.setText("خواندن دفتر ناموفق بود.");}
 }
 private android.content.SharedPreferences paymentPrefs(){return getSharedPreferences("jarvis_owner_payment_destinations",MODE_PRIVATE);}
 private void paymentSettings(){
  LinearLayout f=form();EditText toman=field(f,"همان مقصد پرداخت تومانی (متن اعلامی مالک)",InputType.TYPE_CLASS_TEXT),crypto=field(f,"آدرس دریافت USDT شبکه BSC (BEP20)",InputType.TYPE_CLASS_TEXT);
  toman.setText(paymentPrefs().getString("toman",""));crypto.setText(paymentPrefs().getString("usdt_bsc",""));
  label(f,"آدرس و شماره حساب فقط مقصد اعلامی هستند؛ هیچ دسترسی به حساب، کلید خصوصی، رمز یا موجودی لازم نیست. آدرس را از گزینه کپی صرافی وارد و شبکه و حداقل واریز را مستقل بررسی کنید.");
  CheckBox verified=check(f,"مالک مقصدها و شبکه و حداقل واریز را مستقلاً بررسی کرده است");
  new AlertDialog.Builder(this).setTitle("تنظیم مقصد پرداخت خصوصی").setView(f).setNegativeButton("لغو",null).setPositiveButton("ثبت مقصدها",(x,y)->safe(()->{
   if(!verified.isChecked())throw new SecurityException();
   String tm=toman.getText().toString().trim(),us=crypto.getText().toString().trim();
   if(!tm.isEmpty())tm=MerchantRules.destination("toman",tm);
   if(!us.isEmpty())us=MerchantRules.destination("usdt_bsc",us);
   if(!paymentPrefs().edit().putString("toman",tm).putString("usdt_bsc",us).commit())throw new IllegalStateException();
   status.setText("مقصدهای پرداخت خصوصی ثبت شدند؛ پرداخت یا تأیید تراکنش انجام نشد.");
  })).show();
 }
 private void projectQuote(String customer){
  if(loadingRate)return;
  LinearLayout f=form();EditText desc=field(f,"عنوان پروژه یا خدمت مستمر",InputType.TYPE_CLASS_TEXT),days=field(f,"تعداد روز (هر روز ۲۴ ساعت)",InputType.TYPE_CLASS_NUMBER);days.setText("1");
  Spinner method=new Spinner(this);method.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"تومان","تتر — BSC (BEP20)"}));f.addView(method);
  label(f,"۵ دلار به ازای هر روز خدمت مستمر؛ جدا از اشتراک ۴ دلاری. پرداخت فقط با انتخاب مشتری؛ تمدید یا برداشت خودکار وجود ندارد.");
  new AlertDialog.Builder(this).setTitle("پیش‌فاکتور پروژه").setView(f).setNegativeButton("لغو",null).setPositiveButton("محاسبه",(x,y)->{
   if(!allowed()||loadingRate)return;
   final int n;final String title=desc.getText().toString().trim(),kind=method.getSelectedItemPosition()==0?"toman":"usdt_bsc",destination;
   try{n=Integer.parseInt(MerchantRules.digits(days.getText().toString()));MerchantRules.projectUsd(n);destination=MerchantRules.destination(kind,paymentPrefs().getString(kind,""));if(title.isEmpty()||title.length()>240)throw new IllegalArgumentException();}
   catch(Exception e){status.setText("عنوان، روزها یا مقصد پرداخت هنوز معتبر نیست؛ پیش‌فاکتور صادر نشد.");return;}
   if("usdt_bsc".equals(kind)){previewProject(customer,title,n,kind,destination,null);return;}
   loadingRate=true;status.setText("استعلام عمومی نرخ فروش آبان‌تتر...");
   rateWorker=new Thread(()->{
    try{var rate=AbanRateSource.fetch();h.post(()->{loadingRate=false;if(allowed())previewProject(customer,title,n,kind,destination,rate);});}
    catch(Exception e){h.post(()->{loadingRate=false;if(allowed())status.setText("نرخ معتبر دریافت نشد؛ پیش‌فاکتور تومانی صادر نشد.");});}
   },"jarvis-project-rate");rateWorker.start();
  }).show();
 }
 private void previewProject(String customer,String title,int days,String method,String destination,MerchantRules.RateQuote rate){
  if(!allowed())return;
  try{
   String amount="toman".equals(method)?rate.projectAmount(days)+" تومان (نرخ "+rate.toman()+" تومان)":MerchantRules.projectUsd(days)+" USDT — "+MerchantRules.PROJECT_NETWORK;
   new AlertDialog.Builder(this).setTitle("تأیید مبلغ و مقصد ثابت پروژه").setMessage(title+"\n"+days+" روز × ۵ دلار = "+amount+"\nمقصد: "+destination+"\nاعتبار پیش‌فاکتور ۲۴ ساعت؛ شروع خدمت پس از تأیید مستقل پرداخت. هیچ انتقال وجه خودکار انجام نمی‌شود.").setNegativeButton("لغو",null).setPositiveButton("ثبت پیش‌فاکتور",(x,y)->safe(()->{
    if(!destination.equals(paymentPrefs().getString(method,"")))throw new SecurityException("destination changed");
    ledger.projectQuote(customer,title,days,method,destination,rate);status.setText("پیش‌فاکتور پروژه ثبت شد؛ هیچ پرداختی تأیید نشده است.");
   })).show();
  }catch(Exception e){status.setText("محاسبه مبلغ معتبر نیست.");}
 }
 private void showProjects(String customer){
  LinearLayout f=form();
  try(Cursor c=ledger.projectQuotes(customer)){
   while(c.moveToNext()){
    String id=c.getString(0),state=c.getString(8),method=c.getString(4);
    boolean expired=c.getLong(7)<=System.currentTimeMillis();
    String amount="toman".equals(method)?c.getLong(6)+" تومان":c.getLong(3)+" USDT — "+MerchantRules.PROJECT_NETWORK;
    label(f,c.getString(1)+" | "+c.getInt(2)+" روز | "+amount+"\nمقصد ثبت‌شده: "+c.getString(5)+"\n"+state+(expired?" | منقضی":""));
    if(state.equals("review_quote")&&!expired)button(f,"ثبت ادعای رسید، بدون تأیید پرداخت",()->{
     LinearLayout refForm=form();EditText ref=field(refForm,"شناسه رسید یا هش تراکنش",InputType.TYPE_CLASS_TEXT);
     new AlertDialog.Builder(this).setTitle("رسید به معنای پرداخت نیست").setView(refForm).setNegativeButton("لغو",null).setPositiveButton("ثبت",(x,y)->safe(()->ledger.projectReceipt(id,ref.getText().toString()))).show();
    });
    if(!state.equals("cancelled"))button(f,"لغو پیش‌فاکتور پروژه",()->safe(()->ledger.cancelProject(id)));
   }
  }
  ScrollView sc=new ScrollView(this);sc.addView(f);new AlertDialog.Builder(this).setTitle("پیش‌فاکتورهای خدمات مستمر").setView(sc).setPositiveButton("بستن",null).show();
 }
 private void quote(String id){
  if(loadingRate){status.setText("استعلام قبلی هنوز پایان نیافته است.");return;}
  LinearLayout l=form();EditText model=field(l,"مدل گوشی",InputType.TYPE_CLASS_TEXT),sdk=field(l,"API اندروید (مثلاً ۳۳)",InputType.TYPE_CLASS_NUMBER);
  CheckBox arm=check(l,"معماری ARM64 تأیید شده"),chat=check(l,"ChatGPT نصب و قابل استفاده است");
  label(l,"تعرفه: ۴ دلار / ۳۰ روز. نرخ فروش یک تتر آبان‌تتر به خریدار × ۴. هیچ داده مشتری برای استعلام ارسال نمی‌شود.");
  new AlertDialog.Builder(this).setTitle("استعلام نرخ و پیش‌فاکتور — بدون دریافت وجه").setView(l).setNegativeButton("لغو",null).setPositiveButton("استعلام و محاسبه",(d,w)->{
   if(!allowed()||loadingRate)return;
   final String device=model.getText().toString();final int api;
   try{api=Integer.parseInt(MerchantRules.digits(sdk.getText().toString()));}catch(RuntimeException e){status.setText("نسخه اندروید معتبر نیست.");return;}
   final String abi=arm.isChecked()?"arm64-v8a":"unknown";final boolean hasChat=chat.isChecked();
   if(device.trim().isEmpty()||device.length()>128||!MerchantRules.compatible(api,abi,hasChat)){status.setText("مشخصات یا سازگاری گوشی تأیید نشده.");return;}
   loadingRate=true;status.setText("در حال دریافت نرخ عمومی آبان‌تتر...");
   rateWorker=new Thread(()->{
    try{
     final MerchantRules.RateQuote rate=AbanRateSource.fetch();
     h.post(()->{loadingRate=false;if(!allowed())return;
      if(!rate.fresh(System.currentTimeMillis())){status.setText("نرخ منقضی شده؛ دوباره استعلام کنید.");return;}
      String amount=java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("fa-IR")).format(rate.amount());
      new AlertDialog.Builder(this).setTitle("پیش‌فاکتور ماهانه جارویس").setMessage("نرخ فروش صرافی به خریدار: "+rate.toman()+" تومان برای هر تتر\n۴ × نرخ = "+amount+" تومان\nزمان دریافت نرخ: "+java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(rate.observedAt()))+"\nمدت: ۳۰ روز؛ اعتبار پیش‌فاکتور پس از ثبت: ۲۴ ساعت. بدون دریافت وجه.").setNegativeButton("لغو",null).setPositiveButton("ثبت مبلغ",(x,y)->safe(()->{
       ledger.quote(id,device,api,abi,hasChat,rate);status.setText("پیش‌فاکتور "+amount+" تومان ثبت شد؛ پرداخت واقعی فعال نیست.");
      })).show();
     });
    }catch(Exception e){h.post(()->{loadingRate=false;if(allowed())status.setText("نرخ معتبر آبان‌تتر دریافت نشد؛ پیش‌فاکتور صادر نشد. دوباره استعلام کنید.");});}
   },"jarvis-aban-rate");rateWorker.start();
  }).show();
 }
 private void showQuotes(String id){
  LinearLayout l=form();
  try(Cursor c=ledger.quotes(id)){
   while(c.moveToNext()){
    String q=c.getString(0),state=c.getString(4);boolean expired=c.getLong(3)<=System.currentTimeMillis();
    String source=c.getString(7).equals(MerchantRules.RATE_SOURCE)?"نرخ فروش آبان‌تتر":"نرخ دستی قدیمی";
    label(l,c.getString(1)+" | "+c.getLong(2)+" تومان\n"+c.getInt(5)+" دلار / "+c.getInt(6)+" روز | "+source+" | "+java.math.BigDecimal.valueOf(c.getLong(8),2).stripTrailingZeros().toPlainString()+" تومان\n"+state+(expired?" | منقضی":""));
    if(state.equals("review_quote")&&!expired)button(l,"ثبت شناسه ادعای رسید (نه تأیید واریز)",()->{
     LinearLayout f=form();EditText ref=field(f,"شناسه آزمایشی رسید",InputType.TYPE_CLASS_TEXT);
     new AlertDialog.Builder(this).setTitle("رسید به معنای پرداخت نیست").setView(f).setNegativeButton("لغو",null).setPositiveButton("ثبت",(d,w)->safe(()->ledger.receipt(q,ref.getText().toString()))).show();
    });
    if(!state.equals("cancelled"))button(l,"لغو پیش‌فاکتور آزمایشی",()->safe(()->ledger.cancel(q)));
   }
  }
  ScrollView sc=new ScrollView(this);sc.addView(l);new AlertDialog.Builder(this).setTitle("سفارش‌های محلی آزمایشی").setView(sc).setPositiveButton("بستن",null).show();
 }
 @Override protected void onResume(){super.onResume();active=authorized;if(active)refresh();}
 @Override protected void onPause(){active=false;super.onPause();}
 @Override protected void onStop(){revoke();super.onStop();}
 @Override protected void onDestroy(){authorized=false;active=false;if(rateWorker!=null)rateWorker.interrupt();h.removeCallbacksAndMessages(null);if(registered)unregisterReceiver(locked);if(ledger!=null)ledger.close();super.onDestroy();}
}
