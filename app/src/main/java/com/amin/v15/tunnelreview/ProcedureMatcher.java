package com.amin.v15.tunnelreview;
import java.util.*;

/** Local retrieval of owner-authored examples, NOT authorization or a trained speech model. */
final class ProcedureMatcher {
 record Example(String situation,String reply){}
 record Match(Example example,double score){}
 private static final Set<String> STOP=Set.of("من","تو","او","ما","شما","آن","این","از","به","در","با","برای","و","یا","که","را","رو","است","بود","شد","کرد","کند","می","کن","شود","یک","چه","چی","هم");
 private static Set<String> words(String text){
  Set<String> result=new HashSet<>();
  String s=SecretaryPolicy.normalize(text);
  if(s.length()>8000)return result;
  for(String w:s.split("[^\\p{L}\\p{N}]+"))if(w.length()>1&&!STOP.contains(w)&&!w.matches("\\p{N}+"))result.add(w);
  return result;
 }
 static List<Match> find(String query,List<Example> examples){
  Set<String> q=words(query);
  if(q.size()<2||examples==null)return List.of();
  ArrayList<Match> matches=new ArrayList<>();
  for(Example e:examples){
   if(e==null||e.reply()==null||e.reply().isBlank())continue;
   Set<String> other=words(e.situation());
   if(other.isEmpty())continue;
   int count=0;for(String w:q)if(other.contains(w))count++;
   double score=(2.0*count)/(q.size()+other.size());
   if(count>=2&&score>=0.48)matches.add(new Match(e,score));
  }
  matches.sort(Comparator.comparingDouble(Match::score).reversed().thenComparing(m->m.example().situation()));
  return List.copyOf(matches.subList(0,Math.min(3,matches.size())));
 }
 static boolean requiresFinancialReview(String s){
  String t=SecretaryPolicy.normalize(s);
  return SecretaryPolicy.containsAny(t,"واریز","پرداخت","رسید","چک","حساب","پول","بانک","کارت","تحویل","حواله","تسویه","رمز","کد تایید","شبا");
 }
}
