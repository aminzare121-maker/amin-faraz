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
  label(root,"دفتر مشترک مشتریان جارویس — آزمایشی\nثبت محلی درخواست‌های واقعی با تأیید مالک؛ بله و روبیکا در یک دفتر. قیمت ۷ دلار، مدت ۳۶۵ روز. مبلغ آزمایشی از نرخ دستی، نه نرخ زنده. خرید و پرداخت واقعی غیرفعال است.");
  status=label(root,"");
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
    button(entries,opted?"لغو رضایت معرفی":"ثبت رضایت مستقل معرفی",()->new AlertDialog.Builder(this).setTitle(opted?"لغو رضایت؟":"آیا مشتری صریحاً درخواست دریافت معرفی محصولات آینده را داده است؟").setNegativeButton("لغو",null).setPositiveButton("تأیید",(d,w)->safe(()->ledger.updates(id,!opted,!opted))).show());
    button(entries,"حذف مشتری و سفارش‌های آزمایشی",()->new AlertDialog.Builder(this).setTitle("حذف دائمی این مشتری و سفارش‌های آزمایشی؟").setNegativeButton("لغو",null).setPositiveButton("حذف",(d,w)->safe(()->ledger.remove(id))).show());
   }
  }catch(Exception e){status.setText("خواندن دفتر ناموفق بود.");}
 }
 private void quote(String id){
  LinearLayout l=form();EditText model=field(l,"مدل گوشی",InputType.TYPE_CLASS_TEXT),sdk=field(l,"API اندروید (مثلاً ۳۳)",InputType.TYPE_CLASS_NUMBER),rate=field(l,"نرخ دستی دلار به تومان",InputType.TYPE_CLASS_NUMBER);
  CheckBox arm=check(l,"معماری ARM64 تأیید شده"),chat=check(l,"ChatGPT نصب و قابل استفاده است");
  new AlertDialog.Builder(this).setTitle("پیش‌فاکتور آزمایشی — بدون دریافت وجه").setView(l).setNegativeButton("لغو",null).setPositiveButton("ثبت",(d,w)->safe(()->{
   ledger.quote(id,model.getText().toString(),Integer.parseInt(MerchantRules.digits(sdk.getText().toString())),arm.isChecked()?"arm64-v8a":"unknown",chat.isChecked(),rate.getText().toString());
   status.setText("پیش‌فاکتور آزمایشی ثبت شد؛ پرداخت و صدور مجوز واقعی فعال نیست.");
  })).show();
 }
 private void showQuotes(String id){
  LinearLayout l=form();
  try(Cursor c=ledger.quotes(id)){
   while(c.moveToNext()){
    String q=c.getString(0),state=c.getString(4);boolean expired=c.getLong(3)<=System.currentTimeMillis();
    label(l,c.getString(1)+" | "+c.getLong(2)+" تومان\\n"+state+(expired?" | منقضی":""));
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
 @Override protected void onDestroy(){authorized=false;active=false;if(registered)unregisterReceiver(locked);if(ledger!=null)ledger.close();super.onDestroy();}
}
