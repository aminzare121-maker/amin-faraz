package com.amin.v15.tunnelreview;
public final class SetupOwnerDecisionTest {
 public static void main(String[] args){
  for(SetupPlan.OwnerDecision d:SetupPlan.OwnerDecision.values()){
   SetupPlan.Next n=SetupPlan.next(false,true,true,d,false);
   if(d!=SetupPlan.OwnerDecision.APPROVED && n==SetupPlan.Next.EXECUTE)throw new AssertionError("approval bypass");
   if(SetupPlan.next(false,true,false,d,false)!=SetupPlan.Next.EXECUTE)throw new AssertionError("independent step blocked");
  }
  if(SetupPlan.next(false,true,true,SetupPlan.OwnerDecision.APPROVED,true)!=SetupPlan.Next.VERIFY)throw new AssertionError("repeat action");
  if(SetupPlan.next(true,true,true,SetupPlan.OwnerDecision.APPROVED,true)!=SetupPlan.Next.READY)throw new AssertionError("verified");
 }
}
