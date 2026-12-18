package com.amin.v15.tunnelreview;
public final class FileSharePolicyTest {
 public static void main(String[] args){
  if(!FileSharePolicy.permits("content","com.android.externalstorage.documents","application/pdf",true))throw new AssertionError("pdf");
  if(!FileSharePolicy.permits("content","com.android.providers.media.documents","image/jpeg",true))throw new AssertionError("photo");
  if(FileSharePolicy.permits("content","com.android.externalstorage.documents","application/pdf",false)||FileSharePolicy.permits("file","com.android.externalstorage.documents","application/pdf",true)||FileSharePolicy.permits("content","com.google.android.apps.docs.storage","text/plain",true)||FileSharePolicy.permits("content","com.android.externalstorage.documents","application/vnd.android.package-archive",true)||FileSharePolicy.permits("content",null,"text/plain",true))throw new AssertionError("scope");
  if(!FileSharePolicy.sameMetadata("application/pdf","review.pdf","application/pdf","review.pdf")
   ||FileSharePolicy.sameMetadata("application/pdf","review.pdf","text/plain","review.pdf")
   ||FileSharePolicy.sameMetadata("application/pdf","review.pdf","application/pdf","different.pdf")
   ||FileSharePolicy.sameMetadata("application/pdf","review.pdf",null,null))throw new AssertionError("stale metadata accepted");
  System.out.println("FILE_SHARE_POLICY_TEST=PASS; current metadata and scope, no transfer");
 }
}
