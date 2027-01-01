package com.amin.voiceassistant.owner;
final class SetupFlow {
 enum Step { OWNER, PERMISSIONS, VOICE, SCREEN, ASSISTANT, START, BLOCKED }
 static Step next(boolean owner,boolean essential,boolean optionalAttempted,boolean permissionAttempted,boolean voice,boolean screenAvailable,boolean screenAttempted,boolean roleAvailable,boolean roleAttempted){
  if(!owner)return Step.OWNER;
  if(!essential){return permissionAttempted?Step.BLOCKED:Step.PERMISSIONS;}
  if(!optionalAttempted&&!permissionAttempted)return Step.PERMISSIONS;
  if(!voice)return Step.VOICE;
  if(screenAvailable&&!screenAttempted)return Step.SCREEN;
  if(roleAvailable&&!roleAttempted)return Step.ASSISTANT;
  return Step.START;
 }
}
