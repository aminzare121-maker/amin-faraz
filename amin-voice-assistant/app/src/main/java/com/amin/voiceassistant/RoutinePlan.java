package com.amin.voiceassistant.owner;
import java.util.*;
final class RoutinePlan {
 static List<Command> parse(String raw){String s=Command.normalize(raw);if(!s.contains(" سپس ")||Command.financial(s))return Collections.emptyList();String[] words=s.split(" سپس ",-1);if(words.length<2||words.length>4)return Collections.emptyList();
  List<Command> plan=new ArrayList<>();for(String word:words){Command c=Command.parse(word);
   switch(c.kind){case BATTERY:case TORCH_ON:case TORCH_OFF:case VOLUME_UP:case VOLUME_DOWN:case MUTE:case UNMUTE:plan.add(c);break;default:return Collections.emptyList();}}
  return plan;
 }
}
