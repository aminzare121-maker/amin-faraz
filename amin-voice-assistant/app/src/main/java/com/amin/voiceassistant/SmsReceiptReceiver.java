package com.amin.voiceassistant.owner;
import android.app.Activity;
import android.content.*;
import android.widget.Toast;
public final class SmsReceiptReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent i){
  if(i==null||!"com.amin.voiceassistant.owner.SMS_SENT".equals(i.getAction()))return;
  Toast.makeText(c,getResultCode()==Activity.RESULT_OK?"اپراتور ارسال پیامک را تأیید کرد؛ تحویل به گیرنده هنوز تأیید نشده.":"ارسال پیامک تأیید نشد؛ تکرار خودکار انجام نمی‌شود.",Toast.LENGTH_LONG).show();
 }
}
