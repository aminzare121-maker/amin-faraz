package com.amin.voiceassistant.owner;
final class OwnerChatDraftTest{
 public static void main(String[] a){int n=0;for(int mask=0;mask<8;mask++){
  OwnerChatDraft.arm(1000);boolean ok=OwnerChatDraft.capture((mask&1)!=0,(mask&2)!=0,(mask&4)!=0,2000,"سلام");
  if(ok!=(mask==7))throw new AssertionError(mask);if(ok&&!"سلام".equals(OwnerChatDraft.take()))throw new AssertionError();if(OwnerChatDraft.take()!=null)throw new AssertionError("duplicate");n++;}
  OwnerChatDraft.arm(1000);if(OwnerChatDraft.capture(true,true,true,21000,"سلام"))throw new AssertionError("expired");n++;
  OwnerChatDraft.arm(1000);OwnerChatDraft.cancel();if(OwnerChatDraft.capture(true,true,true,1500,"سلام"))throw new AssertionError("cancel");n++;
  System.out.println("PASS "+n+" scoped local voice draft checks");
 }
}
