package com.amin.v15.tunnelreview;
import java.nio.file.*;
import java.security.MessageDigest;
public final class SecretaryArchiveIntegrityTest{
 interface Op{void run()throws Exception;}
 static void denied(Op op)throws Exception{try{op.run();throw new AssertionError("invalid audio accepted");}catch(java.io.IOException expected){}}
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  Path f=Files.createTempFile("jarvis-archive-test",".bin");
  try{
   byte[] data={1,2,3,4};Files.write(f,data);
   String hash=SecretaryArchiveIntegrity.hex(MessageDigest.getInstance("SHA-256").digest(data));
   check(SecretaryArchiveIntegrity.verify(f.toFile(),4,hash,true,()->true)==SecretaryArchiveIntegrity.State.VERIFIED);
   check(SecretaryArchiveIntegrity.verify(f.toFile(),4,"",false,()->true)==SecretaryArchiveIntegrity.State.LEGACY_SIZE_ONLY);
   denied(()->SecretaryArchiveIntegrity.verify(f.toFile(),4,"",true,()->true));
   denied(()->SecretaryArchiveIntegrity.verify(f.toFile(),5,hash,true,()->true));
   denied(()->SecretaryArchiveIntegrity.verify(f.toFile(),4,hash,true,()->false));
   Files.write(f,new byte[]{1,2,3,5});
   denied(()->SecretaryArchiveIntegrity.verify(f.toFile(),4,hash,true,()->true));
   System.out.println("SECRETARY_ARCHIVE_INTEGRITY=PASS (actual temporary files, no live phone)");
  }finally{Files.deleteIfExists(f);}
 }
}
