package com.amin.voiceassistant.owner;
/** Noise or ASR failure is not a question. Only recognized plausible command
 * speech is eligible for a clarification dialog or notification. */
final class SpeechTextGate {
 static boolean plausible(String raw){String s=Command.normalize(raw);if(s.isEmpty()||s.length()>180)return false;int letters=0;for(int i=0;i<s.length();i++)if(Character.isLetter(s.charAt(i)))letters++;return letters>=2;}
 static boolean ambientOnly(String raw){String s=Command.normalize(raw);return s.matches(".*(?:پنکه|پلاستیک|باد|جاروبرقی|خش خش|خشخش|صدای محیط|کاغذ).*")&&!s.matches(".*(?:گوشی|موبایل|دستیار امین|امین|برنامه).*");}
 static boolean mayClarify(String raw,boolean foreground){
  if(!plausible(raw)||ScreenGate.sensitive(raw)||ambientOnly(raw))return false;
  String s=Command.normalize(raw);
  if(Conversation.explicit(s)||!SemanticRank.domain(s).isEmpty())return true;
  // A completely unrelated utterance outside the assistant is left alone.
  return foreground&&s.matches(".*(?:کن|بگو|بخوان|بخون|بیار|برو|باز|بزن|میخوام|می خواهم|میخا|چقدر|چند|چیه|چیست|کجاست|کجا|نشون بده).*");
 }
}
