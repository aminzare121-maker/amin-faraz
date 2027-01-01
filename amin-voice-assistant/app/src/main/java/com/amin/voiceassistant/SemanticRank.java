package com.amin.voiceassistant.owner;
import java.util.*;
import java.io.*;
final class SemanticRank {
 static class Prototype{final String id,canonical;final float[] vector;Prototype(String i,String c,float[] v){id=i;canonical=c;vector=v;}}
 static class Candidate{final String id,canonical;final double score;Candidate(String i,String c,double v){id=i;canonical=c;score=v;}}
 static List<Prototype> read(Reader in)throws IOException{
  ArrayList<Prototype> out=new ArrayList<>();try(BufferedReader b=new BufferedReader(in)){String s;while((s=b.readLine())!=null){String[] parts=s.split("\t",-1);if(parts.length!=3||!safeCanonical(parts[0],parts[1]))throw new IOException("invalid bank");String[] nums=parts[2].split(",");if(nums.length!=384)throw new IOException("dim");float[] v=new float[384];double norm=0;for(int i=0;i<v.length;i++){v[i]=Float.parseFloat(nums[i]);if(!Float.isFinite(v[i]))throw new IOException("finite");norm+=v[i]*v[i];}if(Math.abs(norm-1)>.002)throw new IOException("normalized");out.add(new Prototype(parts[0],parts[1],v));}}
  if(out.size()<30||out.size()>100)throw new IOException("bank count");return out;
 }
 static boolean safeCanonical(String id,String text){Command.Kind k=Command.parse(text).kind;return id.equals(k.name())&&Arrays.asList(Command.Kind.BATTERY,Command.Kind.TORCH_ON,Command.Kind.TORCH_OFF,Command.Kind.VOLUME_UP,Command.Kind.VOLUME_DOWN,Command.Kind.MUTE,Command.Kind.UNMUTE,Command.Kind.SETTINGS,Command.Kind.WIFI,Command.Kind.BLUETOOTH,Command.Kind.DISPLAY,Command.Kind.SOUND,Command.Kind.CAMERA,Command.Kind.CLOCK).contains(k);}
 static boolean prohibited(String s){s=Command.normalize(s);return s.isEmpty()||Conversation.unlock(s)||ScreenGate.sensitive(s)||s.matches(".*(?:قفل|باز کردن گوشی|گوشی را باز|گوشی رو باز|پرداخت|خرید|فروش|ارسال|پیامک|مخاطب|شماره تلفن|تماس|پاک کن|حذف|نصب|برنامه ها را ببند).*")||s.matches(".*(?:نکن|نزن|نفرست|نبند|نگیر|نرو|نخون|نخوان)(?: |$).*")||s.matches(".*(?:گوشی|دستگاه|موبایل)(?: را| رو)? (?:خاموش|ریست|راه اندازی مجدد).*");}
 static Set<String> domain(String s){
  s=Command.normalize(s);
  // Anchors disambiguate closely related intent families but never grant execution.
  if(s.matches(".*(?:شارژ|شارج|باتری|باطری).*")&&!s.matches(".*(?:سیم کارت|اعتبار|بسته اینترنت|شارژر|پاوربانک).*"))return Collections.singleton("BATTERY");
  if(s.matches(".*(?:فلش|چراغ قوه|چراغ گوشی|نور پشت).*"))return new HashSet<>(Arrays.asList("TORCH_ON","TORCH_OFF"));
  if(s.matches(".*(?:وای فای|وایفای|شبکه بی سیم).*"))return Collections.singleton("WIFI");
  if(s.contains("بلوتوث"))return Collections.singleton("BLUETOOTH");
  if(s.matches(".*(?:نمایشگر|صفحه نمایش|نور صفحه|روشنایی صفحه|تنظیم صفحه).*"))return Collections.singleton("DISPLAY");
  if(s.matches(".*(?:دوربین|عکاسی|عکس بگیر).*"))return Collections.singleton("CAMERA");
  if(s.matches(".*(?:ساعت|آلارم).*")&&!s.matches(".*(?:چند است|چنده|ساعت چند|زنگ بگذار|تنظیم زنگ).*"))return Collections.singleton("CLOCK");
  if(s.matches(".*(?:صدا|صوتی|ولوم|بلندتر|آروم تر|ساکت|بی صدا).*"))return new HashSet<>(Arrays.asList("VOLUME_UP","VOLUME_DOWN","MUTE","UNMUTE","SOUND"));
  if(s.matches(".*(?:تنظیمات|ستینگ).*"))return Collections.singleton("SETTINGS");
  return Collections.emptySet();
 }
 static String direct(String raw,List<Candidate> options){
  // The only semantic command eligible for immediate speech execution is a
  // read-only battery query with explicit query words, not a guessed action.
  String s=Command.normalize(raw);if(prohibited(s)||options==null||options.size()!=1)return null;
  Candidate c=options.get(0);
  if(!c.id.equals("BATTERY")||c.score<.55||!domain(s).equals(Collections.singleton("BATTERY")))return null;
  if(!s.matches(".*(?:چقدر|چند|درصد|میزان|بگو|بخون|بخوان|چنده).*")||s.matches(".*(?:بخر|بخرم|شارژ کن|شارژش کن|سیم کارت|اعتبار|بسته).*"))return null;
  return c.canonical;
 }
 static List<Candidate> rank(String raw,float[] vector,List<Prototype> bank){
  if(prohibited(raw)||vector==null||vector.length!=384||bank==null)return Collections.emptyList();
  double norm=0;for(float f:vector){if(!Float.isFinite(f))return Collections.emptyList();norm+=f*f;}if(norm<.9||norm>1.1)return Collections.emptyList();
  Set<String> domain=domain(raw);Map<String,Candidate> scores=new HashMap<>();
  for(Prototype p:bank){double v=0;for(int i=0;i<384;i++)v+=vector[i]*p.vector[i];if(!domain.isEmpty()&&!domain.contains(p.id))continue;Candidate c=scores.get(p.id);if(c==null||v>c.score)scores.put(p.id,new Candidate(p.id,p.canonical,v));}
  List<Candidate> out=new ArrayList<>(scores.values());out.sort((a,b)->Double.compare(b.score,a.score));
  // No domain, no speculative action for ambient speech. Domain matches may be low-similarity
  // due to transcription errors, so the user may pick explicitly among suggestions.
  if(domain.isEmpty())return Collections.emptyList();ArrayList<Candidate> result=new ArrayList<>();
  for(Candidate c:out){if(result.size()>=3)break;if(c.score>=.23||domain.size()==1)result.add(c);}
  return result;
 }
}
