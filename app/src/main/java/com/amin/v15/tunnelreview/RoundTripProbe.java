package com.amin.v15.tunnelreview;

import java.util.UUID;

/** Nonce round-trip evidence, not proof of the identity or capability of a remote peer. */
final class RoundTripProbe {
 enum State { NONE, WAITING, MATCHED, WRONG_REPLY, INVALID }
 record Challenge(String taskId,String nonce,long expires){}
 static String nonce(){return UUID.randomUUID().toString();}
 static String message(String nonce){
  return "آزمون ارتباط جارویس؛ بدون اجرای کار دیگر، از reply_request برای همین شناسه وظیفه استفاده کن و فقط این کد را برگردان: "+nonce;
 }
 /** A completed, exact local receipt can be displayed after request expiry.
  * This does not change evaluate(), which is the live session check. */
 static boolean historicalLocalReceipt(Challenge c,long now,String id,String nonce,String kind,String battery,long recorded){
  return c!=null&&c.taskId().equals(id)&&c.nonce().equals(nonce)&&"local_self_test".equals(kind)&&battery!=null&&battery.matches("شارژ باتری: (?:100|[1-9]?[0-9])٪")&&recorded>0&&recorded<=now&&recorded<c.expires()&&recorded>=c.expires()-60000L;
 }
 static State evaluate(Challenge c,boolean ready,long now,String currentId,String replyId,String text){
  if(c==null)return State.NONE;
  if(!ready||now>=c.expires()||!c.taskId().equals(currentId))return State.INVALID;
  if(replyId==null)return State.WAITING;
  if(!c.taskId().equals(replyId))return State.INVALID;
  return c.nonce().equals(text)?State.MATCHED:State.WRONG_REPLY;
 }
}
