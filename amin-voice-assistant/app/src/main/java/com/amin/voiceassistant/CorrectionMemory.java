package com.amin.voiceassistant.owner;
import android.content.*;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
/** Learns only explicit owner-selected safe corrections. No recording or raw
 * transcript is retained; salted hashes cannot be used to recover speech.
 * A remembered non-battery meaning is always a suggestion, never an automatic action. */
final class CorrectionMemory {
 private static final String STORE="voice_corrections_v12",SALT="_salt";private static final int LIMIT=64;
 private static SharedPreferences prefs(Context c){return c.getSharedPreferences(STORE,0);}
 private static String key(SharedPreferences p,String phrase,boolean create)throws Exception{
  String s=CorrectionPolicy.normalizedPhrase(phrase);if(s==null)return null;
  String salt=p.getString(SALT,null);if(salt==null){if(!create)return null;byte[] bytes=new byte[32];new SecureRandom().nextBytes(bytes);salt=Base64.encodeToString(bytes,Base64.NO_WRAP);Arrays.fill(bytes,(byte)0);if(!p.edit().putString(SALT,salt).commit())return null;}
  MessageDigest d=MessageDigest.getInstance("SHA-256");d.update(Base64.decode(salt,Base64.NO_WRAP));d.update(s.getBytes(StandardCharsets.UTF_8));return Base64.encodeToString(d.digest(),Base64.NO_WRAP);
 }
 static synchronized void remember(Context c,String heard,String corrected){
  try{if(!VoiceCommandService.running||!VoiceCommandService.owner(c))return;String id=Command.parse(corrected).kind.name(),canonical=CorrectionPolicy.canonical(id);if(canonical==null)return;SharedPreferences p=prefs(c);String k=key(p,heard,true);if(k==null)return;
   Map<String,?> all=p.getAll();SharedPreferences.Editor e=p.edit();if(all.size()>=LIMIT+1&&!all.containsKey(k)){String earliest=null;long oldest=Long.MAX_VALUE;for(Map.Entry<String,?> row:all.entrySet()){if(row.getKey().equals(SALT)||!(row.getValue() instanceof String))continue;String[] z=((String)row.getValue()).split(":",2);if(z.length!=2)continue;try{long t=Long.parseLong(z[0]);if(t<oldest){oldest=t;earliest=row.getKey();}}catch(NumberFormatException ignored){}}if(earliest==null)return;e.remove(earliest);}
   e.putString(k,System.currentTimeMillis()+":"+id).commit();
  }catch(Exception ignored){}
 }
 static synchronized SemanticRank.Candidate lookup(Context c,String phrase){
  try{if(!VoiceCommandService.running||!VoiceCommandService.owner(c))return null;SharedPreferences p=prefs(c);String k=key(p,phrase,false);if(k==null)return null;String record=p.getString(k,null);if(record==null)return null;String[] x=record.split(":",2);if(x.length!=2)return null;String canonical=CorrectionPolicy.canonical(x[1]);if(canonical==null)return null;return new SemanticRank.Candidate(x[1],canonical,1.0);}
  catch(Exception ignored){return null;}
 }
 static synchronized void clear(Context c){prefs(c).edit().clear().commit();}
}
