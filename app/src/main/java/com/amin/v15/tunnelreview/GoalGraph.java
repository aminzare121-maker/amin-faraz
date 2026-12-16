package com.amin.v15.tunnelreview;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;

/** Executes a finite, validated dependency graph, not arbitrary scripts or prompts.
 * A failed branch cannot release its dependents; independent branches continue.
 * All work is dispatched only while the owner grant remains valid.
 */
final class GoalGraph {
 record Node(String id,Set<String> after){
  Node{
   if(id==null||!id.matches("[A-Za-z][A-Za-z0-9_-]{0,39}")||after==null||after.contains(id))throw new IllegalArgumentException("node");
   after=Set.copyOf(after);
  }
 }
 enum State{VERIFIED,BLOCKED,DEPENDENCY_BLOCKED,STOPPED}
 record Receipt(String id,State state,int attempts,String detail){}
 interface Work{String execute(String id)throws Exception;}
 private final Map<String,Node> nodes;
 GoalGraph(List<Node> list){
  if(list==null||list.isEmpty()||list.size()>32)throw new IllegalArgumentException("size");
  Map<String,Node> m=new LinkedHashMap<>();
  for(Node n:list)if(m.putIfAbsent(n.id(),n)!=null)throw new IllegalArgumentException("duplicate");
  for(Node n:m.values())if(!m.keySet().containsAll(n.after()))throw new IllegalArgumentException("missing dependency");
  Set<String> seen=new HashSet<>();
  while(seen.size()<m.size()){
   int before=seen.size();
   for(Node n:m.values())if(seen.containsAll(n.after()))seen.add(n.id());
   if(before==seen.size())throw new IllegalArgumentException("cycle");
  }
  nodes=Collections.unmodifiableMap(m);
 }
 Set<String> ids(){return nodes.keySet();}
 boolean complete(Set<String> verified){return verified!=null&&verified.equals(nodes.keySet());}
 List<Receipt> run(Set<String> checkpoint,BooleanSupplier permit,Work work,Consumer<Receipt> progress)throws InterruptedException{
  if(checkpoint==null||!nodes.keySet().containsAll(checkpoint))throw new IllegalArgumentException("checkpoint");
  for(String id:checkpoint)if(!checkpoint.containsAll(nodes.get(id).after()))throw new IllegalArgumentException("checkpoint dependency");
  Set<String> verified=new HashSet<>(checkpoint),failed=new HashSet<>(),inFlight=new HashSet<>();
  List<Receipt> receipts=new ArrayList<>();
  ExecutorService pool=Executors.newFixedThreadPool(Math.min(4,nodes.size()));
  CompletionService<Receipt> queue=new ExecutorCompletionService<>(pool);
  try{
   while(permit.getAsBoolean()&&!Thread.currentThread().isInterrupted()){
    boolean changed;
    do{
     changed=false;
     for(Node n:nodes.values())if(!verified.contains(n.id())&&!failed.contains(n.id())&&!inFlight.contains(n.id())&&n.after().stream().anyMatch(failed::contains)){
      failed.add(n.id());Receipt r=new Receipt(n.id(),State.DEPENDENCY_BLOCKED,0,"dependency not verified");receipts.add(r);progress.accept(r);changed=true;
     }
    }while(changed&&permit.getAsBoolean());
    for(Node n:nodes.values()){
     if(!permit.getAsBoolean()||inFlight.size()>=4)break;
     if(verified.contains(n.id())||failed.contains(n.id())||inFlight.contains(n.id())||!verified.containsAll(n.after()))continue;
     inFlight.add(n.id());queue.submit(()->attempt(n.id(),permit,work));
    }
    if(inFlight.isEmpty())break;
    Future<Receipt> done=queue.poll(250,TimeUnit.MILLISECONDS);
    if(done==null)continue;
    Receipt r;
    try{r=done.get();}catch(ExecutionException e){throw new IllegalStateException("worker failed",e);}
    inFlight.remove(r.id());
    if(!permit.getAsBoolean())break;
    if(r.state()==State.VERIFIED)verified.add(r.id());else failed.add(r.id());
    receipts.add(r);progress.accept(r);
   }
   return List.copyOf(receipts);
  }finally{pool.shutdownNow();}
 }
 private static Receipt attempt(String id,BooleanSupplier permit,Work work)throws InterruptedException{
  int n=0;
  while(n<2&&permit.getAsBoolean()&&!Thread.currentThread().isInterrupted()){
   n++;
   try{
    String result=work.execute(id);
    if(!permit.getAsBoolean()||Thread.currentThread().isInterrupted())break;
    if(result==null||result.isBlank()||result.length()>2500)throw new IllegalStateException("no verified result");
    return new Receipt(id,State.VERIFIED,n,result);
   }catch(InterruptedException e){throw e;}catch(Exception e){if(n==1&&permit.getAsBoolean())Thread.sleep(150L);}
  }
  return new Receipt(id,permit.getAsBoolean()?State.BLOCKED:State.STOPPED,n,"");
 }
}
