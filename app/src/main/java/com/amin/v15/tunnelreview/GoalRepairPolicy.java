package com.amin.v15.tunnelreview;

import java.util.Objects;

/** Explicit reason and next action; an interruption is never a successful goal.
 * Only typed, locally implemented routes are allowed. A reason is not authority. */
final class GoalRepairPolicy {
 enum Basis { SELF, MISSION, NEED, DEFECT, TARGET, INSTRUCTION }
 enum Route { VERIFY, REPAIR_SOURCE, RETRY_RUNTIME, WAIT_CONNECTION, WAIT_OWNER, SECURITY_HOLD, COMPLETE, OWNER_STOP }
 record Decision(Basis basis,Route route){
  Decision{Objects.requireNonNull(basis);Objects.requireNonNull(route);}
 }
 static Decision decide(boolean materialized,boolean testsRequested,String state,boolean authorized){
  if(!authorized)return new Decision(Basis.INSTRUCTION,Route.OWNER_STOP);
  if(!materialized)return new Decision(Basis.NEED,Route.WAIT_OWNER);
  if(!testsRequested||"passed".equals(state))return new Decision(Basis.TARGET,Route.VERIFY);
  if("failed".equals(state))return new Decision(Basis.DEFECT,Route.REPAIR_SOURCE);
  if("retry".equals(state))return new Decision(Basis.SELF,Route.RETRY_RUNTIME);
  if("security".equals(state))return new Decision(Basis.SELF,Route.SECURITY_HOLD);
  return new Decision(Basis.MISSION,Route.WAIT_OWNER);
 }
 static long nextDelay(long prior){return Math.min(30000L,Math.max(500L,prior)*2L);}
 record Receipt(String pin,Decision decision){
  Receipt{
   if(pin==null||!pin.matches("[a-f0-9-]{36}\\|[a-f0-9]{64}"))throw new IllegalArgumentException("mission pin");
   Objects.requireNonNull(decision);
  }
  String encode(){return pin+"|"+decision.basis()+"|"+decision.route();}
  static Receipt decode(String raw){
   if(raw==null||raw.length()>180)throw new IllegalArgumentException();
   String[] f=raw.split("\\|",-1);
   if(f.length!=4)throw new IllegalArgumentException();
   return new Receipt(f[0]+"|"+f[1],new Decision(Basis.valueOf(f[2]),Route.valueOf(f[3])));
  }
 }
}
