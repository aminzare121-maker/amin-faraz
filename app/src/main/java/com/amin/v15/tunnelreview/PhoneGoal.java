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
  ExecutorService pool=Executors.newFixedThreadPool(plan.size());
  CompletionService<Receipt> results=new ExecutorCompletionService<>(pool);
  List<Receipt> done=new ArrayList<>();
  try{
   for(var step:plan)results.submit(()->{
    int attempts=0;
    while(permit.getAsBoolean()&&!Thread.currentThread().isInterrupted()&&attempts<2){
     attempts++;
     try{
      String value=reader.read(step);
      if(!permit.getAsBoolean()||Thread.currentThread().isInterrupted())break;
      if(value==null||value.isBlank()||value.length()>2500)throw new IllegalStateException();
      return new Receipt(step,"completed",attempts,value);
     }catch(Exception e){
      if(attempts==1&&permit.getAsBoolean())Thread.sleep(150);
     }
    }
    return new Receipt(step,permit.getAsBoolean()?"blocked":"stopped",attempts,"");
   });
   for(int n=0;n<plan.size();n++){
    try{
     Receipt r=results.take().get();
     if(!permit.getAsBoolean())return List.copyOf(done);
     done.add(r);progress.accept(r);
    }catch(ExecutionException e){throw new IllegalStateException("worker failed",e);}
   }
   return List.copyOf(done);
  }finally{pool.shutdownNow();}
 }
 static boolean verified(Receipt r){return r!=null&&r.step()!=null&&"completed".equals(r.state())&&r.attempts()>=1&&r.attempts()<=2&&r.value()!=null&&!r.value().isBlank()&&r.value().length()<=2500;}
 static boolean complete(List<OwnerRecipe.Step> plan,List<Receipt> receipts){
  return plan!=null&&!plan.isEmpty()&&receipts!=null&&receipts.size()==plan.size()&&receipts.stream().allMatch(PhoneGoal::verified)&&new HashSet<>(receipts.stream().map(Receipt::step).collect(java.util.stream.Collectors.toList())).equals(new HashSet<>(plan));
 }
}
