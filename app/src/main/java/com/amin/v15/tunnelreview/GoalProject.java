package com.amin.v15.tunnelreview;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.function.*;

/** Local project materialization from a finite owner-approved specification.
 * No generated code is executed; only new private project directories and files.
 * A completed materialization receipt is not a compiled or tested application.
 */
final class GoalProject {
 record FileSpec(String name,String text){
  FileSpec{
   if(name==null||!name.matches("[A-Za-z0-9][A-Za-z0-9_.-]{0,79}")||name.equalsIgnoreCase("manifest.sha256")||name.endsWith(".")||text==null||text.indexOf(0)>=0||!StandardCharsets.UTF_8.newEncoder().canEncode(text)||text.getBytes(StandardCharsets.UTF_8).length>65536)throw new IllegalArgumentException("file specification");
  }
 }
 record Spec(String id,List<FileSpec> files,boolean testJs){
  Spec(String id,List<FileSpec> files){this(id,files,false);}
  Spec{
   if(id==null||!id.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")||files==null||files.isEmpty()||files.size()>12)throw new IllegalArgumentException("project");
   files=List.copyOf(files);
   Set<String> names=new HashSet<>();
   for(FileSpec f:files)if(!names.add(f.name().toLowerCase(Locale.ROOT)))throw new IllegalArgumentException("duplicate filename");
  }
 }
 static Spec parse(String id,String input){return parse(id,input,false);}
 static Spec parse(String id,String input,boolean testJs){
  // Owner-supplied format: === filename === followed by its text; repeat.
  if(input==null||input.length()>196608)throw new IllegalArgumentException("input");
  String[] lines=input.split("\n",-1);
  List<FileSpec> result=new ArrayList<>();String name=null;StringBuilder content=new StringBuilder();boolean hasLine=false;
  for(String line:lines){
   if(line.startsWith("=== ")&&line.endsWith(" ===")&&line.length()>8){
    if(name!=null)result.add(new FileSpec(name,content.toString()));
    name=line.substring(4,line.length()-4);content.setLength(0);hasLine=false;
   }else{
    if(name==null){if(!line.isBlank())throw new IllegalArgumentException("header required");}
    else{if(hasLine)content.append('\n');content.append(line);hasLine=true;}
   }
  }
  if(name!=null)result.add(new FileSpec(name,content.toString()));
  return new Spec(id,result,testJs);
 }
 static String encode(Spec spec){
  StringBuilder out=new StringBuilder("2|").append(spec.id()).append("|").append(spec.testJs()?"JS":"FILES");
  for(FileSpec f:spec.files())out.append('|').append(f.name()).append(':').append(Base64.getEncoder().encodeToString(f.text().getBytes(StandardCharsets.UTF_8)));
  if(out.length()>1100000)throw new IllegalArgumentException("stored spec too large");
  return out.toString();
 }
 static Spec decode(String encoded){
  if(encoded==null||encoded.length()>1100000)throw new IllegalArgumentException("stored spec");
  String[] fields=encoded.split("\\|",-1);
  boolean legacy=fields.length>=3&&fields[0].equals("1");
  boolean current=fields.length>=4&&fields[0].equals("2")&&(fields[2].equals("JS")||fields[2].equals("FILES"));
  if(!legacy&&!current||fields.length>(legacy?14:15))throw new IllegalArgumentException("stored spec");
  List<FileSpec> files=new ArrayList<>();
  for(int n=legacy?2:3;n<fields.length;n++){
   int sep=fields[n].indexOf(':');if(sep<1)throw new IllegalArgumentException("stored file");
   byte[] bytes=Base64.getDecoder().decode(fields[n].substring(sep+1));
   try{files.add(new FileSpec(fields[n].substring(0,sep),StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString()));}
   catch(java.nio.charset.CharacterCodingException e){throw new IllegalArgumentException("invalid UTF-8");}
  }
  return new Spec(fields[1],files,current&&fields[2].equals("JS"));
 }
 /** Revise source only, under a new ID. Acceptance cases and all other files are immutable. */
 static Spec revisedJs(Spec prior,String nextId,String source){
  if(prior==null||!prior.testJs()||prior.id().equals(nextId)||fileText(prior,"goal-tests.json")==null||source==null||source.isBlank()||source.equals(fileText(prior,"main.js")))throw new IllegalArgumentException("revision");
  List<FileSpec> files=new ArrayList<>();
  for(FileSpec f:prior.files())files.add(f.name().equals("main.js")?new FileSpec(f.name(),source):f);
  if(fileText(prior,"main.js")==null)files.add(new FileSpec("main.js",source));
  return new Spec(nextId,files,true);
 }
 static String manifestDigest(Path base,Spec spec)throws Exception{
  StringBuilder manifest=new StringBuilder();
  for(FileSpec f:spec.files())manifest.append(digest(f.text().getBytes(StandardCharsets.UTF_8))).append("  ").append(f.name()).append('\n');
  byte[] exact=manifest.toString().getBytes(StandardCharsets.UTF_8);
  Path path=base.resolve(spec.id()).resolve("manifest.sha256");
  if(Files.isSymbolicLink(base)||!Files.isDirectory(path.getParent(),LinkOption.NOFOLLOW_LINKS)||!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)!=exact.length||!Arrays.equals(Files.readAllBytes(path),exact))throw new IOException("manifest receipt mismatch");
  // The final receipt is committed after any isolated logic tests. The
  // manifest alone cannot prove the files still match that tested revision.
  for(FileSpec f:spec.files()){
   Path file=path.getParent().resolve(f.name());byte[] expected=f.text().getBytes(StandardCharsets.UTF_8);
   if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)!=expected.length||!Arrays.equals(Files.readAllBytes(file),expected))throw new IOException("final project readback mismatch");
  }
  return digest(exact);
 }
 /** Candidate sources are part of the original approved plan, not new external data.
  * Only the source file changes; the original acceptance suite is never replaced. */
 static Spec repairedFromReply(Spec prior,String nextId,String text){
  Spec response=parse(nextId,text,true);
  if(response.files().size()!=1||!"main.js".equals(response.files().get(0).name()))throw new IllegalArgumentException("repair may only replace main.js");
  return revisedJs(prior,nextId,response.files().get(0).text());
 }
 static List<String> alternatives(Spec spec){
  if(!spec.testJs()||fileText(spec,"goal-tests.json")==null)return List.of();
  List<String> values=new ArrayList<>();
  for(String name:List.of("main.alt1.js","main.alt2.js")){
   String value=fileText(spec,name);
   if(value!=null&&!value.isBlank()&&!value.equals(fileText(spec,"main.js"))&&!values.contains(value))values.add(value);
  }
  return List.copyOf(values);
 }
 static String fileText(Spec spec,String name){for(FileSpec f:spec.files())if(f.name().equals(name))return f.text();return null;}
 static String digest(byte[] bytes)throws GeneralSecurityException{
  byte[] hash=MessageDigest.getInstance("SHA-256").digest(bytes);
  StringBuilder out=new StringBuilder();for(byte b:hash)out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();
 }
 private static void writeNew(Path path,byte[] content,BooleanSupplier permit)throws Exception{
  if(!permit.getAsBoolean())throw new InterruptedException();
  if(Files.exists(path,LinkOption.NOFOLLOW_LINKS)){
   if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)!=content.length||!Arrays.equals(Files.readAllBytes(path),content))throw new IOException("existing file differs");
   return;
  }
  Path tmp=Files.createTempFile(path.getParent(),".goal-",".tmp");
  try{
   try(FileOutputStream out=new FileOutputStream(tmp.toFile())){out.write(content);out.getFD().sync();}
   if(!permit.getAsBoolean())throw new InterruptedException();
   // No overwrite, including concurrent or previously completed outputs.
   Files.move(tmp,path);
  }finally{Files.deleteIfExists(tmp);}
 }
 static List<GoalGraph.Receipt> run(Path base,Spec spec,BooleanSupplier permit,Consumer<GoalGraph.Receipt> progress)throws Exception{
  Path root=base.resolve(spec.id());
  List<GoalGraph.Node> nodes=new ArrayList<>();
  nodes.add(new GoalGraph.Node("prepare",Set.of()));
  Set<String> all=new LinkedHashSet<>();
  Map<String,FileSpec> fileMap=new HashMap<>();
  for(int n=0;n<spec.files().size();n++){
   String create="write"+n,verify="verify"+n;
   fileMap.put(create,spec.files().get(n));fileMap.put(verify,spec.files().get(n));
   nodes.add(new GoalGraph.Node(create,Set.of("prepare")));
   nodes.add(new GoalGraph.Node(verify,Set.of(create)));
   all.add(verify);
  }
  nodes.add(new GoalGraph.Node("manifest",all));
  GoalGraph graph=new GoalGraph(nodes);
  return graph.run(Set.of(),permit,id->{
   if(!permit.getAsBoolean())throw new InterruptedException();
   if(id.equals("prepare")){
    Files.createDirectories(base);
    if(Files.isSymbolicLink(base))throw new IOException("unsafe project root");
    if(!Files.exists(root,LinkOption.NOFOLLOW_LINKS))Files.createDirectory(root);
    if(!Files.isDirectory(root,LinkOption.NOFOLLOW_LINKS))throw new IOException("unsafe project");
    return "private project directory verified";
   }
   if(!Files.isDirectory(root,LinkOption.NOFOLLOW_LINKS))throw new IOException("project missing");
   if(id.equals("manifest")){
    StringBuilder manifest=new StringBuilder();
    for(FileSpec f:spec.files()){
     if(!permit.getAsBoolean())throw new InterruptedException();
     byte[] exact=f.text().getBytes(StandardCharsets.UTF_8);Path p=root.resolve(f.name());
     if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||Files.size(p)!=exact.length||!Arrays.equals(Files.readAllBytes(p),exact))throw new IOException("file verification failed");
     manifest.append(digest(exact)).append("  ").append(f.name()).append('\n');
    }
    byte[] data=manifest.toString().getBytes(StandardCharsets.UTF_8);Path p=root.resolve("manifest.sha256");writeNew(p,data,permit);
    if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||Files.size(p)!=data.length||!Arrays.equals(Files.readAllBytes(p),data))throw new IOException("manifest verification failed");
    return "verified "+spec.files().size()+" files; manifest SHA-256 "+digest(data);
   }
   FileSpec f=fileMap.get(id);if(f==null)throw new IllegalArgumentException("unknown step");
   Path target=root.resolve(f.name());byte[] bytes=f.text().getBytes(StandardCharsets.UTF_8);
   if(id.startsWith("write"))writeNew(target,bytes,permit);
   if(!Files.isRegularFile(target,LinkOption.NOFOLLOW_LINKS)||Files.size(target)!=bytes.length||!Arrays.equals(Files.readAllBytes(target),bytes))throw new IOException("readback mismatch");
   return f.name()+" SHA-256 "+digest(bytes);
  },progress);
 }
 /** Verify a finished project's persisted manifest before displaying any local output. */
 static String review(Path base,String id)throws Exception{return review(base,id,null);}
 static String review(Path base,String id,String expectedDigest)throws Exception{
  if(id==null||!id.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))throw new IllegalArgumentException("project id");
  Path root=base.resolve(id),manifest=root.resolve("manifest.sha256");
  if(Files.isSymbolicLink(base)||!Files.isDirectory(root,LinkOption.NOFOLLOW_LINKS)||!Files.isRegularFile(manifest,LinkOption.NOFOLLOW_LINKS)||Files.size(manifest)>4096)throw new IOException("manifest missing");
  if(expectedDigest!=null&&!digest(Files.readAllBytes(manifest)).equals(expectedDigest))throw new IOException("stored manifest receipt mismatch");
  List<String> rows=Files.readAllLines(manifest,StandardCharsets.UTF_8);
  if(rows.isEmpty()||rows.size()>12)throw new IOException("manifest size");
  Set<String> names=new HashSet<>();StringBuilder report=new StringBuilder("پروژه "+id+"\n");
  for(String row:rows){
   if(!row.matches("[0-9a-f]{64}  [A-Za-z0-9][A-Za-z0-9_.-]{0,79}"))throw new IOException("manifest row");
   String name=row.substring(66);new FileSpec(name,"");
   if(!names.add(name.toLowerCase(Locale.ROOT)))throw new IOException("duplicate");
   Path file=root.resolve(name);
   if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>65536)throw new IOException("file missing");
   byte[] bytes=Files.readAllBytes(file);
   if(!digest(bytes).equals(row.substring(0,64)))throw new IOException("file digest mismatch");
   String value=StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString();
   report.append("\n=== ").append(name).append(" ===\n").append(value.length()>4096?value.substring(0,4096)+"\n[پیش‌نمایش کوتاه شده؛ فایل کامل محفوظ است]":value).append("\n");
  }
  return report.toString();
 }
 static boolean complete(Spec spec,List<GoalGraph.Receipt> r){
  if(r.size()!=2*spec.files().size()+2||r.stream().anyMatch(x->x.state()!=GoalGraph.State.VERIFIED))return false;
  Set<String> expected=new HashSet<>(Set.of("prepare","manifest"));
  for(int i=0;i<spec.files().size();i++){expected.add("write"+i);expected.add("verify"+i);}
  return expected.equals(new HashSet<>(r.stream().map(GoalGraph.Receipt::id).collect(java.util.stream.Collectors.toList())));
 }
}
