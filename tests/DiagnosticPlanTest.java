package com.amin.v15.tunnelreview;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
public final class DiagnosticPlanTest {
 public static void main(String[] args){
  var calls=new ArrayList<DiagnosticPlan.Step>();
  var r=DiagnosticPlan.run(()->true,s->{calls.add(s);return "fixture-"+s;});
  if(!r.complete()||r.receipts().size()!=5||!calls.equals(java.util.List.of(DiagnosticPlan.Step.values())))throw new AssertionError(r);
  r=DiagnosticPlan.run(()->true,s->{if(s==DiagnosticPlan.Step.NETWORK)throw new IllegalStateException();return "ok";});
  if(r.complete()||!"failed".equals(r.receipts().get(3).state())||!"completed".equals(r.receipts().get(4).state()))throw new AssertionError(r);
  AtomicBoolean alive=new AtomicBoolean(true);
  r=DiagnosticPlan.run(alive::get,s->{alive.set(false);return "must not disclose";});
  if(r.complete()||r.text().contains("must not disclose")||r.receipts().stream().anyMatch(x->!x.state().equals("skipped")))throw new AssertionError(r);
  r=DiagnosticPlan.run(()->true,s->"x".repeat(261));
  if(r.complete()||r.receipts().stream().anyMatch(x->!x.state().equals("failed")))throw new AssertionError(r);
  System.out.println("DIAGNOSTIC_PLAN=PASS; order, failure, cancellation, output bound; no physical Android fixture");
 }
}
