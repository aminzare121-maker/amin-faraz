package com.amin.v15.tunnelreview;

/** Never turn an unavailable Android battery reading into a success receipt. */
final class BatteryReading {
 static String text(int value){
  return value>=0&&value<=100?"شارژ باتری: "+value+"٪":"درصد باتری قابل خواندن نیست.";
 }
 static boolean valid(String text){return text!=null&&text.matches("شارژ باتری: (?:100|[1-9]?[0-9])٪");}
 static String completion(String action,String state,String text){
  return "battery".equals(action)&&"completed".equals(state)&&!valid(text)?"failed":state;
 }
}
