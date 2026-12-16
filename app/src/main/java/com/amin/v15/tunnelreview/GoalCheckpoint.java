package com.amin.v15.tunnelreview;

import java.util.*;

/** Persistent progress for the approved read-only goal, never a persisted execution grant.
 * Only step identifiers and validated completion receipts are stored. No credentials or media. */
final class GoalCheckpoint {
 enum Phase {RUNNING,PAUSED,BLOCKED,COMPLETE}
 record Saved(String id,List<OwnerRecipe.Step> plan,Set<OwnerRecipe.Step> verified,Phase phase){
  Saved{
   if(id==null||!id.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")||plan==null||plan.isEmpty()||plan.size()>5||plan.stream().anyMatch(Objects::isNull)||new HashSet<>(plan).size()!=plan.size()||verified==null||!plan.containsAll(verified)||phase==null)throw new IllegalArgumentException("invalid checkpoint");
   plan=List.copyOf(plan);verified=Set.copyOf(verified);
   if((phase==Phase.COMPLETE)!=(verified.size()==plan.size()))throw new IllegalArgumentException("completion mismatch");
  }
  List<OwnerRecipe.Step> remaining(){return plan.stream().filter(s->!verified.contains(s)).collect(java.util.stream.Collectors.toList());}
  Saved accept(PhoneGoal.Receipt receipt){
   if(phase!=Phase.RUNNING||receipt==null||!plan.contains(receipt.step())||!PhoneGoal.verified(receipt)||verified.contains(receipt.step()))throw new IllegalArgumentException("unverified or duplicate receipt");
   Set<OwnerRecipe.Step> next=new HashSet<>(verified);next.add(receipt.step());
   return new Saved(id,plan,next,next.size()==plan.size()?Phase.COMPLETE:Phase.RUNNING);
  }
  Saved phase(Phase next){return new Saved(id,plan,verified,next);}
  String encoded(){return "1|"+id+"|"+join(plan)+"|"+join(plan.stream().filter(verified::contains).collect(java.util.stream.Collectors.toList()))+"|"+phase.name();}
 }
 static String join(List<OwnerRecipe.Step> s){return String.join(",",s.stream().map(Enum::name).collect(java.util.stream.Collectors.toList()));}
 static Saved fresh(List<OwnerRecipe.Step> plan){return new Saved(UUID.randomUUID().toString(),plan,Set.of(),Phase.RUNNING);}
 static Saved decode(String raw){
  if(raw==null||raw.length()>512)throw new IllegalArgumentException("checkpoint");
  String[] fields=raw.split("\\|",-1);
  if(fields.length!=5||!fields[0].equals("1"))throw new IllegalArgumentException("checkpoint");
  return new Saved(fields[1],OwnerRecipe.parse(fields[2]),fields[3].isEmpty()?Set.of():new HashSet<>(OwnerRecipe.parse(fields[3])),Phase.valueOf(fields[4]));
 }
}
