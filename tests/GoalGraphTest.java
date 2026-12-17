package com.amin.v15.tunnelreview;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
public final class GoalGraphTest{
 static GoalGraph.Node n(String id,String... after){return new GoalGraph.Node(id,Set.of(after));}
 static void reject(Runnable r){try{r.run();throw new AssertionError("accepted");}catch(IllegalArgumentException expected){}}
 public static void main(String[] args)throws Exception{
  var g=new GoalGraph(List.of(n("prepare"),n("buildA","prepare"),n("buildB","prepare"),n("verify","buildA","buildB"),n("independent")));
  reject(()->new GoalGraph(List.of(n("a","b"),n("b","a"))));
  reject(()->new GoalGraph(List.of(n("a","missing"))));
  var seen=ConcurrentHashMap.<String>newKeySet();var parallel=new CountDownLatch(2);var retry=new AtomicInteger();
  var result=g.run(Set.of("prepare"),()->true,id->{
   if(id.equals("prepare"))throw new AssertionError("repeated checkpoint");
   if(id.startsWith("build")){parallel.countDown();if(!parallel.await(3,TimeUnit.SECONDS))throw new IllegalStateException("not parallel");}
   if(id.equals("buildA")&&retry.incrementAndGet()<=3)throw new GoalGraph.Retryable("fixture temporary");
   if(id.equals("verify")&&(!seen.contains("buildA")||!seen.contains("buildB")))throw new AssertionError("early verify");
   seen.add(id);return id;
  },r->{});
  if(result.size()!=4||result.stream().anyMatch(r->r.state()!=GoalGraph.State.VERIFIED)||retry.get()!=4)throw new AssertionError(result);
  result=g.run(Set.of("prepare"),()->true,id->{if(id.equals("buildB"))throw new IllegalStateException();if(id.equals("verify"))throw new AssertionError("dependency failure ignored");return id;},r->{});
  if(result.stream().noneMatch(r->r.id().equals("verify")&&r.state()==GoalGraph.State.DEPENDENCY_BLOCKED)||result.stream().noneMatch(r->r.id().equals("independent")&&r.state()==GoalGraph.State.VERIFIED))throw new AssertionError(result);
  try{g.run(Set.of("verify"),()->true,id->id,r->{});throw new AssertionError("invalid checkpoint");}catch(IllegalArgumentException expected){}
  if(!g.run(Set.of(),()->false,id->{throw new AssertionError("stopped");},r->{}).isEmpty())throw new AssertionError();
  var independent=new AtomicBoolean();var attempts=new AtomicInteger();
  var group=new GoalGraph(List.of(n("temporary"),n("other"),n("dependent","temporary")));
  result=group.run(Set.of(),()->true,id->{
   if(id.equals("temporary")&&attempts.incrementAndGet()<=3)throw new GoalGraph.Retryable("temporary");
   if(id.equals("other"))independent.set(true);
   if(id.equals("dependent")&&(!independent.get()||attempts.get()!=4))throw new AssertionError("early dependent");
   return id;
  },r->{});
  if(!group.complete(new HashSet<>(result.stream().filter(r->r.state()==GoalGraph.State.VERIFIED).map(GoalGraph.Receipt::id).toList())))throw new AssertionError("group incomplete");
  var stop=new AtomicBoolean();var pending=new AtomicInteger();
  var halted=group.run(Set.of(),()->!stop.get(),id->{if(id.equals("temporary"))throw new GoalGraph.Retryable("temporary");return id;},r->{if(r.state()==GoalGraph.State.RETRY_WAIT){pending.incrementAndGet();stop.set(true);}});
  if(pending.get()!=1||halted.stream().anyMatch(r->r.id().equals("dependent")))throw new AssertionError("stop during retry");
  System.out.println("GOAL_DEPENDENCY_GRAPH_PARALLEL_RETRY_RESUME=PASS; local logic; typed retries beyond two, independent progress, stop");
 }
}
