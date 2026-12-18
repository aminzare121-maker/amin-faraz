package com.amin.v15.tunnelreview;

/** Fixed official destinations, no arbitrary APK URLs or credential handling. */
final class SetupPlan {
 enum Dependency {
  CHATGPT("ChatGPT","com.openai.chatgpt","https://chatgpt.com/","https://chatgpt.com/"),
  GITHUB("GitHub","com.github.android","https://github.com/signup","https://github.com/login");
  final String label,pkg,signup,login;
  Dependency(String label,String pkg,String signup,String login){this.label=label;this.pkg=pkg;this.signup=signup;this.login=login;}
  String market(){return "market://details?id="+pkg;}
  String store(){return "https://play.google.com/store/apps/details?id="+pkg;}
 }
 enum OwnerDecision { NOT_REQUESTED, WAITING, APPROVED, DENIED }
 enum Next { CHECK, REQUEST_OWNER, WAIT_OWNER, EXECUTE, STOP_DENIED, VERIFY, READY }
 static Next next(boolean verified,boolean actionRequired,boolean ownerRequired,OwnerDecision decision,boolean attempted){
  if(verified)return Next.READY;
  if(!actionRequired)return Next.CHECK;
  if(ownerRequired){
   if(decision==OwnerDecision.DENIED)return Next.STOP_DENIED;
   if(decision==OwnerDecision.NOT_REQUESTED)return Next.REQUEST_OWNER;
   if(decision==OwnerDecision.WAITING)return Next.WAIT_OWNER;
  }
  return attempted?Next.VERIFY:Next.EXECUTE;
 }
 enum Status { NOT_REQUIRED, MISSING, INSTALLED_NOT_VERIFIED, ACCESS_NOT_VERIFIED, READY }
 static boolean required(Dependency d,boolean githubTasks){return d==Dependency.CHATGPT||(d==Dependency.GITHUB&&githubTasks);}
 static Status status(Dependency d,boolean githubTasks,boolean launchable,boolean accountVerified,boolean taskVerified){
  if(!required(d,githubTasks))return Status.NOT_REQUIRED;
  if(!launchable)return Status.MISSING;
  if(!accountVerified)return Status.INSTALLED_NOT_VERIFIED;
  return taskVerified?Status.READY:Status.ACCESS_NOT_VERIFIED;
 }
}
