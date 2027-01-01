package com.amin.voiceassistant.owner;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.hardware.camera2.*;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.telephony.*;
import android.widget.Toast;
import java.util.*;

final class DeviceExecutor {
 private final Context ctx;private final SmsGate sms=new SmsGate();
 DeviceExecutor(Context c){ctx=c;}
 void clear(){sms.clear();AminVoiceInteraction.cancel();NotificationManager m=ctx.getSystemService(NotificationManager.class);if(m!=null){m.cancel(304);m.cancel(305);m.cancel(306);}}
 private boolean valid(){return VoiceCommandService.running&&VoiceCommandService.owner(ctx);}
 private boolean has(String p){return ctx.checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED;}
 private void report(String result,boolean privateData){if(!valid())return;
  if(!privateData)Toast.makeText(ctx,result,Toast.LENGTH_SHORT).show();
  NotificationManager n=ctx.getSystemService(NotificationManager.class);n.notify(privateData?305:304,new Notification.Builder(ctx,VoiceCommandService.RESULTS).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("نتیجه دستیار امین").setContentText(result).setStyle(new Notification.BigTextStyle().bigText(result)).setVisibility(Notification.VISIBILITY_SECRET).setAutoCancel(true).setTimeoutAfter(60000).build());}
 void dispatch(String raw,ScreenControlService.Ticket target){if(!valid())return;Command c=Command.parse(raw);if(c.kind!=Command.Kind.SMS_APPROVE)sms.clear();
  if(ScreenGate.screenCommand(c.kind)){if(c.kind==Command.Kind.SCREEN_MIC){VoiceCommandService.handoff=true;if(!ScreenControlService.queueLive(target,c))report("کنترل میکروفون یکتا و مجاز نیست؛ عملی انجام نشد.",false);else Toast.makeText(ctx,"شنیدن دستیار برای واگذاری میکروفون متوقف می‌شود.",Toast.LENGTH_LONG).show();return;}if(!ScreenControlService.queueLive(target,c))report(ScreenControlService.lastStatus()+"؛ هیچ عملی انجام نشد.",false);return;}
  List<Command> plan=RoutinePlan.parse(raw);if(!plan.isEmpty()){routine(plan);return;}
  try{switch(c.kind){
   case BATTERY:case TORCH_ON:case TORCH_OFF:case VOLUME_UP:case VOLUME_DOWN:case MUTE:case UNMUTE:report(local(c).text,false);break;
   case CONTACT:report(contact(c.value),true);break;
   case SHARED_REPOSITORY:Intent folder=SharedRepository.intent(ctx);if(folder==null){report("مخزن مشترک مالک هنوز تنظیم نشده است.",false);break;}open(folder,"مخزن مشترک دستیار");break;
   case SETTINGS:open(new Intent(Settings.ACTION_SETTINGS),"تنظیمات");break;
   case WIFI:open(new Intent(Settings.ACTION_WIFI_SETTINGS),"وای فای");break;
   case BLUETOOTH:open(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS),"بلوتوث");break;
   case DISPLAY:open(new Intent(Settings.ACTION_DISPLAY_SETTINGS),"تنظیمات نمایشگر");break;
   case SOUND:open(new Intent(Settings.ACTION_SOUND_SETTINGS),"تنظیمات صدا");break;
   case CAMERA:open(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),"دوربین");break;
   case CLOCK:open(new Intent(AlarmClock.ACTION_SHOW_ALARMS),"ساعت");break;
   case OPEN_APP:launchAllowed(c.value);break;
   case SEARCH:open(new Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY,c.value),"جستجو");break;
   case MAP:open(new Intent(Intent.ACTION_VIEW,Uri.parse("geo:0,0?q="+Uri.encode(c.value))),"نقشه");break;
   case TIMER:open(new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH,c.number).putExtra(AlarmClock.EXTRA_SKIP_UI,false),"تنظیم تایمر");break;
   case ALARM:open(new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR,c.number/60).putExtra(AlarmClock.EXTRA_MINUTES,c.number%60).putExtra(AlarmClock.EXTRA_SKIP_UI,false),"تنظیم زنگ");break;
   case DIAL:open(new Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",c.value,null)),"شماره‌گیر؛ تماس آغاز نشده");break;
   case SMS:open(new Intent(Intent.ACTION_SENDTO,Uri.fromParts("smsto",c.value,null)).putExtra("sms_body",c.extra),"پیش‌نویس پیامک؛ ارسال نشده");break;
   case SMS_DIRECT:stage(c);break;
   case SMS_APPROVE:send();break;
   case SMS_CANCEL:sms.clear();ctx.getSystemService(NotificationManager.class).cancel(306);report("ارسال لغو شد.",false);break;
   case HELP:report("عادی بگو: شارژ گوشیم چقدره؟ یا تلگرام رو باز کن؛ راهنما داخل اپ است.",false);break;
   default:report("فرمان خارج از محدوده یا ناشناخته؛ اجرا نشد.",false);
  }}catch(RuntimeException e){report("فرمان از طرف سیستم تأیید نشد؛ تکرار خودکار ندارد.",false);}
 }
 private void open(Intent i,String label){if(!valid())return;i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
  if(MainActivity.visible){try{ctx.startActivity(i);report(label+"؛ درخواست به اندروید تحویل شد.",false);}catch(ActivityNotFoundException|SecurityException e){report("برنامه یا اجازه مناسب موجود نیست.",false);}return;}
  if(AminVoiceInteraction.launch(ctx,i)){report("درخواست باز کردن اپ به دستیار رسمی اندروید ارسال شد؛ باز شدن هنوز باید تأیید شود.",false);return;}
  // No background activity launch bypass: owner can open official intent through system notification.
  PendingIntent pi=PendingIntent.getActivity(ctx,0,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_ONE_SHOT|PendingIntent.FLAG_UPDATE_CURRENT);
  ctx.getSystemService(NotificationManager.class).notify(306,new Notification.Builder(ctx,VoiceCommandService.RESULTS).setSmallIcon(android.R.drawable.ic_menu_view).setContentTitle(label).setContentText("برای باز کردن در پس‌زمینه از اعلان رسمی اندروید استفاده کن.").setContentIntent(pi).setAutoCancel(true).setTimeoutAfter(30000).setVisibility(Notification.VISIBILITY_SECRET).build());}
 private void launchAllowed(String name){Set<String> allowed=new HashSet<>(ctx.getSharedPreferences("MainActivity",0).getStringSet("allowed_app_packages",Collections.emptySet()));List<ResolveInfo> matches=new ArrayList<>();PackageManager pm=ctx.getPackageManager();Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
  for(ResolveInfo r:pm.queryIntentActivities(i,0)){if(r.activityInfo==null||!allowed.contains(r.activityInfo.packageName))continue;String label=Command.normalize(r.loadLabel(pm).toString());if(AppNames.matches(label,r.activityInfo.packageName,name))matches.add(r);}
  if(matches.size()!=1){report("برنامه مجاز و یکتایی با این نام یافت نشد.",false);VoiceCommandService.clarify(name+" را باز کن");return;}ResolveInfo r=matches.get(0);open(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(r.activityInfo.packageName,r.activityInfo.name),r.loadLabel(pm).toString());}
 private static final class Result{final boolean ok;final String text;Result(boolean b,String t){ok=b;text=t;}}
 private Result local(Command c){if(!valid())return new Result(false,"دستیار خاموش یا قفل است.");
  try{switch(c.kind){case BATTERY:BatteryManager b=ctx.getSystemService(BatteryManager.class);int p=b==null?-1:b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);return new Result(p>=0&&p<=100,p>=0&&p<=100?"شارژ واقعی: "+p+"٪":"باتری در دسترس نیست.");
   case TORCH_ON:case TORCH_OFF:if(!has(Manifest.permission.CAMERA))return new Result(false,"مجوز چراغ‌قوه صادر نشده.");CameraManager m=ctx.getSystemService(CameraManager.class);if(m==null)return new Result(false,"چراغ‌قوه در دسترس نیست.");for(String id:m.getCameraIdList()){if(Boolean.TRUE.equals(m.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))){m.setTorchMode(id,c.kind==Command.Kind.TORCH_ON);return new Result(true,"درخواست چراغ‌قوه پذیرفته شد.");}}return new Result(false,"چراغ‌قوه موجود نیست.");
   case VOLUME_UP:case VOLUME_DOWN:case MUTE:case UNMUTE:AudioManager a=ctx.getSystemService(AudioManager.class);if(a==null)return new Result(false,"صدا در دسترس نیست.");int d=c.kind==Command.Kind.VOLUME_UP?AudioManager.ADJUST_RAISE:c.kind==Command.Kind.VOLUME_DOWN?AudioManager.ADJUST_LOWER:c.kind==Command.Kind.MUTE?AudioManager.ADJUST_MUTE:AudioManager.ADJUST_UNMUTE;a.adjustStreamVolume(AudioManager.STREAM_MUSIC,d,AudioManager.FLAG_SHOW_UI);return new Result(true,"صدای رسانه: "+a.getStreamVolume(AudioManager.STREAM_MUSIC)+" / "+a.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
   default:return new Result(false,"عمل نامعتبر");}}catch(Exception e){return new Result(false,"خطای اجرای فرمان؛ تکرار نمی‌شود.");}}
 private void routine(List<Command> plan){for(Command c:plan)if((c.kind==Command.Kind.TORCH_ON||c.kind==Command.Kind.TORCH_OFF)&&!has(Manifest.permission.CAMERA)){report("مجوز لازم صادر نشده؛ هیچ مرحله شروع نشد.",false);return;}List<String> results=new ArrayList<>();for(Command c:plan){Result r=local(c);results.add(r.text);if(!r.ok){results.add("در خطا متوقف شد.");break;}}report(String.join("\n",results),false);}
 private String contact(String name){if(!has(Manifest.permission.READ_CONTACTS))return "مجوز مخاطبان صادر نشده.";String[] cols={ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,ContactsContract.CommonDataKinds.Phone.NUMBER};Set<String> nums=new LinkedHashSet<>();try(Cursor c=ctx.getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,cols,ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME+" = ? COLLATE NOCASE",new String[]{name},null)){
  if(c==null)return "مخاطبان در دسترس نیستند.";while(c.moveToNext()){String n=c.getString(0),v=c.getString(1);if(!Command.normalize(n).equals(name)||v==null)continue;String p=PhoneNumberUtils.normalizeNumber(v);if(p.matches("[+]?[0-9]{7,15}"))nums.add(p);if(nums.size()>8)return "چند مخاطب مبهم؛ نام دقیق را بگو.";}}
  return nums.isEmpty()?"شماره مخاطب پیدا نشد.":(nums.size()==1?"شماره مخاطب:\n":"چند شماره، بدون تماس یا ارسال:\n")+String.join("\n",nums);}
 private void stage(Command c){NotificationManager nm=ctx.getSystemService(NotificationManager.class);NotificationChannel channel=nm.getNotificationChannel(VoiceCommandService.RESULTS);if(channel==null||channel.getImportance()==NotificationManager.IMPORTANCE_NONE||!nm.areNotificationsEnabled()||!has(Manifest.permission.SEND_SMS)||!sms.stage(c,SystemClock.elapsedRealtime())){report("مجوز یا شرایط پیامک معتبر نیست.",false);return;}
  NotificationManager n=ctx.getSystemService(NotificationManager.class);n.notify(306,new Notification.Builder(ctx,VoiceCommandService.RESULTS).setSmallIcon(android.R.drawable.ic_dialog_email).setContentTitle("پیامک آماده است؛ هنوز ارسال نشده").setContentText("شماره: "+c.value).setStyle(new Notification.BigTextStyle().bigText("شماره: "+c.value+"\nمتن: "+c.extra+"\nبگو: ارسال را تایید کن")).setVisibility(Notification.VISIBILITY_SECRET).setTimeoutAfter(SmsGate.TTL).build());}
 private void send(){ctx.getSystemService(NotificationManager.class).cancel(306);if(!has(Manifest.permission.SEND_SMS)){sms.clear();report("مجوز ارسال وجود ندارد.",false);return;}SmsGate.Request p=sms.take(SystemClock.elapsedRealtime(),true,valid());if(p==null){report("پیام تأییدشده و تازه وجود ندارد؛ ارسال نشد.",false);return;}
  int sub=SubscriptionManager.getDefaultSmsSubscriptionId();if(!SubscriptionManager.isValidSubscriptionId(sub)){report("سیم کارت پیش‌فرض پیامک مشخص نیست.",false);return;}try{SmsManager sm=Build.VERSION.SDK_INT>=31?ctx.getSystemService(SmsManager.class).createForSubscriptionId(sub):SmsManager.getSmsManagerForSubscriptionId(sub);if(sm==null||sm.divideMessage(p.body).size()!=1){report("پیام بیش از یک بخش است یا سرویس موجود نیست؛ ارسال نشد.",false);return;}
  Intent i=new Intent(ctx,SmsReceiptReceiver.class).setAction("com.amin.voiceassistant.owner.SMS_SENT").setData(Uri.parse("aminvoice://receipt/"+UUID.randomUUID()));PendingIntent sent=PendingIntent.getBroadcast(ctx,0,i,PendingIntent.FLAG_ONE_SHOT|PendingIntent.FLAG_IMMUTABLE);sm.sendTextMessage(p.number,null,p.body,sent,null);report("پیامک تحویل سرویس اپراتور؛ در انتظار رسید ارسال.",false);}catch(RuntimeException e){report("ارسال پیام تأیید نشد؛ تکرار خودکار ندارد.",false);}}
}

