package com.amin.v15.tunnelreview;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Bounded, read-only steps with a receipt for each completed/failed/skipped step.
 * No shell, retry, arbitrary commands, or claims of repair. */
final class DiagnosticPlan {
 enum Step { DEVICE, POWER, STORAGE, NETWORK, REQUIRED_APPS }
 record Receipt(Step step,String state,String detail){}
 record Result(List<Receipt> receipts,boolean complete){
  String text(){
   StringBuilder b=new StringBuilder("عیب‌یابی چندمرحله‌ای؛ هیچ تنظیمی تغییر نکرده است.\n");
   for(Receipt r:receipts)b.append(r.step()).append(" | ").append(r.state()).append(" | ").append(r.detail()).append('\n');
   return b.append(complete?"تمام بررسی‌ها اجرا شدند؛ رفع عیب یا اتصال سرویس هنوز تأیید نشده.":"بررسی کامل نشد.").toString();
  }
 }
 interface Reader { String read(Step step)throws Exception; }
 static Result run(BooleanSupplier permitted,Reader reader){
  ArrayList<Receipt> rows=new ArrayList<>();boolean complete=true;
  for(Step s:Step.values()){
   if(!permitted.getAsBoolean()){rows.add(new Receipt(s,"skipped","مجوز پایان یافت"));complete=false;continue;}
   try{
    String value=reader.read(s);
    if(value==null||value.isBlank()||value.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>260)throw new IllegalArgumentException("invalid reading");
    if(!permitted.getAsBoolean()){rows.add(new Receipt(s,"skipped","مجوز لغو شد"));complete=false;}
    else rows.add(new Receipt(s,"completed",value));
   }catch(Exception e){rows.add(new Receipt(s,"failed","خواندن نتیجه تأیید نشد"));complete=false;}
  }
  return new Result(List.copyOf(rows),complete);
 }
}
