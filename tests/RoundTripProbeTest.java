package com.amin.v15.tunnelreview;
public final class RoundTripProbeTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  var c=new RoundTripProbe.Challenge("task","random",2000);
  check(RoundTripProbe.evaluate(null,true,1000,"task",null,null)==RoundTripProbe.State.NONE);
  check(RoundTripProbe.evaluate(c,true,1000,"task",null,null)==RoundTripProbe.State.WAITING);
  check(RoundTripProbe.evaluate(c,true,1000,"task","task","random")==RoundTripProbe.State.MATCHED);
  check(RoundTripProbe.evaluate(c,true,1000,"task","task","wrong")==RoundTripProbe.State.WRONG_REPLY);
  check(RoundTripProbe.evaluate(c,false,1000,"task","task","random")==RoundTripProbe.State.INVALID);
  check(RoundTripProbe.evaluate(c,true,2000,"task","task","random")==RoundTripProbe.State.INVALID);
  check(RoundTripProbe.evaluate(c,true,1000,"new","task","random")==RoundTripProbe.State.INVALID);
  check(RoundTripProbe.evaluate(c,true,1000,"task","old","random")==RoundTripProbe.State.INVALID);
  check(!RoundTripProbe.nonce().equals(RoundTripProbe.nonce()));
  check(RoundTripProbe.message("sample").endsWith("sample"));
  System.out.println("ROUND_TRIP_PROBE_TESTS=10 PASS; no hosted tunnel exercised");
 }
}
