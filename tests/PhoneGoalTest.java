package com.amin.v15.tunnelreview;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
public class PhoneGoalTest{
 public static void main(String[] args)throws Exception{
  var plan=OwnerRecipe.parse("DEVICE,BATTERY,NETWORK");
  var started=new CountDownLatch(3);var calls=new ConcurrentHashMap<OwnerRecipe.Step,AtomicInteger>();
  var r=PhoneGoal.run(plan,()->true,s->{int n=calls.computeIfAbsent(s,k->new AtomicInteger()).incrementAndGet();started.countDown();if(!started.await(2,TimeUnit.SECONDS))throw new AssertionError("not parallel");if(s==OwnerRecipe.Step.BATTERY&&n<=3)throw new GoalGraph.Retryable("fixture temporary");return s==OwnerRecipe.Step.BATTERY?BatteryReading.text(53):s.name();},x->{});
  if(!PhoneGoal.complete(plan,r)||calls.get(OwnerRecipe.Step.BATTERY).get()!=4)throw new AssertionError(r);
  r=PhoneGoal.run(plan,()->true,s->{throw new IllegalStateException();},x->{});
  if(PhoneGoal.complete(plan,r)||r.stream().anyMatch(x->x.attempts()!=1||!x.state().equals("blocked")))throw new AssertionError();
  r=PhoneGoal.run(plan,()->false,s->{throw new AssertionError("revoked");},x->{throw new AssertionError("revoked receipt");});
  if(PhoneGoal.complete(plan,r))throw new AssertionError();
  var battery=List.of(OwnerRecipe.Step.BATTERY);
  for(int pct:new int[]{0,53,100}){
   var rows=PhoneGoal.run(battery,()->true,s->BatteryReading.text(pct),x->{});
   if(!PhoneGoal.complete(battery,rows))throw new AssertionError("valid reading rejected");
  }
  for(String invalid:new String[]{"fixture result","شارژ باتری: 101٪",BatteryReading.text(-1),"شارژ باتری: 01٪"}){
   var rows=PhoneGoal.run(battery,()->true,s->invalid,x->{});
   if(PhoneGoal.complete(battery,rows)||rows.size()!=1||!"blocked".equals(rows.get(0).state()))throw new AssertionError("invalid result accepted");
   if(PhoneGoal.verified(new PhoneGoal.Receipt(OwnerRecipe.Step.BATTERY,"completed",1,invalid)))throw new AssertionError("invalid receipt accepted");
  }
  System.out.println("PHONE_GOAL_PARALLEL_RETRY_STOP=PASS; typed battery receipts, local logic only");
 }
}
