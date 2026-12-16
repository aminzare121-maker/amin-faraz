package com.amin.v15.tunnelreview;
public final class FolderRulesTest {
 public static void main(String[] args){
  if(!FolderRules.localProvider("content","com.android.externalstorage.documents",true))throw new AssertionError("local");
  if(FolderRules.localProvider("https","com.android.externalstorage.documents",true)||FolderRules.localProvider("content","com.google.android.apps.docs.storage",true)||FolderRules.localProvider("content","com.android.externalstorage.documents",false))throw new AssertionError("scope");
  if(!FolderRules.safeLabel("الف\nب").equals("الف ب")||FolderRules.safeLabel("a".repeat(300)).length()!=200||FolderRules.LIMIT!=200)throw new AssertionError("bounded display");
  System.out.println("FOLDER_RULES_TEST=PASS");
 }
}
