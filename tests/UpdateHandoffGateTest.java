package com.amin.v15.tunnelreview;
public final class UpdateHandoffGateTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  UpdateHandoffGate g=new UpdateHandoffGate();
  check(g.open(false)==0&&g.idle());long a=g.open(true);check(a>0&&!g.idle()&&g.open(true)==0);
  check(!g.begin(a,false));g.dismiss(a);check(g.idle());
  long b=g.open(true);check(!g.begin(a,true)&&g.begin(b,true)&&!g.begin(b,true));
  g.dismiss(b);check(!g.idle()&&g.open(true)==0&&!g.finish(a));
  check(g.finish(b)&&g.idle()&&!g.finish(b));
  long c=g.open(true);check(g.begin(c,true));g.revoke();check(g.idle()&&!g.finish(c)&&!g.begin(c,true));
  System.out.println("UPDATE_HANDOFF_GATE=PASS; single flight, dismissal, stale callback and revocation");
 }
}
