package com.amin.v15.tunnelreview;
public final class WorkProcedureTest{
 static int n;
 static void check(boolean b){if(!b)throw new AssertionError("case "+(n+1));n++;}
 public static void main(String[] args){
  for(var p:WorkProcedure.PaymentState.values())
   for(int mask=0;mask<32;mask++){
    boolean caller=(mask&1)!=0,match=(mask&2)!=0,evidence=(mask&4)!=0,policy=(mask&8)!=0,done=(mask&16)!=0;
    var result=WorkProcedure.decide(caller,match,p,evidence,policy,done);
    boolean authorized=caller&&match&&p==WorkProcedure.PaymentState.CONFIRMED&&evidence&&policy&&!done;
    check((result==WorkProcedure.Reply.DELIVERY_AUTHORIZED)==authorized);
    if(!caller||!match)check(result==WorkProcedure.Reply.OWNER_REVIEW);
   }
  System.out.println("WORK_PROCEDURE_ASSERTIONS="+n+"; synthetic policy inputs only; no bank access, payment verification, call handling or goods delivery");
 }
}
