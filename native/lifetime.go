package main

import (
 "context"
 "errors"
 "math"
 "time"

 "github.com/modelcontextprotocol/go-sdk/mcp"
)

func lifetimeGuard(clock func()(int64,error),duration time.Duration)(func()bool,error){
 start,err:=clock()
 if err!=nil||start<0||duration<=0||start>math.MaxInt64-int64(duration){return nil,errors.New("invalid transport clock")}
 end:=start+int64(duration)
 return func()bool{now,e:=clock();return e==nil&&now>=start&&now<end},nil
}

// Check each RPC on receipt and before releasing a response, even if a
// suspended device has not yet run its ordinary context timeout.
func guardTool[I,O any](alive func()bool,handler func(context.Context,*mcp.CallToolRequest,I)(*mcp.CallToolResult,O,error))func(context.Context,*mcp.CallToolRequest,I)(*mcp.CallToolResult,O,error){
 return func(ctx context.Context,r *mcp.CallToolRequest,i I)(*mcp.CallToolResult,O,error){
  var zero O
  if !alive(){return nil,zero,errors.New("transport expired")}
  result,out,err:=handler(ctx,r,i)
  if !alive(){return nil,zero,errors.New("transport expired")}
  return result,out,err
 }
}
func watchLifetime(ctx context.Context,cancel context.CancelFunc,alive func()bool){
 timer:=time.NewTicker(time.Second);defer timer.Stop()
 for{select{case <-ctx.Done():return;case <-timer.C:if !alive(){cancel();return}}}
}
