package com.amin.v15.tunnelreview;
import java.nio.file.*;
import java.util.*;
public final class GoalProjectTest{
 public static void main(String[] args)throws Exception{
  var id=UUID.randomUUID().toString();var base=Files.createTempDirectory("goal-project-test");
  try{
   var s=GoalProject.parse(id,"=== Main.java ===\nclass Main {}\n=== README.md ===\nA project\n=== config.json ===\n{}");
   if(!GoalProject.decode(GoalProject.encode(s)).equals(s))throw new AssertionError("checkpoint content");
   // A file specification must represent the exact approved text, not a
   // replacement character silently introduced by String.getBytes().
   for(char bad:new char[]{(char)0xd800,(char)0xdc00}){
    try{new GoalProject.FileSpec("bad.txt","before"+bad+"after");throw new AssertionError("malformed file text accepted");}catch(IllegalArgumentException expected){}
   }
   String unicodeText="متن فارسی 🚀\n";
   var unicode=new GoalProject.Spec(UUID.randomUUID().toString(),List.of(new GoalProject.FileSpec("unicode.txt",unicodeText)));
   if(!GoalProject.decode(GoalProject.encode(unicode)).equals(unicode))throw new AssertionError("Unicode file checkpoint changed");
   if(!GoalProject.complete(unicode,GoalProject.run(base,unicode,()->true,x->{}))||!Arrays.equals(Files.readAllBytes(base.resolve(unicode.id()).resolve("unicode.txt")),unicodeText.getBytes(java.nio.charset.StandardCharsets.UTF_8)))throw new AssertionError("Unicode bytes changed");
   for(String invalid:List.of("2|"+id+"|FILES|bad.txt:/w==","1|"+id+"|bad.txt:7aCA")){
    try{GoalProject.decode(invalid);throw new AssertionError("invalid stored file accepted");}catch(IllegalArgumentException expected){}
   }
   System.out.println("GOAL_PROJECT_EXACT_UNICODE_FILE=PASS; filesystem round trip and malformed text rejection");
   var js=GoalProject.parse(id,"=== main.js ===\nfunction solve(a,b){return a+b;}\n=== goal-tests.json ===\n{\"cases\":[{\"args\":[2,3],\"expected\":5}]}",true);
   if(!GoalProject.decode(GoalProject.encode(js)).equals(js)||!js.testJs()||!GoalProject.fileText(js,"main.js").contains("solve"))throw new AssertionError("test scope lost");
   var options=GoalProject.parse(id,"=== main.js ===\nfunction solve(a,b){return 0;}\n=== goal-tests.json ===\n{}\n=== main.alt1.js ===\nfunction solve(a,b){return a+b;}\n=== main.alt2.js ===\nfunction solve(a,b){return a+b;}",true);
   if(!GoalProject.alternatives(options).equals(List.of("function solve(a,b){return a+b;}")))throw new AssertionError("candidate selection");
   var revision=GoalProject.revisedJs(js,UUID.randomUUID().toString(),"function solve(a,b){return Number(a)+Number(b);}");
   var repair=GoalProject.repairedFromReply(js,UUID.randomUUID().toString(),"=== main.js ===\nfunction solve(a,b){return Number(a)+Number(b);}");
   if(!GoalProject.fileText(repair,"goal-tests.json").equals(GoalProject.fileText(js,"goal-tests.json")))throw new AssertionError("repair changed acceptance");
   for(String invalid:List.of("BLOCKED","=== goal-tests.json ===\n{}","=== main.js ===\nfunction solve(){return 1;}\n=== goal-tests.json ===\n{}")){
    try{GoalProject.repairedFromReply(js,UUID.randomUUID().toString(),invalid);throw new AssertionError("out of scope repair");}catch(IllegalArgumentException expected){}
   }
   final int[] rounds={0};
   GoalRevisionLoop.run(js,()->true,(current,first)->{
    if(first!=(rounds[0]==0))throw new AssertionError("initial alternatives repeated");
    if(!GoalProject.fileText(current,"goal-tests.json").equals(GoalProject.fileText(js,"goal-tests.json")))throw new AssertionError("acceptance changed");
    int n=++rounds[0];
    return n==10000?null:GoalProject.revisedJs(current,UUID.randomUUID().toString(),"function solve(){return "+n+";}");
   });
   if(rounds[0]!=10000)throw new AssertionError("revision loop stopped early");
   final int[] retryRounds={0};
   GoalRevisionLoop.run(js,()->true,(current,first)->{
    int n=++retryRounds[0];
    if(first!=(n<=3))throw new AssertionError("initial alternatives lost after same-revision runtime retry");
    return n<3?current:n==3?revision:null;
   });
   if(retryRounds[0]!=4)throw new AssertionError("retry and revision progression");
   final int[] stopped={0};
   GoalRevisionLoop.run(js,()->stopped[0]<5,(current,first)->{stopped[0]++;return current;});
   if(stopped[0]!=5)throw new AssertionError("owner stop not honored");
   System.out.println("GOAL_ITERATIVE_REPAIR_10000=PASS; synthetic revisions, not live model calls");
   var remote=new GoalRecovery.Remote(id,"/c/fixture-one",java.math.BigInteger.ZERO,GoalRecovery.pin(js));
   var nextRemote=remote.next().forProject(revision);
   if(!GoalRecovery.Remote.decode(nextRemote.encode()).equals(nextRemote)||!nextRemote.matches(revision,"/c/fixture-one")||nextRemote.matches(js,"/c/fixture-one")||nextRemote.matches(revision,"/c/other"))throw new AssertionError("remote scope");
   var approved=new GoalRecovery.Objective("same objective",true);
   var plan=GoalRecovery.Plan.create(id,"/c/fixture-one",approved);
   if(!GoalRecovery.Plan.decode(plan.encode()).equals(plan)||!plan.matches(approved,"/c/fixture-one")||plan.matches(approved,"/c/other")||plan.matches(new GoalRecovery.Objective("changed",true),"/c/fixture-one"))throw new AssertionError("initial goal provenance");
   var missing=GoalProject.parse(id,"=== goal-tests.json ===\n{}\n=== main.alt1.js ===\nfunction solve(){return 1;}",true);
   var filled=GoalProject.revisedJs(missing,UUID.randomUUID().toString(),"function solve(){return 1;}");
   if(!"{}".equals(GoalProject.fileText(filled,"goal-tests.json"))||GoalProject.fileText(filled,"main.js")==null)throw new AssertionError("missing source");
   for(var entry:Map.of("failed",GoalRepairPolicy.Route.REPAIR_SOURCE,"retry",GoalRepairPolicy.Route.RETRY_RUNTIME,"blocked",GoalRepairPolicy.Route.WAIT_OWNER,"security",GoalRepairPolicy.Route.SECURITY_HOLD,"passed",GoalRepairPolicy.Route.VERIFY).entrySet()){
    var decision=GoalRepairPolicy.decide(true,true,entry.getKey(),true);
    if(decision.route()!=entry.getValue())throw new AssertionError("wrong repair route");
    var receipt=new GoalRepairPolicy.Receipt(GoalRecovery.pin(js),decision);
    if(!GoalRepairPolicy.Receipt.decode(receipt.encode()).equals(receipt))throw new AssertionError("receipt recovery");
   }
   if(GoalRepairPolicy.decide(true,true,"passed",false).route()!=GoalRepairPolicy.Route.OWNER_STOP)throw new AssertionError("owner stop");
   if(GoalRepairPolicy.decide(false,true,"passed",true).route()!=GoalRepairPolicy.Route.WAIT_OWNER)throw new AssertionError("unverified files passed");
   long delay=500;for(int n=0;n<10000;n++)delay=GoalRepairPolicy.nextDelay(delay);
   if(delay!=30000)throw new AssertionError("retry interval");
   System.out.println("GOAL_REPAIR_POLICY_ROUTES=PASS");
   var mission=GoalRecovery.Mission.create(js,new GoalRecovery.Objective("same objective",true));
   if(!GoalRecovery.Mission.decode(mission.encode()).equals(mission)||!mission.accepts(revision)||mission.accepts(missing)||mission.accepts(s))throw new AssertionError("mission acceptance integrity");
   var archiveDir=base.resolve("archive");
   String archivePin=GoalRevisionArchive.save(archiveDir,js);
   if(!GoalRevisionArchive.read(archiveDir,js.id(),archivePin).equals(js)||!archivePin.equals(GoalRevisionArchive.save(archiveDir,js)))throw new AssertionError("revision archive");
   try{GoalRevisionArchive.save(archiveDir,GoalProject.parse(js.id(),"=== main.js ===\nchanged"));throw new AssertionError("archive overwrite");}catch(SecurityException expected){}
   Files.writeString(archiveDir.resolve(js.id()+".spec"),"tampered");
   try{GoalRevisionArchive.read(archiveDir,js.id(),archivePin);throw new AssertionError("archive tampering");}catch(SecurityException expected){}
   System.out.println("GOAL_REVISION_ARCHIVE_INTEGRITY=PASS");
   String recoveryPin=GoalRecovery.pin(js);
   if(!GoalRecovery.matches(js,recoveryPin)||GoalRecovery.matches(revision,recoveryPin)||GoalRecovery.matches(js,null))throw new AssertionError("recovery scope");
   var objective=new GoalRecovery.Objective("هدف آزمایشی",true);if(!GoalRecovery.Objective.decode(objective.encode()).equals(objective))throw new AssertionError("objective recovery");
   for(String invalid:new String[]{"JS:/w==","FILES:wyg=","JS:7aCA","JS:YQ","JS:YR=="}){
    try{GoalRecovery.Objective.decode(invalid);throw new AssertionError("corrupt/noncanonical objective accepted: "+invalid);}catch(IllegalArgumentException expected){}
   }
   try{new GoalRecovery.Objective(String.valueOf((char)0xd800),true);throw new AssertionError("unpaired surrogate accepted");}catch(IllegalArgumentException expected){}
   var exactObjective=new GoalRecovery.Objective("هدف فارسی 🚀\nبا سطر جدید",false);
   if(!GoalRecovery.Objective.decode(exactObjective.encode()).equals(exactObjective))throw new AssertionError("Unicode objective changed");
   System.out.println("GOAL_OBJECTIVE_STRICT_UTF8=PASS; malformed persisted text rejected, exact Unicode retained");
   if(revision.id().equals(js.id())||!GoalProject.fileText(revision,"goal-tests.json").equals(GoalProject.fileText(js,"goal-tests.json"))||!js.testJs()||!revision.testJs())throw new AssertionError("revision changed acceptance");
   try{GoalProject.revisedJs(js,id,"other");throw new AssertionError("overwriting revision");}catch(IllegalArgumentException expected){}
   var blank=GoalProject.parse(id,"=== blank.txt ===\n\nline\n");if(!blank.files().get(0).text().equals("\nline\n"))throw new AssertionError("lost line");
   var r=GoalProject.run(base,s,()->true,x->{});
   if(!GoalProject.complete(s,r)||!Files.readString(base.resolve(id).resolve("Main.java")).equals("class Main {}")||Files.readAllLines(base.resolve(id).resolve("manifest.sha256")).size()!=3)throw new AssertionError(r);
   String pin=GoalProject.manifestDigest(base,s);
   if(!GoalProject.review(base,id,pin).contains("class Main {}"))throw new AssertionError("local review");
   try{GoalProject.review(base,id,"0".repeat(64));throw new AssertionError("wrong receipt accepted");}catch(java.io.IOException expected){}
   r=GoalProject.run(base,s,()->true,x->{});if(!GoalProject.complete(s,r))throw new AssertionError("idempotent recovery");
   Files.writeString(base.resolve(id).resolve("Main.java"),"different");
   try{GoalProject.manifestDigest(base,s);throw new AssertionError("unchanged manifest masked changed file");}catch(java.io.IOException expected){}
   Files.delete(base.resolve(id).resolve("Main.java"));
   try{GoalProject.manifestDigest(base,s);throw new AssertionError("unchanged manifest masked missing file");}catch(java.io.IOException expected){}
   Files.writeString(base.resolve(id).resolve("Main.java"),"different");
   System.out.println("GOAL_FINAL_RECEIPT_RECHECK=PASS; changed and missing file rejected even with intact manifest");
   try{GoalProject.review(base,id);throw new AssertionError("tampered project shown");}catch(java.io.IOException expected){}
   r=GoalProject.run(base,s,()->true,x->{});if(GoalProject.complete(s,r)||!Files.readString(base.resolve(id).resolve("Main.java")).equals("different"))throw new AssertionError("overwrote");
   try{GoalProject.parse(id,"=== ../escape ===\nno");throw new AssertionError();}catch(IllegalArgumentException expected){}
   try{GoalProject.parse(id,"=== A.txt ===\nx\n=== a.txt ===\ny");throw new AssertionError();}catch(IllegalArgumentException expected){}
   var other=GoalProject.parse(UUID.randomUUID().toString(),"=== file.txt ===\nx");
   if(!GoalProject.run(base,other,()->false,x->{}).isEmpty()||Files.exists(base.resolve(other.id())))throw new AssertionError("stopped goal wrote files");
   System.out.println("GOAL_PROJECT_REAL_FILES_VERIFY_RESUME_NO_OVERWRITE=PASS; filesystem test, not compile or AI planner");
  }finally{try(var files=Files.walk(base)){for(var p:files.sorted(Comparator.reverseOrder()).collect(java.util.stream.Collectors.toList()))Files.deleteIfExists(p);}}
 }
}
