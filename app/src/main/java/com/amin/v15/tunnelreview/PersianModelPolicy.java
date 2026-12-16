package com.amin.v15.tunnelreview;
import java.util.List;
import java.util.Locale;
final class PersianModelPolicy {
 enum State { INSTALLED, PENDING, DOWNLOADABLE, UNAVAILABLE }
 static boolean containsPersian(List<String> languages){
  if(languages==null)return false;
  for(String language:languages){
   if(language==null)continue;
   String tag=language.replace('_','-').trim();
   if("fa".equals(Locale.forLanguageTag(tag).getLanguage()))return true;
  }
  return false;
 }
 static State state(List<String> installed,List<String> pending,List<String> supported){
  if(containsPersian(installed))return State.INSTALLED;
  if(containsPersian(pending))return State.PENDING;
  if(containsPersian(supported))return State.DOWNLOADABLE;
  return State.UNAVAILABLE;
 }
}
