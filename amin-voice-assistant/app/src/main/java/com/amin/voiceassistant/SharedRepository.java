package com.amin.voiceassistant.owner;
import android.content.*;
import android.net.Uri;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Owner-private folder URL injected into the signed owner build only. No OAuth
 * tokens or general device-file access. Google Drive handles sign-in and upload. */
final class SharedRepository {
 static Uri uri(Context c){
  try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getAssets().open("owner-shared-repository.txt"),StandardCharsets.UTF_8))){
   String s=r.readLine();if(!valid(s)||r.readLine()!=null)return null;return Uri.parse(s);
  }catch(Exception e){return null;}
 }
 static boolean valid(String s){return s!=null&&s.matches("https://drive\\.google\\.com/drive/folders/[A-Za-z0-9_-]{10,100}");}
 static Intent intent(Context c){Uri u=uri(c);return u==null?null:new Intent(Intent.ACTION_VIEW,u);}
}
