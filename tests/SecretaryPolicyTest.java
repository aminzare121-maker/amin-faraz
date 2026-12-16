package com.amin.v15.tunnelreview;
public final class SecretaryPolicyTest {
 static int n;
 static void check(boolean b){if(!b)throw new AssertionError("case "+(n+1));n++;}
 public static void main(String[] args){
  for(int i=0;i<5;i++)check(SecretaryPolicy.decide(true,true,true,false,false,i,true)==SecretaryPolicy.Decision.WAIT);
  check(SecretaryPolicy.decide(true,true,true,false,false,5,true)==SecretaryPolicy.Decision.ELIGIBLE_FOR_SECRETARY);
  check(SecretaryPolicy.decide(true,true,true,false,false,5,false)==SecretaryPolicy.Decision.UNAVAILABLE);
  check(SecretaryPolicy.decide(true,true,true,true,false,5,true)==SecretaryPolicy.Decision.NO_ACTION);
  check(SecretaryPolicy.decide(true,true,true,false,true,5,true)==SecretaryPolicy.Decision.NO_ACTION);
  check(SecretaryPolicy.decide(true,true,false,false,false,5,true)==SecretaryPolicy.Decision.NO_ACTION);
  check(SecretaryPolicy.decide(false,true,true,false,false,5,true)==SecretaryPolicy.Decision.NO_ACTION);
  check(SecretaryPolicy.decide(true,false,true,false,false,5,true)==SecretaryPolicy.Decision.NO_ACTION);
  check(SecretaryPolicy.classify("اداره برق درباره قبض برق")==SecretaryPolicy.Category.UTILITY);
  check(SecretaryPolicy.classify("شركت آبفا")==SecretaryPolicy.Category.UTILITY);
  check(SecretaryPolicy.classify("تماس تبلیغاتی فروش ویژه")==SecretaryPolicy.Category.ADVERTISING);
  check(SecretaryPolicy.classify("شرکت برق تخفیف ویژه")==SecretaryPolicy.Category.CONFLICT);
  check(SecretaryPolicy.classify("شرکت گاز نشت گاز")==SecretaryPolicy.Category.URGENT);
  check(SecretaryPolicy.classify("لطفاً تماس بگیرید")==SecretaryPolicy.Category.ORDINARY);
  check(SecretaryPolicy.classify("سلام")==SecretaryPolicy.Category.UNKNOWN);
  check(SecretaryPolicy.classify(null)==SecretaryPolicy.Category.UNKNOWN);
  for(var c:SecretaryPolicy.Category.values()){
   check(!SecretaryPolicy.mayOffer(c,false,true));
   check(!SecretaryPolicy.mayOffer(c,true,false));
   check(SecretaryPolicy.mayOffer(c,true,true)==(c==SecretaryPolicy.Category.ORDINARY));
  }
  System.out.println("SECRETARY_POLICY_TESTS="+n+"; synthetic events and notes only; no live call or actual ring detection tested");
 }
}
