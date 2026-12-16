package com.amin.v15.tunnelreview;

/** Monotonic one-selection read authorization, invalidated on pause/lock/revocation.
 * Picker return does not extend the grant. */
final class LocalReadGate {
 static final long MAX_MS=600000L;
 private long generation,issued=-1,deadline=-1;
 private boolean awaiting,reading;
 synchronized boolean begin(long now,long remaining){
  cancel();
  if(now<0||remaining<=0||remaining>MAX_MS||now>Long.MAX_VALUE-remaining)return false;
  issued=now;deadline=now+remaining;awaiting=true;return true;
 }
 private boolean live(long now){return issued>=0&&now>=issued&&now<deadline;}
 synchronized boolean awaiting(long now){return awaiting&&live(now);}
 synchronized long consume(long now){
  if(!awaiting||!live(now)){cancel();return -1;}
  awaiting=false;reading=true;return generation;
 }
 synchronized boolean allows(long ticket,long now){return reading&&ticket==generation&&live(now);}
 synchronized void finish(long ticket){if(generation==ticket)cancel();}
 synchronized void cancel(){generation++;issued=-1;deadline=-1;awaiting=false;reading=false;}
}
