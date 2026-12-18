package com.amin.v15.tunnelreview;

/** Inert owner update receipt. Handoff is never evidence of installation. */
record UpdateReceipt(String pkg,long before,long target,String signer,String sha256,long observed){
 enum State{PENDING,EXACT_INSTALLED,IDENTITY_MISMATCH,BYTES_UNVERIFIED,SUPERSEDED}
 UpdateReceipt{
  UpdateRules.validate(pkg,before,signer,pkg,target,signer);
  if(!pkg.matches("[A-Za-z0-9_.]+")||sha256==null||!sha256.matches("[0-9a-f]{64}")||observed<=0)throw new IllegalArgumentException("receipt");
 }
 String encode(){return pkg+"|"+before+"|"+target+"|"+signer+"|"+sha256+"|"+observed;}
 static UpdateReceipt decode(String raw){
  if(raw==null||raw.length()>512)throw new IllegalArgumentException("receipt");
  String[] f=raw.split("\\|",-1);
  if(f.length!=6)throw new IllegalArgumentException("receipt");
  var r=new UpdateReceipt(f[0],Long.parseLong(f[1]),Long.parseLong(f[2]),f[3],f[4],Long.parseLong(f[5]));
  if(!r.encode().equals(raw))throw new IllegalArgumentException("receipt encoding");
  return r;
 }
 State check(String actualPackage,long actualVersion,String actualSigner,String actualSha){
  if(!pkg.equals(actualPackage)||!signer.equals(actualSigner)||actualVersion<before)return State.IDENTITY_MISMATCH;
  if(actualVersion<target)return State.PENDING;
  if(actualVersion>target)return State.SUPERSEDED;
  return sha256.equals(actualSha)?State.EXACT_INSTALLED:State.BYTES_UNVERIFIED;
 }
}
