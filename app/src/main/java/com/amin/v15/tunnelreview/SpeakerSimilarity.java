package com.amin.v15.tunnelreview;

/** Numeric speaker similarity for research only. Never an authorization decision. */
final class SpeakerSimilarity {
 static double cosine(float[] a,float[] b){
  if(a==null||b==null||a.length!=b.length||a.length==0||a.length>4096)throw new IllegalArgumentException("dimensions");
  double dot=0,aa=0,bb=0;
  for(int i=0;i<a.length;i++){
   double x=a[i],y=b[i];
   if(!Double.isFinite(x)||!Double.isFinite(y))throw new IllegalArgumentException("nonfinite");
   dot+=x*y;aa+=x*x;bb+=y*y;
  }
  if(aa<=1e-20||bb<=1e-20)throw new IllegalArgumentException("zero vector");
  return Math.max(-1,Math.min(1,dot/Math.sqrt(aa*bb)));
 }
}
