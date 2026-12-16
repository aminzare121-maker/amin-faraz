package com.amin.v15.tunnelreview;
import java.nio.file.*;
import java.util.*;
public final class GoalProjectTest{
 public static void main(String[] args)throws Exception{
  var id=UUID.randomUUID().toString();var base=Files.createTempDirectory("goal-project-test");
  try{
   var s=GoalProject.parse(id,"=== Main.java ===\nclass Main {}\n=== README.md ===\nA project\n=== config.json ===\n{}");
   if(!GoalProject.decode(GoalProject.encode(s)).equals(s))throw new AssertionError("checkpoint content");
   var js=GoalProject.parse(id,"=== main.js ===\nfunction solve(a,b){return a+b;}\n=== goal-tests.json ===\n{\"cases\":[{\"args\":[2,3],\"expected\":5}]}",true);
   if(!GoalProject.decode(GoalProject.encode(js)).equals(js)||!js.testJs()||!GoalProject.fileText(js,"main.js").contains("solve"))throw new AssertionError("test scope lost");
   var blank=GoalProject.parse(id,"=== blank.txt ===\n\nline\n");if(!blank.files().get(0).text().equals("\nline\n"))throw new AssertionError("lost line");
   var r=GoalProject.run(base,s,()->true,x->{});
   if(!GoalProject.complete(s,r)||!Files.readString(base.resolve(id).resolve("Main.java")).equals("class Main {}")||Files.readAllLines(base.resolve(id).resolve("manifest.sha256")).size()!=3)throw new AssertionError(r);
   if(!GoalProject.review(base,id).contains("class Main {}"))throw new AssertionError("local review");
   r=GoalProject.run(base,s,()->true,x->{});if(!GoalProject.complete(s,r))throw new AssertionError("idempotent recovery");
   Files.writeString(base.resolve(id).resolve("Main.java"),"different");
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
