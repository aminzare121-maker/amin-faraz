//go:build jarvis_emulator_fixture

package main

import (
 "context"
 "encoding/json"
 "errors"
 "net/http"
 "strings"
 "time"

 "github.com/gorilla/websocket"
)

// Only in the isolated emulator fixture. Connects to the actual production
// native listener, not an in-memory server. No external traffic or real key.
func exerciseLocal(ctx context.Context,phase string)error{
 address:="ws://"+localAddress+"/?token="+strings.Repeat("a",64)
 headers:=http.Header{"Origin":[]string{"moz-extension://01234567-89ab-cdef-0123-456789abcdef"}}
 dialer:=websocket.Dialer{HandshakeTimeout:time.Second}
 var ws *websocket.Conn
 for i:=0;i<20;i++{
  var err error
  var res *http.Response
  ws,res,err=dialer.DialContext(ctx,address,headers)
  if err==nil{break}
  if res!=nil{res.Body.Close();return err}
  select{case <-ctx.Done():return ctx.Err();case <-time.After(100*time.Millisecond):}
 }
 if ws==nil{return errors.New("native local listener unavailable")}
 defer ws.Close()
 if deadline,ok:=ctx.Deadline();ok{ws.SetReadDeadline(deadline);ws.SetWriteDeadline(deadline)}
 seq:=0
 rpc:=func(method string,params map[string]any)(map[string]any,error){
  seq++
  if err:=ws.WriteJSON(map[string]any{"jsonrpc":"2.0","id":seq,"method":method,"params":params});err!=nil{return nil,err}
  for{
   var response map[string]any
   if err:=ws.ReadJSON(&response);err!=nil{return nil,err}
   if response["id"]!=float64(seq){continue}
   result,ok:=response["result"].(map[string]any)
   if !ok||result["isError"]==true{return nil,errors.New("RPC rejected: "+method)}
   return result,nil
  }
 }
 if _,err:=rpc("initialize",map[string]any{"protocolVersion":"2025-03-26","capabilities":map[string]any{},"clientInfo":map[string]any{"name":"android-local-fixture","version":"1"}});err!=nil{return err}
 if err:=ws.WriteJSON(map[string]any{"jsonrpc":"2.0","method":"notifications/initialized"});err!=nil{return err}
 call:=func(name string,args map[string]any,out any)error{
  result,err:=rpc("tools/call",map[string]any{"name":name,"arguments":args});if err!=nil{return err}
  rows,ok:=result["content"].([]any);if !ok||len(rows)!=1{return errors.New("invalid result")}
  row,ok:=rows[0].(map[string]any);if !ok{return errors.New("invalid content")}
  text,ok:=row["text"].(string);if !ok{return errors.New("missing text")}
  return json.Unmarshal([]byte(text),out)
 }
 var q QueueStatus
 if err:=call("read_request",map[string]any{},&q);err!=nil{return err}
 expected:="آزمون محلی جارویس"
 if phase!="local"{expected="Android MCP battery fixture"}
 if q.State!="pending"||q.Text!=expected||!idPattern.MatchString(q.ID){return errors.New("fixture task mismatch")}
 if phase!="local"{
  var proposal DeviceActionResult
  if err:=call("propose_device_action",map[string]any{"id":q.ID,"action":"battery"},&proposal);err!=nil{return err}
  if proposal.ID!=q.ID||proposal.Action!="battery"||proposal.State!="awaiting_owner"{return errors.New("unexpected proposal")}
  for i:=0;i<20;i++{
   var result DeviceActionResult
   if err:=call("read_device_action_result",map[string]any{"id":q.ID},&result);err!=nil{return err}
   if result.ID!=q.ID||result.Action!="battery"{return errors.New("wrong action result identity")}
   if phase=="local_grant"&&result.State=="completed"&&strings.HasPrefix(result.Text,"شارژ باتری: "){
    var reply QueueStatus
    if err:=call("reply_request",map[string]any{"id":q.ID,"text":result.Text},&reply);err!=nil{return err}
    if reply.State!="reply_written"||reply.ID!=q.ID{return errors.New("diagnostic reply mismatch")}
    return nil
   }
   if result.State!="awaiting_owner"{return errors.New("unexpected action state")}
   if phase=="local_revoked"&&i==7{return nil}
   select{case <-ctx.Done():return ctx.Err();case <-time.After(200*time.Millisecond):}
  }
  return errors.New("automatic diagnostic was not completed")
 }
 var reply QueueStatus
 if err:=call("reply_request",map[string]any{"id":q.ID,"text":"پاسخ محلی جارویس"},&reply);err!=nil{return err}
 if reply.State!="reply_written"||reply.ID!=q.ID{return errors.New("fixture reply mismatch")}
 return nil
}
