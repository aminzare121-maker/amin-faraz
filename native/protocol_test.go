package main

import (
 "context"
 "encoding/json"
 "os"
 "testing"
 "time"

 "github.com/modelcontextprotocol/go-sdk/mcp"
)

// Real MCP SDK client/server exchange, using only local in-memory transport.
// The device response is synthetic; this does not test the hosted tunnel or a handset.
func TestMCPProtocolRoundTrip(t *testing.T) {
 t.Chdir(t.TempDir())
 ctx, cancel := context.WithTimeout(context.Background(), 15*time.Second)
 defer cancel()
 st, ct := mcp.NewInMemoryTransports()
 ss, err := newReviewServer().Connect(ctx, st, nil)
 if err != nil { t.Fatal(err) }
 defer ss.Close()
 cs, err := mcp.NewClient(&mcp.Implementation{Name:"local-acceptance", Version:"1"}, nil).Connect(ctx, ct, nil)
 if err != nil { t.Fatal(err) }
 defer cs.Close()
 tools, err := cs.ListTools(ctx, nil)
 if err != nil { t.Fatal(err) }
 expected := map[string]bool{"echo":true,"read_request":true,"reply_request":true,"propose_device_action":true,"read_device_action_result":true}
 for _, tool := range tools.Tools {
  if !expected[tool.Name] { t.Fatalf("unexpected tool: %s",tool.Name) }
  delete(expected,tool.Name)
 }
 if len(expected)!=0 { t.Fatalf("missing tools: %v",expected) }
 call := func(name string, args map[string]any, wantError bool) *mcp.CallToolResult {
  t.Helper()
  r,e:=cs.CallTool(ctx,&mcp.CallToolParams{Name:name,Arguments:args})
  if wantError {
   if e==nil && (r==nil || !r.IsError) { t.Fatalf("%s unexpectedly accepted",name) }
   return r
  }
  if e!=nil || r==nil || r.IsError { t.Fatalf("%s failed: %v %v",name,r,e) }
  return r
 }
 state := func(name string,args map[string]any,want string) map[string]any {
  t.Helper()
  r:=call(name,args,false)
  if len(r.Content)==0 { t.Fatalf("%s missing content",name) }
  body,ok:=r.Content[0].(*mcp.TextContent)
  if !ok { t.Fatalf("%s non-text content",name) }
  var obj map[string]any
  if e:=json.Unmarshal([]byte(body.Text),&obj);e!=nil { t.Fatal(e) }
  if obj["state"]!=want { t.Fatalf("%s got %v want %s",name,obj,want) }
  return obj
 }
 write := func(path string,v any) {
  t.Helper()
  b,e:=json.Marshal(v);if e!=nil { t.Fatal(e) }
  if e=os.WriteFile(path,b,0600);e!=nil { t.Fatal(e) }
 }
 empty:=map[string]any{}
 state("read_request",empty,"empty_or_expired")
 id:="aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"
 action:=map[string]any{"id":id,"action":"battery"}
 call("propose_device_action",action,true)
 q:=testRequest(t,id,"بررسی باتری")
 write(requestPath,q)
 if state("read_request",empty,"pending")["text"]!=q.Text { t.Fatal("request text mismatch") }
 call("propose_device_action",map[string]any{"id":id,"action":"shell"},true)
 state("propose_device_action",action,"awaiting_owner")
 resultArgs:=map[string]any{"id":id}
 state("read_device_action_result",resultArgs,"awaiting_owner")
 // Invalid legacy success receipt must be downgraded by the MCP server.
 write(actionResultPath,DeviceActionResult{ID:id,Action:"battery",State:"completed",Text:"synthetic"})
 state("read_device_action_result",resultArgs,"failed")
 // Valid percentage is a synthetic fixture, not a physical phone reading.
 write(actionResultPath,DeviceActionResult{ID:id,Action:"battery",State:"completed",Text:"شارژ باتری: 53٪"})
 if state("read_device_action_result",resultArgs,"completed")["text"]!="شارژ باتری: 53٪" { t.Fatal("result text mismatch") }
 reply:=map[string]any{"id":id,"text":"پاسخ آزمایشی"}
 state("reply_request",reply,"reply_written")
 state("reply_request",reply,"already_answered")
 state("read_request",empty,"answered")
 if err=os.Remove(requestPath);err!=nil { t.Fatal(err) }
 call("read_device_action_result",resultArgs,true)
 state("read_request",empty,"empty_or_expired")
 id2:="bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"
 write(requestPath,testRequest(t,id2,"بررسی اتصال"))
 state("propose_device_action",map[string]any{"id":id2,"action":"connection"},"awaiting_owner")
 call("propose_device_action",map[string]any{"id":id2,"action":"ip_address"},true)
 state("read_device_action_result",map[string]any{"id":id2},"awaiting_owner")
 write(actionResultPath,DeviceActionResult{ID:id2,Action:"connection",State:"completed",Text:"synthetic connection diagnostics"})
 if state("read_device_action_result",map[string]any{"id":id2},"completed")["text"]!="synthetic connection diagnostics"{t.Fatal("connection result mismatch")}
 id3:="dddddddd-dddd-dddd-dddd-dddddddddddd"
 nonce:="eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee"
 q3:=testRequest(t,id3,nonce);q3.Kind="local_self_test";q3.Expires=time.Now().UnixMilli()+45000;q3.BootExpires=q3.BootIssued+45000
 write(requestPath,q3)
 call("propose_device_action",map[string]any{"id":id3,"action":"storage"},true)
 call("reply_request",map[string]any{"id":id3,"text":nonce},true)
 state("propose_device_action",map[string]any{"id":id3,"action":"battery"},"awaiting_owner")
 write(actionResultPath,DeviceActionResult{ID:id3,Action:"battery",State:"completed",Text:"شارژ باتری: 75٪"})
 call("reply_request",map[string]any{"id":id3,"text":"wrong"},true)
 state("reply_request",map[string]any{"id":id3,"text":nonce},"reply_written")
}
