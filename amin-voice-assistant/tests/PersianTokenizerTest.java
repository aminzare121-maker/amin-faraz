package com.amin.voiceassistant.owner;
import java.io.*;import java.nio.charset.StandardCharsets;import java.util.*;
public final class PersianTokenizerTest {
 public static void main(String[] args)throws Exception{
  PersianTokenizer t=new PersianTokenizer(new InputStreamReader(new FileInputStream(args[0]),StandardCharsets.UTF_8));int n=0,bad=0;
  try(BufferedReader r=new BufferedReader(new InputStreamReader(new FileInputStream(args[1]),StandardCharsets.UTF_8))){String s;while((s=r.readLine())!=null){String[] a=s.split("\t",-1);int[] ids=t.encode(a[0]);StringBuilder q=new StringBuilder();if(ids!=null)for(int i=0;i<ids.length;i++){if(i>0)q.append(',');q.append(ids[i]);}if(!q.toString().equals(a[1])){System.out.println("MISMATCH "+a[0]+" "+q+" expected "+a[1]);bad++;}n++;}}
  System.out.println("TOKENIZER "+(n-bad)+"/"+n+" exact");if(bad!=0)throw new AssertionError("tokenizer mismatch");
 }
}
