package com.amin.voiceassistant.owner;
import java.util.*;
public class SpeakerMathTest {
 static int n; static void check(boolean b){if(!b)throw new AssertionError();n++;}
 static void bad(Runnable r){try{r.run();throw new AssertionError();}catch(IllegalArgumentException expected){n++;}}
 public static void main(String[] args){
 float[] a={1,0,0},b={.98f,.1f,0},c={.95f,0,.2f},impostor={0,1,0};
 float[] center=SpeakerMath.enroll(Arrays.asList(a,b,c));check(SpeakerMath.accepts(center,a));check(!SpeakerMath.accepts(center,impostor));check(!SpeakerMath.accepts(a,new float[]{-1,0,0}));check(SpeakerMath.accepts(a,new float[]{5,0,0}));bad(()->SpeakerMath.enroll(Arrays.asList(a,b,impostor)));bad(()->SpeakerMath.enroll(Arrays.asList(a,b)));bad(()->SpeakerMath.unit(new float[]{0}));bad(()->SpeakerMath.unit(new float[]{Float.NaN}));bad(()->SpeakerMath.similarity(a,new float[]{1}));check(SpeakerMath.similarity(a,a)>.999);System.out.println("PASS "+n+" synthetic speaker-math checks (no biometric accuracy claim)");
 }
}
