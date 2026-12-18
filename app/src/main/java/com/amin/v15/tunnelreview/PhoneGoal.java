package com.amin.v15.tunnelreview;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** One authorized goal, parallel independent read-only steps, verified receipts.
 * No general interpreter, external app control, capture or export. */
final class PhoneGoal {
 record Receipt(OwnerRecipe.Step step,String state,int attempts,String value){}
 static List<Receipt> run(List<OwnerRecipe.Step> plan,BooleanSupplier permit,OwnerRecipe.Reader reader,Consumer<Receipt> progress)throws InterruptedException{
  if(plan==null||plan.isEmpty()||plan.size()>5||plan.stream().anyMatch(Objects::isNull)||new HashSet<>(plan).size()!=plan.size())throw new IllegalArgumentException();
  GoalGraph graph=new GoalGraph(plan.stream().map(s->new GoalGraph.Node(s.name(),Set.of())).collect(java.util.stream.Collectors.toList()));
  ArrayList<Receipt> done=new ArrayList<>();
  graph.run(Set.of(),permit,id->{
   OwnerRecipe.Step step=OwnerRecipe.Step.valueOf(id);
   String value=reader.read(step);
   // The receipt boundary must independently validate a typed battery
   // reading even if the caller does not perform its own validation.
   if(step==OwnerRecipe.Step.BATTERY&&!BatteryReading.valid(value))throw new IllegalArgumentException("invalid battery result");
   return value;
  },r->{
   Receipt receipt=new Receipt(OwnerRecipe.Step.valueOf(r.id()),r.state()==GoalGraph.State.VERIFIED?"completed":r.state()==GoalGraph.State.STOPPED?"stopped":r.state()==GoalGraph.State.RETRY_WAIT?"retry_wait":"blocked",r.attempts(),r.state()==GoalGraph.State.VERIFIED?r.detail():"");
   if(r.state()!=GoalGraph.State.RETRY_WAIT)done.add(receipt);progress.accept(receipt);
  });
  return List.copyOf(done);
 }
 static boolean verified(Receipt r){return r!=null&&r.step()!=null&&"completed".equals(r.state())&&r.attempts()>=1&&r.value()!=null&&!r.value().isBlank()&&r.value().length()<=2500&&(r.step()!=OwnerRecipe.Step.BATTERY||BatteryReading.valid(r.value()));}
 static boolean complete(List<OwnerRecipe.Step> plan,List<Receipt> receipts){
  return plan!=null&&!plan.isEmpty()&&receipts!=null&&receipts.size()==plan.size()&&receipts.stream().allMatch(PhoneGoal::verified)&&new HashSet<>(receipts.stream().map(Receipt::step).collect(java.util.stream.Collectors.toList())).equals(new HashSet<>(plan));
 }
}
