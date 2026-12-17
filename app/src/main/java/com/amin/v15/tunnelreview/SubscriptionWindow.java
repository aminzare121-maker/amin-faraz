package com.amin.v15.tunnelreview;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.Base64;
import java.util.UUID;

/** Signed subscription display. Does not trust installation time.
 * Server verification and device/account binding are still required for production enforcement.
 */
final class SubscriptionWindow {
 static final long DAY_MS=86400000L, TERM_MS=30L*DAY_MS, LEGACY_TERM_MS=365L*DAY_MS;
 final UUID id;
 final long starts, expires;
 private SubscriptionWindow(UUID id,long starts,long expires){
  this.id=id;this.starts=starts;this.expires=expires;
 }
 static SubscriptionWindow verify(String token,PublicKey key)throws GeneralSecurityException{return verify(token,key,null);}
 static SubscriptionWindow verify(String token,PublicKey key,UUID installation)throws GeneralSecurityException{
  try {
   if(key==null||token==null||token.length()>4096)throw new GeneralSecurityException("missing key or token");
   String[] p=token.split("\\.",-1);
   if(p.length!=2||!p[0].matches("[A-Za-z0-9_-]+")||!p[1].matches("[A-Za-z0-9_-]+"))throw new GeneralSecurityException("format");
   byte[] body=Base64.getUrlDecoder().decode(p[0]), sig=Base64.getUrlDecoder().decode(p[1]);
   Signature check=Signature.getInstance("SHA256withRSA");
   check.initVerify(key);check.update(body);
   if(!check.verify(sig))throw new GeneralSecurityException("signature");
   String[] fields=new String(body,StandardCharsets.UTF_8).split("\\|",-1);
   boolean bound=fields.length==5&&fields[0].equals("jarvis-sub-v3");
   if(!bound&&(fields.length!=4||(!fields[0].equals("jarvis-sub-v1")&&!fields[0].equals("jarvis-sub-v2"))))throw new GeneralSecurityException("format");
   if(bound&&(installation==null||!installation.toString().equals(fields[4])))throw new GeneralSecurityException("wrong installation");
   long term=fields[0].equals("jarvis-sub-v1")?LEGACY_TERM_MS:TERM_MS;
   UUID id=UUID.fromString(fields[1]);
   if(!id.toString().equals(fields[1]))throw new GeneralSecurityException("id");
   long starts=Long.parseLong(fields[2]), expires=Long.parseLong(fields[3]);
   if(starts<0||expires<=starts||(expires-starts)%term!=0)throw new GeneralSecurityException("duration");
   return new SubscriptionWindow(id,starts,expires);
  }catch(IllegalArgumentException ex){throw new GeneralSecurityException("invalid token",ex);}
 }
 boolean active(long now){return starts<=now&&now<expires;}
 long daysLeft(long now){
  if(now<starts||now>=expires)return 0;
  return 1+(expires-now-1)/DAY_MS;
 }
 boolean expired(long now){return now>=expires;}
}
