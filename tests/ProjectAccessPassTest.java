package com.amin.v15.tunnelreview;
import java.security.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public final class ProjectAccessPassTest {
 static String sign(String body,PrivateKey key)throws Exception{
  byte[] b=body.getBytes(StandardCharsets.UTF_8);Signature s=Signature.getInstance("SHA256withRSA");s.initSign(key);s.update(b);
  var e=Base64.getUrlEncoder().withoutPadding();return e.encodeToString(b)+"."+e.encodeToString(s.sign());
 }
 static void reject(String body,KeyPair kp,UUID device)throws Exception{
  try{ProjectAccessPass.verify(sign(body,kp.getPrivate()),kp.getPublic(),device);throw new AssertionError("invalid project pass accepted");}catch(GeneralSecurityException expected){}
 }
 public static void main(String[] args)throws Exception{
  var gen=KeyPairGenerator.getInstance("RSA");gen.initialize(2048);var kp=gen.generateKeyPair();
  UUID id=UUID.randomUUID(),device=UUID.randomUUID();long start=1797379200000L,end=start+ProjectAccessPass.DAY_MS;
  String prefix="jarvis-project-v1|"+id+"|"+start+"|";
  String token=sign(prefix+end+"|"+device,kp.getPrivate());
  var pass=ProjectAccessPass.verify(token,kp.getPublic(),device);
  if(pass.active(start-1)||!pass.active(start)||!pass.active(end-1)||pass.active(end))throw new AssertionError("24h window");
  if(ProjectAccessPass.verify(sign(prefix+(end+ProjectAccessPass.DAY_MS)+"|"+device,kp.getPrivate()),kp.getPublic(),device).expires()!=end+ProjectAccessPass.DAY_MS)throw new AssertionError("multi-day");
  reject(prefix+end+"|"+UUID.randomUUID(),kp,device);
  reject(prefix+start+"|"+device,kp,device);
  reject(prefix+(end+1)+"|"+device,kp,device);
  reject("jarvis-sub-v3|"+id+"|"+start+"|"+(start+30*ProjectAccessPass.DAY_MS)+"|"+device,kp,device);
  try{ProjectAccessPass.verify(token,gen.generateKeyPair().getPublic(),device);throw new AssertionError("wrong issuer");}catch(GeneralSecurityException expected){}
  if(ProjectAccessPass.observedTime(start-5000,start,1000)!=start+1000||ProjectAccessPass.observedTime(end,start,1000)!=end)throw new AssertionError("clock rollback");
  System.out.println("PROJECT_DAILY_PASS_SIGNATURE_WINDOW=PASS (temporary key; no payment)");
 }
}
