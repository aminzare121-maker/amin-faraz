package com.amin.v15.tunnelreview;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.Arrays;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

/** Local encrypted samples, no export or identity assertion.
 * App-specific AndroidKeyStore key; private files only, no backups.
 */
final class VoiceSampleStore {
 static final int COUNT=5;
 private static final String ALIAS="jarvis-owner-voice-review-v1";
 private static final int MAGIC=0x4a565331;
 private static final int IV_BYTES=12, PCM_BYTES=VoiceSampleQuality.SAMPLES*2;
 private static final int SEALED_BYTES=PCM_BYTES+16, FILE_BYTES=4+IV_BYTES+SEALED_BYTES;
 private final File root;
 VoiceSampleStore(File appDir)throws IOException{
  root=new File(appDir,"owner-voice-review");
  if(!root.isDirectory()&&!root.mkdirs())throw new IOException("private directory unavailable");
 }
 private File slot(int i){
  if(i<0||i>=COUNT)throw new IllegalArgumentException("slot");
  return new File(root,"sample-"+i+".bin");
 }
 private static KeyStore keyStore()throws Exception{
  KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);return ks;
 }
 private static synchronized SecretKey key(boolean create)throws Exception{
  KeyStore ks=keyStore();
  if(ks.containsAlias(ALIAS)){
   Key k=ks.getKey(ALIAS,null);
   if(k instanceof SecretKey)return (SecretKey)k;
   throw new GeneralSecurityException("wrong key");
  }
  if(!create)throw new GeneralSecurityException("missing key");
  KeyGenerator gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
  gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
   .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
   .setKeySize(256).setRandomizedEncryptionRequired(true).build());
  return gen.generateKey();
 }
 private static byte[] aad(int i){
  return ("jarvis-voice-review-v1|16000|pcm16le|"+i).getBytes(StandardCharsets.UTF_8);
 }
 synchronized void save(int i,short[] pcm)throws Exception{
  if(VoiceSampleQuality.assess(pcm)!=VoiceSampleQuality.Result.OK)throw new IOException("sample quality");
  byte[] plain=new byte[PCM_BYTES];ByteBuffer.wrap(plain).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(pcm);
  File temp=null;
  try{
   Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key(true));c.updateAAD(aad(i));
   byte[] iv=c.getIV(), sealed=c.doFinal(plain);
   if(iv.length!=IV_BYTES||sealed.length!=SEALED_BYTES)throw new IOException("invalid encryption result");
   temp=File.createTempFile(".voice-",".tmp",root);
   try(FileOutputStream f=new FileOutputStream(temp);DataOutputStream out=new DataOutputStream(f)){
    out.writeInt(MAGIC);out.write(iv);out.write(sealed);out.flush();f.getFD().sync();
   }
   Files.move(temp.toPath(),slot(i).toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
  }finally{Arrays.fill(plain,(byte)0);if(temp!=null)temp.delete();}
 }
 /** The callback may process the decrypted PCM synchronously in memory.
  * It must not retain the array, write it to disk, log or transmit it.
  * There is no public interface to expose samples.
  */
 interface LocalProcessor<T>{T process(short[] pcm)throws Exception;}
 synchronized <T> T processLocal(int i,LocalProcessor<T> processor)throws Exception{
  if(processor==null)throw new IllegalArgumentException("processor");
  File f=slot(i);if(!f.isFile()||f.length()!=FILE_BYTES)throw new IOException("invalid encrypted sample");
  byte[] plain=null;short[] pcm=null;
  try(DataInputStream in=new DataInputStream(new FileInputStream(f))){
   if(in.readInt()!=MAGIC)throw new IOException("sample format");
   byte[] iv=new byte[IV_BYTES], sealed=new byte[SEALED_BYTES];in.readFully(iv);in.readFully(sealed);
   if(in.read()!=-1)throw new IOException("sample length");
   Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,iv));c.updateAAD(aad(i));
   plain=c.doFinal(sealed);
   if(plain.length!=PCM_BYTES)throw new IOException("sample length");
   pcm=new short[VoiceSampleQuality.SAMPLES];ByteBuffer.wrap(plain).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(pcm);
   if(VoiceSampleQuality.assess(pcm)!=VoiceSampleQuality.Result.OK)throw new IOException("sample quality");
   return processor.process(pcm);
  }finally{if(plain!=null)Arrays.fill(plain,(byte)0);if(pcm!=null)Arrays.fill(pcm,(short)0);}
 }
 synchronized boolean valid(int i){
  try{return processLocal(i,pcm->Boolean.TRUE);}catch(Exception e){return false;}
 }
 synchronized boolean erase(){
  boolean ok=true;
  // Delete key too, so remaining encrypted files cannot be decrypted by the app.
  try{KeyStore ks=keyStore();if(ks.containsAlias(ALIAS))ks.deleteEntry(ALIAS);}
  catch(Exception e){ok=false;}
  File[] list=root.listFiles();
  if(list==null)return false;
  for(File f:list)if(f.isFile()&&!f.delete())ok=false;
  return ok;
 }
}
