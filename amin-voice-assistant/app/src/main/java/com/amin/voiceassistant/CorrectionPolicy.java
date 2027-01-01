package com.amin.voiceassistant.owner;
import java.util.*;
final class CorrectionPolicy {
 private static final Map<String,String> ACTIONS=new LinkedHashMap<>();
 static {ACTIONS.put("BATTERY","باتری را بخوان");ACTIONS.put("TORCH_ON","چراغ قوه را روشن کن");ACTIONS.put("TORCH_OFF","چراغ قوه را خاموش کن");ACTIONS.put("VOLUME_UP","صدا را زیاد کن");ACTIONS.put("VOLUME_DOWN","صدا را کم کن");ACTIONS.put("MUTE","بی صدا کن");ACTIONS.put("UNMUTE","صدا را وصل کن");ACTIONS.put("SETTINGS","تنظیمات گوشی را باز کن");ACTIONS.put("WIFI","تنظیمات وای فای را باز کن");ACTIONS.put("BLUETOOTH","تنظیمات بلوتوث را باز کن");ACTIONS.put("DISPLAY","تنظیمات صفحه باز کن");ACTIONS.put("SOUND","تنظیمات صدا باز کن");ACTIONS.put("CAMERA","دوربین را باز کن");ACTIONS.put("CLOCK","ساعت را باز کن");}
 static String normalizedPhrase(String raw){String s=Command.normalize(raw);return s.length()<3||s.length()>96||SemanticRank.prohibited(s)||s.matches(".*[0-9].*")?null:s;}
 static String canonical(String id){String s=ACTIONS.get(id);return s!=null&&SemanticRank.safeCanonical(id,s)?s:null;}
 static String direct(SemanticRank.Candidate c){return c!=null&&c.id.equals("BATTERY")&&"باتری را بخوان".equals(c.canonical)?c.canonical:null;}
}
