package com.amin.v15.tunnelreview;

/** One-use, short-lived authorization challenge; voice recognition is never proof of identity.
 * Only the trusted Android biometric success callback may invoke consumeSuccess.
 */
final class OwnerAuthGate {
 private long sequence=0, pending=0, deadline=0;
 static final long TTL_MS=30000L;
 synchronized long begin(long now){
  pending=++sequence;deadline=now+TTL_MS;return pending;
 }
 synchronized boolean consumeSuccess(long ticket,long now){
  if(ticket==0||ticket!=pending)return false;
  boolean ok=now>=deadline-TTL_MS&&now<deadline;
  pending=0;deadline=0;return ok;
 }
 synchronized boolean isPending(long ticket){return ticket!=0&&ticket==pending;}
 synchronized void cancel(){pending=0;deadline=0;}
}
