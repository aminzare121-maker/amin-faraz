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
   if(id.equals("buildA")&&retry.incrementAndGet()==1)throw new IllegalStateException();
   if(id.equals("verify")&&(!seen.contains("buildA")||!seen.contains("buildB")))throw new AssertionError("early verify");
   seen.add(id);return id;
  },r->{});
  if(result.size()!=4||result.stream().anyMatch(r->r.state()!=GoalGraph.State.VERIFIED)||retry.get()!=2)throw new AssertionError(result);
  result=g.run(Set.of("prepare"),()->true,id->{if(id.equals("buildB"))throw new IllegalStateException();if(id.equals("verify"))throw new AssertionError("dependency failure ignored");return id;},r->{});
  if(result.stream().noneMatch(r->r.id().equals("verify")&&r.state()==GoalGraph.State.DEPENDENCY_BLOCKED)||result.stream().noneMatch(r->r.id().equals("independent")&&r.state()==GoalGraph.State.VERIFIED))throw new AssertionError(result);
  try{g.run(Set.of("verify"),()->true,id->id,r->{});throw new AssertionError("invalid checkpoint");}catch(IllegalArgumentException expected){}
  if(!g.run(Set.of(),()->false,id->{throw new AssertionError("stopped");},r->{}).isEmpty())throw new AssertionError();
  System.out.println("GOAL_DEPENDENCY_GRAPH_PARALLEL_RETRY_RESUME=PASS; local logic");
 }
}
