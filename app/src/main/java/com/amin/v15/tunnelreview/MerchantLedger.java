package com.amin.v15.tunnelreview;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import java.util.UUID;

/** Device-private common ledger. No bank, message sending or production payment approval. */
final class MerchantLedger extends SQLiteOpenHelper {
 MerchantLedger(Context context){super(context,"jarvis-merchant-review.db",null,1);}
 @Override public void onConfigure(SQLiteDatabase db){db.setForeignKeyConstraintsEnabled(true);}
 @Override public void onCreate(SQLiteDatabase db){
  db.execSQL("CREATE TABLE customers(id TEXT PRIMARY KEY,mobile TEXT NOT NULL UNIQUE,name TEXT NOT NULL,source TEXT NOT NULL,created INTEGER NOT NULL,updates INTEGER NOT NULL DEFAULT 0 CHECK(updates IN(0,1)))");
  db.execSQL("CREATE TABLE quotes(id TEXT PRIMARY KEY,customer TEXT NOT NULL REFERENCES customers(id) ON DELETE CASCADE,model TEXT NOT NULL,rate INTEGER NOT NULL,amount INTEGER NOT NULL CHECK(amount=rate*7),created INTEGER NOT NULL,expires INTEGER NOT NULL,state TEXT NOT NULL CHECK(state IN('review_quote','receipt_claim','cancelled')),receipt TEXT)");
 }
 @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion){throw new IllegalStateException("migration required");}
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
 String quote(String customer,String model,int sdk,String abi,boolean chatgpt,String rate){
  if(model==null||model.trim().isEmpty()||model.length()>128||!MerchantRules.compatible(sdk,abi,chatgpt))throw new IllegalArgumentException("compatibility");
  long amount=MerchantRules.amount(rate),now=System.currentTimeMillis();
  String id=UUID.randomUUID().toString();ContentValues v=new ContentValues();
  v.put("id",id);v.put("customer",customer);v.put("model",model.trim());v.put("rate",amount/7);v.put("amount",amount);v.put("created",now);v.put("expires",now+MerchantRules.QUOTE_MS);v.put("state","review_quote");
  getWritableDatabase().insertOrThrow("quotes",null,v);return id;
 }
 void receipt(String id,String reference){
  if(reference==null||!reference.matches("[A-Za-z0-9_\\-]{1,80}"))throw new IllegalArgumentException("receipt reference");
  SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
  try{
   // A reference is only a claim. Never allocate one claim to multiple quotes.
   try(Cursor c=db.rawQuery("SELECT id FROM quotes WHERE receipt=? LIMIT 1",new String[]{reference})){
    if(c.moveToFirst())throw new IllegalStateException("reference already claimed");
   }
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
 Cursor quotes(String customer){return getReadableDatabase().rawQuery("SELECT id,model,amount,expires,state FROM quotes WHERE customer=? ORDER BY created DESC LIMIT 50",new String[]{customer});}
}
