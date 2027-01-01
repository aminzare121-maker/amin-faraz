package com.amin.voiceassistant.owner;
final class UiUpdatePolicy {
 static final long BRIDGE_POLL_MS=2000L;
 static boolean shouldPoll(boolean visible,boolean enabled,boolean pending,boolean busy,long now,long last){
  return visible&&enabled&&pending&&!busy&&(last<0||now>=last&&now-last>=BRIDGE_POLL_MS);
 }
 static boolean textChanged(CharSequence old,CharSequence next){return old==null?next!=null:next==null||!old.toString().contentEquals(next);}
}
