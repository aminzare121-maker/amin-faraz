package com.amin.v15.tunnelreview;
import java.util.concurrent.*;
public final class PreflightRunGateTest {
 public static void main(String[] args)throws Exception{
  PreflightRunGate old=new PreflightRunGate();
  CountDownLatch started=new CountDownLatch(1),proceed=new CountDownLatch(1);
  ExecutorService pool=Executors.newSingleThreadExecutor();
  try{
   Future<Boolean> worker=pool.submit(()->{started.countDown();if(!proceed.await(2,TimeUnit.SECONDS))throw new AssertionError("timeout");return old.active();});
   if(!started.await(2,TimeUnit.SECONDS)||!old.active())throw new AssertionError("start");
   old.cancel();
   PreflightRunGate fresh=new PreflightRunGate();
   proceed.countDown();
   if(worker.get(2,TimeUnit.SECONDS)||old.active()||!fresh.active())throw new AssertionError("cancelled worker revived");
   old.cancel();if(old.active())throw new AssertionError("revocation not permanent");
   System.out.println("PREFLIGHT_SHARED_CANCELLATION=PASS; real worker thread and fresh run");
  }finally{proceed.countDown();pool.shutdownNow();}
 }
}
