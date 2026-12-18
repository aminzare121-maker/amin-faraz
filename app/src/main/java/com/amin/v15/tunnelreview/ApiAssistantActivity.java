package com.amin.v15.tunnelreview;

import android.app.*;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.net.URL;

/** Owner-opened optional API screen. Credentials and replies remain in memory. */
public final class ApiAssistantActivity extends ProtectedReviewActivity {
 private final Handler h=new Handler(Looper.getMainLooper());
 private EditText endpoint,token,message;
 private TextView status,reply;
 private Button send,cancel;
 private volatile boolean active;
 private volatile ApiBridgeClient.Call inFlight;
 private long generation;
 private final UpdateHandoffGate confirmation=new UpdateHandoffGate();
 private void refreshSend(){if(send!=null)send.setEnabled(allowed()&&inFlight==null&&confirmation.idle());}
 private boolean allowed(){
  KeyguardManager km=getSystemService(KeyguardManager.class);
  return active&&permitValid()&&!isFinishing()&&km!=null&&!km.isDeviceLocked()&&!km.isKeyguardLocked();
 }
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);if(!permitValid())return;
  ScrollView sc=new ScrollView(this);LinearLayout l=new LinearLayout(this);
  l.setOrientation(1);l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
  int pad=(int)(16*getResources().getDisplayMetrics().density);l.setPadding(pad,pad,pad,pad);sc.addView(l);setContentView(sc);
  TextView info=new TextView(this);info.setText("مسیر جایگزین و اختیاری — پرسش متنی از واسط مستقل API، نه گفتگوی حساب ChatGPT یا کنترل گوشی. نیازمند سرور مورد اعتماد و حساب API جداگانه است؛ هر درخواست ممکن است هزینه داشته باشد. هیچ سرور یا حسابی خودکار ایجاد نمی‌شود. اطلاعات حساس، فایل و صدای مالک ارسال نمی‌شود. آدرس و توکن فقط در همین نشست هستند.");l.addView(info);
  endpoint=field(l,"نشانی HTTPS واسط متعلق به خودت",false,true);
  token=field(l,"توکن ۶۴ کاراکتری واسط (نه کلید OpenAI)",true,true);
  message=field(l,"پرسش متنی غیرحساس",false,false);
  send=new Button(this);send.setText("بررسی و تأیید همین پرسش");send.setTag("api-review-send");l.addView(send);send.setOnClickListener(v->confirm());
  cancel=new Button(this);cancel.setText("لغو انتظار پاسخ");l.addView(cancel);cancel.setEnabled(false);cancel.setOnClickListener(v->{cancelCall();status.setText("انتظار لغو شد؛ درخواست قبلاً ارسال‌شده ممکن است پردازش شده و هزینه داشته باشد. تکرار خودکار نمی‌شود.");});
  status=new TextView(this);status.setText("اتصال واقعی هنوز بررسی نشده است.");l.addView(status);
  reply=new TextView(this);reply.setTextIsSelectable(false);l.addView(reply);
  Button exit=new Button(this);exit.setText("خروج و پاک کردن نشست");l.addView(exit);exit.setOnClickListener(v->finish());
 }
 private EditText field(LinearLayout l,String hint,boolean secret,boolean single){
  EditText e=new EditText(this);e.setSaveEnabled(false);e.setHint(hint);e.setSingleLine(single);e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
  if(secret)e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
  if(single)e.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);l.addView(e);return e;
 }
 private void confirm(){
  if(!allowed()||inFlight!=null||!confirmation.idle())return;
  final String address=endpoint.getText().toString(),key=token.getText().toString(),text=message.getText().toString();
  final URL dest;final ApiBridgeClient.Request request;
  try{dest=ApiBridgeClient.endpoint(address);request=ApiBridgeClient.request(text);if(!ApiBridgeClient.validToken(key))throw new IllegalArgumentException();}
  catch(Exception e){status.setText("نشانی، توکن یا متن نامعتبر/خارج از محدوده است؛ چیزی ارسال نشد.");return;}
  long approval=confirmation.open(allowed());if(approval==0)return;refreshSend();
  AlertDialog prompt=new AlertDialog.Builder(this).setTitle("ارسال یک پرسش به API مستقل؟")
   .setMessage("مقصد: "+dest.getHost()+"\nمتن: "+request.text()+"\nاین مسیر با حساب ChatGPT یکسان نیست و ممکن است هزینه داشته باشد. اطلاعات را فقط به واسطی که خودت کنترل می‌کنی بفرست.")
   .setNegativeButton("لغو",null).setPositiveButton("ارسال همین پرسش",(dialog,which)->{
    if(!confirmation.begin(approval,allowed()&&inFlight==null&&address.equals(endpoint.getText().toString())&&key.equals(token.getText().toString())&&text.equals(message.getText().toString())))return;
    start(address,key,request,approval);
   }).create();
  prompt.setOnDismissListener(d->{confirmation.dismiss(approval);refreshSend();});
  prompt.show();
 }
 private void start(String address,String key,ApiBridgeClient.Request request,long approval){
  if(!allowed()||inFlight!=null){confirmation.finish(approval);refreshSend();return;}
  final ApiBridgeClient.Call call;
  try{call=new ApiBridgeClient.Call(address,key,request,this::allowed);}
  catch(Exception e){confirmation.finish(approval);refreshSend();status.setText("درخواست آماده نشد؛ چیزی ارسال نشد.");return;}
  long ticket=++generation;inFlight=call;send.setEnabled(false);cancel.setEnabled(true);
  reply.setText("");status.setText("در حال ارسال درخواست تأییدشده؛ نتیجه هنوز مشخص نیست.");
  new Thread(()->{
   ApiBridgeClient.Reply result=null;
   try{result=call.execute();}catch(Exception ignored){}
   final ApiBridgeClient.Reply exact=result;
   h.post(()->{
    if(ticket!=generation||inFlight!=call||!confirmation.finish(approval))return;
    inFlight=null;refreshSend();cancel.setEnabled(false);
    if(!allowed())return;
    if(exact==null){status.setText("پاسخ کامل برای همین شناسه تأیید نشد. ممکن است درخواست پردازش شده باشد؛ تکرار خودکار انجام نمی‌شود.");return;}
    status.setText("پاسخ متنی از واسط API مستقل دریافت شد. شناسه: "+exact.id());
    reply.setText(exact.text());
   });
  },"jarvis-api-one-request").start();
 }
 private void cancelCall(){
  generation++;confirmation.revoke();ApiBridgeClient.Call old=inFlight;inFlight=null;if(old!=null)old.cancel();
  refreshSend();if(cancel!=null)cancel.setEnabled(false);
 }
 private void erase(){
  active=false;cancelCall();
  if(endpoint!=null)endpoint.setText("");if(token!=null)token.setText("");if(message!=null)message.setText("");if(reply!=null)reply.setText("");
 }
 @Override protected void onResume(){super.onResume();active=permitValid();refreshSend();}
 @Override protected void onPause(){erase();super.onPause();}
 @Override protected void onStop(){finish();super.onStop();}
 @Override protected void onDestroy(){erase();super.onDestroy();}
}
