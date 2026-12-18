package com.amin.v15.tunnelreview;
import android.app.*;
import android.os.*;
import android.widget.*;
import java.util.*;
public final class RecipeActivity extends ProtectedReviewActivity {
 private boolean active;private TextView result;private EditText steps;
 private boolean allowed(){KeyguardManager k=getSystemService(KeyguardManager.class);return active&&permitValid()&&!isFinishing()&&k!=null&&!k.isDeviceLocked()&&!k.isKeyguardLocked();}
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);if(!permitValid())return;
  LinearLayout l=new LinearLayout(this);l.setOrientation(1);ScrollView sc=new ScrollView(this);sc.addView(l);setContentView(sc);
  TextView info=new TextView(this);info.setText("رویه‌های چندمرحله‌ای محلی: مراحل را به ترتیب از DEVICE,BATTERY,STORAGE,NETWORK,APPS انتخاب کنید. فقط نام مراحل ذخیره می‌شود؛ نتایج و داده‌ها ارسال یا ذخیره نمی‌شوند.");l.addView(info);
  steps=new EditText(this);steps.setText(getPreferences(MODE_PRIVATE).getString("recipe","DEVICE,BATTERY,STORAGE,NETWORK,APPS"));l.addView(steps);
  Button save=new Button(this);save.setText("ذخیره رویه مالک");l.addView(save);save.setOnClickListener(v->{if(!allowed())return;try{OwnerRecipe.parse(steps.getText().toString());if(!getPreferences(MODE_PRIVATE).edit().putString("recipe",steps.getText().toString()).commit()){result.setText("ذخیره رویه تأیید نشد.");return;}result.setText("ترتیب مراحل ذخیره شد؛ هیچ فرمان جدیدی تعریف نشد.");}catch(Exception e){result.setText("رویه نامعتبر است.");}});
  Button run=new Button(this);run.setText("اجرای رویه و ثبت نتیجه مراحل");l.addView(run);run.setOnClickListener(v->execute(false));
  Button retry=new Button(this);retry.setText("بررسی مجدد مراحل ناموفق");l.addView(retry);retry.setOnClickListener(v->execute(true));
  result=new TextView(this);l.addView(result);
 }
 private List<OwnerRecipe.Step> failed=List.of();
 private void execute(boolean retry){
  if(!allowed())return;try{
   List<OwnerRecipe.Step> plan=retry?failed:OwnerRecipe.parse(steps.getText().toString());if(plan.isEmpty()){result.setText("مرحله ناموفق برای بررسی وجود ندارد.");return;}
   var rows=OwnerRecipe.run(plan,this::allowed,s->switch(s){
    case DEVICE->PhoneActions.status(this);case BATTERY->PhoneActions.battery(this);case STORAGE->PhoneActions.storage(this);case NETWORK->PhoneActions.connection(this);case APPS->PhoneActions.appState(this,SetupPlan.Dependency.CHATGPT)+" / "+PhoneActions.appState(this,SetupPlan.Dependency.GITHUB);
   });
   ArrayList<OwnerRecipe.Step> next=new ArrayList<>();StringBuilder r=new StringBuilder();for(var row:rows){r.append(row.step()).append(" | ").append(row.state()).append("\n").append(row.value()).append("\n");if(row.state().equals("failed"))next.add(row.step());}
   failed=List.copyOf(next);if(allowed())result.setText(r.toString()+"\nاجرای بررسی‌ها، نه اثبات رفع عیب یا تغییر تنظیمات.");
  }catch(Exception e){result.setText("رویه کامل تأیید نشد.");}
 }
 @Override protected void onResume(){super.onResume();active=permitValid();}
 @Override protected void onPause(){active=false;failed=List.of();if(result!=null)result.setText("");super.onPause();}
}
