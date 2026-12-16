package com.amin.v15.tunnelreview;

import java.text.Normalizer;
import java.util.Locale;

/** Local decision policy only. Not a telephony integration or voice classifier.
 * A future authorized call adapter must supply distinct completed ring events.
 */
final class SecretaryPolicy {
 static final int RINGS_REQUIRED=5;
 enum Category { UNKNOWN, ORDINARY, ADVERTISING, UTILITY, URGENT, CONFLICT }
 enum Decision { WAIT, NO_ACTION, ELIGIBLE_FOR_SECRETARY, UNAVAILABLE }
 static Decision decide(boolean enabled,boolean incoming,boolean stillRinging,
                        boolean ownerAnswered,boolean ownerDeclined,
                        int verifiedCompletedRings,boolean approvedAudioRouteReady){
  if(!enabled||!incoming||!stillRinging||ownerAnswered||ownerDeclined)return Decision.NO_ACTION;
  if(verifiedCompletedRings<RINGS_REQUIRED)return Decision.WAIT;
  return approvedAudioRouteReady?Decision.ELIGIBLE_FOR_SECRETARY:Decision.UNAVAILABLE;
 }
 static String normalize(String text){
  return Normalizer.normalize(text==null?"":text,Normalizer.Form.NFKC)
   .replace('ي','ی').replace('ك','ک').replace('\u200c',' ')
   .replaceAll("[\\p{M}\\p{Cf}]","").replaceAll("\\s+"," ").trim().toLowerCase(Locale.ROOT);
 }
 static boolean containsAny(String t,String... words){
  for(String w:words)if(t.contains(w))return true;
  return false;
 }
 /** Heuristic tags for notes or consented transcript; NOT verified caller identity.
  * Unknown/conflicting content is retained for owner review, not blocked.
  */
 static Category classify(String note){
  String t=normalize(note);
  if(t.isEmpty()||t.length()>8000)return Category.UNKNOWN;
  if(containsAny(t,"نشت گاز","آتش سوزی","آتش‌سوزی","برق گرفتگی","خطر جانی","اورژانس","فوری کمک"))return Category.URGENT;
  boolean utility=containsAny(t,"شرکت آب و فاضلاب","اداره آب","شرکت آبفا","آبفا","اداره برق","شرکت توزیع برق","شرکت برق","اداره گاز","شرکت گاز","قبض آب","قبض برق","قبض گاز","قطعی آب","قطعی برق","قطعی گاز","قرائت کنتور");
  boolean ads=containsAny(t,"پیشنهاد ویژه خرید","تبلیغات","تماس تبلیغاتی","فروش ویژه","طرح فروش","خرید اشتراک","تخفیف ویژه","بازاریابی");
  if(utility&&ads)return Category.CONFLICT;
  if(utility)return Category.UTILITY;
  if(ads)return Category.ADVERTISING;
  if(containsAny(t,"وقت ملاقات","قرار ملاقات","لطفا تماس","لطفاً تماس","با آقای زارع کار دارم","پیام شخصی","تماس خانوادگی"))return Category.ORDINARY;
  return Category.UNKNOWN;
 }
 static String label(Category c){
  switch(c){
   case ADVERTISING:return "احتمال تبلیغاتی";
   case UTILITY:return "احتمال خدمات آب، برق یا گاز";
   case URGENT:return "نشانه فوریت؛ بررسی سریع مالک";
   case ORDINARY:return "احتمال تماس عادی";
   case CONFLICT:return "نشانه متعارض؛ بررسی مالک";
   default:return "نامشخص؛ بررسی مالک";
  }
 }
 /** Never send an offer merely because a caller number or category is known. */
 static boolean mayOffer(Category c,boolean callerRequested,boolean releaseReady){
  return c==Category.ORDINARY&&callerRequested&&releaseReady;
 }
}
