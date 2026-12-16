//go:build jarvis_emulator_fixture

package main

import (
 "context"
 "encoding/json"
 "errors"
 "fmt"
 "os"
 "time"

 "github.com/modelcontextprotocol/go-sdk/mcp"
)

// Only built into the isolated x86_64 emulator test APK. Never opens a
// external network connection, accepts real credentials, executes commands, or accesses
// anything outside the existing private queue in the test working directory.
func main(){
 if len(os.Args)!=2 || (os.Args[1]!="propose"&&os.Args[1]!="finish"&&os.Args[1]!="local"&&os.Args[1]!="local_grant"&&os.Args[1]!="local_revoked"){
  fmt.Println("ANDROID_MCP_FIXTURE_FAILED");os.Exit(1)
 }
 ctx,cancel:=context.WithTimeout(context.Background(),12*time.Second)
 defer cancel()
 var err error
 if os.Args[1]=="local"||os.Args[1]=="local_grant"||os.Args[1]=="local_revoked"{err=exerciseLocal(ctx,os.Args[1])}else{err=exercise(ctx,os.Args[1])}
 if err!=nil{
  fmt.Println("ANDROID_MCP_FIXTURE_FAILED:",err);os.Exit(1)
 }
 fmt.Println("ANDROID_MCP_FIXTURE_"+os.Args[1]+"_PASS")
}
func exercise(ctx context.Context,phase string)error{
 st,ct:=mcp.NewInMemoryTransports()
 ss,err:=newReviewServer().Connect(ctx,st,nil);if err!=nil{return err};defer ss.Close()
 cs,err:=mcp.NewClient(&mcp.Implementation{Name:"isolated-android-fixture",Version:"1"},nil).Connect(ctx,ct,nil);if err!=nil{return err};defer cs.Close()
 call:=func(name string,args map[string]any,v any)error{
  result,e:=cs.CallTool(ctx,&mcp.CallToolParams{Name:name,Arguments:args})
  if e!=nil{return e}
  if result==nil||result.IsError||len(result.Content)!=1{return errors.New("tool rejected "+name)}
  text,ok:=result.Content[0].(*mcp.TextContent);if !ok{return errors.New("invalid result type")}
  return json.Unmarshal([]byte(text.Text),v)
 }
 var q QueueStatus
 if err=call("read_request",map[string]any{},&q);err!=nil{return err}
 if q.State!="pending"||q.Text!="Android MCP battery fixture"||!idPattern.MatchString(q.ID){return errors.New("invalid isolated fixture task")}
 var a DeviceActionResult
 if phase=="propose"{
  if err=call("propose_device_action",map[string]any{"id":q.ID,"action":"battery"},&a);err!=nil{return err}
  if a.State!="awaiting_owner"||a.ID!=q.ID||a.Action!="battery"{return errors.New("proposal mismatch")}
  return nil
 }
 if err=call("read_device_action_result",map[string]any{"id":q.ID},&a);err!=nil{return err}
 if a.State!="completed"||a.ID!=q.ID||a.Action!="battery"||a.Text==""{return errors.New("Android result not available")}
 var r QueueStatus
 if err=call("reply_request",map[string]any{"id":q.ID,"text":a.Text},&r);err!=nil{return err}
 if r.State!="reply_written"||r.ID!=q.ID{return errors.New("reply not written")}
 return nil
}
