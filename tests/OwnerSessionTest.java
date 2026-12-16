package com.amin.v15.tunnelreview;
public final class OwnerSessionTest{
 static int n=0;
 static void check(boolean ok){if(!ok)throw new AssertionError("case "+(n+1));n++;}
 public static void main(String[] args){
  OwnerSession s=new OwnerSession();
  check(!s.allowsTyped(1000,true,true,false));
  s.grant(1000);
  check(s.allowsTyped(1001,true,true,false));
  check(s.allowsTyped(1002,true,true,false));
  check(!s.allowsTyped(1003,true,true,true));
  check(s.allowsTyped(1004,true,true,false));
  check(!s.allowsTyped(1005,true,false,false));
  check(s.allowsTyped(1006,true,true,false));
  check(!s.allowsTyped(1007,false,true,false));
  check(!s.allowsTyped(1008,true,true,false));
  s.grant(2000);check(s.remaining(2001)==599999);
  check(!s.allowsTyped(602000,true,true,false));
  check(s.remaining(602000)==0);
  s.grant(700000);s.revoke();check(!s.allowsTyped(700001,true,true,false));
  s.grant(800000);check(!s.allowsTyped(799999,true,true,false));
  System.out.println("OWNER_SESSION_TESTS="+n+"; pure Java, no physical Android authentication tested");
 }
}
