package com.amin.v15.tunnelreview;
import java.io.InterruptedIOException;
import java.util.concurrent.atomic.*;
public final class MessengerRequestGateTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 interface Attempt{void run()throws Exception;}
 static void denied(Attempt a)throws Exception{try{a.run();throw new AssertionError("revoked action permitted");}catch(InterruptedIOException expected){}}
 public static void main(String[] args)throws Exception{
  AtomicBoolean permit=new AtomicBoolean(true);
  AtomicInteger aborted=new AtomicInteger();
  MessengerRequestGate g=new MessengerRequestGate(permit::get);
  Runnable cancel=aborted::incrementAndGet;
  g.check();g.attach(cancel);
  permit.set(false);denied(g::check);
  g.close();check(aborted.get()==1);
  permit.set(true);denied(g::check);denied(()->g.attach(cancel));
  g.close();check(aborted.get()==1);
  MessengerRequestGate fresh=new MessengerRequestGate(permit::get);
  fresh.attach(cancel);fresh.detach(cancel);fresh.close();check(aborted.get()==1);
  MessengerRequestGate pending=new MessengerRequestGate(permit::get);
  pending.close();denied(()->pending.attach(cancel));
  System.out.println("MESSENGER_REQUEST_GATE=PASS (local cancellation, permanent revocation, no live API)");
 }
}
