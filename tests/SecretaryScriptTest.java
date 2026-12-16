package com.amin.v15.tunnelreview;
public final class SecretaryScriptTest {
 public static void main(String[] args){
  if(!SecretaryScript.GREETING.equals("بله بفرمایید در خدمتم. من دستیار هوشمند این گوشی هستم هر دستور یا امری دارید در خدمتم"))throw new AssertionError("greeting");
  if(!SecretaryScript.CONSENT.equals("این تماس جهت مشاهده و پیگیری آقای زارع ضبط می‌شود.")||!SecretaryScript.preview(false).equals(SecretaryScript.GREETING+" "+SecretaryScript.CONSENT+" "+SecretaryScript.QUESTION))throw new AssertionError("consent and message prompt");
  if(!SecretaryScript.preview(true).equals(SecretaryScript.CLOSING)||!SecretaryScript.CLOSING.equals("من فرمایش شما را شنیدم و به جناب زارع اطلاع میدم ایشان در اسرع وقت با شما تماس میگیرند"))throw new AssertionError("closing");
  if(!SecretaryScript.DECLINED.contains("پیام ثبت نمی‌شود"))throw new AssertionError("refusal");
  System.out.println("SECRETARY_SCRIPT_TESTS=4 PASS; fixed wording only, real TTS and call not tested");
 }
}
