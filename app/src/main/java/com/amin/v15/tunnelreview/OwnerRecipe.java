package com.amin.v15.tunnelreview;
import java.util.*;
import java.util.function.BooleanSupplier;
/** Reusable owner-authored diagnostic recipes, not executable scripts. */
final class OwnerRecipe {
 enum Step{DEVICE,BATTERY,STORAGE,NETWORK,APPS}
 interface Reader{String read(Step s)throws Exception;}
 record Row(Step step,String state,String value){}
 static List<Step> parse(String value){
  if(value==null||value.isBlank())throw new IllegalArgumentException();
  String[] fields=value.split(",",-1);if(fields.length>5)throw new IllegalArgumentException();
  ArrayList<Step> result=new ArrayList<>();
  for(String f:fields){Step s=Step.valueOf(f);if(result.contains(s))throw new IllegalArgumentException();result.add(s);}
  return List.copyOf(result);
 }
 static List<Row> run(List<Step> steps,BooleanSupplier permit,Reader reader){
  if(steps==null||steps.isEmpty()||steps.size()>5||new HashSet<>(steps).size()!=steps.size()||steps.stream().anyMatch(Objects::isNull))throw new IllegalArgumentException();
  ArrayList<Row> result=new ArrayList<>();
  for(Step s:steps){
   if(!permit.getAsBoolean()){result.add(new Row(s,"skipped",""));continue;}
   try{
    String v=reader.read(s);
    if(!permit.getAsBoolean()){result.add(new Row(s,"skipped",""));continue;}
    if(v==null||v.isBlank()||v.length()>2500||s==Step.BATTERY&&!BatteryReading.valid(v))throw new IllegalStateException();
    result.add(new Row(s,"completed",v));
   }catch(Exception e){result.add(new Row(s,permit.getAsBoolean()?"failed":"skipped",""));}
  }
  return List.copyOf(result);
 }
}
