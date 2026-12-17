package com.amin.v15.tunnelreview;

import java.util.*;
/** Twelve original release criteria remain pending until end-to-end evidence exists.
 * A local probe is not a full acceptance receipt. */
final class ReleaseCompletionPlan {
 record Item(int id,String title,String probe,String remaining){}
 static final List<Item> ITEMS=List.of(
  new Item(1,"خوداصلاحی عمومی GOAL","repair","اصلاح مستقل پروژه واقعی، بر اساس شش اصل و آزمون پذیرش مستقل."),
  new Item(2,"اجرای خودمختار پروژه پیچیده","repair","اجرای پروژه چندفایلی واقعی، وابستگی‌ها، ساخت و آزمون؛ نه فقط منطق JS."),
  new Item(3,"ساخت، آزمون و نصب برنامه","files","ساخت APK واقعی، تأیید نصب رسمی و اجرای خروجی."),
  new Item(4,"بازیابی اتصال ChatGPT","bridge","رفت‌وبرگشت در گفتگوی واقعی، قطع اینترنت و بازیابی همان هدف."),
  new Item(5,"اتصال پایدار گوشی","bridge","دریافت پاسخ از گوشی واقعی با شناسه تطبیق‌یافته و لغو مجوز."),
  new Item(6,"مشاهده و کنترل مجاز گوشی","bridge","اجرای عملیات انتخابی در برنامه غیرحساس؛ هر ارسال فایل یا تصویر جداگانه."),
  new Item(7,"حفاظت اطلاعات بانکی","privacy","آزمون عدم دسترسی به حساب و عدم خروج اطلاعات؛ بررسی مستقل مسیرهای مجاز."),
  new Item(8,"منشی تلفنی واقعی","","تماس مجاز واقعی با مسیر صوتی مورد رضایت طرفین؛ فعلاً آرشیو و آزمون محلی."),
  new Item(9,"دستیار صوتی پیوسته","speech","شنیدن و پاسخ فارسی در گوشی واقعی با توقف و مجوز؛ بدون ثبت صدای مالک در این مرحله."),
  new Item(10,"پرداخت و اعتبار مشتری","tariff","تطبیق مقصدهای اعلامی، تأیید مستقل پرداخت و فعال‌سازی واقعی ۵ دلار روزانه و ۴ دلار ماهانه."),
  new Item(11,"امضای پایدار تجاری","identity","کلید مالک، گواهی ثابت، نصب نسخه بالاتر بدون حذف داده."),
  new Item(12,"آزمون کامل گوشی واقعی","identity","تأیید همه موارد بالا با شواهد عملی؛ آزمون روی شبیه‌ساز کافی نیست.")
 );
 static String remainingText(){StringBuilder s=new StringBuilder();for(Item x:ITEMS)s.append(x.id()).append(". ").append(x.title()).append(": ").append(x.remaining()).append('\n');return s.toString();}
}
