package com.amin.v15.tunnelreview;
public final class PrivateScreenGateTest {
 static void check(boolean value){if(!value)throw new AssertionError();}
 public static void main(String[] args){
  var g=new PrivateScreenGate();
  var a=g.issue("folder",100,500);
  check(g.consume("file",a.token(),101)==null);
  check(g.consume("folder","wrong",101)==null);
  var used=g.consume("folder",a.token(),101);
  check(used!=null&&g.valid(used,599));
  check(g.consume("folder",a.token(),102)==null);
  check(!g.valid(used,600)&&!g.valid(used,99));
  var b=g.issue("secretary",1000,600000);
  check(!g.valid(used,102));
  check(g.consume("secretary",b.token(),16000)==null);
  var c=g.issue("file",2000,3000);var lease=g.consume("file",c.token(),2001);
  check(lease!=null);g.revoke();check(!g.valid(lease,2002));
  try{g.issue("file",0,600001);throw new AssertionError();}catch(IllegalArgumentException expected){}
  check(g.consume("file",null,0)==null);
  System.out.println("PRIVATE_SCREEN_GATE_TEST=PASS");
 }
}
