package com.amin.v15.tunnelreview;

import java.util.UUID;

/** Internal one-use, screen-specific owner authorization; no persisted tickets. */
final class PrivateScreenGate {
 static final long MAX_MS=600000L, ENTRY_MS=15000L;
 record Ticket(String screen,String token,long issued,long deadline,long generation){}
 private Ticket pending;
 private long generation;
 synchronized Ticket issue(String screen,long now,long remaining){
  revoke();
  if(screen==null||screen.isEmpty()||now<0||remaining<=0||remaining>MAX_MS||now>Long.MAX_VALUE-remaining)throw new IllegalArgumentException("invalid owner grant");
  pending=new Ticket(screen,UUID.randomUUID().toString(),now,now+remaining,generation);
  return pending;
 }
 synchronized Ticket consume(String screen,String token,long now){
  Ticket t=pending;
  if(t==null||!t.screen().equals(screen)||!t.token().equals(token))return null;
  pending=null;
  return valid(t,now)&&now-t.issued()<ENTRY_MS?t:null;
 }
 synchronized boolean valid(Ticket t,long now){
  return t!=null&&t.generation()==generation&&now>=t.issued()&&now<t.deadline();
 }
 synchronized void revoke(){pending=null;generation++;}
}
