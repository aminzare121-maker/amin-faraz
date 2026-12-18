package com.amin.v15.tunnelreview;
import java.util.*;
public final class GoalCheckpointTest{
 static void reject(Runnable r){try{r.run();throw new AssertionError("accepted");}catch(IllegalArgumentException expected){}}
 public static void main(String[] args)throws Exception{
  var plan=OwnerRecipe.parse("DEVICE,BATTERY,NETWORK");
  var initial=GoalCheckpoint.fresh(plan);
  var first=initial.accept(new PhoneGoal.Receipt(OwnerRecipe.Step.DEVICE,"completed",1,"actual result"));
  var recovered=GoalCheckpoint.decode(first.phase(GoalCheckpoint.Phase.PAUSED).encoded());
  if(!recovered.id().equals(initial.id())||!recovered.remaining().equals(OwnerRecipe.parse("BATTERY,NETWORK"))||!recovered.verified().equals(Set.of(OwnerRecipe.Step.DEVICE)))throw new AssertionError();
  reject(()->initial.accept(new PhoneGoal.Receipt(OwnerRecipe.Step.DEVICE,"blocked",2,"")));
  reject(()->initial.accept(new PhoneGoal.Receipt(OwnerRecipe.Step.DEVICE,"completed",1,"")));
  reject(()->first.accept(new PhoneGoal.Receipt(OwnerRecipe.Step.DEVICE,"completed",1,"duplicate")));
  reject(()->first.phase(GoalCheckpoint.Phase.COMPLETE));
  reject(()->GoalCheckpoint.decode(initial.encoded().replace("|RUNNING","|COMPLETE")));
  var resume=recovered.phase(GoalCheckpoint.Phase.RUNNING);
  var beforeBattery=resume;
  reject(()->beforeBattery.accept(new PhoneGoal.Receipt(OwnerRecipe.Step.BATTERY,"completed",1,"unknown")));
  for(var r:PhoneGoal.run(resume.remaining(),()->true,s->s==OwnerRecipe.Step.BATTERY?BatteryReading.text(53):s.name(),x->{}))resume=resume.accept(r);
  if(resume.phase()!=GoalCheckpoint.Phase.COMPLETE||!resume.remaining().isEmpty())throw new AssertionError();
  if(!GoalCheckpoint.decode(resume.encoded()).equals(resume))throw new AssertionError();
  System.out.println("GOAL_CHECKPOINT_RESUME=PASS; verified steps not repeated, false completion rejected; local logic only");
 }
}
