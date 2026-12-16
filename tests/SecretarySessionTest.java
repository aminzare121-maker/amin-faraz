package com.amin.v15.tunnelreview;
import java.io.IOException;
import java.util.ArrayList;
public final class SecretarySessionTest {
 static int n;
 static void check(boolean b){if(!b)throw new AssertionError("case "+(n+1));n++;}
 static SecretarySession ready(SecretarySession.Sink sink,boolean media){
  SecretarySession s=new SecretarySession(true,true,sink);
  for(int i=1;i<=5;i++)check(s.completedRing(i,media));
  return s;
 }
 public static void main(String[] args)throws Exception{
  ArrayList<String> saved=new ArrayList<>();
  SecretarySession s=new SecretarySession(true,true,saved::add);
  check(s.mediaAccepted(true,true).isEmpty());
  check(!s.completedRing(2,true));
  for(int i=1;i<=4;i++){check(s.completedRing(i,true));check(!s.completedRing(i,true));check(s.state()==SecretarySession.State.RINGING);}
  check(s.completedRing(5,true));check(s.state()==SecretarySession.State.ELIGIBLE);
  check(s.mediaAccepted(true,true).contains(SecretaryScript.CONSENT));
  check(s.mediaAccepted(true,true).isEmpty());
  try{s.message("پیام پیش از رضایت");throw new AssertionError("unconsented");}catch(IllegalStateException expected){n++;}
  check(saved.isEmpty());check(s.consent(true).equals(SecretaryScript.QUESTION));
  check(s.message("لطفا تماس بگیرید").equals(SecretaryScript.CLOSING));
  check(saved.size()==1&&s.state()==SecretarySession.State.COMPLETE);
  try{s.message("تکرار");throw new AssertionError("duplicate");}catch(IllegalStateException expected){n++;}
  s=ready(saved::add,true);s.stop();check(s.mediaAccepted(true,true).isEmpty());
  s=ready(saved::add,true);check(s.mediaAccepted(false,true).isEmpty());check(s.state()==SecretarySession.State.STOPPED);
  s=ready(saved::add,false);check(s.state()==SecretarySession.State.UNAVAILABLE);check(s.mediaAccepted(true,true).isEmpty());
  s=ready(saved::add,true);s.mediaAccepted(true,true);check(s.consent(false).equals(SecretaryScript.DECLINED));check(saved.size()==1);
  s=ready(saved::add,true);s.mediaAccepted(true,true);s.consent(true);s.stop();
  try{s.message("پس از پایان تماس");throw new AssertionError("stopped");}catch(IllegalStateException expected){n++;}
  s=ready(text->{throw new IOException("storage failure");},true);s.mediaAccepted(true,true);s.consent(true);
  try{s.message("خطای ذخیره");throw new AssertionError("false acknowledgment");}catch(IOException expected){check(s.state()==SecretarySession.State.STOPPED);}
  check(new SecretarySession(false,true,saved::add).state()==SecretarySession.State.STOPPED);
  check(new SecretarySession(true,false,saved::add).state()==SecretarySession.State.STOPPED);
  System.out.println("SECRETARY_SESSION_TESTS="+n+" PASS; synthetic adapter events, no live telephony");
 }
}
