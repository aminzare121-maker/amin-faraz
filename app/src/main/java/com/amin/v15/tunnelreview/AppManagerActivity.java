package com.amin.v15.tunnelreview;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
import java.util.*;

/** Owner-selected launchable applications. No remote inventory, background
 * launch, removal, arbitrary intents, app-data access or permission changes.
 */
public final class AppManagerActivity extends ProtectedReviewActivity {
 private boolean active;
 private LinearLayout list;
 private EditText search;
 private TextView status;
 private static final String[] EXCLUDED_PREFIX={"com.android.settings","com.android.systemui","com.google.android.permissioncontroller","com.android.permissioncontroller"};
 record Entry(String label,String pkg){}
 static boolean permittedPackage(String pkg,String own){
  if(pkg==null||pkg.equals(own)||!pkg.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+"))return false;
  for(String p:EXCLUDED_PREFIX)if(pkg.equals(p)||pkg.startsWith(p+"."))return false;
  return true;
 }
 static List<Entry> entries(Context c){
  PackageManager pm=c.getPackageManager();
  Intent launcher=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
  TreeMap<String,Entry> unique=new TreeMap<>();
  for(ResolveInfo r:pm.queryIntentActivities(launcher,0)){
   if(r.activityInfo==null||!r.activityInfo.exported||!r.activityInfo.enabled)continue;
   String pkg=r.activityInfo.packageName;
   if(!permittedPackage(pkg,c.getPackageName())||pm.getLaunchIntentForPackage(pkg)==null)continue;
   CharSequence label=r.loadLabel(pm);
   String name=label==null?pkg:label.toString().replaceAll("[\\p{Cc}\\p{Cf}]"," ").trim();
   if(name.isEmpty())name=pkg;
   if(name.length()>160)name=name.substring(0,160);
   unique.putIfAbsent(pkg,new Entry(name,pkg));
  }
  ArrayList<Entry> result=new ArrayList<>(unique.values());
  result.sort(Comparator.comparing(Entry::label,String.CASE_INSENSITIVE_ORDER).thenComparing(Entry::pkg));
  return result;
 }
 private boolean allowed(){
  KeyguardManager km=getSystemService(KeyguardManager.class);
  return permitValid()&&active&&!isFinishing()&&km!=null&&!km.isDeviceLocked()&&!km.isKeyguardLocked();
 }
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);if(!permitValid())return;
  getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
  ScrollView sc=new ScrollView(this);LinearLayout root=new LinearLayout(this);
  root.setOrientation(1);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
  int pad=(int)(16*getResources().getDisplayMetrics().density);root.setPadding(pad,pad,pad,pad);sc.addView(root);setContentView(sc);
  TextView title=new TextView(this);title.setText("مدیریت برنامه‌های گوشی");title.setTextSize(22);root.addView(title);
  TextView info=new TextView(this);info.setText("فقط برنامه‌های قابل اجرا در همین گوشی نشان داده می‌شوند. فهرست به اینترنت یا ChatGPT ارسال نمی‌شود. برنامه را انتخاب کن؛ جارویس فقط صفحه آن یا تنظیمات رسمی اندروید را باز می‌کند. حذف، تغییر مجوز یا داده برنامه فقط توسط خودت در اندروید انجام می‌شود.");root.addView(info);
  search=new EditText(this);search.setHint("جستجوی نام برنامه");search.setSingleLine(true);search.setSaveEnabled(false);root.addView(search);
  status=new TextView(this);root.addView(status);
  Button refresh=new Button(this);refresh.setText("بررسی مجدد برنامه‌ها");root.addView(refresh);refresh.setOnClickListener(v->render());
  Button back=new Button(this);back.setText("بازگشت به جارویس");root.addView(back);back.setOnClickListener(v->finish());
  list=new LinearLayout(this);list.setOrientation(1);root.addView(list);
  search.addTextChangedListener(new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence s,int start,int count,int after){}
   public void onTextChanged(CharSequence s,int start,int before,int count){render();}
   public void afterTextChanged(android.text.Editable e){}
  });
 }
 private void render(){
  if(!allowed()||list==null)return;
  list.removeAllViews();
  try{
   String term=search.getText().toString().trim().toLowerCase(Locale.ROOT);
   int n=0;
   for(Entry entry:entries(this)){
    if(!entry.label().toLowerCase(Locale.ROOT).contains(term)&&!entry.pkg().toLowerCase(Locale.ROOT).contains(term))continue;
    n++;Button button=new Button(this);button.setAllCaps(false);button.setText(entry.label()+"\n"+entry.pkg());list.addView(button);
    button.setOnClickListener(v->choose(entry));
   }
   status.setText(n+" برنامه پیدا شد. انتخاب فقط با لمس خودت انجام می‌شود.");
  }catch(RuntimeException e){status.setText("بررسی برنامه‌ها ناموفق بود.");}
 }
 private void choose(Entry entry){
  if(!allowed())return;
  new AlertDialog.Builder(this).setTitle(entry.label()).setMessage("فقط برای "+entry.pkg()+" یکی از مسیرهای رسمی را انتخاب کن.")
   .setPositiveButton("باز کردن برنامه",(d,w)->open(entry,false))
   .setNeutralButton("تنظیمات برنامه",(d,w)->open(entry,true))
   .setNegativeButton("لغو",null).show();
 }
 private void open(Entry e,boolean settings){
  if(!allowed())return;
  try{
   if(entries(this).stream().noneMatch(x->x.pkg().equals(e.pkg()))){status.setText("برنامه دیگر در دسترس نیست؛ دوباره بررسی کن.");return;}
   Intent i=settings?new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.fromParts("package",e.pkg(),null)):getPackageManager().getLaunchIntentForPackage(e.pkg());
   if(i==null)throw new ActivityNotFoundException();
   startActivity(i);
   status.setText("درخواست باز کردن صفحه به اندروید تحویل داده شد؛ هیچ تغییر دیگری تأیید نشده است.");
  }catch(RuntimeException ex){status.setText("باز کردن صفحه ناموفق بود.");}
 }
 @Override protected void onResume(){super.onResume();active=permitValid();if(active)render();}
 @Override protected void onPause(){active=false;if(list!=null)list.removeAllViews();super.onPause();}
 @Override protected void onStop(){finish();super.onStop();}
}
