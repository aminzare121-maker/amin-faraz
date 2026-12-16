package com.amin.v15.tunnelreview;

/** Deterministic business procedure review; NOT a bank connector, caller verifier,
 * learned speaker model, or authority to release goods. Evidence flags in this
 * unit are test inputs, not verified evidence from a live source.
 */
final class WorkProcedure {
 enum PaymentState { UNKNOWN, PENDING, CONFIRMED, MISMATCH, REVERSED }
 enum Reply { RECORD_REQUEST, AWAIT_VERIFICATION, OWNER_REVIEW, PAYMENT_CONFIRMED, DELIVERY_AUTHORIZED }
 static Reply decide(boolean knownAuthorizedCaller,boolean exactOrderMatch,
                     PaymentState payment,boolean authoritativeEvidence,
                     boolean ownerApprovedDeliveryPolicy,boolean fulfillmentAlreadyRecorded){
  if(!knownAuthorizedCaller||!exactOrderMatch)return Reply.OWNER_REVIEW;
  if(payment==PaymentState.MISMATCH||payment==PaymentState.REVERSED)return Reply.OWNER_REVIEW;
  if(payment!=PaymentState.CONFIRMED||!authoritativeEvidence)return Reply.AWAIT_VERIFICATION;
  if(!ownerApprovedDeliveryPolicy||fulfillmentAlreadyRecorded)return Reply.PAYMENT_CONFIRMED;
  return Reply.DELIVERY_AUTHORIZED;
 }
 static String label(Reply r){
  switch(r){
   case AWAIT_VERIFICATION:return "درخواست بررسی واریز ثبت شد؛ وصول وجه هنوز تأیید نشده است.";
   case OWNER_REVIEW:return "برای تطبیق هویت، سفارش یا وضعیت پرداخت به بررسی مالک نیاز است.";
   case PAYMENT_CONFIRMED:return "وصول وجه در داده آزمون تأیید شده؛ مجوز تحویل صادر نشده است.";
   case DELIVERY_AUTHORIZED:return "شرایط فرضی رویه تحویل برقرار است؛ هیچ دستور واقعی صادر نشده است.";
   default:return "درخواست ثبت شود.";
  }
 }
}
