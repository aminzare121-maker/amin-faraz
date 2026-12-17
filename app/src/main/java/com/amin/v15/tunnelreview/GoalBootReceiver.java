package com.amin.v15.tunnelreview;
import android.content.*;
/** No direct-boot data, network connection or UI automation is started here. */
public final class GoalBootReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent i){
  if(Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())||Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction()))PhoneGoalService.recoverLocal(c);
 }
}
