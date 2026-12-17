package com.amin.v15.tunnelreview;
import java.util.HashSet;
public final class CapabilityGuideTest {
 public static void main(String[] args){
  HashSet<String> ids=new HashSet<>();
  for(var i:CapabilityGuide.ITEMS){
   if(!ids.add(i.id())||i.title().isBlank()||i.benefit().isBlank()||i.how().isBlank()||i.example().isBlank()||i.limits().isBlank()||i.stage()==null)throw new AssertionError("invalid catalog");
   String text=CapabilityGuide.detail(i);
   if(i.id().equals("subscription")&&(!text.contains("۴ دلار")||!text.contains("۳۰ روز")||!text.contains("۵ دلار")||text.contains("۳۶۵")))throw new AssertionError("obsolete tariff");
   if(!text.contains("روش استفاده")||!text.contains("پیش‌نیازها")||!text.contains(i.stage().label))throw new AssertionError("missing detail");
   if((i.id().equals("secretary")||i.id().equals("sms"))&&i.stage()!=CapabilityGuide.Stage.PLANNED)throw new AssertionError("unavailable feature mislabeled");
  }
  if(ids.size()!=22||!ids.containsAll(java.util.Set.of("setup","task","voice","github","secretary","subscription","privacy")))throw new AssertionError("coverage");
  System.out.println("CAPABILITY_GUIDE_ENTRIES="+ids.size()+" PASS");
 }
}
