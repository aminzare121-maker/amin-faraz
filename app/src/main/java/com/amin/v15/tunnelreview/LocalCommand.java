package com.amin.v15.tunnelreview;

/** Narrow, deterministic local actions. Never interpret arbitrary text as an Android intent. */
final class LocalCommand {
 enum Action { NONE, STATUS, BATTERY, STORAGE, CONNECTION, WIFI_SETTINGS, APP_SETTINGS, PICK_FILE, MANAGE_APPS, REVIEW_FOLDER, SECRETARY, SHARE_FILE, DIAGNOSE, OPEN_CHATGPT, OPEN_GITHUB, STORE_CHATGPT, STORE_GITHUB }
 static Action parse(String text){
  String c=JarvisIntent.clean(text);
  switch(c){
   case "وضعیت گوشی را بررسی کن": case "وضعیت گوشی": return Action.STATUS;
   case "باتری را بررسی کن": case "شارژ باتری": case "چند درصد شارژ دارم": return Action.BATTERY;
   case "حافظه گوشی را بررسی کن": case "فضای خالی گوشی": return Action.STORAGE;
   case "اتصال اینترنت را بررسی کن": case "وضعیت اتصال": case "وضعیت اینترنت": return Action.CONNECTION;
   case "تنظیمات وای فای را باز کن": case "تنظیمات وای فای": return Action.WIFI_SETTINGS;
   case "تنظیمات جارویس را باز کن": case "تنظیمات جارویس": return Action.APP_SETTINGS;
   case "هش فایل را بررسی کن": case "هش فایل": return Action.PICK_FILE;
   case "مدیریت برنامه های گوشی": case "مدیریت برنامه ها": case "مدیریت برنامه ها را باز کن": return Action.MANAGE_APPS;
   case "بررسی پوشه و فایل های گوشی": case "بررسی پوشه": case "پوشه ها را بررسی کن": return Action.REVIEW_FOLDER;
   case "منشی را باز کن": case "آرشیو منشی": case "تمرین منشی را باز کن": return Action.SECRETARY;
   case "تحویل فایل به چت جی پی تی": case "تحویل عکس به چت جی پی تی": case "انتخاب فایل برای چت جی پی تی": return Action.SHARE_FILE;
   case "عیب یابی گوشی": case "گوشی را عیب یابی کن":return Action.DIAGNOSE;
   case "چت جی پی تی را باز کن": case "chatgpt را باز کن":return Action.OPEN_CHATGPT;
   case "گیت هاب را باز کن": case "github را باز کن":return Action.OPEN_GITHUB;
   case "چت جی پی تی را نصب کن": case "چت جی پی تی را به روز رسانی کن": case "chatgpt را نصب کن":return Action.STORE_CHATGPT;
   case "گیت هاب را نصب کن": case "گیت هاب را به روز رسانی کن": case "github را نصب کن":return Action.STORE_GITHUB;
   default:return Action.NONE;
  }
 }
}
