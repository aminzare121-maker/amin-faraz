import com.amin.v15.tunnelreview.JarvisIntent;
public class JarvisIntentTest{
 static int n=0;
 static void check(String s,JarvisIntent.Kind k){
  var d=JarvisIntent.classify(s);if(d.kind()!=k)throw new AssertionError(s+": "+d.kind());n++;
 }
 public static void main(String[] args){
  check("جارویس، بیا با هم صحبت کنیم",JarvisIntent.Kind.TALK);
  check("جارویس می‌خوام حرف بزنم",JarvisIntent.Kind.TALK);
  check("جارویس، چت صوتی را شروع کن",JarvisIntent.Kind.TALK);
  check("جارویس رادار ایران را تکمیل کن",JarvisIntent.Kind.TASK);
  check("جارویس تلگرام را باز کن",JarvisIntent.Kind.TASK);
  check("جارویس قطع شو",JarvisIntent.Kind.STOP);
  check("جارویس",JarvisIntent.Kind.NEED_COMMAND);
  check("بیا حرف بزنیم",JarvisIntent.Kind.NO_WAKE);
  check("جارویس سلام",JarvisIntent.Kind.AMBIGUOUS);
  check("جارویس حساب بانکی را باز کن",JarvisIntent.Kind.BLOCKED);
  check("جارویس رمز عبور را بخوان",JarvisIntent.Kind.BLOCKED);
  check("Jarvis رادار را بررسی کن",JarvisIntent.Kind.TASK);
  check("جارویس چت صوتی را غیرفعال کن",JarvisIntent.Kind.TASK);
  check("جارویس "+"x".repeat(2049),JarvisIntent.Kind.BLOCKED);
  System.out.println("JARVIS_INTENT_TESTS="+n+"; classifier only, not live speech");
 }
}
