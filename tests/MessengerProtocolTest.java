package com.amin.v15.tunnelreview;
public final class MessengerProtocolTest {
 static int n;
 static void check(boolean b){if(!b)throw new AssertionError("case "+(n+1));n++;}
 public static void main(String[] args){
  String t="123456789:TEST_TOKEN";
  check(MessengerProtocol.url(MessengerProtocol.Provider.BALE,t,MessengerProtocol.Method.getMe).equals("https://tapi.bale.ai/bot"+t+"/getMe"));
  check(MessengerProtocol.url(MessengerProtocol.Provider.RUBIKA,t,MessengerProtocol.Method.getUpdates).equals("https://botapi.rubika.ir/v3/"+t+"/getUpdates"));
  for(String bad:new String[]{"https://example.com","abcdefabcdef/../x","abcdefabcdef?x","abcdefabcdef#x","abcdefabcdef@x","short","abcdefabcdef%20"})try{MessengerProtocol.url(MessengerProtocol.Provider.BALE,bad,MessengerProtocol.Method.getMe);throw new AssertionError("bad token accepted");}catch(IllegalArgumentException expected){n++;}
  check(MessengerProtocol.requested("/start"));
  check(MessengerProtocol.requested("معرفی جارویس"));
  check(!MessengerProtocol.requested("سلام"));
  check(!MessengerProtocol.requested("رسید واریز"));
  check(MessengerProtocol.inquiryKind("درخواست خرید جارویس")==MessengerProtocol.InquiryKind.REGISTRATION);
  check(MessengerProtocol.inquiryKind("درخواست ثبت‌نام جارویس")==MessengerProtocol.InquiryKind.REGISTRATION);
  check(MessengerProtocol.inquiryKind("/start")==MessengerProtocol.InquiryKind.INTRO);
  check(MessengerProtocol.inquiryKind("خرید اشتراک دیگر")==MessengerProtocol.InquiryKind.NONE);
  check(MessengerProtocol.replyText("ثبت نام جارویس").contains("هیچ وجهی واریز نکنید"));
  check(MessengerProtocol.replyText("/start").equals(MessengerProtocol.INTRO));
  try{MessengerProtocol.replyText("رسید واریز");throw new AssertionError("unrequested reply");}catch(IllegalArgumentException expected){n++;}
  check(!MessengerProtocol.requested("stop"));
  check(!MessengerProtocol.validId("chat/../../"));
  check(MessengerProtocol.INTRO.contains("۴ دلار")&&MessengerProtocol.INTRO.contains("۳۰ روز")&&MessengerProtocol.INTRO.contains("۵ دلار")&&MessengerProtocol.INTRO.contains("فعلاً خرید و پرداخت فعال نیست"));
  check(MessengerProtocol.REGISTRATION_REPLY.contains("۴ دلار")&&MessengerProtocol.REGISTRATION_REPLY.contains("۳۰ روز")&&MessengerProtocol.REGISTRATION_REPLY.contains("۵ دلار")&&MessengerProtocol.REGISTRATION_REPLY.contains("هیچ وجهی واریز نکنید"));
  check(!MessengerProtocol.INTRO.contains("۳۶۵")&&!MessengerProtocol.REGISTRATION_REPLY.contains("۳۶۵"));
  System.out.println("MESSENGER_PROTOCOL_TESTS="+n+"; pure policy only; no live bot credentials or API tests");
 }
}
