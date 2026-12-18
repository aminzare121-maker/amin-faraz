package com.amin.v15.tunnelreview;
import java.util.Set;
final class FileSharePolicy {
 static final String TARGET="com.openai.chatgpt";
 static final Set<String> TYPES=Set.of("application/pdf","text/plain","text/csv","image/jpeg","image/png","image/webp");
 static boolean sameMetadata(String expectedType,String expectedName,String currentType,String currentName){
  return expectedType!=null&&TYPES.contains(expectedType)&&expectedName!=null&&!expectedName.isBlank()&&expectedType.equals(currentType)&&expectedName.equals(currentName);
 }
 static boolean permits(String scheme,String authority,String mime,boolean readGranted){
  return readGranted&&"content".equals(scheme)&&Set.of("com.android.externalstorage.documents","com.android.providers.media.documents","com.android.providers.downloads.documents").contains(authority==null?"":authority)&&mime!=null&&TYPES.contains(mime);
 }
}
