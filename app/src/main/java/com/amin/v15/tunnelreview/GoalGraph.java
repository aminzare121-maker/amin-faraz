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
 enum State{VERIFIED,BLOCKED,DEPENDENCY_BLOCKED,STOPPED,RETRY_WAIT}
 /** A worker explicitly identifies a temporary, retry-safe failure. */
 static final class Retryable extends Exception {Retryable(String message){super(message);}}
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
  Map<String,Integer> attempts=new HashMap<>();Map<String,Long> retryAt=new HashMap<>();
  Map<String,Long> delayMs=new HashMap<>();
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
     Long due=retryAt.get(n.id());if(due!=null&&System.nanoTime()-due<0)continue;
     inFlight.add(n.id());int count=attempts.compute(n.id(),(k,v)->v==null?1:v==Integer.MAX_VALUE?v:v+1);queue.submit(()->attempt(n.id(),count,permit,work));
    }
    if(inFlight.isEmpty()){
     if(retryAt.keySet().stream().noneMatch(id->!verified.contains(id)&&!failed.contains(id)))break;
     Thread.sleep(50L);continue;
    }
    Future<Receipt> done=queue.poll(250,TimeUnit.MILLISECONDS);
    if(done==null)continue;
    Receipt r;
    try{r=done.get();}catch(ExecutionException e){throw new IllegalStateException("worker failed",e);}
    inFlight.remove(r.id());
    if(!permit.getAsBoolean())break;
    if(r.state()==State.RETRY_WAIT){
     long delay=delayMs.getOrDefault(r.id(),150L);
     retryAt.put(r.id(),System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(delay));
     delayMs.put(r.id(),Math.min(30000L,delay*2));progress.accept(r);continue;
    }
    retryAt.remove(r.id());delayMs.remove(r.id());
    if(r.state()==State.VERIFIED)verified.add(r.id());else failed.add(r.id());
    receipts.add(r);progress.accept(r);
   }
   return List.copyOf(receipts);
  }finally{pool.shutdownNow();}
 }
 private static Receipt attempt(String id,int n,BooleanSupplier permit,Work work)throws InterruptedException{
  if(!permit.getAsBoolean()||Thread.currentThread().isInterrupted())return new Receipt(id,State.STOPPED,n,"");
  try{
   String result=work.execute(id);
   if(!permit.getAsBoolean()||Thread.currentThread().isInterrupted())return new Receipt(id,State.STOPPED,n,"");
   if(result==null||result.isBlank()||result.length()>2500)return new Receipt(id,State.BLOCKED,n,"no verified result");
   return new Receipt(id,State.VERIFIED,n,result);
  }catch(InterruptedException e){throw e;}
  catch(Retryable e){return new Receipt(id,State.RETRY_WAIT,n,"temporary failure; retry pending");}
  catch(Exception e){return new Receipt(id,State.BLOCKED,n,e instanceof SecurityException?"security hold":"unclassified or permanent failure");}
 }
}
