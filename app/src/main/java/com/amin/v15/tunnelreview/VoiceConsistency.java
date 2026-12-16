package com.amin.v15.tunnelreview;

import java.util.Arrays;

/** Enrollment consistency measurements only: no identity decision or threshold. */
final class VoiceConsistency {
 record Summary(int samples,int pairs,double min,double median,double max){}
 static Summary compare(float[][] embeddings,float[] trial){
  if(embeddings==null||embeddings.length!=VoiceSampleStore.COUNT)throw new IllegalArgumentException("five samples required");
  double[] scores=new double[5];
  try{
   for(int i=0;i<5;i++)scores[i]=SpeakerSimilarity.cosine(embeddings[i],trial);
   Arrays.sort(scores);return new Summary(5,5,scores[0],scores[2],scores[4]);
  }finally{Arrays.fill(scores,0);}
 }
 static Summary summarize(float[][] embeddings){
  if(embeddings==null||embeddings.length!=VoiceSampleStore.COUNT)throw new IllegalArgumentException("five samples required");
  double[] scores=new double[10];int n=0;
  try{
   for(int i=0;i<embeddings.length;i++)for(int j=i+1;j<embeddings.length;j++)scores[n++]=SpeakerSimilarity.cosine(embeddings[i],embeddings[j]);
   Arrays.sort(scores);return new Summary(5,n,scores[0],(scores[4]+scores[5])/2,scores[9]);
  }finally{Arrays.fill(scores,0);}
 }
}
