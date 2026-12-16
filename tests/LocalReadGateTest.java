package com.amin.v15.tunnelreview;
public final class LocalReadGateTest {
 static void check(boolean yes){if(!yes)throw new AssertionError();}
 public static void main(String[] args){
  var g=new LocalReadGate();
  check(!g.begin(1,0));check(!g.begin(1,600001));
  check(g.begin(100,50));check(g.awaiting(149));check(!g.awaiting(150));check(g.consume(150)==-1);
  check(g.begin(200,20));long ticket=g.consume(201);
  check(ticket>=0&&g.allows(ticket,219)&&!g.allows(ticket,220));
  check(!g.allows(ticket,199));g.finish(ticket);check(!g.allows(ticket,202));
  check(g.begin(300,100));long next=g.consume(301);g.cancel();check(!g.allows(next,302));
  check(g.begin(400,100));long latest=g.consume(401);g.finish(next);check(g.allows(latest,402));
  check(g.consume(403)==-1&&!g.allows(latest,404));
  System.out.println("LOCAL_READ_GATE_TEST=PASS");
 }
}
