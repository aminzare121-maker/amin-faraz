package com.amin.jarvis.browserreview;

import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.PowerManager;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import org.json.JSONObject;
import org.mozilla.geckoview.*;

public final class BrowserActivity extends Activity {
 private static GeckoRuntime runtime;
 private GeckoSession session;
 private long viewGeneration;
 private AlertDialog viewImageDialog;
 private android.graphics.Bitmap viewImage;
 private byte[] viewImageBytes;
 private final Runnable expireViewImage=this::cancelViewImage;
 private WebExtension.Port port;
 private TextView status;
 private EditText pairing;
 private boolean active;
 private LinearLayout controls;
 private ScrollView controlsScroll;
 private GeckoView browserView;
 private LinearLayout shellToolbar;
 private TextView shellOrigin,shellBrand,extensionReceipt;
 private Button shellMenu,shellTools;
 private boolean pageUiReady=false;
 private boolean initialPageLoaded=false;
 private void openInitialPage(GeckoView view){if(initialPageLoaded||isDestroyed()||session==null)return;initialPageLoaded=true;session.open(runtime);view.setSession(session);session.loadUri(getPackageName().endsWith(".emulatortest")?"about:blank":"https://chatgpt.com/");}
 private static final String EXT_VERSION="0.1.22";
 private boolean captureSafePage;
 private String pageUrl="";
 private String controlsRequest="",selfTestId="";
 private String pendingPairAddress=null;
 private int pairAttempts=0;
 private boolean recoveryDisabled;
 private boolean localReady=false,offerConversation=false;
 private final Runnable pairRetry=()->tryInternalPairing();
 private Bundle currentInternalPairing(){
  if(!isUnified()||recoveryDisabled||!unlocked())return Bundle.EMPTY;
  try{
   Bundle result=getContentResolver().call(android.net.Uri.parse("content://"+getPackageName()+".localpairing"),"current",null,null);
   return result!=null?result:Bundle.EMPTY;
  }catch(IllegalArgumentException|SecurityException ignored){return Bundle.EMPTY;}
 }
 private void tryInternalPairing(){
  if(!active||!unlocked()||port==null||localReady)return;
  Bundle binding=currentInternalPairing();
  String current=binding.getString("address");
  long remaining=binding.getLong("remaining_ms");
  if(current==null||remaining<=0){pendingPairAddress=null;timer.removeCallbacks(pairRetry);return;}
  if(!current.equals(pendingPairAddress)){pendingPairAddress=current;pairAttempts=0;}
  timer.removeCallbacks(pairRetry);
  if(pairAttempts>=3){pendingPairAddress=null;status.setText("اتصال گوشی کامل نشد؛ از دستیار دوباره اتصال را بزنید.");Toast.makeText(this,"اتصال برقرار نشد؛ از دکمه برگشت گوشی، امکانات بیشتر را باز کنید.",Toast.LENGTH_LONG).show();return;}
  pairAttempts++;
  try{sendPair(pendingPairAddress,remaining);timer.postDelayed(pairRetry,12000L);}
  catch(Exception e){timer.postDelayed(pairRetry,1000L);}
 }
 private void sendPair(String address)throws Exception{
  sendPair(address,android.os.Build.VERSION.SDK_INT<35?86400000L:600000L);
 }
 private void sendPair(String address,long remaining)throws Exception{
  long duration=Math.min(remaining,android.os.Build.VERSION.SDK_INT<35?86400000L:600000L);
  if(duration<=0)throw new IllegalStateException("Pairing lease expired");
  pairedUntil=SystemClock.elapsedRealtime()+duration;timer.removeCallbacks(expirePair);timer.postDelayed(expirePair,duration);
  port.postMessage(new JSONObject().put("op","pair").put("address",address).put("duration_ms",duration));
 }
 // Explicit owner click starts existing native authorization, never grants it silently.
 private void connectFromToolbar(){
  if(!active||!unlocked()){Toast.makeText(this,"برای اتصال، گوشی باید باز و جارویس فعال باشد.",Toast.LENGTH_LONG).show();return;}
  if(!localReady||pairedUntil<=SystemClock.elapsedRealtime()){
   if(isUnified()){
    recoveryDisabled=false;
    if(currentInternalPairing().getString("address")!=null&&port!=null){
     tryInternalPairing();
     return;
    }
    status.setText("در حال باز کردن راه‌انداز اتصال گوشی؛ تأیید مالک لازم است.");
    try{startActivity(new Intent().setClassName(this,"com.amin.v15.tunnelreview.MainActivity").addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT).putExtra("jarvis.internal.connect_requested",true));}
    catch(android.content.ActivityNotFoundException e){status.setText("راه‌انداز اتصال در دسترس نیست.");Toast.makeText(this,"راه‌انداز اتصال در دسترس نیست.",Toast.LENGTH_LONG).show();}
   }else{setControlsVisible(true);status.setText("ابتدا نشانی خصوصی پل را وارد کنید.");Toast.makeText(this,"ابتدا نشانی خصوصی پل را وارد کنید.",Toast.LENGTH_LONG).show();}
   return;
  }
  if(conversationPath(pageUrl)==null){status.setText("پل گوشی آماده است؛ یک گفتگوی موجود را باز کنید یا گفتگو را شروع کنید.");Toast.makeText(this,"پل گوشی آماده است؛ ابتدا یک گفتگوی ChatGPT را باز کنید.",Toast.LENGTH_LONG).show();return;}
  confirmConversationConnection();
 }
 private String taskAuthorization="";
 private final Runnable taskAuthorizationTimeout=()->{if(!taskAuthorization.isEmpty()){taskAuthorization="";status.setText("صفحه گفتگو مجوز اتصال را دریافت نکرد؛ افزونه یا مسیر گفتگو پاسخ نداد.");Toast.makeText(this,"اتصال گفتگوی واقعی تأیید نشد؛ پل داخلی ممکن است سالم باشد.",Toast.LENGTH_LONG).show();}};
 private void confirmConversationConnection(){
  final String path=conversationPath(pageUrl);
  if(!active||!unlocked()||!localReady||port==null||path==null||pairedUntil<=SystemClock.elapsedRealtime())return;
  if(!taskAuthorization.isEmpty()){Toast.makeText(this,"در انتظار پاسخ همین درخواست اتصال.",Toast.LENGTH_SHORT).show();return;}
  new AlertDialog.Builder(this).setTitle("اتصال واقعی همین گفتگو")
   .setMessage("آزمون باتری و بازگشت شناسه تصادفی در همین گفتگو انجام شود؟ سپس فقط درخواست‌های ثبت‌شده جارویس و ابزارهای عادی مجاز تا پایان پل مالک در همین گفتگو مبادله می‌شوند. فایل، اطلاعات بانکی، میکروفون و تغییر تنظیمات بدون مجوز جداگانه مجاز نیستند.")
   .setNegativeButton("لغو",null).setPositiveButton("اتصال و آزمون",(dialog,which)->{
    if(!active||!unlocked()||!localReady||port==null||!path.equals(conversationPath(pageUrl))||pairedUntil<=SystemClock.elapsedRealtime())return;
    try{
     taskAuthorization=java.util.UUID.randomUUID().toString();
     setControlsVisible(false);
     status.setText("مجوز مالک ثبت شد؛ در انتظار دریافت آن توسط همین گفتگو…");
     timer.removeCallbacks(taskAuthorizationTimeout);timer.postDelayed(taskAuthorizationTimeout,22000L);
     port.postMessage(new JSONObject().put("op","authorize_task").put("path",path).put("request",taskAuthorization));
    }catch(Exception e){taskAuthorization="";timer.removeCallbacks(taskAuthorizationTimeout);status.setText("تحویل مجوز به افزونه ناموفق بود.");}
   }).show();
 }
 private void requestConversationControls(){
  if(!active||!unlocked()||port==null||!localReady)return;
  String path=conversationPath(pageUrl);if(path==null){status.setText("یک گفتگوی ChatGPT را باز کنید.");return;}
  if(!controlsRequest.isEmpty())return;
  try{controlsRequest=java.util.UUID.randomUUID().toString();status.setText("در حال آماده‌سازی اتصال همین گفتگو…");timer.removeCallbacks(controlsTimeout);timer.postDelayed(controlsTimeout,10000L);port.postMessage(new JSONObject().put("op","show_controls").put("path",path).put("request",controlsRequest));}
  catch(Exception e){controlsRequest="";timer.removeCallbacks(controlsTimeout);status.setText("آماده‌سازی گفتگو ناموفق بود.");}
 }
 private TextView selfTestStatus;
 private final Runnable controlsTimeout=()->{if(!controlsRequest.isEmpty()){controlsRequest="";status.setText("اتصال گفتگو تأیید نشد؛ دکمه اتصال همین گفتگو را بزنید.");}};
 private static String conversationPath(String url){try{java.net.URI u=new java.net.URI(url);String p=u.getRawPath();return "https".equalsIgnoreCase(u.getScheme())&&"chatgpt.com".equalsIgnoreCase(u.getHost())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&p.matches("/(?:g/[A-Za-z0-9_-]+/)?c/[A-Za-z0-9_-]+/?")?p:null;}catch(Exception e){return null;}}
 private static final int PICK_UPLOAD=73, MIC_PERMISSION=75;
 private boolean webMicGranted;
 private TextView micStatus;
 private Button micStop;
 private GeckoSession.PermissionDelegate.MediaCallback pendingMic;
 private AlertDialog micDialog;
 private GeckoSession.PromptDelegate.FilePrompt filePrompt;
 private GeckoResult<GeckoSession.PromptDelegate.PromptResponse> fileResult;
 private String filePage;
 private android.net.Uri[] pendingUpload;
 private AlertDialog uploadConsent;
 private static final int SAVE_DOWNLOAD=76;
 private WebResponse pendingDownload;
 private String downloadPage;
 private boolean downloadPickerOpen;
 private boolean savingDownload;
 private volatile long downloadGeneration;
 private TextView downloadStatus;
 private boolean pendingDownloadApk;
 private Button reviewDownloadedApk;
 private android.net.Uri verifiedDownloadUri;
 private String verifiedDownloadSha;
 private void clearVerifiedDownload(){
  verifiedDownloadUri=null;verifiedDownloadSha=null;
  if(reviewDownloadedApk!=null)reviewDownloadedApk.setVisibility(View.GONE);
 }
 private void openDownloadedUpdate(){
  if(!isUnified()||!active||!unlocked()||verifiedDownloadUri==null||verifiedDownloadSha==null)return;
  android.net.Uri exact=verifiedDownloadUri;String sha=verifiedDownloadSha;
  clearVerifiedDownload();
  try{
   startActivity(new Intent().setClassName(this,"com.amin.v15.tunnelreview.DownloadUpdateEntryActivity")
    .setData(exact).putExtra("download_sha256",sha).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
  }catch(RuntimeException e){downloadNote("مسیر بررسی همان APK باز نشد؛ فایل ذخیره شده است و بررسی دستی همچنان ممکن است.");}
 }
 private void downloadNote(String text){if(downloadStatus!=null)downloadStatus.setText(text);}
 public static String downloadPageScope(String url){
  try{java.net.URI u=new java.net.URI(url);String p=u.getRawPath();
   if(!"https".equalsIgnoreCase(u.getScheme())||!"chatgpt.com".equalsIgnoreCase(u.getHost())||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443)||p==null)return null;
   if(p.isEmpty()||"/".equals(p))return "/";
   return p.matches("/(?:g/[A-Za-z0-9_-]+/)?c/[A-Za-z0-9_-]+/?")?p.replaceFirst("/$",""):null;
  }catch(Exception e){return null;}
 }
 public static boolean downloadResponseAllowed(String uri,int code){
  try{
   java.net.URI u=new java.net.URI(uri);
   if("blob".equalsIgnoreCase(u.getScheme())){
    java.net.URI inner=new java.net.URI(u.getRawSchemeSpecificPart());
    return "https".equalsIgnoreCase(inner.getScheme())&&"chatgpt.com".equalsIgnoreCase(inner.getHost())&&inner.getUserInfo()==null&&(inner.getPort()==-1||inner.getPort()==443)&&inner.getRawQuery()==null&&inner.getRawFragment()==null&&inner.getRawPath()!=null&&inner.getRawPath().matches("/[a-fA-F0-9-]{36}")&&(code==0||code==200);
   }
   return "https".equalsIgnoreCase(u.getScheme())&&u.getHost()!=null&&u.getUserInfo()==null&&code>=200&&code<300&&code!=204&&code!=205&&code!=206;
  }catch(Exception e){return false;}
 }
 private boolean uploadPickerOpen;
 private long uploadGeneration;
 private final Runnable uploadExpiry=this::cancelUpload;
 static Intent uploadIntent(String[] mimeTypes,boolean multiple){
  Intent i=new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
  i.setType("*/*");
  if(mimeTypes!=null&&mimeTypes.length>0){
   java.util.ArrayList<String> types=new java.util.ArrayList<>();
   for(String m:mimeTypes)if(m!=null&&m.matches("[A-Za-z0-9!#^_.+-]+/[A-Za-z0-9!#^_.+*\\-]+"))types.add(m);
   if(types.size()==1)i.setType(types.get(0));
   else if(types.size()>1)i.putExtra(Intent.EXTRA_MIME_TYPES,types.toArray(new String[0]));
  }
  i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,multiple);
  return i;
 }
 private boolean hasMicrophonePermission(){return checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)==android.content.pm.PackageManager.PERMISSION_GRANTED;}
 private void rejectPendingMicrophone(){
  var request=pendingMic;pendingMic=null;
  var dialog=micDialog;micDialog=null;if(dialog!=null)dialog.dismiss();
  if(request!=null)request.reject();
 }
 private void stopWebMicrophone(){
  rejectPendingMicrophone();
  if(!webMicGranted)return;
  webMicGranted=false;
  if(micStop!=null)micStop.setVisibility(android.view.View.GONE);
  if(micStatus!=null)micStatus.setText("پایان دسترسی میکروفون این صفحه؛ گفتگوی صوتی دوباره باید با اجازه شما شروع شود.");
  if(session!=null&&!isDestroyed())session.loadUri(captureAllowedUrl(pageUrl)?pageUrl:"https://chatgpt.com/");
 }
 @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
  super.onRequestPermissionsResult(code,permissions,results);
  if(code==MIC_PERMISSION&&micStatus!=null)micStatus.setText(hasMicrophonePermission()?"مجوز اندروید آماده است؛ گزینه صوتی را در ChatGPT انتخاب کنید.":"مجوز میکروفون داده نشد.");
 }
 private void cancelViewImage(){
  viewGeneration++;timer.removeCallbacks(expireViewImage);
  AlertDialog d=viewImageDialog;viewImageDialog=null;if(d!=null)d.dismiss();
  if(viewImage!=null){viewImage.recycle();viewImage=null;}
  if(viewImageBytes!=null){java.util.Arrays.fill(viewImageBytes,(byte)0);viewImageBytes=null;}
 }
 private boolean viewImageAllowed(long generation,String page){
  return generation==viewGeneration&&active&&unlocked()&&!isFinishing()&&!isDestroyed()&&captureSafePage&&captureAllowedUrl(pageUrl)&&page.equals(pageUrl)&&conversationPath(page)!=null&&!webMicGranted&&filePrompt==null;
 }
 private void captureConversationView(GeckoView view){
  cancelViewImage();
  final long ticket=viewGeneration;final String page=pageUrl;
  if(!viewImageAllowed(ticket,page)){
   Toast.makeText(this,"فقط تصویر گفتگوی باز و مجاز؛ نه صفحه ورود، تنظیمات یا برنامه دیگر.",Toast.LENGTH_LONG).show();return;
  }
  timer.postDelayed(expireViewImage,60000L);
  try{view.capturePixels().accept(bitmap->{
   if(bitmap==null)return;
   if(!viewImageAllowed(ticket,page)||bitmap.getWidth()<1||bitmap.getHeight()<1||(long)bitmap.getWidth()*bitmap.getHeight()>6000000){bitmap.recycle();cancelViewImage();return;}
   try{
    java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
    if(!bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out)||out.size()>2000000){bitmap.recycle();cancelViewImage();return;}
    viewImage=bitmap;viewImageBytes=out.toByteArray();final byte[] exact=viewImageBytes;
    ImageView preview=new ImageView(this);preview.setAdjustViewBounds(true);preview.setImageBitmap(bitmap);
    ScrollView scroll=new ScrollView(this);scroll.addView(preview,new ScrollView.LayoutParams(-1,-2));
    viewImageDialog=new AlertDialog.Builder(this).setTitle("پیش‌نمایش واقعی گفتگوی جارویس")
     .setMessage("فقط تصویر همین سطح مرورگر؛ بدون ضبط نمایشگر. اگر تصویر دارای اطلاعات بانکی یا حساس است، آن را ارسال نکنید. مقصد در صورت تأیید: برنامه رسمی ChatGPT.")
     .setView(scroll).setNegativeButton("رد و حذف",(d,w)->cancelViewImage())
     .setPositiveButton("اجازه تحویل همین تصویر",(d,w)->{
      if(!viewImageAllowed(ticket,page)||viewImageBytes!=exact){cancelViewImage();return;}
      try{
       android.net.Uri uri=BrowserImageProvider.stage(this,exact);
       Intent share=new Intent(Intent.ACTION_SEND).setPackage("com.openai.chatgpt").setType("image/png").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
       share.setClipData(ClipData.newRawUri("Jarvis conversation preview",uri));
       startActivity(share);
       Toast.makeText(this,"تحویل درخواست شد؛ ارسال در گفتگو تأیید نشده.",Toast.LENGTH_LONG).show();
      }catch(RuntimeException e){BrowserImageProvider.revoke();Toast.makeText(this,"تحویل انجام نشد.",Toast.LENGTH_LONG).show();}
      finally{preview.setImageDrawable(null);cancelViewImage();}
     }).setOnCancelListener(d->{preview.setImageDrawable(null);cancelViewImage();}).create();
    viewImageDialog.setOnDismissListener(d->{preview.setImageDrawable(null);if(viewGeneration==ticket)cancelViewImage();});
    if(viewImageDialog.getWindow()!=null)viewImageDialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    viewImageDialog.show();
   }catch(RuntimeException e){if(viewImage!=bitmap)bitmap.recycle();cancelViewImage();}
  },error->{if(viewGeneration==ticket){cancelViewImage();Toast.makeText(this,"مرورگر تصویر قابل تأیید نداد.",Toast.LENGTH_LONG).show();}});}
  catch(RuntimeException e){cancelViewImage();}
 }
 private void cancelUpload(){
  uploadGeneration++;uploadPickerOpen=false;pendingUpload=null;timer.removeCallbacks(uploadExpiry);
  var dialog=uploadConsent;uploadConsent=null;if(dialog!=null)dialog.dismiss();
  var p=filePrompt;var r=fileResult;filePrompt=null;fileResult=null;filePage=null;
  if(p!=null&&r!=null&&!p.isComplete())r.complete(p.dismiss());
 }
 private boolean uploadAllowed(long generation){
  return generation==uploadGeneration&&active&&unlocked()&&!isFinishing()&&!isDestroyed()&&filePrompt!=null&&!filePrompt.isComplete()&&fileResult!=null&&pendingUpload!=null&&captureAllowedUrl(pageUrl)&&pageUrl.equals(filePage);
 }
 private String selectedName(android.net.Uri uri){
  try(android.database.Cursor row=getContentResolver().query(uri,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){
   if(row==null||!row.moveToFirst()||row.isNull(0))return null;
   String name=row.getString(0).replaceAll("[\\p{Cc}\\p{Cf}]"," ").trim();
   if(name.isEmpty()||name.length()>200)return null;
   return name;
  }catch(RuntimeException e){return null;}
 }
 private void showUploadConsent(){
  if(pendingUpload==null||uploadConsent!=null||uploadPickerOpen||!active)return;
  final long generation=uploadGeneration;
  if(!uploadAllowed(generation)){cancelUpload();return;}
  final android.net.Uri[] exact=pendingUpload.clone();
  StringBuilder names=new StringBuilder("فایل‌ها یا عکس‌های زیر ممکن است به محض تحویل به صفحه وب، از گوشی خارج شوند.\nمقصد صفحه: chatgpt.com\n\n");
  for(android.net.Uri uri:exact){
   if(checkUriPermission(uri,android.os.Process.myPid(),android.os.Process.myUid(),Intent.FLAG_GRANT_READ_URI_PERMISSION)!=android.content.pm.PackageManager.PERMISSION_GRANTED){cancelUpload();return;}
   String name=selectedName(uri);if(name==null){cancelUpload();return;}
   names.append("• ").append(name).append('\n');
  }
  names.append("\nفایل بانکی، رمز، کد تأیید یا اطلاعات حساس را تأیید نکنید. این مجوز فقط برای همین انتخاب و همین صفحه است؛ هیچ فایل دیگری مجاز نمی‌شود.");
  uploadConsent=new AlertDialog.Builder(this).setTitle("اجازه جداگانه خروج فایل از گوشی")
   .setMessage(names.toString()).setNegativeButton("رد و لغو",(d,w)->cancelUpload())
   .setPositiveButton("اجازه ارسال همین فایل‌ها",(d,w)->{
    if(!uploadAllowed(generation)||!java.util.Arrays.equals(exact,pendingUpload)){cancelUpload();return;}
    for(android.net.Uri uri:exact)if(checkUriPermission(uri,android.os.Process.myPid(),android.os.Process.myUid(),Intent.FLAG_GRANT_READ_URI_PERMISSION)!=android.content.pm.PackageManager.PERMISSION_GRANTED){cancelUpload();return;}
    var prompt=filePrompt;var result=fileResult;
    uploadGeneration++;pendingUpload=null;uploadConsent=null;filePrompt=null;fileResult=null;filePage=null;timer.removeCallbacks(uploadExpiry);
    try{result.complete(prompt.confirm(getApplicationContext(),exact));}
    catch(RuntimeException e){if(!prompt.isComplete())result.complete(prompt.dismiss());Toast.makeText(this,"تحویل فایل ناموفق بود؛ ارسال تأیید نشده.",Toast.LENGTH_LONG).show();}
   }).setOnCancelListener(d->cancelUpload()).create();
  if(uploadConsent.getWindow()!=null)uploadConsent.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  uploadConsent.show();
 }
 @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
  super.onActivityResult(requestCode,resultCode,data);
  if(requestCode==SAVE_DOWNLOAD){finishDownload(resultCode,data);return;}
  if(requestCode!=PICK_UPLOAD)return;
  if(!uploadPickerOpen)return;
  uploadPickerOpen=false;
  var p=filePrompt;
  if(p==null||fileResult==null||p.isComplete()||resultCode!=RESULT_OK||data==null||!unlocked()||!captureAllowedUrl(pageUrl)||!pageUrl.equals(filePage)){cancelUpload();return;}
  java.util.LinkedHashSet<android.net.Uri> selected=new java.util.LinkedHashSet<>();
  if(data.getClipData()!=null){
   if(data.getClipData().getItemCount()>20){cancelUpload();return;}
   for(int n=0;n<data.getClipData().getItemCount();n++){
    android.net.Uri u=data.getClipData().getItemAt(n).getUri();if(u==null){cancelUpload();return;}selected.add(u);
   }
  }
  if(data.getData()!=null)selected.add(data.getData());
  if(selected.isEmpty()||selected.size()>20||(p.type==GeckoSession.PromptDelegate.FilePrompt.Type.SINGLE&&selected.size()!=1)||selected.stream().anyMatch(u->!"content".equals(u.getScheme()))){cancelUpload();return;}
  pendingUpload=selected.toArray(new android.net.Uri[0]);
  showUploadConsent();
 }
 // The browser supplies the authenticated response stream. Never re-fetch a signed URL,
 // export cookies, or automatically install an executable. The owner selects the destination.
 private static void closeDownload(WebResponse r){
  if(r!=null&&r.body!=null)try{r.body.close();}catch(java.io.IOException ignored){}
 }
 private void cancelDownload(){
  downloadGeneration++;pendingDownloadApk=false;clearVerifiedDownload();
  WebResponse r=pendingDownload;pendingDownload=null;downloadPage=null;downloadPickerOpen=false;closeDownload(r);
 }
 public static String safeDownloadName(String suggested){
  String name=suggested==null?"download":suggested.replaceAll("[\\p{Cntrl}/\\\\:]","_").replaceAll("[\\u202A-\\u202E\\u2066-\\u2069]","");
  name=name.trim();
  if(name.isEmpty()||name.equals(".")||name.equals(".."))name="download";
  if(name.length()>180)name=name.substring(0,180);
  return name;
 }
 public static long copyDownload(java.io.InputStream in,java.io.OutputStream out,long max)throws java.io.IOException{
  return DownloadTransfer.copy(in,out,max,()->true);
 }
 private void offerDownload(GeckoSession source,WebResponse response){
  if(response==null)return;
  if(android.os.Looper.myLooper()!=android.os.Looper.getMainLooper()){runOnUiThread(()->offerDownload(source,response));return;}
  if(source!=session||!active||!unlocked()||downloadPageScope(pageUrl)==null){closeDownload(response);return;}
  if(pendingDownload!=null||savingDownload){closeDownload(response);downloadNote("یک دانلود دیگر در حال انجام است.");return;}
  if(response.body==null||!downloadResponseAllowed(response.uri,response.statusCode)){
   downloadNote("مرورگر پاسخ داد، اما جریان فایل معتبر نیست (کد "+response.statusCode+").");
   closeDownload(response);
   if(active&&source==session)Toast.makeText(this,"دریافت فایل از مرورگر کامل نشد.",Toast.LENGTH_LONG).show();
   return;
  }
  response.setReadTimeoutMillis(120000L);
  downloadNote("جریان فایل دریافت شد؛ انتخاب محل ذخیره لازم است.");
  String type=response.headers.get("content-type");
  if(type==null)type="application/octet-stream";
  type=type.split(";",2)[0].trim();
  if(!type.matches("[A-Za-z0-9!#$&^_.+-]+/[A-Za-z0-9!#$&^_.+-]+"))type="application/octet-stream";
  String name=safeDownloadName(android.webkit.URLUtil.guessFileName(response.uri,response.headers.get("content-disposition"),type));
  clearVerifiedDownload();
  pendingDownloadApk="application/vnd.android.package-archive".equalsIgnoreCase(type)||name.toLowerCase(java.util.Locale.ROOT).endsWith(".apk");
  pendingDownload=response;downloadPage=downloadPageScope(pageUrl);downloadPickerOpen=true;
  // ACTION_CREATE_DOCUMENT is the user's explicit save confirmation; no storage permission or auto-install.
  Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type).putExtra(Intent.EXTRA_TITLE,name).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
  try{startActivityForResult(save,SAVE_DOWNLOAD);}catch(RuntimeException e){cancelDownload();Toast.makeText(this,"انتخاب محل ذخیره در دسترس نیست.",Toast.LENGTH_LONG).show();}
 }
 private void finishDownload(int resultCode,Intent data){
  WebResponse response=pendingDownload;String page=downloadPage;
  final boolean apk=pendingDownloadApk;pendingDownloadApk=false;
  boolean authorized=downloadPickerOpen&&resultCode==RESULT_OK&&data!=null&&data.getData()!=null&&"content".equals(data.getData().getScheme())&&unlocked()&&page!=null&&page.equals(downloadPageScope(pageUrl));
  pendingDownload=null;downloadPage=null;downloadPickerOpen=false;
  if(!authorized||response==null){closeDownload(response);downloadNote("ذخیره لغو شد یا مجوز قبلی معتبر نیست.");return;}
  android.net.Uri target=data.getData();final long ticket=++downloadGeneration;savingDownload=true;downloadNote("در حال ذخیره؛ کامل بودن هنوز تأیید نشده است.");
  Toast.makeText(this,"در حال ذخیره فایل…",Toast.LENGTH_SHORT).show();
  new Thread(()->{
   boolean complete=false,removed=false,readback=false,mismatch=false;
   DownloadTransfer.Receipt receipt=null;
   try{
    String len=response.headers.get("content-length"),enc=response.headers.get("content-encoding");
    long expected=-1;
    if(len!=null&&(enc==null||"identity".equalsIgnoreCase(enc))){
     expected=Long.parseLong(len);if(expected<0)throw new java.io.IOException("invalid declared length");
    }
    receipt=DownloadTransfer.saveReceipt(response.body,()->getContentResolver().openOutputStream(target,"w"),512L*1024L*1024L,expected,()->ticket==downloadGeneration&&unlocked());
    complete=true;
    // Read the same owner-selected destination, never another file or grant.
    // A provider that denies readback does not establish a verified download.
    try{
     if(ticket==downloadGeneration&&unlocked()){
      readback=DownloadTransfer.verifySaved(()->getContentResolver().openInputStream(target),receipt,512L*1024L*1024L,()->ticket==downloadGeneration&&unlocked());
      mismatch=!readback;
     }
    }catch(Exception noReadback){readback=false;}
   }catch(Exception ignored){
    closeDownload(response);
    try{removed=android.provider.DocumentsContract.deleteDocument(getContentResolver(),target);}catch(Exception ignoredAgain){}
   }
   final boolean ok=complete,cleaned=removed,verified=readback,wrong=mismatch;final DownloadTransfer.Receipt exact=receipt;
   runOnUiThread(()->{
    savingDownload=false;
    if(isDestroyed()||ticket!=downloadGeneration||!unlocked())return;
    if(ok&&verified){
     downloadNote("ذخیره و بازخوانی فایل تأیید شد.\nحجم: "+exact.bytes()+" بایت\nSHA-256: "+exact.sha256()+"\nاین هش محلی است؛ اعتبار ناشر جداگانه بررسی می‌شود.");
     if(apk&&isUnified()&&android.provider.DocumentsContract.isDocumentUri(this,target)){
      verifiedDownloadUri=target;verifiedDownloadSha=exact.sha256();
      if(reviewDownloadedApk!=null)reviewDownloadedApk.setVisibility(View.VISIBLE);
      if(active)new AlertDialog.Builder(this).setTitle("بررسی APK دانلودشده؟")
       .setMessage("همین فایل برای بررسی نام بسته، امضای قبلی و افزایش نسخه باز می‌شود؛ هیچ نصب بی‌تأییدی انجام نمی‌شود.")
       .setNegativeButton("بعداً",null).setPositiveButton("بررسی همین APK",(d,w)->{if(target.equals(verifiedDownloadUri)&&exact.sha256().equals(verifiedDownloadSha))openDownloadedUpdate();}).show();
     }
    }
    else if(ok)downloadNote(wrong?"فایل ذخیره شد اما محتوا با جریان دریافتی تطبیق ندارد؛ برای نصب استفاده نکن.":"جریان ذخیره بسته شد؛ بازخوانی و سلامت فایل تأیید نشد.");
    else downloadNote(cleaned?"ذخیره ناموفق بود؛ خروجی ناقص حذف شد.":"ذخیره ناموفق بود؛ حذف خروجی ناقص تأیید نشد.");
    Toast.makeText(this,ok&&verified?"فایل ذخیره و بازخوانی شد؛ نصب جداگانه است.":"سلامت نهایی فایل تأیید نشد.",Toast.LENGTH_LONG).show();
   });
  },"jarvis-owner-download").start();
 }
 static boolean captureAllowedUrl(String url){
  try{
   java.net.URI u=new java.net.URI(url);
   String p=u.getRawPath();
   return "https".equalsIgnoreCase(u.getScheme())&&"chatgpt.com".equalsIgnoreCase(u.getHost())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&u.getRawQuery()==null&&u.getRawFragment()==null&&(p.equals("/")||p.isEmpty()||p.matches("/(?:g/[A-Za-z0-9_-]+/)?c/[A-Za-z0-9_-]+/?"));
  }catch(Exception e){return false;}
 }
 // In the unified app the original web viewport owns the entire ordinary conversation.
 // Native controls occupy space only while the owner explicitly opens the separate panel,
 // or on non-conversation pages where the verified origin must remain visible.
 private void refreshShellChrome(){
  if(!isUnified()||shellToolbar==null||controls==null)return;
  boolean expanded=controls.getVisibility()==android.view.View.VISIBLE;
  // No extra native strip on the ordinary conversation; Android Back remains a manual entry.
  boolean fallback=false;
  boolean show=expanded||!captureSafePage;
  int mode=show?android.view.View.VISIBLE:android.view.View.GONE;
  shellToolbar.setVisibility(mode);
  if(shellMenu!=null){
   shellMenu.setText(fallback?"افزونه جارویس":"☰");
   android.view.ViewGroup.LayoutParams lp=shellMenu.getLayoutParams();
   int width=fallback?android.view.ViewGroup.LayoutParams.WRAP_CONTENT:(int)(44*getResources().getDisplayMetrics().density);
   if(lp.width!=width){lp.width=width;shellMenu.setLayoutParams(lp);}
   int pad=fallback?(int)(12*getResources().getDisplayMetrics().density):0;
   shellMenu.setPadding(pad,0,pad,0);
  }
  if(shellBrand!=null)shellBrand.setVisibility(fallback?android.view.View.GONE:android.view.View.VISIBLE);
  if(shellTools!=null)shellTools.setVisibility(fallback?android.view.View.GONE:android.view.View.VISIBLE);
  if(status!=null)status.setVisibility(fallback?android.view.View.GONE:mode);
  if(shellOrigin!=null)shellOrigin.setVisibility(fallback?android.view.View.GONE:mode);
 }
 @Override public void onBackPressed(){
  if(isUnified()&&controls!=null&&captureSafePage&&unlocked()){
   setControlsVisible(controls.getVisibility()!=android.view.View.VISIBLE);
   return;
  }
  super.onBackPressed();
 }
 // Ordinary owner-visible tools may be captured. Private connection input,
 // non-conversation origins, locked/background windows and sensitive dialogs stay protected.
 public static boolean ordinaryCaptureAllowed(boolean foreground,boolean conversation,boolean unlocked,boolean sensitive){
  return foreground&&conversation&&unlocked&&!sensitive;
 }
 private void refreshCaptureProtection(){
  refreshShellChrome();
  boolean expanded=controls!=null&&controls.getVisibility()==android.view.View.VISIBLE;
  boolean secret=expanded&&(pairing==null||pairing.hasFocus()||pairing.length()>0);
  boolean sensitive=secret||pendingMic!=null||filePrompt!=null||viewImageDialog!=null||uploadConsent!=null;
  if(ordinaryCaptureAllowed(active,captureSafePage&&captureAllowedUrl(pageUrl)&&controls!=null,unlocked(),sensitive))getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
  else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
 }
 private void setControlsVisible(boolean show){
  if(show)getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  boolean wasVisible=controls.getVisibility()==android.view.View.VISIBLE;
  controls.setVisibility(show?android.view.View.VISIBLE:android.view.View.GONE);
  if(controlsScroll!=null)controlsScroll.setVisibility(show?android.view.View.VISIBLE:android.view.View.GONE);
  refreshCaptureProtection();
  // Return native keyboard focus to the web surface after dismissing tools.
  if(!show&&wasVisible&&browserView!=null&&active&&unlocked())browserView.requestFocus();
 }
 private long pairedUntil;
 private final Handler timer=new Handler(Looper.getMainLooper());
 private final Runnable expirePair=this::disconnect;
 private boolean lockRegistered;
 private final BroadcastReceiver locked=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){if(Intent.ACTION_SCREEN_OFF.equals(i.getAction())){cancelDownload();cancelViewImage();BrowserImageProvider.revoke();cancelUpload();stopWebMicrophone();disconnect();}}};
 private boolean unlocked(){KeyguardManager k=getSystemService(KeyguardManager.class);PowerManager p=getSystemService(PowerManager.class);return k!=null&&p!=null&&p.isInteractive()&&!k.isDeviceLocked()&&!k.isKeyguardLocked();}
 private static final String EXT_ID="jarvis-builtin-review@amin.local";
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  logBatteryTrace("android_logger_ready",java.util.UUID.randomUUID().toString());
  IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);
  if(android.os.Build.VERSION.SDK_INT>=33)registerReceiver(locked,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(locked,f);
  lockRegistered=true;
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setLayoutDirection(1);setContentView(root);
  // Brand the native shell, never disguise the service or its sign-in origin.
  LinearLayout toolbar=new LinearLayout(this);shellToolbar=toolbar;toolbar.setOrientation(0);toolbar.setGravity(android.view.Gravity.CENTER_VERTICAL);
  int dp=Math.max(1,(int)getResources().getDisplayMetrics().density);
  toolbar.setPadding(8*dp,2*dp,8*dp,2*dp);root.addView(toolbar,new LinearLayout.LayoutParams(-1,-2));
  Button menu=new Button(this);shellMenu=menu;menu.setText("☰");menu.setContentDescription("امکانات بیشتر JARVIS AMIN");menu.setMinHeight(0);menu.setMinimumHeight(0);menu.setMinWidth(0);menu.setMinimumWidth(0);menu.setPadding(0,0,0,0);
  toolbar.addView(menu,new LinearLayout.LayoutParams(44*dp,44*dp));
  TextView brand=new TextView(this);shellBrand=brand;brand.setTag("jarvis-brand");brand.setText("JARVIS AMIN");brand.setTextSize(20);brand.setTypeface(null,android.graphics.Typeface.BOLD);brand.setTextDirection(android.view.View.TEXT_DIRECTION_LTR);brand.setGravity(android.view.Gravity.CENTER);
  toolbar.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
  Button tools=new Button(this);shellTools=tools;tools.setText("اتصال");tools.setTag("jarvis-toolbar-connect");tools.setContentDescription("اتصال همین گفتگو");tools.setMinHeight(0);tools.setMinimumHeight(0);tools.setPadding(8*dp,0,8*dp,0);toolbar.addView(tools,new LinearLayout.LayoutParams(-2,44*dp));
  if(isUnified()){
   selfTestStatus=new TextView(this);selfTestStatus.setVisibility(android.view.View.GONE);root.addView(selfTestStatus);
  }
  controls=new LinearLayout(this);controls.setOrientation(1);
  // Keep the composer usable on short displays and during adjustResize.
  controlsScroll=new ScrollView(this){
   @Override protected void onMeasure(int widthSpec,int heightSpec){
    int cap=Math.max(1,getResources().getDisplayMetrics().heightPixels/3);
    int available=android.view.View.MeasureSpec.getMode(heightSpec)==android.view.View.MeasureSpec.UNSPECIFIED?cap:android.view.View.MeasureSpec.getSize(heightSpec);
    super.onMeasure(widthSpec,android.view.View.MeasureSpec.makeMeasureSpec(Math.min(cap,available),android.view.View.MeasureSpec.AT_MOST));
   }
  };
  controlsScroll.setTag("jarvis-tools-scroll");controlsScroll.setFillViewport(false);controlsScroll.addView(controls,new ScrollView.LayoutParams(-1,-2));root.addView(controlsScroll,new LinearLayout.LayoutParams(-1,-2));
  Button returnChat=new Button(this);returnChat.setTag("jarvis-return-chat");returnChat.setText("بازگشت به گفتگو و تایپ");controls.addView(returnChat);returnChat.setOnClickListener(v->setControlsVisible(false));
  TextView appVersion=new TextView(this);appVersion.setTag("jarvis-apk-version");try{appVersion.setText("نسخه برنامه: "+getPackageManager().getPackageInfo(getPackageName(),0).versionName);}catch(android.content.pm.PackageManager.NameNotFoundException e){appVersion.setText("نسخه برنامه: نامشخص");}controls.addView(appVersion);
  TextView extensionLabel=new TextView(this);extensionLabel.setText("نسخه افزونه داخلی:");controls.addView(extensionLabel);
  extensionReceipt=new TextView(this);extensionReceipt.setTag("jarvis-extension-version");extensionReceipt.setText("در انتظار بررسی نسخه افزونه");controls.addView(extensionReceipt);
  downloadStatus=new TextView(this);downloadStatus.setTag("jarvis-download-status");downloadStatus.setText("دانلود: هنوز جریان فایل از مرورگر دریافت نشده است.");controls.addView(downloadStatus);
  if(isUnified()){
   reviewDownloadedApk=new Button(this);reviewDownloadedApk.setText("بررسی و نصب همین APK دانلودشده");reviewDownloadedApk.setVisibility(View.GONE);controls.addView(reviewDownloadedApk);
   reviewDownloadedApk.setOnClickListener(v->openDownloadedUpdate());
   Button assistant=new Button(this);assistant.setText("دستیار و پروژه‌ها");assistant.setTag("jarvis-return-assistant");controls.addView(assistant);
   assistant.setOnClickListener(v->{if(active&&unlocked())startActivity(new Intent().setClassName(this,"com.amin.v15.tunnelreview.MainActivity").addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));});
  }
  menu.setTag("jarvis-settings-menu");
  menu.setOnClickListener(v->setControlsVisible(controls.getVisibility()!=android.view.View.VISIBLE));
  status=new TextView(this);status.setTag("jarvis-bridge-status");status.setText("در صورت نیاز، وارد حساب ChatGPT شوید.");status.setTextSize(12);status.setGravity(android.view.Gravity.CENTER);root.addView(status);
  pairing=new EditText(this);pairing.setTag("jarvis-pairing");pairing.setSingleLine(true);pairing.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);pairing.setHint("نشانی خصوصی پل از جارویس");pairing.setSaveEnabled(false);controls.addView(pairing);
  pairing.setOnFocusChangeListener((v,focused)->refreshCaptureProtection());
  pairing.addTextChangedListener(new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence s,int start,int count,int after){}
   public void onTextChanged(CharSequence s,int start,int before,int count){refreshCaptureProtection();}
   public void afterTextChanged(android.text.Editable s){}
  });
  Button pair=new Button(this);pair.setTag("jarvis-pair");pair.setText("اتصال محلی");controls.addView(pair);
  Button cut=new Button(this);cut.setTag("jarvis-disconnect");cut.setText("قطع اتصال جارویس");controls.addView(cut);
  Button home=new Button(this);home.setText("گفتگوی جدید");controls.addView(home);
  Button back=new Button(this);back.setText("صفحه قبل");back.setEnabled(false);controls.addView(back);
  TextView origin=new TextView(this);shellOrigin=origin;origin.setText("https://chatgpt.com");origin.setTextSize(10);origin.setGravity(android.view.Gravity.CENTER);origin.setTextDirection(android.view.View.TEXT_DIRECTION_LTR);root.addView(origin);
  Button mic=new Button(this);mic.setText("آماده‌سازی میکروفون برای Voice در ChatGPT");controls.addView(mic);
  micStatus=new TextView(this);micStatus.setText("گفتگوی صوتی فقط در صفحه رسمی و با اجازه شما؛ عملکرد واقعی Voice نیازمند آزمون حساب است.");controls.addView(micStatus);
  mic.setOnClickListener(v->{
   if(!active||!unlocked()||!captureAllowedUrl(pageUrl)){micStatus.setText("ابتدا صفحه رسمی گفتگو را باز کنید.");return;}
   if(hasMicrophonePermission())micStatus.setText("مجوز اندروید آماده است؛ گزینه صوتی ChatGPT را انتخاب کنید.");
   else requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},MIC_PERMISSION);
  });
  micStop=new Button(this);micStop.setText("پایان دسترسی میکروفون وب");micStop.setVisibility(android.view.View.GONE);root.addView(micStop);
  micStop.setOnClickListener(v->stopWebMicrophone());
  tools.setOnClickListener(v->connectFromToolbar());
  Button viewShot=new Button(this);viewShot.setText("تصویر همین گفتگو — با اجازه ارسال");controls.addView(viewShot);
  GeckoView view=new GeckoView(this);browserView=view;view.setTag("jarvis-web-input");view.setFocusable(true);view.setFocusableInTouchMode(true);root.addView(view,new LinearLayout.LayoutParams(-1,0,1));
  viewShot.setOnClickListener(v->{setControlsVisible(false);timer.postDelayed(()->captureConversationView(view),300L);});
  if(runtime==null)runtime=GeckoRuntime.create(getApplicationContext());
  session=new GeckoSession();
  session.setContentDelegate(new GeckoSession.ContentDelegate(){
   @Override public void onExternalResponse(GeckoSession source,WebResponse response){offerDownload(source,response);}
  });
  session.setPermissionDelegate(new GeckoSession.PermissionDelegate(){
   @Override public void onAndroidPermissionsRequest(GeckoSession source,String[] permissions,Callback callback){
    if(source!=session||!active||!unlocked()||!captureAllowedUrl(pageUrl)||permissions==null||permissions.length!=1||!android.Manifest.permission.RECORD_AUDIO.equals(permissions[0])||!hasMicrophonePermission()){callback.reject();return;}
    callback.grant();
   }
   @Override public void onMediaPermissionRequest(GeckoSession source,String uri,MediaSource[] video,MediaSource[] audio,MediaCallback callback){
    if(source!=session||!active||!unlocked()||!captureAllowedUrl(pageUrl)||!captureAllowedUrl(uri)||!hasMicrophonePermission()||(video!=null&&video.length>0)||audio==null||pendingMic!=null){callback.reject();return;}
    MediaSource chosen=null;
    for(MediaSource candidate:audio)if(candidate!=null&&candidate.source==MediaSource.SOURCE_MICROPHONE&&candidate.type==MediaSource.TYPE_AUDIO){chosen=candidate;break;}
    if(chosen==null){callback.reject();return;}
    final MediaSource exact=chosen;final String page=pageUrl;pendingMic=callback;
    micDialog=new AlertDialog.Builder(BrowserActivity.this).setTitle("اجازه میکروفون به ChatGPT؟")
     .setMessage("صدای میکروفون فقط به صفحه رسمی گفتگو داده می‌شود. هیچ دوربین یا صدای تماس سیم‌کارت در اختیار این صفحه قرار نمی‌گیرد. دکمه پایان دسترسی یا خروج از مرورگر ضبط این صفحه را متوقف می‌کند.")
     .setNegativeButton("رد",(d,w)->rejectPendingMicrophone())
     .setPositiveButton("اجازه همین گفتگو",(d,w)->{
      if(pendingMic!=callback)return;
      pendingMic=null;micDialog=null;
      if(!active||!unlocked()||!page.equals(pageUrl)||!hasMicrophonePermission()){callback.reject();return;}
      webMicGranted=true;micStop.setVisibility(android.view.View.VISIBLE);micStatus.setText("مجوز میکروفون به صفحه گفتگو داده شد؛ اتصال صوتی هنوز باید آزموده شود.");
      callback.grant((MediaSource)null,exact);
     }).setOnCancelListener(d->rejectPendingMicrophone()).create();
    micDialog.show();
   }
  });
  session.setNavigationDelegate(new GeckoSession.NavigationDelegate(){
   @Override public void onCanGoBack(GeckoSession source,boolean canGoBack){back.setEnabled(canGoBack);}
   @Override public void onLocationChange(GeckoSession source,String url,java.util.List<GeckoSession.PermissionDelegate.ContentPermission> perms,Boolean gesture){
    String previousConversation=conversationPath(pageUrl);
    String nextConversation=conversationPath(url==null?"":url);
    if(!java.util.Objects.equals(pageUrl,url)){pageUiReady=false;cancelViewImage();cancelUpload();rejectPendingMicrophone();}pageUrl=url==null?"":url;
    if(previousConversation!=null&&!previousConversation.equals(nextConversation)){
     controlsRequest="";timer.removeCallbacks(controlsTimeout);
     taskAuthorization="";timer.removeCallbacks(taskAuthorizationTimeout);
     // A location change inside the SPA need not produce a content pagehide event.
     // Revoke the prior exact conversation only, including while the Activity is paused.
     if(port!=null)try{port.postMessage(new JSONObject().put("op","conversation_navigated").put("from",previousConversation).put("to",nextConversation==null?"":nextConversation));}catch(Exception ignored){}
    }
    publishPageScope();
    captureSafePage=captureAllowedUrl(url);refreshCaptureProtection();
    android.net.Uri u=url==null?null:android.net.Uri.parse(url);
    origin.setText(u!=null&&u.getHost()!=null?u.getScheme()+"://"+u.getHost()+(u.getPort()==-1?"":":"+u.getPort()):"نشانی وب تأیید نشده");
    if(offerConversation&&localReady&&conversationPath(pageUrl)!=null)requestConversationControls();
   }
  });
  session.setProgressDelegate(new GeckoSession.ProgressDelegate(){
   @Override public void onPageStart(GeckoSession source,String url){cancelViewImage();pageUiReady=false;captureSafePage=captureAllowedUrl(url);refreshCaptureProtection();}
  });
  session.setPromptDelegate(new GeckoSession.PromptDelegate(){
   @Override public GeckoResult<GeckoSession.PromptDelegate.PromptResponse> onFilePrompt(GeckoSession source,GeckoSession.PromptDelegate.FilePrompt prompt){
    GeckoResult<GeckoSession.PromptDelegate.PromptResponse> result=new GeckoResult<>();
    if(!active||!unlocked()||source!=session||!captureAllowedUrl(pageUrl)||filePrompt!=null||
       (prompt.type!=GeckoSession.PromptDelegate.FilePrompt.Type.SINGLE&&prompt.type!=GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE)){
     result.complete(prompt.dismiss());return result;
    }
    filePrompt=prompt;fileResult=result;filePage=pageUrl;uploadGeneration++;uploadPickerOpen=true;timer.removeCallbacks(uploadExpiry);timer.postDelayed(uploadExpiry,120000L);
    try{startActivityForResult(uploadIntent(prompt.mimeTypes,prompt.type==GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE),PICK_UPLOAD);}
    catch(RuntimeException e){cancelUpload();Toast.makeText(BrowserActivity.this,"انتخاب‌گر فایل اندروید در دسترس نیست.",Toast.LENGTH_LONG).show();}
    return result;
   }
   @Override public GeckoResult<GeckoSession.PromptDelegate.PromptResponse> onButtonPrompt(GeckoSession source,GeckoSession.PromptDelegate.ButtonPrompt prompt){
    GeckoResult<GeckoSession.PromptDelegate.PromptResponse> result=new GeckoResult<>();
    if(!active||isDestroyed()){result.complete(prompt.dismiss());return result;}
    new AlertDialog.Builder(BrowserActivity.this).setTitle("درخواست صفحه وب: "+origin.getText()).setMessage(prompt.message)
     .setPositiveButton("تأیید",(d,w)->result.complete(prompt.confirm(GeckoSession.PromptDelegate.ButtonPrompt.Type.POSITIVE)))
     .setNegativeButton("لغو",(d,w)->result.complete(prompt.confirm(GeckoSession.PromptDelegate.ButtonPrompt.Type.NEGATIVE)))
     .setOnCancelListener(d->result.complete(prompt.dismiss())).show();
    return result;
   }
  });
  // Upgrade the built-in extension and register its delegate before opening a page session.
  runtime.getWebExtensionController().ensureBuiltIn("resource://android/assets/jarvis/",EXT_ID).accept(
   ext->{
    if(isDestroyed())return;
    if(!ext.isBuiltIn||!EXT_ID.equals(ext.id)||ext.metaData==null||!EXT_VERSION.equals(ext.metaData.version)){status.setText("نسخه افزونه معتبر نیست؛ اتصال تأیید نشد.");extensionReceipt.setText("ناموفق");openInitialPage(view);return;}
    extensionReceipt.setText(ext.metaData.version);
    ext.setMessageDelegate(new WebExtension.MessageDelegate(){
     @Override public void onConnect(WebExtension.Port p){
      if(isDestroyed()||p.sender.environmentType!=WebExtension.MessageSender.ENV_TYPE_EXTENSION||p.sender.session!=null||!EXT_ID.equals(p.sender.webExtension.id)){p.disconnect();return;}
      // A replaced extension port may already be closing in Gecko. Do not shut down its native dispatcher twice.
      WebExtension.Port previous=port;port=p;
      if(previous!=null&&previous!=p){localReady=false;try{previous.postMessage(new JSONObject().put("op","disconnect"));}catch(Exception ignored){}}
      status.setText("افزونه داخلی آماده است؛ پل محلی متصل نیست.");
      p.setDelegate(new WebExtension.PortDelegate(){
       @Override public void onPortMessage(Object msg,WebExtension.Port from){
        if(port!=from||!active||!(msg instanceof JSONObject))return;
        String s=((JSONObject)msg).optString("state");
        if("page_ui_ready".equals(s)){
         String requested=((JSONObject)msg).optString("path");String exact=conversationPath(pageUrl);
         if(!isUnified()||!unlocked()||!captureAllowedUrl(pageUrl)||!(requested.equals(exact)||("/".equals(requested)&&("https://chatgpt.com/".equals(pageUrl)||"https://chatgpt.com".equals(pageUrl)))))return;
         boolean ready=((JSONObject)msg).optBoolean("entry",false);if(pageUiReady!=ready){pageUiReady=ready;refreshShellChrome();}return;
        }
        if("open_native_connection".equals(s)){
          String requested=((JSONObject)msg).optString("path");
          if(isUnified()&&unlocked()&&captureAllowedUrl(pageUrl)&&requested.equals(conversationPath(pageUrl)))startActivity(new Intent().setClassName(BrowserActivity.this,"com.amin.v15.tunnelreview.MainActivity").addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT).putExtra("jarvis.internal.connect_requested",true));
          return;
         }
         if("open_native_tools".equals(s)){
         String requested=((JSONObject)msg).optString("path");
         String exact=conversationPath(pageUrl);
         if(!isUnified()||!unlocked()||!captureAllowedUrl(pageUrl)||!(requested.equals(exact)||("/".equals(requested)&&("https://chatgpt.com/".equals(pageUrl)||"https://chatgpt.com".equals(pageUrl)))))return;
         setControlsVisible(true);
         return;
        }
        if("local_not_ready_snapshot".equals(s)){
         if(localReady){localReady=false;offerConversation=false;controlsRequest="";timer.removeCallbacks(controlsTimeout);status.setText("پل محلی آماده نیست؛ اتصال گوشی باید بازیابی شود.");}
         return;
        }
        if("local_ready_snapshot".equals(s)){
         // A snapshot is not owner authorization and cannot renew a deadline.
         if(localReady||!unlocked()||pairedUntil<=SystemClock.elapsedRealtime())return;
         s="ready";
        }
        if("ready".equals(s)){localReady=true;pendingPairAddress=null;timer.removeCallbacks(pairRetry);pairing.setText("");offerConversation=true;status.setText("پل محلی آماده؛ اتصال واقعی به حساب هنوز آزمون نشده.");setControlsVisible(false);if(conversationPath(pageUrl)!=null)requestConversationControls();}
        else if(("self_test_pass".equals(s)||"self_test_fail".equals(s))&&!selfTestId.isEmpty()&&selfTestId.equals(((JSONObject)msg).optString("request"))){if(selfTestStatus!=null)selfTestStatus.setText("self_test_pass".equals(s)?"آزمون داخلی: رفت‌وبرگشت پل و باتری انجام شد؛ برای رسید به دستیار برگردید.":"آزمون داخلی ناموفق؛ اتصال یا نتیجه باتری تأیید نشد.");selfTestId="";}
        else if("task_authorization_rejected".equals(s)&&!taskAuthorization.isEmpty()&&taskAuthorization.equals(((JSONObject)msg).optString("request"))){taskAuthorization="";timer.removeCallbacks(taskAuthorizationTimeout);status.setText("اتصال تازه پذیرفته نشد؛ نشست یا درخواست دیگری فعال است.");Toast.makeText(BrowserActivity.this,"اتصال تازه پذیرفته نشد؛ وضعیت نشست را بررسی کنید.",Toast.LENGTH_LONG).show();}
        else if("controls_opened".equals(s)&&!controlsRequest.isEmpty()&&controlsRequest.equals(((JSONObject)msg).optString("request"))){controlsRequest="";timer.removeCallbacks(controlsTimeout);offerConversation=false;status.setText("برای فعال‌سازی JARVIS AMIN، اجازه همین گفتگو را تأیید کنید.");setControlsVisible(false);}
        else if("select_chat".equals(s)){controlsRequest="";timer.removeCallbacks(controlsTimeout);status.setText("اتصال گفتگو تأیید نشد؛ یک گفتگوی مشخص را باز کنید.");}
        else if("task_session_bound".equals(s)&&isUnified()&&localReady&&unlocked()&&pairedUntil>SystemClock.elapsedRealtime()){
          String path=((JSONObject)msg).optString("path");
          if(path.equals(conversationPath(pageUrl))){taskAuthorization="";timer.removeCallbacks(taskAuthorizationTimeout);sendBroadcast(new Intent("com.amin.jarvis.TASK_SESSION_BOUND").setClassName(BrowserActivity.this.getPackageName(),"com.amin.v15.tunnelreview.GoalSessionReceiver").putExtra("conversation",path));status.setText("در انتظار آزمون واقعی باتری در همین گفتگو.");}
         }
         else if("chat_message_shape".equals(s)){
          String trace=((JSONObject)msg).optString("trace");
          String shape=((JSONObject)msg).optString("shape");
          if(trace.matches("[0-9a-f-]{36}")&&shape.length()<=900&&shape.matches("[A-Z0-6a-z,=/]+"))
           android.util.Log.i("JarvisBatteryTrace","stage=message_shape trace="+trace+" shape="+shape);
         }
         else if("chat_battery_trace".equals(s)){
          String stage=((JSONObject)msg).optString("stage");
          if("detected".equals(stage)||"receipt_visible".equals(stage))logBatteryTrace(stage,((JSONObject)msg).optString("trace"));
         }
         else if("chat_battery_requested".equals(s)&&isUnified()&&localReady&&unlocked()&&pairedUntil>SystemClock.elapsedRealtime()){
          String path=((JSONObject)msg).optString("path");
          String id=((JSONObject)msg).optString("id");
          if(path.equals(conversationPath(pageUrl))&&id.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")){
           String trace=((JSONObject)msg).optString("trace");
           logBatteryTrace("android_received",trace);
           android.os.BatteryManager battery=getSystemService(android.os.BatteryManager.class);
           int percent=battery==null?-1:battery.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
           if(percent>=0&&percent<=100)logBatteryTrace("battery_read",trace);
           if(percent>=0&&percent<=100)try{from.postMessage(new JSONObject().put("op","chat_battery_result").put("path",path).put("id",id).put("percent",percent));}catch(Exception ignored){}
          }
         }
         else if("connection_probe_pass".equals(s)&&localReady&&unlocked()&&pairedUntil>SystemClock.elapsedRealtime()&&((JSONObject)msg).optString("path").equals(conversationPath(pageUrl))){status.setText("آزمون ارتباط واقعی: پاسخ و رسید باتری ثبت شد.");}
         else if("goal_session_bound".equals(s)&&isUnified()&&unlocked()&&pairedUntil>SystemClock.elapsedRealtime()){
         String path=((JSONObject)msg).optString("path");
         if(path.equals(conversationPath(pageUrl)))sendBroadcast(new Intent("com.amin.jarvis.GOAL_SESSION_BOUND").setClassName(BrowserActivity.this.getPackageName(),"com.amin.v15.tunnelreview.GoalSessionReceiver").putExtra("conversation",path));
        }
        else if("conversation_released".equals(s)){offerConversation=true;status.setText("پل گوشی برقرار است؛ برای گفتگوی جدید اجازه همان گفتگو لازم است.");}
        else if("disconnected".equals(s)){localReady=false;status.setText(pendingPairAddress!=null?"در حال اتصال گوشی…":"پل قطع است.");}
        else if("error".equals(s)){localReady=false;status.setText("در حال بررسی اتصال گوشی…");if(pendingPairAddress!=null){timer.removeCallbacks(pairRetry);timer.postDelayed(pairRetry,1000L);}}
       }
       @Override public void onDisconnect(WebExtension.Port from){if(port==from){port=null;localReady=false;pageUiReady=false;status.setText("پل قطع است.");refreshShellChrome();}}
      });
      publishPageScope();
      publishVisibility();
      tryInternalPairing();
     }
    },"jarvis_bridge");
    status.setText("در حال آماده‌سازی اتصال داخلی…");
    openInitialPage(view);
   },e->{if(!isDestroyed()){status.setText("بارگذاری افزونه داخلی ناموفق بود.");extensionReceipt.setText("ناموفق");openInitialPage(view);}});
  pair.setOnClickListener(v->{
   String a=pairing.getText().toString().trim();
   if(a.isEmpty()&&isUnified()){connectFromToolbar();return;}
   if(!active||!unlocked()||port==null||!a.matches("ws://127\\.0\\.0\\.1:18765/\\?token=[0-9a-f]{64}")){status.setText("نشانی محلی معتبر یا افزونه آماده نیست.");return;}
   new AlertDialog.Builder(this).setTitle("اتصال همین گوشی؟").setMessage("فقط درخواست ثبت‌شده جارویس و پاسخ همان درخواست در گفتگوی وب منتقل می‌شوند. حالت خودکار فقط در گفتگوی انتخابی خودتان و تا پایان پل مالک، حداکثر ۲۴ ساعت در اندروید ۱۴ و پایین‌تر، مجاز است. قفل گوشی و توقف دستی اتصال را قطع می‌کنند.").setNegativeButton("لغو",null).setPositiveButton("اتصال",(d,w)->{
    if(!active||!unlocked()||port==null)return;try{sendPair(a);pairing.setText("");}catch(Exception e){disconnect();status.setText("اتصال ناموفق.");}
   }).show();
  });
  cut.setOnClickListener(v->{recoveryDisabled=true;disconnect();});
  home.setOnClickListener(v->session.loadUri("https://chatgpt.com/"));
  back.setOnClickListener(v->session.goBack());
  setControlsVisible(false);
  acceptInternalPairing(getIntent());acceptSelfTest(getIntent());
  // Initial navigation waits for extension installation and delegate registration.
 }
 private boolean isUnified(){return getPackageName().equals("com.amin.v15.jarvisreview.unified")||getPackageName().equals("com.amin.v15.jarvisreview.unified.emulatortest")||getPackageName().equals("com.amin.v15.jarvisreview.unified.owner31");}
 private void acceptInternalPairing(Intent incoming){
  if(incoming==null)return;
  String address=incoming.getStringExtra("jarvis.internal.pair_address");
  incoming.removeExtra("jarvis.internal.pair_address");
  if(!isUnified()||address==null||!unlocked())return;
  if(address.matches("ws://127\\.0\\.0\\.1:18765/\\?token=[0-9a-f]{64}")){
   recoveryDisabled=false;
   disconnect();pendingPairAddress=address;pairAttempts=0;setControlsVisible(false);
   status.setText("در حال اتصال خودکار گوشی…");tryInternalPairing();
  }
 }
 private final Runnable selfTestDispatch=this::runSelfTest;
 private void scheduleSelfTest(){timer.removeCallbacks(selfTestDispatch);timer.postDelayed(selfTestDispatch,400L);}
 private void acceptSelfTest(Intent intent){
  if(intent==null)return;String id=intent.getStringExtra("jarvis.internal.self_test_id");intent.removeExtra("jarvis.internal.self_test_id");
  if(!isUnified()||!unlocked()||id==null||!id.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))return;
  selfTestId=id;
  if(selfTestStatus!=null){selfTestStatus.setVisibility(android.view.View.VISIBLE);selfTestStatus.setText("آزمون داخلی در حال بررسی پل محلی؛ هیچ اطلاعاتی به صفحه وب ارسال نمی‌شود.");}
  if(active)scheduleSelfTest();
 }
 private void runSelfTest(){
  if(selfTestId.isEmpty()||!active||!unlocked())return;
  if(port==null){if(selfTestStatus!=null)selfTestStatus.setText("آزمون ناموفق: درگاه افزونه آماده نیست.");selfTestId="";return;}
  try{port.postMessage(new JSONObject().put("op","local_self_test").put("request",selfTestId));}
  catch(Exception e){if(selfTestStatus!=null)selfTestStatus.setText("آزمون ناموفق: درگاه افزونه پاسخ نداد.");selfTestId="";}
 }
 @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);acceptInternalPairing(intent);acceptSelfTest(intent);setIntent(intent);}
 private static void logBatteryTrace(String stage,String trace){
  if(trace.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))
   android.util.Log.i("JarvisBatteryTrace","stage="+stage+" trace="+trace);
 }
 private void publishPageScope(){if(port!=null)try{String path=conversationPath(pageUrl);port.postMessage(new JSONObject().put("op","page_scope").put("path",path==null?"":path));}catch(Exception ignored){}}
 private void publishVisibility(){if(port!=null)try{port.postMessage(new JSONObject().put("op","visibility").put("visible",active&&unlocked()));}catch(Exception ignored){}}
 private void disconnect(){timer.removeCallbacks(selfTestDispatch);taskAuthorization="";timer.removeCallbacks(taskAuthorizationTimeout);pendingPairAddress=null;localReady=false;offerConversation=false;timer.removeCallbacks(pairRetry);controlsRequest="";timer.removeCallbacks(controlsTimeout);pairedUntil=0;timer.removeCallbacks(expirePair);if(port!=null)try{port.postMessage(new JSONObject().put("op","disconnect"));}catch(Exception ignored){}pairing.setText("");}
 @Override protected void onResume(){super.onResume();active=true;refreshCaptureProtection();if(!unlocked()||pairedUntil>0&&SystemClock.elapsedRealtime()>=pairedUntil)disconnect();publishVisibility();tryInternalPairing();if(offerConversation&&localReady&&conversationPath(pageUrl)!=null)requestConversationControls();showUploadConsent();if(!selfTestId.isEmpty())scheduleSelfTest();}
 @Override protected void onPause(){active=false;cancelViewImage();if(!uploadPickerOpen)cancelUpload();stopWebMicrophone();refreshCaptureProtection();publishVisibility();if(!unlocked())disconnect();super.onPause();}
 @Override protected void onDestroy(){cancelDownload();cancelViewImage();cancelUpload();rejectPendingMicrophone();webMicGranted=false;disconnect();if(lockRegistered){unregisterReceiver(locked);lockRegistered=false;}if(port!=null){port.disconnect();port=null;}if(session!=null)session.close();super.onDestroy();}
}
