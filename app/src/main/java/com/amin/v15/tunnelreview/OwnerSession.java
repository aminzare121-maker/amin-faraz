package com.amin.v15.tunnelreview;
/** Foreground typed-command grant. Not a speaker-verification result. */
final class OwnerSession {
 static final long TTL_MS=600000L;
 private long grantedAt=-1, expiresAt=-1;
 synchronized void grant(long now){
  if(now<0||now>Long.MAX_VALUE-TTL_MS){revoke();return;}
  grantedAt=now;expiresAt=now+TTL_MS;
 }
 synchronized boolean allowsTyped(long now,boolean unlocked,boolean foreground,boolean voiceOrigin){
  if(!unlocked||now<grantedAt||now>=expiresAt){revoke();return false;}
  return grantedAt>=0&&foreground&&!voiceOrigin;
 }
 synchronized long remaining(long now){
  if(grantedAt<0||now<grantedAt||now>=expiresAt){revoke();return 0;}
  return expiresAt-now;
 }
 synchronized void revoke(){grantedAt=-1;expiresAt=-1;}
}
