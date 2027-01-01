package com.amin.voiceassistant.owner;
import android.content.Context;
import ai.onnxruntime.*;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
/** Private on-device transformer; converts text to contextual embeddings,
 * then ranks safe command meanings. Suggestions never execute without an explicit choice. */
final class SemanticModel {
 private static final String SHA="783fea82d71a58179b830a4dbd2d58447e640609e98eedf9ffa12622d375a672";
 private static final long BYTES=118412398L;
 private static SemanticModel model;
 private final PersianTokenizer tokenizer; private final List<SemanticRank.Prototype> bank; private final OrtSession session;
 private SemanticModel(Context context)throws Exception{
  tokenizer=new PersianTokenizer(new InputStreamReader(context.getAssets().open("semantic/vocab.tsv"),StandardCharsets.UTF_8));
  bank=SemanticRank.read(new InputStreamReader(context.getAssets().open("semantic/bank.tsv"),StandardCharsets.UTF_8));
  File f=verifiedLocalModel(context);OrtEnvironment env=OrtEnvironment.getEnvironment();
  try(OrtSession.SessionOptions options=new OrtSession.SessionOptions()){options.setIntraOpNumThreads(2);options.setInterOpNumThreads(1);session=env.createSession(f.getAbsolutePath(),options);}
 }
 private static String hex(byte[] a){StringBuilder s=new StringBuilder();for(byte x:a)s.append(String.format(Locale.ROOT,"%02x",x&255));return s.toString();}
 private static String digest(File f)throws Exception{MessageDigest d=MessageDigest.getInstance("SHA-256");byte[] buffer=new byte[65536];try(InputStream in=new FileInputStream(f)){int n;while((n=in.read(buffer))>0)d.update(buffer,0,n);}return hex(d.digest());}
 private static File verifiedLocalModel(Context c)throws Exception{
  File dir=new File(c.getNoBackupFilesDir(),"semantic-v12");if(!dir.exists()&&!dir.mkdirs())throw new IOException("dir");
  File dest=new File(dir,"minilm-qint8.onnx");
  if(dest.isFile()&&dest.length()==BYTES&&SHA.equals(digest(dest)))return dest;
  File tmp=new File(dir,"minilm.tmp");if(tmp.exists()&&!tmp.delete())throw new IOException("tmp");
  MessageDigest d=MessageDigest.getInstance("SHA-256");long count=0;byte[] buf=new byte[65536];
  try(InputStream in=c.getAssets().open("semantic/model_qint8_arm64.onnx");FileOutputStream out=new FileOutputStream(tmp)){int n;while((n=in.read(buf))>0){count+=n;if(count>BYTES)throw new IOException("size");d.update(buf,0,n);out.write(buf,0,n);}out.getFD().sync();}
  catch(Exception ex){tmp.delete();throw ex;}
  if(count!=BYTES||!SHA.equals(hex(d.digest()))){tmp.delete();throw new IOException("integrity");}
  if(dest.exists()&&!dest.delete()){tmp.delete();throw new IOException("destination");}if(!tmp.renameTo(dest)){tmp.delete();throw new IOException("rename");}
  return dest;
 }
 static synchronized List<SemanticRank.Candidate> suggest(Context c,String text){
  if(SemanticRank.prohibited(text)||SemanticRank.domain(text).isEmpty())return Collections.emptyList();
  try{if(model==null)model=new SemanticModel(c.getApplicationContext());return model.rank(text);}catch(Exception|LinkageError e){return Collections.emptyList();}
 }
 private List<SemanticRank.Candidate> rank(String raw)throws Exception{
  int[] ids=tokenizer.encode(raw);if(ids==null||ids.length<3)return Collections.emptyList();long[] input=new long[ids.length],mask=new long[ids.length],types=new long[ids.length];for(int i=0;i<ids.length;i++){input[i]=ids[i];mask[i]=1;}
  OrtEnvironment env=OrtEnvironment.getEnvironment();long[] shape={1,ids.length};
  try(OnnxTensor in=OnnxTensor.createTensor(env,LongBuffer.wrap(input),shape);OnnxTensor att=OnnxTensor.createTensor(env,LongBuffer.wrap(mask),shape);OnnxTensor typ=OnnxTensor.createTensor(env,LongBuffer.wrap(types),shape)){
   Map<String,OnnxTensor> feed=new HashMap<>();feed.put("input_ids",in);feed.put("attention_mask",att);feed.put("token_type_ids",typ);
   try(OrtSession.Result res=session.run(feed)){Object val=res.get(0).getValue();if(!(val instanceof float[][][]))return Collections.emptyList();float[][] hidden=((float[][][])val)[0];if(hidden.length!=ids.length)return Collections.emptyList();float[] v=new float[384];
    for(float[] row:hidden){if(row.length!=384)return Collections.emptyList();for(int i=0;i<384;i++)v[i]+=row[i]/hidden.length;}
    double sum=0;for(float x:v){if(!Float.isFinite(x))return Collections.emptyList();sum+=x*x;}if(sum<1e-8)return Collections.emptyList();float norm=(float)Math.sqrt(sum);for(int i=0;i<384;i++)v[i]/=norm;
    return SemanticRank.rank(raw,v,bank);
   }
  }
 }
 static synchronized void close(){if(model!=null){try{model.session.close();}catch(Exception ignored){}model=null;}}
}
