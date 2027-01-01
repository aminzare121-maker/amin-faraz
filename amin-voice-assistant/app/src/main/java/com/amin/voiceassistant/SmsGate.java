package com.amin.voiceassistant.owner;
final class SmsGate {
 static final long TTL=45000,COOLDOWN=30000;
 static final class Request {final String number,body;final long deadline;Request(String n,String b,long d){number=n;body=b;deadline=d;}}
 private Request pending; private long lastSent=-COOLDOWN;
 synchronized boolean stage(Command c,long now){pending=null;if(c.kind!=Command.Kind.SMS_DIRECT||now<0||now-lastSent<COOLDOWN||!c.value.matches("(?:09[0-9]{9}|[+]989[0-9]{9})")||c.extra.length()>70||c.extra.isEmpty()||ScreenGate.sensitive(c.extra))return false;pending=new Request(c.value,c.extra,now+TTL);return true;}
 synchronized Request take(long now,boolean voice,boolean owner){Request p=pending;pending=null;if(!voice||!owner||p==null||now<0||now>=p.deadline||now-lastSent<COOLDOWN)return null;lastSent=now;return p;}
 synchronized void clear(){pending=null;}
 synchronized boolean active(long now){return pending!=null&&now<pending.deadline;}
}
