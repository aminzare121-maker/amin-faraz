package com.amin.voiceassistant.owner;
import java.util.*;
final class SpeakerMath {
 // Experimental conservative threshold, NOT a calibrated identity/password replacement.
 static final double LIMIT=.80, CONSISTENCY=.60;
 static float[] unit(float[] a){if(a==null||a.length<1||a.length>4096)throw new IllegalArgumentException();double z=0;for(float x:a){if(!Float.isFinite(x))throw new IllegalArgumentException();z+=(double)x*x;}if(z<1e-12)throw new IllegalArgumentException();float[] b=a.clone();for(int i=0;i<b.length;i++)b[i]/=Math.sqrt(z);return b;}
 static double similarity(float[] a,float[] b){float[] x=unit(a),y=unit(b);if(x.length!=y.length)throw new IllegalArgumentException();double score=0;for(int i=0;i<x.length;i++)score+=(double)x[i]*y[i];return Math.max(-1,Math.min(1,score));}
 static float[] enroll(List<float[]> samples){if(samples==null||samples.size()!=3)throw new IllegalArgumentException();float[] sum=new float[samples.get(0).length];for(int i=0;i<3;i++){float[] a=unit(samples.get(i));if(a.length!=sum.length)throw new IllegalArgumentException();for(int j=0;j<i;j++)if(similarity(a,samples.get(j))<CONSISTENCY)throw new IllegalArgumentException("inconsistent");for(int j=0;j<a.length;j++)sum[j]+=a[j];}return unit(sum);}
 static boolean accepts(float[] a,float[] b){return similarity(a,b)>=LIMIT;}
}
