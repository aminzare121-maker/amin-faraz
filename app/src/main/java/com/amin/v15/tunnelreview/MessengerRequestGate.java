package com.amin.v15.tunnelreview;

import java.io.InterruptedIOException;
import java.util.function.BooleanSupplier;

/** One lifetime per connected bot. Revocation is permanent for this instance.
 * The cancellation callback must not re-enter this gate. */
final class MessengerRequestGate {
 private final BooleanSupplier allowed;
 private boolean closed;
 private Runnable abort;
 MessengerRequestGate(BooleanSupplier allowed){
  if(allowed==null)throw new IllegalArgumentException("permit");
  this.allowed=allowed;
 }
 synchronized void check()throws InterruptedIOException{
  if(closed||!allowed.getAsBoolean())throw new InterruptedIOException("cancelled");
 }
 synchronized void attach(Runnable callback)throws InterruptedIOException{
  check();if(callback==null||abort!=null)throw new IllegalStateException("one request at a time");
  abort=callback;
 }
 synchronized void detach(Runnable callback){if(abort==callback)abort=null;}
 void close(){
  Runnable callback;
  synchronized(this){closed=true;callback=abort;abort=null;}
  if(callback!=null)callback.run();
 }
}
