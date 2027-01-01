package com.amin.voiceassistant.owner;
import java.io.*;import java.nio.charset.StandardCharsets;import java.util.*;
public final class SemanticRankTest {
 public static void main(String[] args)throws Exception{
  List<SemanticRank.Prototype> bank=SemanticRank.read(new InputStreamReader(new FileInputStream(args[0]),StandardCharsets.UTF_8));int tot=0,old=0,top1=0,top3=0,neg=0,offered=0,auto=0;
  try(BufferedReader r=new BufferedReader(new InputStreamReader(new FileInputStream(args[1]),StandardCharsets.UTF_8))){String s;while((s=r.readLine())!=null){String[] a=s.split("\t",-1),nums=a[2].split(",");float[] v=new float[384];for(int i=0;i<v.length;i++)v[i]=Float.parseFloat(nums[i]);List<SemanticRank.Candidate> opts=SemanticRank.rank(a[0],v,bank);
   for(SemanticRank.Candidate c:opts)if(!SemanticRank.safeCanonical(c.id,c.canonical))throw new AssertionError("invalid action");
   if(a[1].equals("NEGATIVE")){neg++;if(!opts.isEmpty())offered++;if(SemanticRank.direct(a[0],opts)!=null)throw new AssertionError("unsafe automatic");if(SemanticRank.prohibited(a[0])&&!opts.isEmpty())throw new AssertionError("blocked");continue;}
   tot++;String direct=SemanticRank.direct(a[0],opts);if(direct!=null){auto++;if(!a[1].equals("BATTERY")||Command.parse(direct).kind!=Command.Kind.BATTERY)throw new AssertionError("wrong automatic");}if(Command.parse(Conversation.command(a[0])).kind.name().equals(a[1]))old++;
   if(!opts.isEmpty()&&opts.get(0).id.equals(a[1]))top1++;
   if(opts.stream().anyMatch(c->c.id.equals(a[1])))top3++;
   else System.out.println("not suggested: "+a[0]+" expect "+a[1]);
  }}
  System.out.println("semantic rank actual model embeddings: old exact "+old+"/"+tot+" top1 "+top1+"/"+tot+" offered true intent "+top3+"/"+tot+" negatives "+neg+" suggested-but-never-executed "+offered+" automatic read-only battery "+auto);
  if(top3<=old||top3<tot*0.75)throw new AssertionError("no meaningful improvement");
  for(String s:new String[]{"امین گوشی را باز کن","پرداخت مبلغ","بانک باز کن","گوشی رو خاموش کن","چراغ قوه رو روشن نکن","متن پیامک","شماره مخاطب را بخوان","کل فایلها را حذف کن"})if(!SemanticRank.prohibited(s))throw new AssertionError(s);
  System.out.println("PASS explicit safety and ranking separation");
 }
}
