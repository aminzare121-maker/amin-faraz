package main

import("context";"errors";"os";"reflect";"testing";"time")

func TestReconnectAfterEstablishedSession(t *testing.T){
 t.Chdir(t.TempDir())
 for _,p:=range []string{requestPath,replyPath,actionPath,actionResultPath}{if err:=os.WriteFile(p,[]byte("synthetic"),0600);err!=nil{t.Fatal(err)}}
 calls,notices:=0,0
 var delays []time.Duration
 err:=superviseTunnel(context.Background(),func(context.Context)(bool,error){calls++;if calls==1{return true,errors.New("lost")};if calls==2{return false,errors.New("offline")};return true,nil},func(_ context.Context,d time.Duration)error{delays=append(delays,d);for _,p:=range []string{requestPath,replyPath,actionPath,actionResultPath}{if _,e:=os.Stat(p);!errors.Is(e,os.ErrNotExist){t.Fatal("stale slot",p,e)}};return nil},resetDisconnectedTask,func(){notices++})
 if err!=nil||calls!=3||notices!=2||!reflect.DeepEqual(delays,[]time.Duration{5*time.Second,10*time.Second}){t.Fatal(calls,notices,delays,err)}
}
func TestReconnectInitialFailureAndCancellation(t *testing.T){
 calls:=0
 bad:=errors.New("initial failure")
 err:=superviseTunnel(context.Background(),func(context.Context)(bool,error){calls++;return false,bad},func(context.Context,time.Duration)error{t.Fatal("unexpected retry");return nil},func()error{t.Fatal("unexpected reset");return nil},func(){t.Fatal("unexpected notice")})
 if !errors.Is(err,bad)||calls!=1{t.Fatal(calls,err)}
 ctx,cancel:=context.WithCancel(context.Background());defer cancel()
 calls=0
 err=superviseTunnel(ctx,func(context.Context)(bool,error){calls++;return true,bad},func(ctx context.Context,_ time.Duration)error{cancel();return ctx.Err()},func()error{return nil},func(){})
 if !errors.Is(err,context.Canceled)||calls!=1{t.Fatal(calls,err)}
}
func TestReconnectBudget(t *testing.T){
 calls:=0;notices:=0
 err:=superviseTunnel(context.Background(),func(context.Context)(bool,error){calls++;return true,errors.New("lost")},func(context.Context,time.Duration)error{return nil},func()error{return nil},func(){notices++})
 if err==nil||calls!=4||notices!=3{t.Fatal(calls,notices,err)}
}
