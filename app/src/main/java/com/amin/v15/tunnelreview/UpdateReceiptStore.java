package com.amin.v15.tunnelreview;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;

/** Metadata only, app-private. No APK, token, or additional permission is persisted. */
final class UpdateReceiptStore {
 private static SharedPreferences prefs(Context c){return c.getSharedPreferences("jarvis_update_receipt",Context.MODE_PRIVATE);}
 static synchronized void remember(Context c,UpdateReceipt receipt){
  if(!prefs(c).edit().putString("last",receipt.encode()).commit())throw new IllegalStateException("update receipt not stored");
 }
 static synchronized void failed(Context c,UpdateReceipt receipt){
  if(receipt.encode().equals(prefs(c).getString("last","")))prefs(c).edit().remove("last").commit();
 }
 static String current(Context c)throws Exception{
  String raw=prefs(c).getString("last","");
  if(raw.isEmpty())return "";
  UpdateReceipt r=UpdateReceipt.decode(raw);
  var installed=UpdateIdentity.installed(c);
  String hash=null;
  if(r.pkg().equals(installed.pkg())&&r.signer().equals(installed.signer())&&r.target()==installed.version()){
   hash=UpdateIdentity.sha(new File(c.getApplicationInfo().sourceDir));
   if(!installed.equals(UpdateIdentity.installed(c)))return "هویت نسخه حین بررسی تغییر کرد؛ نتیجه تأیید نشد.";
  }
  if(!raw.equals(prefs(c).getString("last","")))return "";
  return switch(r.check(installed.pkg(),installed.version(),installed.signer(),hash)){
   case PENDING->"به‌روزرسانی "+r.target()+": درخواست تحویل ثبت شده؛ نصب هنوز تأیید نشده.";
   case EXACT_INSTALLED->"به‌روزرسانی "+r.target()+": نسخه نصب‌شده، امضا و SHA-256 فایل اصلی تطبیق دارند. اجرای این صفحه مشاهده شد.";
   case IDENTITY_MISMATCH->"به‌روزرسانی: هویت نسخه فعلی با رسید تطبیق ندارد.";
   case BYTES_UNVERIFIED->"به‌روزرسانی "+r.target()+": نسخه و امضا مطابق‌اند؛ بایت‌های APK تأیید نشدند.";
   case SUPERSEDED->"نسخه نصب‌شده از رسید قبلی جدیدتر است؛ تطبیق دقیق رسید قبلی قابل تأیید نیست.";
  };
 }
}
