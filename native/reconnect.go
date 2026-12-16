package main

import (
 "context"
 "errors"
 "os"
 "time"
)

// Retry only after a previously established session fails. The original owner
// deadline is never extended; no failed first-time credentials are retried.
func superviseTunnel(ctx context.Context,run func(context.Context)(bool,error),wait func(context.Context,time.Duration)error,reset func()error,notify func())error {
 established:=false
 for attempt:=0;attempt<=3;attempt++ {
  if ctx.Err()!=nil{return ctx.Err()}
  ready,err:=run(ctx)
  if ctx.Err()!=nil{return ctx.Err()}
  established=established||ready
  if err==nil{return nil}
  if !established||attempt==3{return err}
  if err=reset();err!=nil{return err}
  notify()
  if err=wait(ctx,time.Duration(5*(1<<attempt))*time.Second);err!=nil{return err}
 }
 return errors.New("retry budget exhausted")
}
func waitRetry(ctx context.Context,d time.Duration)error{
 timer:=time.NewTimer(d);defer timer.Stop()
 select{case <-ctx.Done():return ctx.Err();case <-timer.C:return nil}
}
func resetDisconnectedTask()error{
 queueMu.Lock();defer queueMu.Unlock()
 for _,p:=range []string{requestPath,replyPath,actionPath,actionResultPath}{
  if err:=os.Remove(p);err!=nil&&!errors.Is(err,os.ErrNotExist){return err}
 }
 return nil
}
