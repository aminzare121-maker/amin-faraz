package com.amin.v15.tunnelreview;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.Base64;
import java.util.UUID;

/** A paid-project pass is distinct from the ordinary monthly subscription. */
record ProjectAccessPass(UUID id,UUID installation,long starts,long expires){
 static final long DAY_MS=86400000L;
 ProjectAccessPass{
  if(id==null||installation==null||starts<0||expires<=starts||(expires-starts)%DAY_MS!=0)throw new IllegalArgumentException("project term");
 }
 boolean active(long now){return starts<=now&&now<expires;}
 static long observedTime(long wall,long previousWall,long elapsed){return Math.max(wall,Math.addExact(previousWall,Math.max(0,elapsed)));}
 static ProjectAccessPass verify(String token,PublicKey issuer,UUID installation)throws GeneralSecurityException{
  try{
   if(token==null||token.length()>4096||issuer==null||installation==null)throw new GeneralSecurityException("project pass unavailable");
   String[] p=token.split("\\.",-1);
   if(p.length!=2||!p[0].matches("[A-Za-z0-9_-]+")||!p[1].matches("[A-Za-z0-9_-]+"))throw new GeneralSecurityException("format");
   byte[] body=Base64.getUrlDecoder().decode(p[0]),sig=Base64.getUrlDecoder().decode(p[1]);
   Signature check=Signature.getInstance("SHA256withRSA");check.initVerify(issuer);check.update(body);
   if(!check.verify(sig))throw new GeneralSecurityException("signature");
   String[] f=new String(body,StandardCharsets.UTF_8).split("\\|",-1);
   if(f.length!=5||!"jarvis-project-v1".equals(f[0])||!installation.toString().equals(f[4]))throw new GeneralSecurityException("wrong scope or installation");
   UUID id=UUID.fromString(f[1]);if(!id.toString().equals(f[1]))throw new GeneralSecurityException("identity");
   return new ProjectAccessPass(id,installation,Long.parseLong(f[2]),Long.parseLong(f[3]));
  }catch(IllegalArgumentException e){throw new GeneralSecurityException("invalid project pass",e);}
 }
}
