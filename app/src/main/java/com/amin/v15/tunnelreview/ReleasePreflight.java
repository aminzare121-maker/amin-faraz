package com.amin.v15.tunnelreview;

import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import android.speech.SpeechRecognizer;
import java.io.File;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import org.json.JSONObject;

/** Runs only locally authorized non-sensitive preflight probes. No external actions. */
final class ReleasePreflight {
 static final List<String> PROBES=List.of("repair","files","bridge","privacy","speech","tariff","identity");
 static String identity(Context c)throws Exception {
  var id=UpdateIdentity.installed(c);
  return id.pkg()+"|"+id.version()+"|"+id.signer()+"|"+UpdateIdentity.sha(new File(c.getApplicationInfo().sourceDir));
 }
 static String run(Context c,BooleanSupplier permit,Consumer<String> progress)throws Exception{
  if(!permit.getAsBoolean())throw new InterruptedException();
  String build=identity(c);
  if(!permit.getAsBoolean())throw new InterruptedException();
  var graph=new GoalGraph(PROBES.stream().map(x->new GoalGraph.Node(x,Set.of())).collect(java.util.stream.Collectors.toList()));
  JSONObject rows=new JSONObject();
  List<GoalGraph.Receipt> receipts=graph.run(Set.of(),permit,id->probe(c,id,permit),r->{
   if(!permit.getAsBoolean())return;
   try{rows.put(r.id(),new JSONObject().put("state",r.state().name()).put("detail",r.detail()));}catch(Exception e){throw new IllegalStateException(e);}
   progress.accept(r.id()+" | "+r.state());
  });
  if(!permit.getAsBoolean())throw new InterruptedException();
  if(receipts.size()!=PROBES.size()||rows.length()!=PROBES.size()||!new HashSet<>(receipts.stream().map(GoalGraph.Receipt::id).collect(java.util.stream.Collectors.toList())).equals(new HashSet<>(PROBES)))throw new IllegalStateException("incomplete preflight receipts");
  // Save exact build identity; this never marks any end-to-end criterion complete.
  JSONObject out=new JSONObject().put("build",build).put("observed",System.currentTimeMillis()).put("probes",rows);
  String text=out.toString();
  if(!permit.getAsBoolean())throw new InterruptedException();
  if(!c.getSharedPreferences("jarvis_release_preflight",Context.MODE_PRIVATE).edit().putString("last",text).commit())throw new IllegalStateException("preflight receipt");
  return text;
 }
 static String previous(Context c)throws Exception{
  String raw=c.getSharedPreferences("jarvis_release_preflight",Context.MODE_PRIVATE).getString("last","");
  if(raw.isEmpty())return "";
  return identity(c).equals(new JSONObject(raw).optString("build"))?raw:"";
 }
 private static String probe(Context c,String id,BooleanSupplier permit)throws Exception{
  if(!permit.getAsBoolean())throw new InterruptedException();
  return switch(id){
   case "repair" -> {
    String suite="{\"cases\":[{\"args\":[2,3],\"expected\":5}]}";
    var before=GoalJsTestClient.run(c,"function solve(a,b){return 0;}",suite,permit);
    if("retry".equals(before.state()))throw new GoalGraph.Retryable("isolated worker temporarily unavailable");
    if(!"failed".equals(before.state()))throw new IllegalStateException("negative control");
    var after=GoalJsTestClient.run(c,"function solve(a,b){return a+b;}",suite,permit);
    if("retry".equals(after.state()))throw new GoalGraph.Retryable("isolated worker temporarily unavailable");
    if(!after.verified())throw new IllegalStateException("repair fixture");
    yield "آزمون واقعی JS جداگانه: شکست نسخه فرضی و موفقیت نسخه اصلاحی با همان آزمون؛ نه اصلاح زنده ChatGPT.";
   }
   case "files" -> {
    Path dir=Files.createTempDirectory(c.getCacheDir().toPath(),"release-probe-");
    try{
     var spec=GoalProject.parse(UUID.randomUUID().toString(),"=== fixture.txt ===\njarvis local fixture");
     var rows=GoalProject.run(dir.resolve("project"),spec,permit,r->{});
     if(!GoalProject.complete(spec,rows))throw new IllegalStateException("file verification");
     String pin=GoalRevisionArchive.save(dir.resolve("archive"),spec);
     if(!GoalRevisionArchive.read(dir.resolve("archive"),spec.id(),pin).equals(spec))throw new IllegalStateException("archive verification");
     yield "فایل آزمایشی خصوصی، هش، آرشیو و بازخوانی تأیید شدند؛ نه ساخت APK.";
    }finally{try(var files=Files.walk(dir)){for(Path p:files.sorted(Comparator.reverseOrder()).collect(java.util.stream.Collectors.toList()))Files.deleteIfExists(p);}}
   }
   case "bridge" -> {
    if(!TunnelService.hasLocalPeer())throw new IllegalStateException("local peer not bound");
    yield "همتای پل محلی اکنون متصل گزارش شده؛ پاسخ واقعی ChatGPT هنوز آزمون نشده.";
   }
   case "privacy" -> {
    var pm=c.getPackageManager();
    var svc=pm.getServiceInfo(new ComponentName(c,GoalJsTestService.class),0);
    if(svc.exported||(svc.flags&android.content.pm.ServiceInfo.FLAG_ISOLATED_PROCESS)==0)throw new SecurityException("isolation declaration");
    yield "سرویس آزمون غیرعمومی و جداگانه است؛ این بررسی همه مسیرهای بانک و داده را اثبات نمی‌کند.";
   }
   case "speech" -> {
    if(Build.VERSION.SDK_INT<31||!SpeechRecognizer.isOnDeviceRecognitionAvailable(c))throw new IllegalStateException("offline recognition unavailable");
    yield "موتور تشخیص محلی موجود است؛ بدون روشن کردن میکروفون؛ فارسی و مکالمه واقعی هنوز آزمون نشده.";
   }
   case "tariff" -> {
    var rate=MerchantRules.observed("100000.01","99000",1000000L);
    if(rate.amount()!=400001L||rate.projectAmount(1)!=500001L||MerchantRules.projectUsd(2)!=10)throw new IllegalStateException("tariff");
    yield "تعرفه ۴ دلار ماهانه و ۵ دلار روزانه با نرخ فرضی کنترل شد؛ پرداخت واقعی نیست.";
   }
   case "identity" -> {
    var actual=UpdateIdentity.installed(c);
    var archive=UpdateIdentity.archive(c,new File(c.getApplicationInfo().sourceDir));
    if(!actual.equals(archive)||!actual.signer().matches("[0-9a-f]{64}"))throw new SecurityException("APK identity");
    yield "نام بسته، شماره نسخه و امضای APK نصب‌شده تطبیق دارند؛ کلید تجاری و ارتقا هنوز آزمون نشده.";
   }
   default -> throw new IllegalArgumentException("probe");
  };
 }
 static String render(String raw)throws Exception{
  JSONObject rows=raw.isEmpty()?new JSONObject():new JSONObject(raw).getJSONObject("probes");
  StringBuilder text=new StringBuilder("۱۲ معیار پذیرش نهایی — هیچ آزمون جزئی به معنای تکمیل نهایی نیست.\n");
  for(var item:ReleaseCompletionPlan.ITEMS){
   var receipt=rows.optJSONObject(item.probe());
   text.append('\n').append(item.id()).append(". ").append(item.title()).append('\n');
   if(receipt!=null)text.append("پیش‌آزمون محلی: ").append(receipt.optString("state")).append(" | ").append(receipt.optString("detail")).append('\n');
   else text.append("پیش‌آزمون محلی ثبت نشده یا قابل اجرا نیست.\n");
   text.append("باقی‌مانده: ").append(item.remaining()).append('\n');
  }
  return text.toString();
 }
}
