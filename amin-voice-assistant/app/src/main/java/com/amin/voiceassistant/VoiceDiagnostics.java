package com.amin.voiceassistant.owner;
/** Ephemeral, content-free status. Never stores a transcript, recording or biometric score. */
final class VoiceDiagnostics {
 enum Phase {
  OFF("شنیدن متوقف است"),
  STARTING("در حال آماده‌سازی میکروفون"),
  LISTENING("میکروفون آماده؛ صدای محیط نادیده گرفته می‌شود"),
  HEARD("صدا دریافت شد؛ پس از فرمان مکث کن"),
  TOO_SHORT("قطعه صدا خیلی کوتاه بود؛ فرمان را یک‌جا بگو"),
  TOO_LONG("صدای پیوسته بیشتر از حد مجاز بود؛ مکث کن"),
  LOCK_WAIT("گوشی قفل است؛ فقط فرمان مخصوص باز کردن قفل بررسی می‌شود"),
  UNLOCK_REQUEST("صدا تطبیق یافت؛ درخواست تأیید رسمی قفل آماده است"),
  SEMANTIC("در حال فهم معنای فرمان با مدل فارسی"),
  CLARIFY("فرمان نامفهوم؛ توضیحت را در کادر وارد کن"),
  CHECKING_OWNER("در حال بررسی صدای مالک"),
  OWNER_MISMATCH("صدای دریافتی با نمونه مالک تطبیق نداشت؛ اجرا نشد"),
  OWNER_CHECK_ERROR("خطای بررسی نمونه صوتی مالک؛ اجرا نشد"),
  DECODING("در حال تبدیل گفتار به فرمان"),
  WAKE_MISMATCH("عبارت «دستیار امین» همراه فرمان تشخیص داده نشد"),
  ASR_ERROR("گفتار واضح تشخیص داده نشد؛ دوباره فرمان را بگو"),
  DISPATCHING("فرمان معتبر به مرحله اجرا رسید"),
  DISPATCHED("فرمان بررسی شد؛ نتیجه اجرا در اعلان جداگانه"),
  DISPATCH_ERROR("تحویل فرمان کامل نشد؛ توقف برای جلوگیری از تکرار"),
  MIC_ERROR("میکروفون متوقف شد؛ اتصال قطع است"),
  BLOCKED("مجوز یا تأیید مالک معتبر نیست؛ اتصال قطع است");
  final String label; Phase(String label){this.label=label;}
 }
 static Phase rejection(VoiceFrameGate.Rejection r) {
  if(r==VoiceFrameGate.Rejection.TOO_SHORT)return Phase.TOO_SHORT;
  if(r==VoiceFrameGate.Rejection.TOO_LONG)return Phase.TOO_LONG;
  return null;
 }
}
