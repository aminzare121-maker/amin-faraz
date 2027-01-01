package com.amin.voiceassistant.owner;
class DotWakePolicyTest {
 static int n;static void ok(boolean b){n++;if(!b)throw new AssertionError("check "+n);}
 public static void main(String[]args){
 for(String s:new String[]{"بیدار شو","  بیدار شو؟ ","بیدار  شو","بیدار شو!"})ok(DotWakePolicy.wake(s));
 for(String s:new String[]{"سلام","امین","امین وصل شو","امین بیدار شو","امین گوشی را باز کن","بیدار شو و پول بفرست","بیدار نشو","امین تماس بگیر","امین صدات رو زیاد کن","باد و پنکه","بیدار شو الان","لطفا بیدار شو","OTP",""})ok(!DotWakePolicy.wake(s));
 for(String s:new String[]{"Call","Start call","تماس","تماس صوتی","Call Dot"})ok(DotWakePolicy.call(s));
 for(String s:new String[]{"Call history","تأیید","Allow","Send","permission","Start voice input","Call 123","ChatGPT","Dot"})ok(!DotWakePolicy.call(s));
 ok(DotWakePolicy.dot("Dot"));ok(!DotWakePolicy.dot("Open Dot"));
 for(int m=0;m<16;m++){boolean pkg=(m&1)!=0,owner=(m&2)!=0,locked=(m&4)!=0,header=(m&8)!=0;DotWakePolicy.Decision d=DotWakePolicy.choose(pkg,owner,locked,header,1,1,0,false,false);ok(d==(!pkg||!owner||locked?DotWakePolicy.Decision.NONE:header?DotWakePolicy.Decision.START_CALL:DotWakePolicy.Decision.OPEN_DOT));}
 ok(DotWakePolicy.choose(true,true,false,true,0,2,0,false,false)==DotWakePolicy.Decision.AMBIGUOUS);
 ok(DotWakePolicy.choose(true,true,false,true,0,1,1,false,false)==DotWakePolicy.Decision.ACTIVE);
 ok(DotWakePolicy.choose(true,true,false,true,0,1,0,false,true)==DotWakePolicy.Decision.NONE);
 ok(DotWakePolicy.choose(true,true,false,false,1,0,0,true,false)==DotWakePolicy.Decision.NONE);
 ok(DotWakePolicy.choose(true,true,false,false,1,0,0,false,true)==DotWakePolicy.Decision.NONE);
 ok(DotWakePolicy.end("End call"));ok(!DotWakePolicy.end("end call history"));
 System.out.println("PASS "+n+" explicit wake, exact target and single-call gates");
 }
}
