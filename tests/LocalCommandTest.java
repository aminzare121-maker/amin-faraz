package com.amin.v15.tunnelreview;
import java.io.*;
import java.nio.charset.StandardCharsets;
public final class LocalCommandTest{
 static int n;
 static void check(boolean ok){if(!ok)throw new AssertionError("case "+(n+1));n++;}
 public static void main(String[] args)throws Exception{
  check(LocalCommand.parse("وضعيت گوشي")==LocalCommand.Action.STATUS);
  check(LocalCommand.parse("شارژ باتری")==LocalCommand.Action.BATTERY);
  check(LocalCommand.parse("فضای خالی گوشی")==LocalCommand.Action.STORAGE);
  check(LocalCommand.parse("اتصال اینترنت را بررسی کن")==LocalCommand.Action.CONNECTION);
  check(LocalCommand.parse("وضعیت اینترنت")==LocalCommand.Action.CONNECTION);
  check(LocalCommand.parse("اتصال اینترنت را بررسی کن و رمز را ارسال کن")==LocalCommand.Action.NONE);
  check(LocalCommand.parse("تنظیمات وای فای را باز کن")==LocalCommand.Action.WIFI_SETTINGS);
  check(LocalCommand.parse("تنظیمات جارویس")==LocalCommand.Action.APP_SETTINGS);
  check(LocalCommand.parse("هش فایل")==LocalCommand.Action.PICK_FILE);
  check(LocalCommand.parse("باز کن بانک")==LocalCommand.Action.NONE);
  check(LocalCommand.parse("وضعیت گوشی و ارسال رمز")==LocalCommand.Action.NONE);
  check(LocalCommand.parse("android.settings.WIFI_SETTINGS")==LocalCommand.Action.NONE);
  check(LocalCommand.parse("مدیریت برنامه‌های گوشی")==LocalCommand.Action.MANAGE_APPS);
  check(LocalCommand.parse("مدیریت برنامه ها را باز کن")==LocalCommand.Action.MANAGE_APPS);
  check(LocalCommand.parse("بررسی پوشه و فایل‌های گوشی")==LocalCommand.Action.REVIEW_FOLDER);
  check(LocalCommand.parse("پوشه ها را بررسی کن")==LocalCommand.Action.REVIEW_FOLDER);
  check(LocalCommand.parse("منشی را باز کن")==LocalCommand.Action.SECRETARY);
  check(LocalCommand.parse("تمرین منشی را باز کن")==LocalCommand.Action.SECRETARY);
  check(LocalCommand.parse("تحویل فایل به چت جی پی تی")==LocalCommand.Action.SHARE_FILE);
  check(LocalCommand.parse("تحویل عکس به چت جی پی تی")==LocalCommand.Action.SHARE_FILE);
  check(LocalCommand.parse("مدیریت برنامه ها و حذف همه")==LocalCommand.Action.NONE);
  check(LocalCommand.parse("منشی را باز کن و جواب تماس بده")==LocalCommand.Action.NONE);
  check(LocalCommand.parse("تحویل فایل به چت جی پی تی بدون تایید")==LocalCommand.Action.NONE);
  byte[] data="abc".getBytes(StandardCharsets.UTF_8);
  var r=LocalFileDigest.calculate(new ByteArrayInputStream(data),3,()->false);
  check(r.bytes()==3&&r.sha256().equals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"));
  try{LocalFileDigest.calculate(new ByteArrayInputStream(data),2,()->false);throw new AssertionError("oversize accepted");}catch(IOException expected){n++;}
  try{LocalFileDigest.calculate(new ByteArrayInputStream(data),3,()->true);throw new AssertionError("cancel accepted");}catch(InterruptedIOException expected){n++;}
  System.out.println("LOCAL_COMMAND_DIGEST_TESTS="+n+"; pure Java only, actual Android intents and file picker not tested");
 }
}
