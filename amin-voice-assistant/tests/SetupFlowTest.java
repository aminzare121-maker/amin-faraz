package com.amin.voiceassistant.owner;
public class SetupFlowTest {
 static int n; static void check(SetupFlow.Step actual,SetupFlow.Step expected){if(actual!=expected)throw new AssertionError(actual+" != "+expected);n++;}
 public static void main(String[] a){
 check(SetupFlow.next(false,false,false,false,false,true,false,true,false),SetupFlow.Step.OWNER);
 check(SetupFlow.next(true,false,false,false,false,true,false,true,false),SetupFlow.Step.PERMISSIONS);
 check(SetupFlow.next(true,false,true,true,false,true,false,true,false),SetupFlow.Step.BLOCKED);
 check(SetupFlow.next(true,true,false,false,false,true,false,true,false),SetupFlow.Step.PERMISSIONS);
 check(SetupFlow.next(true,true,true,true,false,true,false,true,false),SetupFlow.Step.VOICE);
 check(SetupFlow.next(true,true,true,true,true,true,false,true,false),SetupFlow.Step.SCREEN);
 check(SetupFlow.next(true,true,true,true,true,true,true,true,false),SetupFlow.Step.ASSISTANT);
 check(SetupFlow.next(true,true,true,true,true,true,true,true,true),SetupFlow.Step.START);
 check(SetupFlow.next(true,true,true,false,true,false,false,false,false),SetupFlow.Step.START);
 check(SetupFlow.next(true,true,true,false,true,true,true,true,true),SetupFlow.Step.START);
 check(SetupFlow.next(true,false,true,false,true,true,true,true,true),SetupFlow.Step.PERMISSIONS);
 System.out.println("PASS "+n+" one-button setup state transitions");
 }
}
