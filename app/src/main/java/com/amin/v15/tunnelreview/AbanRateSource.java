package com.amin.v15.tunnelreview;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** Public read-only price lookup. No credentials, account access, orders or customer data. */
final class AbanRateSource {
 static final String ENDPOINT="https://api.abantether.ir/api/v2/manager/coins";
 static final int MAX_BYTES=8*1024*1024;
 static MerchantRules.RateQuote fetch()throws Exception{
  HttpsURLConnection c=(HttpsURLConnection)new URL(ENDPOINT).openConnection();
  try{
   c.setRequestMethod("GET");c.setConnectTimeout(8000);c.setReadTimeout(8000);
   c.setInstanceFollowRedirects(false);c.setUseCaches(false);
   c.setRequestProperty("Accept","application/json");
   c.setRequestProperty("Cache-Control","no-cache, no-store");
   if(c.getResponseCode()!=200)throw new IOException("quote source unavailable");
   String age=c.getHeaderField("Age");
   if(age!=null&&(Long.parseLong(age)<0||Long.parseLong(age)>120))throw new IOException("stale cache");
   long serverDate=c.getDate(), now=System.currentTimeMillis();
   if(serverDate>0&&(serverDate>now+300000L||now-serverDate>300000L))throw new IOException("stale HTTP response");
   try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
    byte[] buf=new byte[8192];int count;
    while((count=in.read(buf))!=-1){if(Thread.currentThread().isInterrupted()||out.size()+count>MAX_BYTES)throw new IOException("quote read limit");out.write(buf,0,count);}
    return parse(out.toString(StandardCharsets.UTF_8.name()),System.currentTimeMillis());
   }
  }finally{c.disconnect();}
 }
 static MerchantRules.RateQuote parse(String json,long observedAt)throws JSONException,IOException{
  if(json==null||json.length()>MAX_BYTES)throw new IOException("quote size");
  JSONArray data=new JSONObject(json).getJSONArray("data");
  MerchantRules.RateQuote found=null;
  for(int n=0;n<data.length();n++){
   JSONObject coin=data.getJSONObject(n);
   if(!"USDT".equals(coin.optString("symbol")))continue;
   if(found!=null||!"COIN".equals(coin.optString("coin_type"))||!coin.optBoolean("is_active")||!coin.optBoolean("is_buy_active"))throw new IOException("ambiguous or inactive USDT");
   // Public endpoint reports Iranian Toman; price_buy is the retail customer buy price.
   if(!coin.has("price_buy")||!coin.has("price_sell")||coin.isNull("price_buy")||coin.isNull("price_sell"))throw new IOException("missing quote side");
   found=MerchantRules.observed(coin.get("price_buy").toString(),coin.get("price_sell").toString(),observedAt);
  }
  if(found==null)throw new IOException("USDT quote missing");
  return found;
 }
}
