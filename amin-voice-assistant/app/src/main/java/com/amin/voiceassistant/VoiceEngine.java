package com.amin.voiceassistant.owner;
import android.content.Context;
import android.media.*;
import android.security.keystore.*;
import android.util.Base64;
import com.k2fsa.sherpa.onnx.*;
import java.nio.*;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

final class VoiceEngine implements AutoCloseable {
 private static final String ALIAS="amin.voice.owner.template.v1", STORE="voice_template_v1";
 private final Context context; private SpeakerEmbeddingExtractor speaker; private OfflineRecognizer asr;
 VoiceEngine(Context c){context=c.getApplicationContext();}
 static final int RATE=16000, SECONDS=8;
 static float[] recordStarted(AudioRecord r,java.util.function.BooleanSupplier active) {
  short[] buf=new short[1024];float[] audio=new float[RATE*SECONDS];int n=0;
  try{while(n<audio.length){if(!active.getAsBoolean())throw new IllegalStateException("cancelled");int read=r.read(buf,0,Math.min(buf.length,audio.length-n),AudioRecord.READ_BLOCKING);if(read<=0)throw new IllegalStateException("audio");for(int j=0;j<read;j++)audio[n++]=buf[j]/32768f;}}catch(RuntimeException e){Arrays.fill(audio,0);throw e;}finally{Arrays.fill(buf,(short)0);try{r.stop();}catch(Exception ignored){}}
  double rms=0,tail=0;int clipped=0;for(int i=0;i<audio.length;i++){float f=audio[i];rms+=f*f;if(i>=audio.length-RATE/4)tail+=f*f;if(Math.abs(f)>.98)clipped++;}
  if(Math.sqrt(rms/audio.length)<0.005||clipped>audio.length/50||(Math.sqrt(tail/(RATE/4))>.02&&Math.sqrt(tail/(RATE/4))>Math.sqrt(rms/audio.length)*.65)){Arrays.fill(audio,0);throw new IllegalArgumentException("empty_or_clipped");}return audio;
 }
 static AudioRecord newRecorder(){int min=AudioRecord.getMinBufferSize(RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);if(min<=0)throw new IllegalStateException("microphone");
  AudioRecord r=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min,4096));if(r.getState()!=AudioRecord.STATE_INITIALIZED){r.release();throw new IllegalStateException("microphone");}return r;}
 synchronized float[] embedding(float[] audio){if(speaker==null){speaker=new SpeakerEmbeddingExtractor(context.getAssets(),new SpeakerEmbeddingExtractorConfig("models/speaker.onnx",2,false,"cpu"));}
  OnlineStream st=speaker.createStream();try{st.acceptWaveform(audio,RATE);st.inputFinished();if(!speaker.isReady(st))throw new IllegalStateException("short_audio");return SpeakerMath.unit(speaker.compute(st));}finally{st.release();}}
 synchronized String transcribe(float[] audio){if(asr==null){OfflineRecognizerConfig cfg=new OfflineRecognizerConfig();OfflineModelConfig m=new OfflineModelConfig();OfflineWhisperModelConfig w=new OfflineWhisperModelConfig();w.setEncoder("models/tiny-encoder.int8.onnx");w.setDecoder("models/tiny-decoder.int8.onnx");w.setLanguage("fa");w.setTask("transcribe");m.setWhisper(w);m.setTokens("models/tiny-tokens.txt");m.setNumThreads(2);m.setProvider("cpu");m.setModelType("whisper");cfg.setModelConfig(m);asr=new OfflineRecognizer(context.getAssets(),cfg);}
  OfflineStream st=asr.createStream();try{st.setOption("max_tokens_per_second","16");st.acceptWaveform(audio,RATE);asr.decode(st);OfflineRecognizerResult result=asr.getResult(st);if(result.getTokens().length>=Math.max(1,(int)Math.ceil(audio.length/(double)RATE*16)-1))throw new IllegalArgumentException("truncated");return result.getText();}finally{st.release();}}
 private android.content.SharedPreferences prefs(){return context.getSharedPreferences("voice_owner",0);}
 boolean enrolled(){return prefs().contains(STORE);}
 private SecretKey key(boolean create)throws Exception{KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);if(ks.containsAlias(ALIAS))return (SecretKey)ks.getKey(ALIAS,null);if(!create)throw new IllegalStateException("missing_key");
  KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");kg.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build());return kg.generateKey();}
 synchronized void save(float[] vec)throws Exception{float[] v=SpeakerMath.unit(vec);ByteBuffer data=ByteBuffer.allocate(4+4*v.length).order(ByteOrder.BIG_ENDIAN);data.putInt(v.length);for(float f:v)data.putFloat(f);Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key(true));c.updateAAD(STORE.getBytes("UTF-8"));byte[] enc=c.doFinal(data.array());ByteBuffer all=ByteBuffer.allocate(1+c.getIV().length+enc.length);all.put((byte)c.getIV().length).put(c.getIV()).put(enc);if(!prefs().edit().putString(STORE,Base64.encodeToString(all.array(),Base64.NO_WRAP)).commit())throw new IllegalStateException("store");Arrays.fill(v,0);Arrays.fill(data.array(),(byte)0);}
 synchronized float[] load()throws Exception{byte[] bytes=Base64.decode(prefs().getString(STORE,""),Base64.NO_WRAP);if(bytes.length<30||bytes.length>18000)throw new IllegalStateException("invalid");ByteBuffer b=ByteBuffer.wrap(bytes);int n=b.get()&255;if(n!=12)throw new IllegalStateException("iv");byte[] iv=new byte[n];b.get(iv);byte[] enc=new byte[b.remaining()];b.get(enc);Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,iv));c.updateAAD(STORE.getBytes("UTF-8"));byte[] raw=c.doFinal(enc);ByteBuffer d=ByteBuffer.wrap(raw).order(ByteOrder.BIG_ENDIAN);int dim=d.getInt();if(dim<1||dim>4096||d.remaining()!=dim*4)throw new IllegalStateException("dim");float[] v=new float[dim];for(int j=0;j<dim;j++)v[j]=d.getFloat();Arrays.fill(raw,(byte)0);return SpeakerMath.unit(v);}
 synchronized void erase(){prefs().edit().remove(STORE).commit();try{KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);if(ks.containsAlias(ALIAS))ks.deleteEntry(ALIAS);}catch(Exception ignored){}}
 @Override public synchronized void close(){if(asr!=null){asr.release();asr=null;}if(speaker!=null){speaker.release();speaker=null;}}
}
