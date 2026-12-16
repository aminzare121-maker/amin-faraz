package com.amin.v15.tunnelreview;
public final class FileSharePolicyTest {
 public static void main(String[] args){
  if(!FileSharePolicy.permits("content","com.android.externalstorage.documents","application/pdf",true))throw new AssertionError("pdf");
  if(!FileSharePolicy.permits("content","com.android.providers.media.documents","image/jpeg",true))throw new AssertionError("photo");
  if(FileSharePolicy.permits("content","com.android.externalstorage.documents","application/pdf",false)||FileSharePolicy.permits("file","com.android.externalstorage.documents","application/pdf",true)||FileSharePolicy.permits("content","com.google.android.apps.docs.storage","text/plain",true)||FileSharePolicy.permits("content","com.android.externalstorage.documents","application/vnd.android.package-archive",true)||FileSharePolicy.permits("content",null,"text/plain",true))throw new AssertionError("scope");
  System.out.println("FILE_SHARE_POLICY_TEST=PASS; no transfer");
 }
}
