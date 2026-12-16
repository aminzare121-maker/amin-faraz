package com.amin.v15.tunnelreview;
public final class SetupPlanTest {
 public static void main(String[] args){
  var c=SetupPlan.Dependency.CHATGPT;var g=SetupPlan.Dependency.GITHUB;
  if(!SetupPlan.required(c,false)||SetupPlan.required(g,false)||!SetupPlan.required(g,true))throw new AssertionError("feature selection");
  if(!g.store().equals("https://play.google.com/store/apps/details?id=com.github.android")||!c.market().equals("market://details?id=com.openai.chatgpt"))throw new AssertionError("official app IDs");
  if(!g.signup.equals("https://github.com/signup")||!g.login.equals("https://github.com/login"))throw new AssertionError("official sign in");
  if(SetupPlan.status(g,false,false,false,false)!=SetupPlan.Status.NOT_REQUIRED)throw new AssertionError("optional");
  if(SetupPlan.status(g,true,false,true,true)!=SetupPlan.Status.MISSING)throw new AssertionError("missing");
  if(SetupPlan.status(g,true,true,false,true)!=SetupPlan.Status.INSTALLED_NOT_VERIFIED)throw new AssertionError("installed not account proof");
  if(SetupPlan.status(g,true,true,true,false)!=SetupPlan.Status.ACCESS_NOT_VERIFIED)throw new AssertionError("account not access proof");
  if(SetupPlan.status(g,true,true,true,true)!=SetupPlan.Status.READY)throw new AssertionError("verified");
  System.out.println("SMART_SETUP_POLICY_TESTS=8 PASS; no actual install or account signup");
 }
}
