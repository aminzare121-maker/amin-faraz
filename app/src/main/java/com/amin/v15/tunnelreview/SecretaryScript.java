package com.amin.v15.tunnelreview;

/** Fixed Persian wording; no caller data is supplied to the speech engine. */
final class SecretaryScript {
 static final String GREETING="بله بفرمایید در خدمتم. من دستیار هوشمند این گوشی هستم هر دستور یا امری دارید در خدمتم";
 static final String CONSENT="این تماس جهت مشاهده و پیگیری آقای زارع ضبط می‌شود.";
 static final String QUESTION="لطفاً نام، موضوع تماس و در صورت فوریت، دلیل آن را بفرمایید.";
 static final String CLOSING="من فرمایش شما را شنیدم و به جناب زارع اطلاع میدم ایشان در اسرع وقت با شما تماس میگیرند";
 static final String DECLINED="متوجه شدم. بدون رضایت شما پیام ثبت نمی‌شود.";
 static String preview(boolean closing){return closing?CLOSING:GREETING+" "+CONSENT+" "+QUESTION;}
}
