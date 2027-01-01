package com.amin.voiceassistant.owner;
import android.app.*;
import android.os.*;
import android.widget.TextView;

/** Not a lock replacement. Only Android's credential UI can dismiss secure keyguard. */
public final class UnlockActivity extends Activity {
 @Override protected void onCreate(Bundle saved){super.onCreate(saved);setShowWhenLocked(true);
  if(!VoiceCommandService.claimUnlock(this,getIntent().getStringExtra("token"))){finish();return;}
  KeyguardManager k=getSystemService(KeyguardManager.class);
  if(k==null||!k.isDeviceSecure()||!k.isKeyguardLocked()){finish();return;}
  TextView v=new TextView(this);v.setText("درخواست صوتی دریافت شد. قفل گوشی را با روش امن خود اندروید باز کن.");v.setTextSize(20);v.setPadding(36,48,36,36);setContentView(v);
  k.requestDismissKeyguard(this,new KeyguardManager.KeyguardDismissCallback(){
   @Override public void onDismissSucceeded(){finish();}
   @Override public void onDismissCancelled(){finish();}
   @Override public void onDismissError(){finish();}
  });
 }
}
