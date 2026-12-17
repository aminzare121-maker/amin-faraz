package com.amin.v15.tunnelreview;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Arrays;

/** Private immutable archive; no network, deletion or overwriting of prior revisions. */
final class GoalRevisionArchive {
 static synchronized String save(Path base,GoalProject.Spec spec)throws Exception{
  Files.createDirectories(base);
  if(!Files.isDirectory(base,LinkOption.NOFOLLOW_LINKS)||Files.isSymbolicLink(base))throw new IOException("unsafe archive");
  byte[] exact=GoalProject.encode(spec).getBytes(StandardCharsets.UTF_8);
  String digest=GoalProject.digest(exact);
  Path target=base.resolve(spec.id()+".spec");
  if(!Files.exists(target,LinkOption.NOFOLLOW_LINKS)){
   Path tmp=Files.createTempFile(base,".revision-",".tmp");
   try{
    try(FileOutputStream out=new FileOutputStream(tmp.toFile())){out.write(exact);out.getFD().sync();}
    Files.move(tmp,target);
   }finally{Files.deleteIfExists(tmp);}
  }
  if(!Files.isRegularFile(target,LinkOption.NOFOLLOW_LINKS)||Files.size(target)!=exact.length||!Arrays.equals(exact,Files.readAllBytes(target)))throw new SecurityException("revision archive mismatch");
  return digest;
 }
 static GoalProject.Spec read(Path base,String id,String pin)throws Exception{
  if(id==null||!id.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")||pin==null||!pin.matches("[0-9a-f]{64}"))throw new IllegalArgumentException("archive identity");
  Path file=base.resolve(id+".spec");
  if(!Files.isDirectory(base,LinkOption.NOFOLLOW_LINKS)||!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>1100000)throw new IOException("archive unavailable");
  byte[] bytes=Files.readAllBytes(file);
  if(!GoalProject.digest(bytes).equals(pin))throw new SecurityException("archive digest mismatch");
  GoalProject.Spec spec=GoalProject.decode(new String(bytes,StandardCharsets.UTF_8));
  if(!id.equals(spec.id()))throw new SecurityException("archive identity mismatch");
  return spec;
 }
}
