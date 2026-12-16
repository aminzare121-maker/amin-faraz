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
 static State evaluate(Challenge c,boolean ready,long now,String currentId,String replyId,String text){
  if(c==null)return State.NONE;
  if(!ready||now>=c.expires()||!c.taskId().equals(currentId))return State.INVALID;
  if(replyId==null)return State.WAITING;
  if(!c.taskId().equals(replyId))return State.INVALID;
  return c.nonce().equals(text)?State.MATCHED:State.WRONG_REPLY;
 }
}
