package com.amin.v15.tunnelreview;
public final class WorkspaceRecipeTest{
 static void reject(Runnable r){try{r.run();throw new AssertionError("accepted");}catch(IllegalArgumentException expected){}}
 public static void main(String[] args){
  if(!WorkspaceRules.textName("test.txt")||WorkspaceRules.validName("../file")||WorkspaceRules.validName("a/b")||WorkspaceRules.validName("a\\b")||WorkspaceRules.validName(".hidden")||WorkspaceRules.textName("a.apk"))throw new AssertionError();
  if(!WorkspaceRules.directChild("primary:Documents/test","primary:Documents/test/x.txt")||WorkspaceRules.directChild("primary:Documents/test","primary:Documents/test2/x.txt")||WorkspaceRules.allowedTree("primary:Android/data")||WorkspaceRules.allowedTree("primary:Documents/../Android/data")||WorkspaceRules.allowedTree("primary:Documents/")||WorkspaceRules.allowedTree("primary:Documents//sub")||WorkspaceRules.validText("x".repeat(65537)))throw new AssertionError();
  if(WorkspaceRules.validName("a\nb")||WorkspaceRules.validName("a\u202eb")||!WorkspaceRules.textName("main.py")||!WorkspaceRules.textName("main.mq5")||WorkspaceRules.textName("app.apk"))throw new AssertionError("source name rules");
  byte[] preview={65,66},same={65,66};byte[] result=WorkspaceRules.confirmedCopy(preview,same);result[0]=0;
  if(preview[0]!=65)throw new AssertionError("mutable snapshot");
  reject(()->WorkspaceRules.confirmedCopy(preview,new byte[]{65,67}));
  try{WorkspaceRules.decode(new byte[]{(byte)0xff});throw new AssertionError("invalid UTF8");}catch(java.nio.charset.CharacterCodingException expected){}
  var gate=new WorkspaceRules.Confirmation();long first=gate.issue(),second=gate.issue();
  if(gate.consume(first)||!gate.consume(second)||gate.consume(second))throw new AssertionError("stale or replayed confirmation");
  long third=gate.issue();gate.invalidate();if(gate.consume(third))throw new AssertionError("selection change retained grant");
  long fourth=gate.issue();if(!gate.consume(fourth))throw new AssertionError("fresh selection refused");
  System.out.println("WORKSPACE_EXACT_SOURCE_COPY=PASS; single-use preview confirmation");
  reject(()->OwnerRecipe.parse("DEVICE,DEVICE"));reject(()->OwnerRecipe.parse("SHELL"));reject(()->OwnerRecipe.parse("NETWORK,"));
  var p=OwnerRecipe.parse("NETWORK,BATTERY,STORAGE");var r=OwnerRecipe.run(p,()->true,s->{if(s==OwnerRecipe.Step.BATTERY)throw new IllegalStateException();return s.name();});
  if(r.size()!=3||!r.get(1).state().equals("failed")||!r.get(2).state().equals("completed"))throw new AssertionError();
  var flag=new java.util.concurrent.atomic.AtomicBoolean(true);r=OwnerRecipe.run(p,flag::get,s->{flag.set(false);return "not disclosed";});if(r.stream().anyMatch(x->!x.state().equals("skipped")||!x.value().isEmpty()))throw new AssertionError();
  var battery=OwnerRecipe.parse("BATTERY");
  for(int pct:new int[]{0,53,100})if(!OwnerRecipe.run(battery,()->true,s->BatteryReading.text(pct)).get(0).state().equals("completed"))throw new AssertionError("valid battery rejected");
  for(int pct:new int[]{-1,101,Integer.MIN_VALUE})if(!OwnerRecipe.run(battery,()->true,s->BatteryReading.text(pct)).get(0).state().equals("failed"))throw new AssertionError("unavailable battery completed");
  flag.set(true);
  r=OwnerRecipe.run(p,flag::get,s->{flag.set(false);throw new java.io.IOException("revoked");});
  if(r.stream().anyMatch(x->!x.state().equals("skipped")||!x.value().isEmpty()))throw new AssertionError("revocation misreported");
  System.out.println("WORKSPACE_RECIPE_RULES=PASS; valid battery and revocation, pure logic, not Android storage runtime");
 }
}
