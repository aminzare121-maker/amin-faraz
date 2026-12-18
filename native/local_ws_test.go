package main

import (
 "context"
 "encoding/json"
 "net/http"
 "net/http/httptest"
 "os"
 "strings"
 "testing"
 "time"

 "github.com/gorilla/websocket"
)

func TestLocalWebSocketRoundTrip(t *testing.T){
 t.Chdir(t.TempDir())
 ctx,cancel:=context.WithCancel(context.Background());defer cancel()
 token:=strings.Repeat("a",64)
 const host="127.0.0.1:18765"
 handler:=localHandler(ctx,token,host,func()bool{return ctx.Err()==nil})
 srv:=httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter,r *http.Request){handler.ServeHTTP(w,r)}));defer srv.Close()
 address:="ws"+strings.TrimPrefix(srv.URL,"http")+"/?token="
 headers:=http.Header{"Origin":[]string{"moz-extension://01234567-89ab-cdef-0123-456789abcdef"},"Host":[]string{host}}
 dialer:=websocket.Dialer{HandshakeTimeout:3*time.Second}
 bad:=func(tok,origin,wantHost string){
  t.Helper()
  h:=headers.Clone();h.Set("Origin",origin);h.Set("Host",wantHost)
  ws,resp,e:=dialer.Dial(address+tok,h)
  if ws!=nil{ws.Close()}
  if e==nil||resp==nil||resp.StatusCode!=403{t.Fatalf("unauthorized upgrade: %v %v",resp,e)}
  resp.Body.Close()
 }
 bad(strings.Repeat("b",64),headers.Get("Origin"),host)
 bad(token,"https://chatgpt.com",host)
 bad(token,headers.Get("Origin"),"example.com")
 ws,_,e:=dialer.Dial(address+token,headers);if e!=nil{t.Fatal(e)};defer ws.Close()
 ws.SetReadDeadline(time.Now().Add(10*time.Second))
 send:=func(v any){t.Helper();if e:=ws.WriteJSON(v);e!=nil{t.Fatal(e)}}
 rpc:=func(id int,method string,params any)map[string]any{
  t.Helper();send(map[string]any{"jsonrpc":"2.0","id":id,"method":method,"params":params})
  for{
   var v map[string]any
   if e:=ws.ReadJSON(&v);e!=nil{t.Fatal(e)}
   if v["id"]!=float64(id){continue}
   if v["error"]!=nil{t.Fatalf("%s: %v",method,v)}
   result,ok:=v["result"].(map[string]any);if !ok{t.Fatalf("missing result: %v",v)};return result
  }
 }
 init:=rpc(1,"initialize",map[string]any{"protocolVersion":"2025-03-26","capabilities":map[string]any{},"clientInfo":map[string]any{"name":"phone-bridge-fixture","version":"1"}})
 if init["serverInfo"]==nil{t.Fatal("missing server identity")}
 send(map[string]any{"jsonrpc":"2.0","method":"notifications/initialized"})
 list:=rpc(2,"tools/list",map[string]any{})
 tools,ok:=list["tools"].([]any);if !ok||len(tools)!=5{t.Fatalf("unexpected tools %v",list)}
 call:=func(id int,name string,args map[string]any)map[string]any{
  t.Helper();r:=rpc(id,"tools/call",map[string]any{"name":name,"arguments":args})
  if r["isError"]==true{t.Fatalf("tool error %v",r)};return r
 }
 msg:="جارویس، آزمون ارتباط"
 result:=call(3,"echo",map[string]any{"message":msg})
 b,_:=json.Marshal(result);if !strings.Contains(string(b),msg){t.Fatal("echo mismatch")}
 id:="aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"
 q:=testRequest(t,id,msg);b,e=json.Marshal(q);if e!=nil{t.Fatal(e)}
 if e=os.WriteFile(requestPath,b,0600);e!=nil{t.Fatal(e)}
 result=call(4,"read_request",map[string]any{})
 b,_=json.Marshal(result);if !strings.Contains(string(b),id)||!strings.Contains(string(b),msg){t.Fatal("request mismatch")}
 // Go's JSON encoder escapes < to six bytes; logical reply is 4096 bytes.
 code:=strings.Repeat("<",4096)
 call(5,"reply_request",map[string]any{"id":id,"text":code})
 var reply Reply
 if e=readLimited(replyPath,&reply);e!=nil||reply.ID!=id||reply.Text!=code{t.Fatal("escaped reply mismatch",e)}
 result=call(6,"read_request",map[string]any{})
 b,_=json.Marshal(result);if !strings.Contains(string(b),"answered"){t.Fatal("reply slot not recognized")}
 cancel()
 if _,_,e=ws.ReadMessage();e==nil{t.Fatal("revoked socket remained open")}
 t.Log("PHONE_LOCAL_WEBSOCKET_ROUNDTRIP=PASS; synthetic request, real socket and MCP SDK")
}
