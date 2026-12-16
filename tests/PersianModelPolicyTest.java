package com.amin.v15.tunnelreview;
import java.util.List;
public final class PersianModelPolicyTest {
 public static void main(String[] args){
  var none=List.<String>of();
  if(PersianModelPolicy.state(List.of("fa-IR"),none,none)!=PersianModelPolicy.State.INSTALLED)throw new AssertionError("installed");
  if(PersianModelPolicy.state(none,List.of("fa_IR"),List.of("fa"))!=PersianModelPolicy.State.PENDING)throw new AssertionError("pending");
  if(PersianModelPolicy.state(List.of("en-US"),none,List.of("fa"))!=PersianModelPolicy.State.DOWNLOADABLE)throw new AssertionError("download");
  if(PersianModelPolicy.state(List.of("en"),none,List.of("ar","fr"))!=PersianModelPolicy.State.UNAVAILABLE)throw new AssertionError("unsupported");
  if(PersianModelPolicy.state(none,none,none)!=PersianModelPolicy.State.UNAVAILABLE)throw new AssertionError("empty");
  System.out.println("PERSIAN_MODEL_POLICY_TESTS=5 PASS; no actual model download");
 }
}
