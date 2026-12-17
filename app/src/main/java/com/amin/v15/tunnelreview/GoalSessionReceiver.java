package com.amin.v15.tunnelreview;
import android.content.*;
/** Same-app explicit event from the trusted visible browser after owner bind. */
public final class GoalSessionReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent i){
  if("com.amin.jarvis.GOAL_SESSION_BOUND".equals(i.getAction()))PhoneGoalService.resumeRemote(c,i.getStringExtra("conversation"));
 }
}
