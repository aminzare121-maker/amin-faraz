package com.amin.v15.tunnelreview;

import java.util.Locale;

/** Exact official bot API origins, constrained methods and explicit inbound interest. */
final class MessengerProtocol {
 enum Provider { BALE, RUBIKA }
 enum Method { getMe, getUpdates, getChat, sendMessage }
 static String url(Provider p, String token, Method method) {
  if(p==null||method==null||token==null||!token.matches("[A-Za-z0-9_:\\-]{12,256}"))throw new IllegalArgumentException("invalid token");
  return (p==Provider.BALE?"https://tapi.bale.ai/bot":"https://botapi.rubika.ir/v3/")+token+"/"+method.name();
 }
 enum InquiryKind { NONE, INTRO, REGISTRATION }
 static InquiryKind inquiryKind(String text){
  if(text==null||text.length()>200)return InquiryKind.NONE;
  String s=JarvisIntent.clean(text).toLowerCase(Locale.ROOT);
  if(s.equals("درخواست ثبت نام جارویس")||s.equals("درخواست خرید جارویس")||s.equals("ثبت نام جارویس"))return InquiryKind.REGISTRATION;
  if(s.equals("/start")||s.equals("معرفی جارویس")||s.equals("شرایط جارویس")||s.equals("معرفی")||s.equals("شرایط نصب"))return InquiryKind.INTRO;
  return InquiryKind.NONE;
 }
 static boolean requested(String text){
  return inquiryKind(text)!=InquiryKind.NONE;
 }
 static boolean validId(String id){return id!=null&&id.matches("[A-Za-z0-9_\\-]{1,128}");}
 static String replyText(String text){
  switch(inquiryKind(text)){
   case INTRO:return INTRO;
   case REGISTRATION:return REGISTRATION_REPLY;
   default:throw new IllegalArgumentException("not requested");
  }
 }
 static final String REGISTRATION_REPLY="درخواست شما برای ثبت‌نام جارویس دریافت شد. ابتدا سازگاری گوشی و امکان استفاده از ChatGPT باید بررسی شود. قیمت هدف پس از پذیرش نهایی ۴ دلار برای ۳۰ روز است. اجرای پروژه جداگانه با تعرفه روزانه ۵ دلار است. فعلاً پرداخت و تحویل فعال نیست؛ هیچ وجهی واریز نکنید.";
 static final String INTRO="سلام، من جارویس، دستیار هوشمند آقای زارع هستم. جارویس برای کمک اجرایی روی گوشی و منشی تلفنی در حال توسعه و آزمایش است. قیمت هدف برنامه پس از پذیرش نهایی، ۴ دلار به نرخ روز تومان برای ۳۰ روز است. اجرای پروژه جداگانه با تعرفه روزانه ۵ دلار است. هزینه ChatGPT جداست. فعلاً خرید و پرداخت فعال نیست. راه ارتباطی مالک در بله و روبیکا: @Aminzare121";
}
