package com.amin.v15.tunnelreview;

import android.content.Context;
import android.widget.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Explicit foreground rehearsal with the real state machine and fixed synthetic
 * input only. Never creates a telephone call, stores a customer record, or listens. */
final class SecretaryRehearsalPanel extends LinearLayout {
 static final String DEMO_MESSAGE="پیام کاملاً آزمایشی: لطفاً برای سفارش رنگ تماس بگیرید.";
 private final BooleanSupplier allowed;
 private final Consumer<String> speak;
 private final Runnable stopSound;
 private final TextView stateText,scriptText;
 private final Button begin,ring,yes,no,message,stop;
 private SecretarySession session;
 private String demoSaved="";
 SecretaryRehearsalPanel(Context c,BooleanSupplier allowed,Consumer<String> speak,Runnable stopSound){
  super(c);this.allowed=allowed;this.speak=speak;this.stopSound=stopSound;
  setOrientation(VERTICAL);
  TextView info=new TextView(c);info.setText("تمرین محلی منشی — بدون تماس واقعی، میکروفون، پیامک یا داده مشتری. زنگ‌ها و پاسخ تماس‌گیرنده صرفاً آزمایشی هستند.");addView(info);
  stateText=new TextView(c);stateText.setTag("secretary-rehearsal-state");addView(stateText);
  scriptText=new TextView(c);scriptText.setTag("secretary-rehearsal-script");addView(scriptText);
  begin=button("شروع تمرین تازه","begin",()->{
   cancel();if(!allowed.getAsBoolean())return;
   session=new SecretarySession(true,true,text->{if(!allowed.getAsBoolean())throw new SecurityException("expired");if(!DEMO_MESSAGE.equals(text))throw new IllegalArgumentException("fixture only");demoSaved=text;});
   scriptText.setText("در انتظار پنج زنگ آزمایشی.");render();
  });
  ring=button("ثبت یک زنگ کامل آزمایشی","ring",()->{
   if(!usable()||session.state()!=SecretarySession.State.RINGING)return;
   if(!session.completedRing(session.rings()+1,true))return;
   if(session.state()==SecretarySession.State.ELIGIBLE)output(session.mediaAccepted(true,true));
   render();
  });
  yes=button("تماس‌گیرنده آزمایشی رضایت داد","yes",()->{
   if(!usable()||session.state()!=SecretarySession.State.AWAITING_CONSENT)return;
   output(session.consent(true));render();
  });
  no=button("تماس‌گیرنده آزمایشی رضایت نداد","no",()->{
   if(!usable()||session.state()!=SecretarySession.State.AWAITING_CONSENT)return;
   output(session.consent(false));render();
  });
  message=button("دریافت پیام متنی نمونه","message",()->{
   if(!usable()||session.state()!=SecretarySession.State.AWAITING_MESSAGE)return;
   try{output(session.message(DEMO_MESSAGE));}
   catch(Exception e){scriptText.setText("ثبت موقت پیام نمونه ناموفق بود؛ تأیید انجام نشد.");}
   render();
  });
  stop=button("مالک پاسخ داد / تماس آزمایشی پایان یافت","stop",this::cancel);
  render();
 }
 private Button button(String text,String tag,Runnable action){
  Button b=new Button(getContext());b.setText(text);b.setTag("secretary-rehearsal-"+tag);addView(b);
  b.setOnClickListener(v->{if(allowed.getAsBoolean())action.run();else cancel();});return b;
 }
 private boolean usable(){return allowed.getAsBoolean()&&session!=null;}
 private void output(String phrase){
  if(phrase==null||phrase.isEmpty()||!usable())return;
  scriptText.setText(phrase);speak.accept(phrase);
 }
 void cancel(){
  if(session!=null)session.stop();
  session=null;demoSaved="";stopSound.run();scriptText.setText("تمرین متوقف شد؛ هیچ پیامی در آرشیو واقعی ثبت نشده است.");render();
 }
 private void render(){
  SecretarySession.State s=session==null?SecretarySession.State.STOPPED:session.state();
  String text="تمرین: "+switch(s){
   case RINGING->"زنگ آزمایشی "+session.rings()+" از ۵";
   case ELIGIBLE->"آماده معرفی آزمایشی";
   case AWAITING_CONSENT->"در انتظار رضایت آزمایشی";
   case AWAITING_MESSAGE->"در انتظار پیام نمونه";
   case COMPLETE->"تمرین کامل شد؛ پیام فقط در حافظه موقت: "+demoSaved+" | نوع احتمالی: "+SecretaryPolicy.label(SecretaryPolicy.classify(demoSaved));
   case UNAVAILABLE->"مسیر صوتی آزمایشی در دسترس نیست";
   case STOPPED->"متوقف";
  };
  stateText.setText(text);
  begin.setEnabled(true);
  ring.setEnabled(s==SecretarySession.State.RINGING);
  yes.setEnabled(s==SecretarySession.State.AWAITING_CONSENT);no.setEnabled(s==SecretarySession.State.AWAITING_CONSENT);
  message.setEnabled(s==SecretarySession.State.AWAITING_MESSAGE);
  stop.setEnabled(session!=null);
 }
}
