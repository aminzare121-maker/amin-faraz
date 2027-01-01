package com.amin.voiceassistant.owner;
import java.io.*;
import java.text.Normalizer;
import java.util.*;
/** Local Unigram segmentation with original MiniLM vocabulary IDs/scores.
 * Supported script is Persian/Arabic and ordinary Latin text. Unknown symbols
 * cause a clarification rather than a model-generated action. */
final class PersianTokenizer {
 static final class Piece {final int id;final double score;Piece(int id,double score){this.id=id;this.score=score;}}
 private final Map<String,Piece> pieces=new HashMap<>();private int maxLen;
 PersianTokenizer(Reader input)throws IOException{
  try(BufferedReader r=new BufferedReader(input)){String line;while((line=r.readLine())!=null){String[] a=line.split("\t",-1);if(a.length!=3||a[0].isEmpty())throw new IOException("vocab");int id=Integer.parseInt(a[1]);double score=Double.parseDouble(a[2]);if(id<4||!Double.isFinite(score)||pieces.put(a[0],new Piece(id,score))!=null)throw new IOException("vocab");maxLen=Math.max(maxLen,a[0].length());}}
  if(pieces.size()<1000||!pieces.containsKey("▁"))throw new IOException("vocab incomplete");
 }
 static String normalized(String raw){if(raw==null||raw.length()>200)return "";return Command.normalize(Normalizer.normalize(raw,Normalizer.Form.NFKC));}
 int[] encode(String raw){
  String s=normalized(raw);if(s.isEmpty())return null;ArrayList<Integer> ids=new ArrayList<>();ids.add(0);
  for(String word:s.split(" ")){
   if(word.isEmpty())continue;String w="▁"+word;int n=w.length();double[] best=new double[n+1];Arrays.fill(best,Double.NEGATIVE_INFINITY);best[0]=0;int[] before=new int[n+1],token=new int[n+1];Arrays.fill(before,-1);
   for(int i=0;i<n;i++){if(!Double.isFinite(best[i]))continue;for(int end=i+1;end<=Math.min(i+maxLen,n);end++){Piece p=pieces.get(w.substring(i,end));if(p==null)continue;double score=best[i]+p.score;if(score>best[end]){best[end]=score;before[end]=i;token[end]=p.id;}}}
   if(before[n]<0)return null;ArrayList<Integer> rev=new ArrayList<>();for(int i=n;i>0;i=before[i]){if(before[i]<0)return null;rev.add(token[i]);}for(int i=rev.size()-1;i>=0;i--)ids.add(rev.get(i));if(ids.size()>63)return null;
  }
  ids.add(2);int[] out=new int[ids.size()];for(int i=0;i<out.length;i++)out[i]=ids.get(i);return out;
 }
}
