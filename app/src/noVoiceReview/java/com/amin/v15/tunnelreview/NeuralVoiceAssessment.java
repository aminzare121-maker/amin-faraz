package com.amin.v15.tunnelreview;
import android.content.Context;
import java.util.function.BooleanSupplier;
final class NeuralVoiceAssessment {
 static boolean available(){return false;}
 static VoiceConsistency.Summary compareFresh(Context c,VoiceSampleStore store,short[] fresh,BooleanSupplier alive)throws Exception{
  throw new IllegalStateException("model not included in this build");
 }
 static VoiceConsistency.Summary assess(Context c,VoiceSampleStore store,BooleanSupplier alive)throws Exception{
  throw new IllegalStateException("model not included in this build");
 }
}
