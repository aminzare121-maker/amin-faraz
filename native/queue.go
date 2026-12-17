package main
import (
 "context"
 "encoding/json"
 "errors"
 "io"
 "os"
 "regexp"
 "strconv"
 "strings"
 "sync"
 "time"
 "unicode/utf8"
 "github.com/modelcontextprotocol/go-sdk/mcp"
)
const requestPath="jarvis-request.json"
const replyPath="jarvis-reply.json"
var queueMu sync.Mutex
var idPattern=regexp.MustCompile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")
var positiveRound=regexp.MustCompile("^[1-9][0-9]*$")
var goalConversation=regexp.MustCompile(`^/(g/[A-Za-z0-9_-]+/)?c/[A-Za-z0-9_-]+/?$`)
func validConversation(path string)bool{return len(path)<=512&&goalConversation.MatchString(path)}
type Request struct {
 ID string `json:"id"`
 Text string `json:"text"`
 Kind string `json:"kind"`
 Conversation string `json:"conversation,omitempty"`
 Expires int64 `json:"expires_at_ms"`
 BootIssued int64 `json:"boot_issued_ms"`
 BootExpires int64 `json:"boot_expires_ms"`
}
type Reply struct{
 ID string `json:"id"`
 Text string `json:"text"`
 Conversation string `json:"conversation,omitempty"`
}
type QueueStatus struct{
 State string `json:"state"`
 ID string `json:"id,omitempty"`
 Text string `json:"text,omitempty"`
 Kind string `json:"kind,omitempty"`
 Conversation string `json:"conversation,omitempty"`
 Expires int64 `json:"expires_at_ms,omitempty"`
}
func readLimited(path string,v any)error{
 f,e:=os.Open(path);if e!=nil{return e};defer f.Close()
 b,e:=io.ReadAll(io.LimitReader(f,8193));if e!=nil||len(b)>8192{return errors.New("invalid slot")}
 return json.Unmarshal(b,v)
}
func bootMillis()(int64,error){
 n,e:=bootNanos();return n/1000000,e
}
func validBootWindow(issued,expires,now,max int64)bool{
 return issued>=0&&expires>issued&&expires-issued<=max&&now>=issued&&now<expires
}
func validRepairReceipt(text string)bool{
 parts:=strings.Split(text,"|")
 if len(parts)!=4||!idPattern.MatchString(parts[0])||!positiveRound.MatchString(parts[1]){return false}
 passed,e1:=strconv.Atoi(parts[2]);total,e2:=strconv.Atoi(parts[3])
 return e1==nil&&e2==nil&&passed>=0&&passed<total&&total<=16&&strconv.Itoa(passed)==parts[2]&&strconv.Itoa(total)==parts[3]
}
func loadRequest(now int64)(Request,error){
 var q Request
 boot,err:=bootMillis()
 if err!=nil{return q,errors.New("suspend-aware clock unavailable")}
 if readLimited(requestPath,&q)!=nil||!idPattern.MatchString(q.ID)||(q.Kind!="task"&&q.Kind!="secretary_review"&&q.Kind!="local_self_test"&&q.Kind!="connection_probe"&&q.Kind!="goal_project"&&q.Kind!="goal_repair")||!utf8.ValidString(q.Text)||len(q.Text)==0||len(q.Text)>2048||q.Expires<=now||q.Expires>now+300000||!validBootWindow(q.BootIssued,q.BootExpires,boot,300000){return Request{},errors.New("no valid current request")}
 if q.Kind=="local_self_test"&&(!idPattern.MatchString(q.Text)||q.Expires>now+60000||!validBootWindow(q.BootIssued,q.BootExpires,boot,60000)){return Request{},errors.New("invalid local self-test")}
 if q.Kind=="connection_probe"&&(!idPattern.MatchString(q.Text)||!validConversation(q.Conversation)||q.Expires>now+180000||!validBootWindow(q.BootIssued,q.BootExpires,boot,180000)){return Request{},errors.New("invalid bound connection probe")}
 if q.Conversation!=""&&((q.Kind!="goal_repair"&&q.Kind!="goal_project"&&q.Kind!="connection_probe")||!validConversation(q.Conversation)){return Request{},errors.New("invalid request conversation")}
 if q.Kind=="goal_repair"&&!validRepairReceipt(q.Text){return Request{},errors.New("invalid repair receipt")}
 if q.Kind=="secretary_review"&&(q.Expires>now+60000||!validBootWindow(q.BootIssued,q.BootExpires,boot,60000)){return Request{},errors.New("invalid secretary review deadline")}
 return q,nil
}
func hasReply(id string)bool{var r Reply;return readLimited(replyPath,&r)==nil&&r.ID==id}
func resultText(v QueueStatus)(*mcp.CallToolResult,QueueStatus,error){
 b,_:=json.Marshal(v);return &mcp.CallToolResult{Content:[]mcp.Content{&mcp.TextContent{Text:string(b)}}},v,nil
}
func readRequestTool(ctx context.Context,_ *mcp.CallToolRequest,_ struct{})(*mcp.CallToolResult,QueueStatus,error){
 queueMu.Lock();defer queueMu.Unlock()
 if ctx.Err()!=nil{return nil,QueueStatus{},ctx.Err()}
 q,e:=loadRequest(time.Now().UnixMilli());if e!=nil{return resultText(QueueStatus{State:"empty_or_expired"})}
 if hasReply(q.ID){return resultText(QueueStatus{State:"answered",ID:q.ID})}
 return resultText(QueueStatus{State:"pending",ID:q.ID,Text:q.Text,Kind:q.Kind,Conversation:q.Conversation,Expires:q.Expires})
}
func replyRequestTool(ctx context.Context,_ *mcp.CallToolRequest,r Reply)(*mcp.CallToolResult,QueueStatus,error){
 queueMu.Lock();defer queueMu.Unlock()
 if ctx.Err()!=nil{return nil,QueueStatus{},ctx.Err()}
 q,e:=loadRequest(time.Now().UnixMilli())
 if e!=nil||q.ID!=r.ID||!utf8.ValidString(r.Text)||len(r.Text)==0||len(r.Text)>4096{return nil,QueueStatus{},errors.New("request ID expired, missing, or invalid text")}
 if r.Conversation!=""&&((q.Kind!="goal_project"&&q.Kind!="goal_repair"&&q.Kind!="connection_probe")||!validConversation(r.Conversation)){return nil,QueueStatus{},errors.New("invalid reply conversation")}
 if q.Conversation!=""&&r.Conversation!=q.Conversation{return nil,QueueStatus{},errors.New("wrong repair conversation")}
 if hasReply(q.ID){
  var previous Reply
  if (q.Kind=="goal_project"||q.Kind=="goal_repair")&&readLimited(replyPath,&previous)==nil&&previous==r{return resultText(QueueStatus{State:"already_answered_exact",ID:q.ID})}
  return resultText(QueueStatus{State:"already_answered",ID:q.ID})
 }
 if q.Kind=="local_self_test"||q.Kind=="connection_probe"{var a DeviceActionResult;if r.Text!=q.Text||readLimited(actionResultPath,&a)!=nil||a.ID!=q.ID||a.Action!="battery"||a.State!="completed"||a.Text==""||(q.Kind=="connection_probe"&&!regexp.MustCompile(`^شارژ باتری: (100|[1-9]?[0-9])٪package main
import (
 "context"
 "encoding/json"
 "errors"
 "io"
 "os"
 "regexp"
 "strconv"
 "strings"
 "sync"
 "time"
 "unicode/utf8"
 "github.com/modelcontextprotocol/go-sdk/mcp"
)
const requestPath="jarvis-request.json"
const replyPath="jarvis-reply.json"
var queueMu sync.Mutex
var idPattern=regexp.MustCompile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")
var positiveRound=regexp.MustCompile("^[1-9][0-9]*$")
var goalConversation=regexp.MustCompile(`^/(g/[A-Za-z0-9_-]+/)?c/[A-Za-z0-9_-]+/?$`)
func validConversation(path string)bool{return len(path)<=512&&goalConversation.MatchString(path)}
type Request struct {
 ID string `json:"id"`
 Text string `json:"text"`
 Kind string `json:"kind"`
 Conversation string `json:"conversation,omitempty"`
 Expires int64 `json:"expires_at_ms"`
 BootIssued int64 `json:"boot_issued_ms"`
 BootExpires int64 `json:"boot_expires_ms"`
}
type Reply struct{
 ID string `json:"id"`
 Text string `json:"text"`
 Conversation string `json:"conversation,omitempty"`
}
type QueueStatus struct{
 State string `json:"state"`
 ID string `json:"id,omitempty"`
 Text string `json:"text,omitempty"`
 Kind string `json:"kind,omitempty"`
 Conversation string `json:"conversation,omitempty"`
 Expires int64 `json:"expires_at_ms,omitempty"`
}
func readLimited(path string,v any)error{
 f,e:=os.Open(path);if e!=nil{return e};defer f.Close()
 b,e:=io.ReadAll(io.LimitReader(f,8193));if e!=nil||len(b)>8192{return errors.New("invalid slot")}
 return json.Unmarshal(b,v)
}
func bootMillis()(int64,error){
 n,e:=bootNanos();return n/1000000,e
}
func validBootWindow(issued,expires,now,max int64)bool{
 return issued>=0&&expires>issued&&expires-issued<=max&&now>=issued&&now<expires
}
func validRepairReceipt(text string)bool{
 parts:=strings.Split(text,"|")
 if len(parts)!=4||!idPattern.MatchString(parts[0])||!positiveRound.MatchString(parts[1]){return false}
 passed,e1:=strconv.Atoi(parts[2]);total,e2:=strconv.Atoi(parts[3])
 return e1==nil&&e2==nil&&passed>=0&&passed<total&&total<=16&&strconv.Itoa(passed)==parts[2]&&strconv.Itoa(total)==parts[3]
}
func loadRequest(now int64)(Request,error){
 var q Request
 boot,err:=bootMillis()
 if err!=nil{return q,errors.New("suspend-aware clock unavailable")}
 if readLimited(requestPath,&q)!=nil||!idPattern.MatchString(q.ID)||(q.Kind!="task"&&q.Kind!="secretary_review"&&q.Kind!="local_self_test"&&q.Kind!="connection_probe"&&q.Kind!="goal_project"&&q.Kind!="goal_repair")||!utf8.ValidString(q.Text)||len(q.Text)==0||len(q.Text)>2048||q.Expires<=now||q.Expires>now+300000||!validBootWindow(q.BootIssued,q.BootExpires,boot,300000){return Request{},errors.New("no valid current request")}
 if q.Kind=="local_self_test"&&(!idPattern.MatchString(q.Text)||q.Expires>now+60000||!validBootWindow(q.BootIssued,q.BootExpires,boot,60000)){return Request{},errors.New("invalid local self-test")}
 if q.Kind=="connection_probe"&&(!idPattern.MatchString(q.Text)||!validConversation(q.Conversation)||q.Expires>now+180000||!validBootWindow(q.BootIssued,q.BootExpires,boot,180000)){return Request{},errors.New("invalid bound connection probe")}
 if q.Conversation!=""&&((q.Kind!="goal_repair"&&q.Kind!="goal_project"&&q.Kind!="connection_probe")||!validConversation(q.Conversation)){return Request{},errors.New("invalid request conversation")}
 if q.Kind=="goal_repair"&&!validRepairReceipt(q.Text){return Request{},errors.New("invalid repair receipt")}
 if q.Kind=="secretary_review"&&(q.Expires>now+60000||!validBootWindow(q.BootIssued,q.BootExpires,boot,60000)){return Request{},errors.New("invalid secretary review deadline")}
 return q,nil
}
func hasReply(id string)bool{var r Reply;return readLimited(replyPath,&r)==nil&&r.ID==id}
func resultText(v QueueStatus)(*mcp.CallToolResult,QueueStatus,error){
 b,_:=json.Marshal(v);return &mcp.CallToolResult{Content:[]mcp.Content{&mcp.TextContent{Text:string(b)}}},v,nil
}
func readRequestTool(ctx context.Context,_ *mcp.CallToolRequest,_ struct{})(*mcp.CallToolResult,QueueStatus,error){
 queueMu.Lock();defer queueMu.Unlock()
 if ctx.Err()!=nil{return nil,QueueStatus{},ctx.Err()}
 q,e:=loadRequest(time.Now().UnixMilli());if e!=nil{return resultText(QueueStatus{State:"empty_or_expired"})}
 if hasReply(q.ID){return resultText(QueueStatus{State:"answered",ID:q.ID})}
 return resultText(QueueStatus{State:"pending",ID:q.ID,Text:q.Text,Kind:q.Kind,Conversation:q.Conversation,Expires:q.Expires})
}
func replyRequestTool(ctx context.Context,_ *mcp.CallToolRequest,r Reply)(*mcp.CallToolResult,QueueStatus,error){
 queueMu.Lock();defer queueMu.Unlock()
 if ctx.Err()!=nil{return nil,QueueStatus{},ctx.Err()}
 q,e:=loadRequest(time.Now().UnixMilli())
 if e!=nil||q.ID!=r.ID||!utf8.ValidString(r.Text)||len(r.Text)==0||len(r.Text)>4096{return nil,QueueStatus{},errors.New("request ID expired, missing, or invalid text")}
 if r.Conversation!=""&&((q.Kind!="goal_project"&&q.Kind!="goal_repair"&&q.Kind!="connection_probe")||!validConversation(r.Conversation)){return nil,QueueStatus{},errors.New("invalid reply conversation")}
 if q.Conversation!=""&&r.Conversation!=q.Conversation{return nil,QueueStatus{},errors.New("wrong repair conversation")}
 if hasReply(q.ID){
  var previous Reply
  if (q.Kind=="goal_project"||q.Kind=="goal_repair")&&readLimited(replyPath,&previous)==nil&&previous==r{return resultText(QueueStatus{State:"already_answered_exact",ID:q.ID})}
  return resultText(QueueStatus{State:"already_answered",ID:q.ID})
 }
 if q.Kind=="local_self_test"||q.Kind=="connection_probe"{var a DeviceActionResult;if r.Text!=q.Text||readLimited(actionResultPath,&a)!=nil||a.ID!=q.ID||a.Action!="battery").MatchString(a.Text)){return nil,QueueStatus{},errors.New("self-test requires exact nonce and completed device action")}}
 b,e:=json.Marshal(r);if e!=nil{return nil,QueueStatus{},e}
 f,e:=os.CreateTemp(".","jarvis-reply-*.tmp");if e!=nil{return nil,QueueStatus{},e};defer os.Remove(f.Name())
 if _,e=f.Write(b);e!=nil{f.Close();return nil,QueueStatus{},e}
 if e=f.Sync();e!=nil{f.Close();return nil,QueueStatus{},e};if e=f.Close();e!=nil{return nil,QueueStatus{},e}
 q2,e:=loadRequest(time.Now().UnixMilli());if e!=nil||q2.ID!=q.ID||q2.Kind!=q.Kind||q2.Text!=q.Text||q2.Conversation!=q.Conversation||ctx.Err()!=nil{return nil,QueueStatus{},errors.New("request revoked")}
 if e=os.Rename(f.Name(),replyPath);e!=nil{return nil,QueueStatus{},e}
 return resultText(QueueStatus{State:"reply_written",ID:q.ID})
}
