package com.amin.v15.tunnelreview;
public final class UpdateReceiptTest {
 public static void main(String[] args){
  String pkg="com.amin.v15.jarvisreview.unified",cert="a".repeat(64),hash="b".repeat(64);
  var r=new UpdateReceipt(pkg,30,31,cert,hash,1);
  if(!UpdateReceipt.decode(r.encode()).equals(r))throw new AssertionError("round trip");
  if(r.check(pkg,30,cert,hash)!=UpdateReceipt.State.PENDING)throw new AssertionError("handoff false install");
  if(r.check(pkg,31,cert,hash)!=UpdateReceipt.State.EXACT_INSTALLED)throw new AssertionError("verified bytes");
  if(r.check(pkg,31,cert,null)!=UpdateReceipt.State.BYTES_UNVERIFIED||r.check(pkg,31,cert,cert)!=UpdateReceipt.State.BYTES_UNVERIFIED)throw new AssertionError("wrong bytes");
  if(r.check(pkg,31,hash,hash)!=UpdateReceipt.State.IDENTITY_MISMATCH||r.check("other",31,cert,hash)!=UpdateReceipt.State.IDENTITY_MISMATCH||r.check(pkg,29,cert,hash)!=UpdateReceipt.State.IDENTITY_MISMATCH)throw new AssertionError("wrong identity");
  if(r.check(pkg,32,cert,hash)!=UpdateReceipt.State.SUPERSEDED)throw new AssertionError("newer unrelated version");
  for(String bad:new String[]{"",r.encode().replace("|31|","|30|"),r.encode().replace("|30|","|030|")}){
   try{UpdateReceipt.decode(bad);throw new AssertionError("invalid receipt accepted");}catch(IllegalArgumentException expected){}
  }
  System.out.println("UPDATE_RECEIPT=PASS; no install claim without actual identity and APK digest");
 }
}
