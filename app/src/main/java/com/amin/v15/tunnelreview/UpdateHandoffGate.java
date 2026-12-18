package com.amin.v15.tunnelreview;

/** Foreground single-flight confirmation and handoff (installer or optional API). No new authorization is granted here. */
final class UpdateHandoffGate {
 private long sequence,dialog,work;
 long open(boolean allowed){
  if(!allowed||dialog!=0||work!=0)return 0;
  return dialog=++sequence;
 }
 boolean begin(long ticket,boolean allowed){
  if(!allowed||ticket==0||dialog!=ticket||work!=0)return false;
  dialog=0;work=ticket;return true;
 }
 void dismiss(long ticket){if(dialog==ticket)dialog=0;}
 boolean finish(long ticket){
  if(ticket==0||work!=ticket)return false;
  work=0;return true;
 }
 boolean idle(){return dialog==0&&work==0;}
 void revoke(){dialog=0;work=0;}
}
