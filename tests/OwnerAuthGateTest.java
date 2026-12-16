package com.amin.v15.tunnelreview;
public final class OwnerAuthGateTest{
 static int n=0;
 static void check(boolean ok){if(!ok)throw new AssertionError("case "+(n+1));n++;}
 public static void main(String[] args){
  OwnerAuthGate g=new OwnerAuthGate();
  check(!g.consumeSuccess(1,1000));
  long a=g.begin(1000);check(g.isPending(a));
  check(!g.consumeSuccess(a+1,1001));
  check(g.consumeSuccess(a,1001));check(!g.consumeSuccess(a,1002));
  long b=g.begin(2000);check(!g.consumeSuccess(b,32000));
  long c=g.begin(40000);g.cancel();check(!g.consumeSuccess(c,40001));
  long d=g.begin(50000),e=g.begin(50001);check(!g.consumeSuccess(d,50002));check(g.consumeSuccess(e,50002));
  long f=g.begin(60000);check(!g.consumeSuccess(f,59999));check(!g.isPending(f));
  System.out.println("OWNER_AUTH_GATE_TESTS="+n+"; pure Java authorization lifecycle; physical fingerprint not tested");
 }
}
