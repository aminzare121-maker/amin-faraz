package com.amin.v15.tunnelreview;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import java.util.UUID;

/** Device-private common ledger. No bank, message sending or production payment approval. */
final class MerchantLedger extends SQLiteOpenHelper {
 MerchantLedger(Context context){super(context,"jarvis-merchant-review.db",null,3);}
 @Override public void onConfigure(SQLiteDatabase db){db.setForeignKeyConstraintsEnabled(true);}
 @Override public void onCreate(SQLiteDatabase db){
  db.execSQL("CREATE TABLE customers(id TEXT PRIMARY KEY,mobile TEXT NOT NULL UNIQUE,name TEXT NOT NULL,source TEXT NOT NULL,created INTEGER NOT NULL,updates INTEGER NOT NULL DEFAULT 0 CHECK(updates IN(0,1)))");
  createQuotes(db,"quotes");createProjectQuotes(db);
 }
 private static void createQuotes(SQLiteDatabase db,String table){
  db.execSQL("CREATE TABLE "+table+"(id TEXT PRIMARY KEY,customer TEXT NOT NULL REFERENCES customers(id) ON DELETE CASCADE,model TEXT NOT NULL,rate_minor INTEGER NOT NULL CHECK(rate_minor BETWEEN 100 AND 100000000000),amount INTEGER NOT NULL,price_usd INTEGER NOT NULL,term_days INTEGER NOT NULL,rate_source TEXT NOT NULL,observed INTEGER NOT NULL,created INTEGER NOT NULL,expires INTEGER NOT NULL,state TEXT NOT NULL CHECK(state IN('review_quote','receipt_claim','cancelled')),receipt TEXT,CHECK(amount=(rate_minor*price_usd+99)/100),CHECK((price_usd=7 AND term_days=365 AND rate_source='legacy_manual') OR (price_usd=4 AND term_days=30 AND rate_source='abantether_ask')))");
 }
 private static void createProjectQuotes(SQLiteDatabase db){
  db.execSQL("CREATE TABLE project_quotes(id TEXT PRIMARY KEY,customer TEXT NOT NULL REFERENCES customers(id) ON DELETE CASCADE,description TEXT NOT NULL,days INTEGER NOT NULL CHECK(days>0),usd INTEGER NOT NULL CHECK(usd=5*days),method TEXT NOT NULL CHECK(method IN('toman','usdt_bsc')),destination TEXT NOT NULL,rate_minor INTEGER,amount_toman INTEGER,observed INTEGER,created INTEGER NOT NULL,expires INTEGER NOT NULL,state TEXT NOT NULL CHECK(state IN('review_quote','receipt_claim','cancelled')),receipt TEXT UNIQUE,CHECK((method='toman' AND rate_minor IS NOT NULL AND rate_minor BETWEEN 100 AND 100000000000 AND amount_toman IS NOT NULL AND amount_toman=(rate_minor*usd+99)/100 AND observed IS NOT NULL) OR (method='usdt_bsc' AND rate_minor IS NULL AND amount_toman IS NULL AND observed IS NULL)))");
 }
 @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion){
  if((oldVersion!=1&&oldVersion!=2)||newVersion!=3)throw new IllegalStateException("migration required");
  if(oldVersion==1){
  createQuotes(db,"quotes_v2");
  db.execSQL("INSERT INTO quotes_v2(id,customer,model,rate_minor,amount,price_usd,term_days,rate_source,observed,created,expires,state,receipt) SELECT id,customer,model,rate*100,amount,7,365,'legacy_manual',created,created,expires,state,receipt FROM quotes");
  db.execSQL("DROP TABLE quotes");db.execSQL("ALTER TABLE quotes_v2 RENAME TO quotes");
  }
  createProjectQuotes(db);
 }
 String register(String number,String name,String source,boolean requested,boolean confirmed){
  if(!requested||!confirmed)throw new SecurityException("owner attestation required");
  String mobile=MerchantRules.mobile(number), src=MerchantRules.source(source);
  if(name==null||name.length()>120)throw new IllegalArgumentException("name");
  SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
  try{
   try(Cursor c=db.rawQuery("SELECT id FROM customers WHERE mobile=?",new String[]{mobile})){
    if(c.moveToFirst()){String id=c.getString(0);db.setTransactionSuccessful();return id;}
   }
   String id=UUID.randomUUID().toString();
   ContentValues v=new ContentValues();v.put("id",id);v.put("mobile",mobile);v.put("name",name.trim());v.put("source",src);v.put("created",System.currentTimeMillis());
   db.insertOrThrow("customers",null,v);db.setTransactionSuccessful();return id;
  }finally{db.endTransaction();}
 }
 void updates(String id,boolean allowed,boolean explicitlyRequested){
  if(allowed&&!explicitlyRequested)throw new SecurityException("separate consent");
  ContentValues v=new ContentValues();v.put("updates",allowed?1:0);
  if(getWritableDatabase().update("customers",v,"id=?",new String[]{id})!=1)throw new IllegalArgumentException("customer");
 }
 String quote(String customer,String model,int sdk,String abi,boolean chatgpt,MerchantRules.RateQuote rate){
  if(model==null||model.trim().isEmpty()||model.length()>128||!MerchantRules.compatible(sdk,abi,chatgpt))throw new IllegalArgumentException("compatibility");
  long now=System.currentTimeMillis();
  if(rate==null||!rate.fresh(now))throw new IllegalArgumentException("missing or stale Aban quote");
  String id=UUID.randomUUID().toString();ContentValues v=new ContentValues();
  v.put("id",id);v.put("customer",customer);v.put("model",model.trim());v.put("rate_minor",rate.askMinor());v.put("amount",rate.amount());v.put("price_usd",MerchantRules.PRICE_USD);v.put("term_days",MerchantRules.TERM_DAYS);v.put("rate_source",MerchantRules.RATE_SOURCE);v.put("observed",rate.observedAt());v.put("created",now);v.put("expires",now+MerchantRules.QUOTE_MS);v.put("state","review_quote");
  getWritableDatabase().insertOrThrow("quotes",null,v);return id;
 }
 String projectQuote(String customer,String description,int days,String method,String destination,MerchantRules.RateQuote rate){
  if(description==null||description.trim().isEmpty()||description.length()>240||description.codePoints().anyMatch(Character::isISOControl))throw new IllegalArgumentException("project description");
  long usd=MerchantRules.projectUsd(days),now=System.currentTimeMillis();
  String exact=MerchantRules.destination(method,destination);
  ContentValues v=new ContentValues();String id=UUID.randomUUID().toString();
  v.put("id",id);v.put("customer",customer);v.put("description",description.trim());v.put("days",days);v.put("usd",usd);v.put("method",method);v.put("destination",exact);
  if("toman".equals(method)){
   if(rate==null||!rate.fresh(now))throw new IllegalArgumentException("missing or stale Aban quote");
   v.put("rate_minor",rate.askMinor());v.put("amount_toman",rate.projectAmount(days));v.put("observed",rate.observedAt());
  }else if(rate!=null)throw new IllegalArgumentException("unexpected exchange rate");
  v.put("created",now);v.put("expires",now+MerchantRules.QUOTE_MS);v.put("state","review_quote");
  getWritableDatabase().insertOrThrow("project_quotes",null,v);return id;
 }
 Cursor projectQuotes(String customer){return getReadableDatabase().rawQuery("SELECT id,description,days,usd,method,destination,amount_toman,expires,state,rate_minor,observed FROM project_quotes WHERE customer=? ORDER BY created DESC LIMIT 50",new String[]{customer});}
 private static boolean claimed(SQLiteDatabase db,String reference){
  try(Cursor c=db.rawQuery("SELECT receipt FROM quotes WHERE receipt=? UNION ALL SELECT receipt FROM project_quotes WHERE receipt=? LIMIT 1",new String[]{reference,reference})){return c.moveToFirst();}
 }
 void projectReceipt(String id,String reference){
  if(reference==null||!reference.matches("[A-Za-z0-9_-]{1,80}"))throw new IllegalArgumentException("receipt reference");
  SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
  try{
   if(claimed(db,reference))throw new IllegalStateException("reference already claimed");
   ContentValues v=new ContentValues();v.put("state","receipt_claim");v.put("receipt",reference);
   if(db.update("project_quotes",v,"id=? AND state='review_quote' AND expires>?",new String[]{id,Long.toString(System.currentTimeMillis())})!=1)throw new IllegalStateException("invalid or expired quote");
   db.setTransactionSuccessful();
  }finally{db.endTransaction();}
 }
 void cancelProject(String id){
  ContentValues v=new ContentValues();v.put("state","cancelled");getWritableDatabase().update("project_quotes",v,"id=? AND state!='cancelled'",new String[]{id});
 }
 void receipt(String id,String reference){
  if(reference==null||!reference.matches("[A-Za-z0-9_\\-]{1,80}"))throw new IllegalArgumentException("receipt reference");
  SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
  try{
   // A reference is only a claim. Never allocate one claim to multiple quotes.
   if(claimed(db,reference))throw new IllegalStateException("reference already claimed");
   ContentValues v=new ContentValues();v.put("state","receipt_claim");v.put("receipt",reference);
   if(db.update("quotes",v,"id=? AND state='review_quote' AND expires>?",new String[]{id,Long.toString(System.currentTimeMillis())})!=1)throw new IllegalStateException("invalid or expired quote");
   db.setTransactionSuccessful();
  }finally{db.endTransaction();}
 }
 void cancel(String id){
  // Keep the claim on a cancelled quote to prevent reuse until customer deletion.
  ContentValues v=new ContentValues();v.put("state","cancelled");
  getWritableDatabase().update("quotes",v,"id=? AND state!='cancelled'",new String[]{id});
 }
 void remove(String id){getWritableDatabase().delete("customers","id=?",new String[]{id});}
 Cursor customers(){return getReadableDatabase().rawQuery("SELECT id,mobile,name,source,updates FROM customers ORDER BY created DESC LIMIT 100",null);}
 Cursor quotes(String customer){return getReadableDatabase().rawQuery("SELECT id,model,amount,expires,state,price_usd,term_days,rate_source,rate_minor,observed FROM quotes WHERE customer=? ORDER BY created DESC LIMIT 50",new String[]{customer});}
}
