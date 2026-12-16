package com.amin.v15.tunnelreview;
import java.util.*;
public final class ProcedureMatcherTest{
 static int n;
 static void check(boolean ok){if(!ok)throw new AssertionError("case "+(n+1));n++;}
 public static void main(String[] args){
  var e=new ProcedureMatcher.Example("مشتری درخواست ارسال سفارش رنگ","سفارش را بررسی کن");
  var f=new ProcedureMatcher.Example("پیگیری چک و تحویل جنس","بررسی مستقل لازم است");
  var examples=List.of(e,f);
  check(ProcedureMatcher.find("درخواست ارسال سفارش رنگ",examples).get(0).example().equals(e));
  check(ProcedureMatcher.find("پیگیری چک تحویل جنس",examples).get(0).example().equals(f));
  check(ProcedureMatcher.find("سلام",examples).isEmpty());
  check(ProcedureMatcher.find("قیمت خودرو",examples).isEmpty());
  check(ProcedureMatcher.find("از من به تو",examples).isEmpty());
  check(ProcedureMatcher.requiresFinancialReview("مشتری رسید واریز فرستاده"));
  check(ProcedureMatcher.requiresFinancialReview("تحویل جنس"));
  check(!ProcedureMatcher.requiresFinancialReview("وقت ملاقات"));
  System.out.println("PROCEDURE_MATCHER_TESTS="+n+"; lexical retrieval only, not speaker recognition or payment verification");
 }
}
