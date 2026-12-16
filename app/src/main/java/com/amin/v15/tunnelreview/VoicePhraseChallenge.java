package com.amin.v15.tunnelreview;

import java.security.SecureRandom;

/** One-use spoken content check, not liveness or speaker authentication. */
final class VoicePhraseChallenge {
 static final long TTL_MS=30000L;
 private static final String[] WORDS={"باران","کتاب","دریا","بهار","آسمان","پرنده","خورشید","درخت","پنجره","ساحل","کوه","جنگل","چراغ","ستاره","رودخانه","کاغذ","نسیم","سپیده","گل","موج","مداد","ساعت","راه","ابر"};
 private static final SecureRandom RNG=new SecureRandom();
 record Prompt(long id,String phrase,long issued){}
 enum Result { MATCHED, DIFFERENT, INVALID }
 private long sequence;
 private Prompt pending;
 synchronized Prompt issue(long now){
  if(now<0||now>Long.MAX_VALUE-TTL_MS)throw new IllegalArgumentException("clock");
  StringBuilder phrase=new StringBuilder("جارویس");
  for(int i=0;i<6;i++)phrase.append(' ').append(WORDS[RNG.nextInt(WORDS.length)]);
  pending=new Prompt(++sequence,phrase.toString(),now);
  return pending;
 }
 synchronized Result consume(long id,long now,String transcript){
  if(pending==null||pending.id()!=id)return Result.INVALID;
  Prompt p=pending;pending=null;
  if(now<p.issued()||now-p.issued()>=TTL_MS)return Result.INVALID;
  return JarvisIntent.clean(p.phrase()).equals(JarvisIntent.clean(transcript))?Result.MATCHED:Result.DIFFERENT;
 }
 synchronized void cancel(){pending=null;}
}
