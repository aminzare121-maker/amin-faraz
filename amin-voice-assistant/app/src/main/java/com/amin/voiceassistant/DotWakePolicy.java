package com.amin.voiceassistant.owner;
import java.util.*;
/** No arbitrary commands, no transcript forwarding, only the explicit call wake phrase. */
final class DotWakePolicy {
 static final String PACKAGE="com.openai.chatgpt";
 static boolean wake(String s){return "بیدار شو".equals(Command.normalize(s));}
 static boolean dot(String s){return Command.normalize(s).equals("dot");}
 static boolean call(String s){return Arrays.asList("call","start call","start voice call","voice call","call dot","start a call","تماس","شروع تماس","تماس صوتی","تماس با dot","شروع تماس صوتی","تماس گرفتن").contains(Command.normalize(s));}
 static boolean end(String s){return Arrays.asList("end call","hang up","end voice call","disconnect call","پایان تماس","قطع تماس","پایان تماس صوتی","قطع تماس صوتی").contains(Command.normalize(s));}
 enum Decision { NONE,OPEN_DOT,START_CALL,ACTIVE,AMBIGUOUS }
 static Decision choose(boolean exactPackage,boolean owner,boolean locked,boolean header,int nav,int call,int end,boolean navAlready,boolean callAlready){
  if(!exactPackage||!owner||locked)return Decision.NONE;
  if(end>1||call>1||nav>1)return Decision.AMBIGUOUS;
  if(end==1)return Decision.ACTIVE;
  if(header&&!callAlready&&call==1)return Decision.START_CALL;
  if(!header&&!navAlready&&!callAlready&&nav==1)return Decision.OPEN_DOT;
  return Decision.NONE;
 }
}
