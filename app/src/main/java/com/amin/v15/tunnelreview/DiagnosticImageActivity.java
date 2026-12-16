package com.amin.v15.tunnelreview;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.ByteArrayOutputStream;

/** Only draws this app's dedicated diagnostic card. No display capture, other windows,
 * accessibility service, WebView, external input or automatic transmission. */
public final class DiagnosticImageActivity extends ProtectedReviewActivity {
 private LinearLayout card;
 private TextView status;
 private ImageView preview;
 private Button release;
 private Bitmap image;
 private byte[] png;
 private boolean active;
 private boolean allowed(){
  KeyguardManager km=getSystemService(KeyguardManager.class);
  return active&&permitValid()&&!isFinishing()&&km!=null&&!km.isDeviceLocked()&&!km.isKeyguardLocked();
 }
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);if(!permitValid())return;
  ScrollView sc=new ScrollView(this);LinearLayout l=new LinearLayout(this);
  l.setOrientation(1);l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);int p=(int)(16*getResources().getDisplayMetrics().density);l.setPadding(p,p,p,p);sc.addView(l);setContentView(sc);
  TextView info=new TextView(this);info.setText("تصویر امن عیب‌یابی: فقط کارت داخلی زیر تصویر می‌شود؛ هیچ صفحه بانکی، اعلان، صفحه برنامه دیگر یا کل نمایشگر خوانده نمی‌شود. تصویر تنها پس از تأیید جداگانه به برنامه رسمی ChatGPT تحویل می‌شود.");l.addView(info);
  card=new LinearLayout(this);card.setOrientation(1);card.setPadding(p,p,p,p);card.setBackgroundColor(Color.WHITE);l.addView(card);
  Button refresh=new Button(this);refresh.setText("بررسی و ساخت پیش‌نمایش تصویر");l.addView(refresh);refresh.setOnClickListener(v->capture());
  preview=new ImageView(this);preview.setAdjustViewBounds(true);l.addView(preview,new LinearLayout.LayoutParams(-1,-2));
  status=new TextView(this);status.setText("هیچ تصویری تولید یا ارسال نشده است.");l.addView(status);
  release=new Button(this);release.setText("اجازه جداگانه تحویل همین تصویر");release.setEnabled(false);l.addView(release);release.setOnClickListener(v->confirm());
  Button exit=new Button(this);exit.setText("لغو و بازگشت");l.addView(exit);exit.setOnClickListener(v->{clear();finish();});
 }
 private void line(String value){
  TextView t=new TextView(this);t.setTextColor(Color.BLACK);t.setTextSize(15);t.setText(value);card.addView(t);
 }
 private void clear(){
  if(preview!=null)preview.setImageDrawable(null);
  if(image!=null){image.recycle();image=null;}
  if(png!=null){java.util.Arrays.fill(png,(byte)0);png=null;}
  if(release!=null)release.setEnabled(false);
 }
 private void capture(){
  if(!allowed())return;clear();card.removeAllViews();
  try{
   line("جارویس — تصویر عیب‌یابی محلی");
   line(PhoneActions.diagnose(this,this::allowed).text());
   int w=card.getWidth();if(w<1||w>2048)throw new IllegalStateException();
   card.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
   int h=card.getMeasuredHeight();if(h<1||h>4096||(long)w*h>6000000)throw new IllegalStateException();
   card.layout(0,0,w,h);
   image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
   card.draw(new Canvas(image));
   ByteArrayOutputStream bytes=new ByteArrayOutputStream();
   if(!image.compress(Bitmap.CompressFormat.PNG,100,bytes)||bytes.size()>2000000||!allowed())throw new IllegalStateException();
   png=bytes.toByteArray();preview.setImageBitmap(image);release.setEnabled(true);
   status.setText("پیش‌نمایش همین تصویر آماده است. هنوز از جارویس خارج نشده است.");
  }catch(RuntimeException e){clear();status.setText("تصویر داخلی ساخته نشد؛ چیزی ارسال نشده است.");}
 }
 private void confirm(){
  if(!allowed()||png==null)return;final byte[] exact=png;
  new AlertDialog.Builder(this).setTitle("اجازه خروج همین تصویر عیب‌یابی؟")
   .setMessage("مقصد: برنامه رسمی ChatGPT. فقط تصویر نمایش‌داده‌شده با اطلاعات عیب‌یابی عمومی، نه صفحه دیگر برنامه‌ها. تحویل ممکن است به ارسال در ChatGPT منجر شود.")
   .setNegativeButton("رد",null).setPositiveButton("اجازه تحویل همین تصویر",(d,w)->{
    if(!allowed()||png!=exact)return;
    try{
     android.net.Uri uri=DiagnosticImageProvider.stage(this,exact);
     Intent i=new Intent(Intent.ACTION_SEND).setPackage("com.openai.chatgpt").setType("image/png").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
     i.setClipData(ClipData.newRawUri("Jarvis diagnostic image",uri));
     if(i.resolveActivity(getPackageManager())==null)throw new ActivityNotFoundException();
     startActivity(i);clear();status.setText("تحویل به ChatGPT درخواست شد؛ ارسال در گفتگو تأیید نشده است.");
    }catch(RuntimeException e){DiagnosticImageProvider.revoke();status.setText("تحویل تصویر ممکن نشد؛ ارسال تأیید نشده است.");}
   }).show();
 }
 @Override protected void onResume(){super.onResume();active=permitValid();}
 @Override protected void onPause(){active=false;clear();super.onPause();}
 @Override protected void onDestroy(){clear();super.onDestroy();}
}
