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
  var historical=new RoundTripProbe.Challenge("task","random",70000);
  String battery="شارژ باتری: 37٪";
  check(RoundTripProbe.historicalLocalReceipt(historical,71000,"task","random","local_self_test",battery,69000));
  check(!RoundTripProbe.historicalLocalReceipt(historical,71000,"wrong","random","local_self_test",battery,69000));
  check(!RoundTripProbe.historicalLocalReceipt(historical,71000,"task","wrong","local_self_test",battery,69000));
  check(!RoundTripProbe.historicalLocalReceipt(historical,71000,"task","random","connection_probe",battery,69000));
  check(!RoundTripProbe.historicalLocalReceipt(historical,71000,"task","random","local_self_test","شارژ باتری: 101٪",69000));
  check(!RoundTripProbe.historicalLocalReceipt(historical,71000,"task","random","local_self_test",battery,70000));
  check(!RoundTripProbe.historicalLocalReceipt(historical,71000,"task","random","local_self_test",battery,9999));
  check(!RoundTripProbe.historicalLocalReceipt(historical,68000,"task","random","local_self_test",battery,69000));
  check(RoundTripProbe.evaluate(historical,true,71000,"task","task","random")==RoundTripProbe.State.INVALID);
  System.out.println("ROUND_TRIP_PROBE_TESTS=19 PASS; historical receipt does not authorize live action");
 }
}
