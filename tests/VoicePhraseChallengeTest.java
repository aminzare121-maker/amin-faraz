package com.amin.v15.tunnelreview;
public final class VoicePhraseChallengeTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args){
  var g=new VoicePhraseChallenge();
  var a=g.issue(1000);
  check(a.phrase().split(" ").length==7);
  check(g.consume(a.id(),1001,"جارویس متن قدیمی")==VoicePhraseChallenge.Result.DIFFERENT);
  check(g.consume(a.id(),1002,a.phrase())==VoicePhraseChallenge.Result.INVALID);
  var b=g.issue(2000);
  check(g.consume(a.id(),2001,a.phrase())==VoicePhraseChallenge.Result.INVALID);
  check(g.consume(b.id(),2002,b.phrase())==VoicePhraseChallenge.Result.MATCHED);
  check(g.consume(b.id(),2003,b.phrase())==VoicePhraseChallenge.Result.INVALID);
  var c=g.issue(3000);
  check(g.consume(c.id(),33000,c.phrase())==VoicePhraseChallenge.Result.INVALID);
  var e=g.issue(40000);
  check(g.consume(e.id(),39999,e.phrase())==VoicePhraseChallenge.Result.INVALID);
  var f=g.issue(50000);g.cancel();
  check(g.consume(f.id(),50001,f.phrase())==VoicePhraseChallenge.Result.INVALID);
  var h=g.issue(60000);
  check(g.consume(h.id(),60001,h.phrase().replace("جارویس","جارویس،"))==VoicePhraseChallenge.Result.MATCHED);
  System.out.println("VOICE_PHRASE_CHALLENGE_TESTS=10 PASS; text freshness only, no liveness or authentication");
 }
}
