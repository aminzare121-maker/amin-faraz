package main

import("context";"errors";"testing";"time";"github.com/modelcontextprotocol/go-sdk/mcp")

func TestSuspendAwareLifetimeGuard(t *testing.T){
 now:=int64(time.Second);failed:=false
 clock:=func()(int64,error){if failed{return 0,errors.New("clock failed")};return now,nil}
 alive,err:=lifetimeGuard(clock,10*time.Minute);if err!=nil||!alive(){t.Fatal("initial")}
 now+=int64(10*time.Minute)-1;if !alive(){t.Fatal("early expiry")}
 now++;if alive(){t.Fatal("suspend elapsed time ignored")}
 now=0;if alive(){t.Fatal("clock rollback accepted")}
 failed=true;if alive(){t.Fatal("failed clock accepted")}
}
func TestExpiredToolGuard(t *testing.T){
 alive:=true;calls:=0
 handle:=guardTool(func()bool{return alive},func(context.Context,*mcp.CallToolRequest,struct{})(*mcp.CallToolResult,string,error){calls++;return &mcp.CallToolResult{},"result",nil})
 if _,out,err:=handle(context.Background(),nil,struct{}{});err!=nil||out!="result"{t.Fatal("valid rejected")}
 alive=false
 if _,_,err:=handle(context.Background(),nil,struct{}{});err==nil||calls!=1{t.Fatal("expired accepted")}
 alive=true
 late:=guardTool(func()bool{return alive},func(context.Context,*mcp.CallToolRequest,struct{})(*mcp.CallToolResult,string,error){alive=false;return &mcp.CallToolResult{},"secret",nil})
 if r,out,err:=late(context.Background(),nil,struct{}{});err==nil||r!=nil||out!=""{t.Fatal("late result released")}
}
