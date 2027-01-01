package com.amin.voiceassistant.owner;
public final class CorrectionPolicyTest{
 public static void main(String[] args){int n=0;
  for(Command.Kind k:Command.Kind.values()){String c=CorrectionPolicy.canonical(k.name());if(c!=null&&(!SemanticRank.safeCanonical(k.name(),c)||Command.parse(c).kind!=k))throw new AssertionError(k);n++;}
  if(!"شارج گوشیم چقد ر".equals(CorrectionPolicy.normalizedPhrase("شارج گوشیم چقد ر")))throw new AssertionError();n++;
  for(String s:new String[]{"امین گوشی را باز کن","بانک را باز کن","انتقال پول","شماره مخاطب را بخوان","چراغ قوه را روشن نکن","رمز وای فای","09123456789","خرید ارز دیجیتال","کل فایلها را پاک کن","صدا رو قطع نکن",null,""}){if(CorrectionPolicy.normalizedPhrase(s)!=null)throw new AssertionError(s);n++;}
  for(Command.Kind k:Command.Kind.values()){String c=CorrectionPolicy.canonical(k.name());String direct=CorrectionPolicy.direct(c==null?null:new SemanticRank.Candidate(k.name(),c,1));if((direct!=null)!=(k==Command.Kind.BATTERY))throw new AssertionError(k);n++;}
  if(CorrectionPolicy.direct(new SemanticRank.Candidate("BATTERY","ارسال را تایید کن",1))!=null)throw new AssertionError();n++;
  System.out.println("PASS "+n+" correction eligibility and read-only auto-action checks");
 }
}
