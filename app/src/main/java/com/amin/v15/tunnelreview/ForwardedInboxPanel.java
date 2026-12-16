package com.amin.v15.tunnelreview;

import android.app.AlertDialog;
import android.content.Context;
import android.os.*;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import java.io.File;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Explicit foreground retrieval panel inside the existing private secretary. */
final class ForwardedInboxPanel extends LinearLayout {
 private final BooleanSupplier allowed;private final File root;private final Runnable refresh;
 private final Handler h=new Handler(Looper.getMainLooper());
 private final EditText endpoint,token;private final TextView status;private final LinearLayout rows;private final Button fetch;
 private volatile ForwardedInboxClient client;
 private long generation;private boolean busy;
 ForwardedInboxPanel(Context c,BooleanSupplier allowed,File root,Runnable refresh){
  super(c);this.allowed=allowed;this.root=root;this.refresh=refresh;setOrientation(VERTICAL);
  TextView info=new TextView(c);info.setText("صندوق اختیاری منشی SIP — فقط پیام دارای رضایت از مرکز تلفن مورد اعتماد خودت. هنوز سرویس واقعی یا انتقال تماس فعال نشده است. دانلود انتخابی و محلی؛ بدون حذف نسخه سرور یا ارسال به ChatGPT.");addView(info);
  endpoint=field("نشانی HTTPS مرکز تماس خودت",false);token=field("توکن مستقل صندوق خصوصی",true);
  fetch=new Button(c);fetch.setText("بررسی و دریافت فهرست پیام‌های منشی");addView(fetch);fetch.setOnClickListener(v->confirmList());
  Button stop=new Button(c);stop.setText("قطع دسترسی صندوق SIP");addView(stop);stop.setOnClickListener(v->clear());
  status=new TextView(c);addView(status);rows=new LinearLayout(c);rows.setOrientation(VERTICAL);addView(rows);
 }
 private EditText field(String hint,boolean secret){
  EditText e=new EditText(getContext());e.setHint(hint);e.setSingleLine(true);e.setSaveEnabled(false);e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
  e.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);if(secret)e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);addView(e);return e;
 }
 private void confirmList(){
  if(!allowed.getAsBoolean()||busy)return;
  String address=endpoint.getText().toString(),key=token.getText().toString();
  final String host;
  try{host=ApiBridgeClient.endpoint(address).getHost();if(!ApiBridgeClient.validToken(key))throw new IllegalArgumentException();}
  catch(Exception e){status.setText("نشانی یا توکن نامعتبر است؛ چیزی ارسال نشد.");return;}
  new AlertDialog.Builder(getContext()).setTitle("دسترسی به صندوق خصوصی مرکز تماس؟").setMessage("مقصد: "+host+"\nفقط فهرست پیام‌های دارای رضایت. صدای تماس تنها با انتخاب جداگانه دریافت خواهد شد.")
   .setNegativeButton("لغو",null).setPositiveButton("دریافت فهرست",(dialog,w)->{
    if(!allowed.getAsBoolean()||busy||!address.equals(endpoint.getText().toString())||!key.equals(token.getText().toString()))return;
    disconnect();final ForwardedInboxClient current;
    try{current=new ForwardedInboxClient(address,key,allowed);}catch(Exception e){status.setText("اتصال آماده نشد.");return;}
    client=current;long ticket=++generation;busy=true;fetch.setEnabled(false);rows.removeAllViews();status.setText("دریافت فهرست…");
    new Thread(()->{
     List<ForwardedInboxClient.Item> result=null;try{result=current.list();}catch(Exception ignored){}
     final List<ForwardedInboxClient.Item> exact=result;
     h.post(()->{if(!valid(ticket,current))return;busy=false;fetch.setEnabled(true);
      if(exact==null){disconnect();status.setText("صندوق تأیید نشد.");return;}
      status.setText("پیام‌های معتبر در فهرست: "+exact.size());
      for(var item:exact){
       Button pick=new Button(getContext());pick.setText(java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(item.time()))+" — "+Math.round(item.seconds())+" ثانیه؛ دریافت");
       rows.addView(pick);pick.setOnClickListener(v->confirmMessage(current,item));
      }
     });
    },"jarvis-inbox-list").start();
   }).show();
 }
 private boolean valid(long ticket,ForwardedInboxClient current){return allowed.getAsBoolean()&&ticket==generation&&client==current;}
 private void confirmMessage(ForwardedInboxClient current,ForwardedInboxClient.Item item){
  if(!allowed.getAsBoolean()||busy||client!=current)return;
  new AlertDialog.Builder(getContext()).setTitle("دریافت همین پیام صوتی؟").setMessage("مرکز تماس رضایت با کلید ۱ را ثبت کرده است. فقط اگر این مرکز متعلق به تو و نگهداری این پیام مجاز است، تأیید کن. نسخه سرور حذف نمی‌شود.")
   .setNegativeButton("لغو",null).setPositiveButton("دریافت و ذخیره",(d,w)->{
    if(!allowed.getAsBoolean()||busy||client!=current)return;
    busy=true;fetch.setEnabled(false);long ticket=generation;
    new Thread(()->{
     String result;try{result=current.save(item,root)?"پیام با هش معتبر در آرشیو محلی ذخیره شد.":"این پیام قبلاً در آرشیو موجود است.";}catch(Exception e){result="دریافت یا بررسی پیام ناموفق بود.";}
     final String exact=result;
     h.post(()->{if(valid(ticket,current)){busy=false;fetch.setEnabled(true);status.setText(exact);refresh.run();}});
    },"jarvis-inbox-save").start();
   }).show();
 }
 private void disconnect(){generation++;ForwardedInboxClient old=client;client=null;if(old!=null)old.close();busy=false;fetch.setEnabled(true);rows.removeAllViews();}
 void clear(){disconnect();endpoint.setText("");token.setText("");status.setText("صندوق قطع شد؛ داده‌های ذخیره‌شده محلی باقی می‌مانند.");}
}
