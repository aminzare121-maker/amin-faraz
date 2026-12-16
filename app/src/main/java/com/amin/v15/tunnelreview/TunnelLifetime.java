package com.amin.v15.tunnelreview;
/** Transport lifetime only; never extends OwnerSession. Android 15+ retains short review. */
final class TunnelLifetime {
 static int minutes(int sdk,boolean extended){return extended&&sdk>=26&&sdk<35?1440:10;}
 static boolean unexpired(long started,long now,int minutes){return started>=0&&now>=started&&(minutes==10||minutes==1440)&&now-started<minutes*60000L;}
 static boolean keepAfterTaskRemoved(int minutes){return minutes==1440;}
}
