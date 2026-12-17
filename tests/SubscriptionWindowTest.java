package com.amin.v15.tunnelreview;
import java.security.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class SubscriptionWindowTest {
 static int n=0;
 static void check(boolean b){if(!b)throw new AssertionError("case "+(n+1));n++;}
 static String sign(String body,PrivateKey key)throws Exception{
  byte[] b=body.getBytes(StandardCharsets.UTF_8);
  Signature s=Signature.getInstance("SHA256withRSA");s.initSign(key);s.update(b);
  var enc=Base64.getUrlEncoder().withoutPadding();
  return enc.encodeToString(b)+"."+enc.encodeToString(s.sign());
 }
 static void reject(String t,PublicKey k)throws Exception{
  boolean rejected=false;try{SubscriptionWindow.verify(t,k);}catch(GeneralSecurityException e){rejected=true;}check(rejected);
 }
 public static void main(String[] args)throws Exception{
  KeyPairGenerator gen=KeyPairGenerator.getInstance("RSA");gen.initialize(2048);KeyPair k=gen.generateKeyPair();
  long start=1797379200000L,end=start+SubscriptionWindow.TERM_MS;
  String prefix="jarvis-sub-v2|12345678-1234-1234-1234-123456789abc|"+start+"|";
  String t=sign(prefix+end,k.getPrivate());
  SubscriptionWindow w=SubscriptionWindow.verify(t,k.getPublic());
  check(w.daysLeft(start)==30);check(w.daysLeft(start+SubscriptionWindow.DAY_MS)==29);
  check(!w.active(start-1));check(w.active(start));check(w.daysLeft(end-1)==1);
  check(!w.expired(end-1));check(w.expired(end));check(!w.active(end));check(w.daysLeft(end)==0);
  reject(t,null);reject(t,gen.generateKeyPair().getPublic());
  reject(t.substring(0,t.indexOf('.'))+".AAAA",k.getPublic());
  reject(sign(prefix+(end+1),k.getPrivate()),k.getPublic());
  reject(sign(prefix+start,k.getPrivate()),k.getPublic());
  check(SubscriptionWindow.verify(sign(prefix+(end+SubscriptionWindow.TERM_MS),k.getPrivate()),k.getPublic()).daysLeft(start)==60);
  String legacy=prefix.replace("jarvis-sub-v2","jarvis-sub-v1");
  check(SubscriptionWindow.verify(sign(legacy+(start+SubscriptionWindow.LEGACY_TERM_MS),k.getPrivate()),k.getPublic()).daysLeft(start)==365);
  reject(sign(prefix+(start+SubscriptionWindow.LEGACY_TERM_MS),k.getPrivate()),k.getPublic());
  UUID device=UUID.randomUUID();
  String bound=sign(prefix.replace("jarvis-sub-v2","jarvis-sub-v3")+end+"|"+device,k.getPrivate());
  check(SubscriptionWindow.verify(bound,k.getPublic(),device).daysLeft(start)==30);
  reject(bound,k.getPublic());
  try{SubscriptionWindow.verify(bound,k.getPublic(),UUID.randomUUID());throw new AssertionError("wrong installation accepted");}catch(GeneralSecurityException expected){check(true);}
  check(SubscriptionWindow.verify(t,k.getPublic(),device).active(start)); // legacy remains valid
  System.out.println("SUBSCRIPTION_WINDOW_TESTS="+n+"; ephemeral test key only, no real entitlement or physical notification tested");
 }
}
