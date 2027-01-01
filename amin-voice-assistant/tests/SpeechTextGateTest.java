package com.amin.voiceassistant.owner;
public final class SpeechTextGateTest {
 public static void main(String[] args){int n=0;for(String s:new String[]{null,"","؟","...", "123",":","%","!","الف\u0000ب"}){if(SpeechTextGate.plausible(s)||SpeechTextGate.mayClarify(s,true))throw new AssertionError(String.valueOf(s));n+=2;}
 for(String s:new String[]{"صدای پنکه","صدای پلاستیک","پنکه روشنه","صدای خش خش","جاروبرقی صدا میده","باد میاد","سلام","هوا خوبه","سلام خوبی"}){if(SpeechTextGate.mayClarify(s,true)||SpeechTextGate.mayClarify(s,false))throw new AssertionError(s);n+=2;}
 for(String s:new String[]{"شارژ گوشیم چقدره","امین یک چیزی میخوام","صدا رو کم کن","بگو یعنی چی","تلگرام رو بازش کن"}){if(!SpeechTextGate.plausible(s)||!SpeechTextGate.mayClarify(s,true))throw new AssertionError(s);n+=2;}
 if(SpeechTextGate.mayClarify("تلگرام رو بازش کن",false))throw new AssertionError();n++;
 if(SpeechTextGate.mayClarify("بانک را باز کن",true))throw new AssertionError();n++;
 System.out.println("PASS "+n+" no-noise/no-empty transcript clarification policy checks");
 }
}
