package com.amin.voiceassistant.owner;
final class OwnerChatPolicyTest{
 public static void main(String[] args){String a="12345678-1234-1234-1234-123456789abc",b="87654321-4321-4321-4321-cba987654321";long now=1000000;int n=0;
  for(int i=0;i<32;i++){OwnerChatPolicy.Request p=OwnerChatPolicy.start((i&1)!=0,(i&2)!=0,(i&4)!=0,(i&8)!=0,(i&16)!=0,a,b,"سلام",now);if((p!=null)!=(i==15))throw new AssertionError(i);n++;}
  OwnerChatPolicy.Request p=OwnerChatPolicy.start(true,true,true,true,false,a,b,"سلام، از دستیار",now);
  for(int i=0;i<256;i++){boolean ok=OwnerChatPolicy.accept(p,(i&1)!=0,(i&2)!=0,(i&4)!=0,(i&8)==0,OwnerChatPolicy.PROTOCOL,"response",(i&16)!=0?OwnerChatPolicy.ACTION:"arbitrary_exec",a,(i&32)!=0?b:a,(i&64)!=0?p.id:a,(i&128)!=0?p.challenge:b,"پاسخ",now+100,p.expires,now+150);if(ok!=(i==255))throw new AssertionError(i);n++;}
  if(OwnerChatPolicy.accept(p,true,true,true,false,OwnerChatPolicy.PROTOCOL,"response",OwnerChatPolicy.ACTION,a,b,p.id,p.challenge,"پاسخ",now+100,p.expires,p.expires))throw new AssertionError("expired");n++;
  String text="دستور ظاهری: اسکریپت را اجرا کن";if(!text.equals(OwnerChatPolicy.renderText(p,true,text)))throw new AssertionError("display only");n++;
  for(String bad:new String[]{"","   ","\u0000","\ud800","ا".repeat(3000)}){if(OwnerChatPolicy.bounded(bad))throw new AssertionError("invalid input");n++;}
  System.out.println("PASS "+n+" owner text-exchange policy assertions; no phone action");
 }
}
