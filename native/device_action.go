package main
import (
 "context"
 "encoding/json"
 "errors"
 "os"
 "regexp"
 "time"
 "unicode/utf8"
 "github.com/modelcontextprotocol/go-sdk/mcp"
)
const actionPath="jarvis-action.json"
const actionResultPath="jarvis-action-result.json"
type ActionArgs struct{ID string `json:"id"`; Action string `json:"action"`}
type ActionProposal struct{
 ID string `json:"id"`
 Action string `json:"action"`
 Expires int64 `json:"expires_at_ms"`
 BootIssued int64 `json:"boot_issued_ms"`
 BootExpires int64 `json:"boot_expires_ms"`
}
type DeviceActionResult struct{
 ID string `json:"id"`
 Action string `json:"action"`
 State string `json:"state"`
 Text string `json:"text,omitempty"`
}
func actionKindAllowed(kind,action string)bool{return kind=="task"||((kind=="local_self_test"||kind=="connection_probe")&&action=="battery")}
func allowedAction(a string)bool{return a=="status"||a=="battery"||a=="storage"||a=="connection"||a=="open_wifi_settings"||a=="open_jarvis_settings"||a=="diagnose"||a=="open_chatgpt"||a=="open_github"||a=="store_chatgpt"||a=="store_github"}
func actionResult(v DeviceActionResult)(*mcp.CallToolResult,DeviceActionResult,error){
 b,e:=json.Marshal(v);if e!=nil{return nil,DeviceActionResult{},e}
 return &mcp.CallToolResult{Content:[]mcp.Content{&mcp.TextContent{Text:string(b)}}},v,nil
}
func atomicSlot(path string,v any,stillValid func()bool)error{
 b,e:=json.Marshal(v);if e!=nil{return e}
 f,e:=os.CreateTemp(".","jarvis-action-*.tmp");if e!=nil{return e}
 defer os.Remove(f.Name())
 if _,e=f.Write(b);e!=nil{f.Close();return e}
 if e=f.Sync();e!=nil{f.Close();return e}
 if e=f.Close();e!=nil{return e}
 if !stillValid(){return errors.New("request revoked")}
 return os.Rename(f.Name(),path)
}
func proposeActionTool(ctx context.Context,_ *mcp.CallToolRequest,a ActionArgs)(*mcp.CallToolResult,DeviceActionResult,error){
 queueMu.Lock();defer queueMu.Unlock()
 now:=time.Now().UnixMilli()
 q,e:=loadRequest(now)
 if ctx.Err()!=nil||e!=nil||q.ID!=a.ID||!actionKindAllowed(q.Kind,a.Action)||hasReply(q.ID)||!allowedAction(a.Action){return nil,DeviceActionResult{},errors.New("only an active owner task and an explicitly allowed action")}
 var prev ActionProposal
 if readLimited(actionPath,&prev)==nil&&prev.ID==q.ID{
  if prev.Action!=a.Action{return nil,DeviceActionResult{},errors.New("one action per task")}
  return actionResult(DeviceActionResult{ID:q.ID,Action:prev.Action,State:"already_proposed"})
 }
 boot,e:=bootMillis();if e!=nil{return nil,DeviceActionResult{},e}
 expiry:=now+60000;if q.Expires<expiry{expiry=q.Expires}
 bootExpiry:=boot+60000;if q.BootExpires<bootExpiry{bootExpiry=q.BootExpires}
 if !validBootWindow(boot,bootExpiry,boot,60000){return nil,DeviceActionResult{},errors.New("task expired")}
 proposal:=ActionProposal{ID:q.ID,Action:a.Action,Expires:expiry,BootIssued:boot,BootExpires:bootExpiry}
 e=atomicSlot(actionPath,proposal,func()bool{
  current,e:=loadRequest(time.Now().UnixMilli())
  return e==nil&&current.ID==q.ID&&actionKindAllowed(current.Kind,a.Action)&&!hasReply(q.ID)&&ctx.Err()==nil
 })
 if e!=nil{return nil,DeviceActionResult{},e}
 return actionResult(DeviceActionResult{ID:q.ID,Action:a.Action,State:"awaiting_owner"})
}
func readActionTool(ctx context.Context,_ *mcp.CallToolRequest,a struct{ID string `json:"id"`})(*mcp.CallToolResult,DeviceActionResult,error){
 queueMu.Lock();defer queueMu.Unlock()
 q,e:=loadRequest(time.Now().UnixMilli())
 if ctx.Err()!=nil||e!=nil||q.ID!=a.ID||(q.Kind!="task"&&q.Kind!="local_self_test"&&q.Kind!="connection_probe"){return nil,DeviceActionResult{},errors.New("task not current")}
 var p ActionProposal
 if readLimited(actionPath,&p)!=nil||p.ID!=q.ID||!allowedAction(p.Action)||!actionKindAllowed(q.Kind,p.Action){return actionResult(DeviceActionResult{ID:q.ID,State:"not_proposed"})}
 var r DeviceActionResult
 if readLimited(actionResultPath,&r)==nil&&r.ID==p.ID&&r.Action==p.Action&&utf8.ValidString(r.Text)&&len(r.Text)<=2048&&(r.State=="completed"||r.State=="declined"||r.State=="failed"){
  if r.Action=="battery"&&r.State=="completed"&&!regexp.MustCompile("^شارژ باتری: (100|[1-9]?[0-9])٪$").MatchString(r.Text){
   r.State="failed";r.Text="درصد باتری قابل خواندن نیست."
  }
  return actionResult(r)
 }
 boot,e:=bootMillis()
 state:="awaiting_owner";if e!=nil||p.Expires<=time.Now().UnixMilli()||!validBootWindow(p.BootIssued,p.BootExpires,boot,60000)||p.BootExpires>q.BootExpires{state="expired"}
 return actionResult(DeviceActionResult{ID:q.ID,Action:p.Action,State:state})
}
