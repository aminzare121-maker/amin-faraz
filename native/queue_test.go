package main
import("context";"encoding/json";"os";"strings";"testing";"time")
func testRequest(t *testing.T,id,text string)Request{
 t.Helper()
 boot,e:=bootMillis();if e!=nil{t.Fatal(e)}
 return Request{ID:id,Text:text,Kind:"task",Expires:time.Now().UnixMilli()+120000,BootIssued:boot,BootExpires:boot+120000}
}
func TestBootWindow(t *testing.T){
 if !validBootWindow(1000,2000,1999,300000){t.Fatal("valid deadline rejected")}
 for _,v:=range [][3]int64{{1000,2000,2000},{1000,2000,999},{0,0,1},{0,300001,1},{-1,100,1}}{
  if validBootWindow(v[0],v[1],v[2],300000){t.Fatal("invalid deadline accepted",v)}
 }
}
func TestQueue(t *testing.T){
 t.Chdir(t.TempDir())
 ctx:=context.Background()
 _,s,e:=readRequestTool(ctx,nil,struct{}{});if e!=nil||s.State!="empty_or_expired"{t.Fatal(s,e)}
 q:=testRequest(t,"aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa","بررسی رادار")
 b,_:=json.Marshal(q);if e=os.WriteFile(requestPath,b,0600);e!=nil{t.Fatal(e)}
 _,s,e=readRequestTool(ctx,nil,struct{}{});if e!=nil||s.State!="pending"||s.Text!=q.Text{t.Fatal(s,e)}
 if _,_,e=replyRequestTool(ctx,nil,Reply{ID:"wrong",Text:"x"});e==nil{t.Fatal("wrong ID")}
 if _,_,e=replyRequestTool(ctx,nil,Reply{ID:q.ID,Text:strings.Repeat("x",4097)});e==nil{t.Fatal("too large")}
 _,s,e=replyRequestTool(ctx,nil,Reply{ID:q.ID,Text:"پاسخ آزمایشی"});if e!=nil||s.State!="reply_written"{t.Fatal(s,e)}
 _,s,e=readRequestTool(ctx,nil,struct{}{});if e!=nil||s.State!="answered"{t.Fatal(s,e)}
 _,s,e=replyRequestTool(ctx,nil,Reply{ID:q.ID,Text:"second"});if e!=nil||s.State!="already_answered"{t.Fatal(s,e)}
 original:=q
 q.BootExpires=q.BootIssued;b,_=json.Marshal(q);if e=os.WriteFile(requestPath,b,0600);e!=nil{t.Fatal(e)}
 _,s,e=readRequestTool(ctx,nil,struct{}{});if e!=nil||s.State!="empty_or_expired"{t.Fatal("invalid boot deadline",s,e)}
 q=original
 q.Expires=time.Now().UnixMilli()-1;b,_=json.Marshal(q);os.WriteFile(requestPath,b,0600)
 _,s,e=readRequestTool(ctx,nil,struct{}{});if e!=nil||s.State!="empty_or_expired"{t.Fatal(s,e)}
 os.Remove(requestPath)
 if _,_,e=replyRequestTool(ctx,nil,Reply{ID:q.ID,Text:"revoked"});e==nil{t.Fatal("revocation")}
}

func TestSecretaryReviewCannotUseDeviceActions(t *testing.T){
 t.Chdir(t.TempDir())
 ctx:=context.Background()
 q:=testRequest(t,"aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa","متن فرضی: لطفاً ساعت مراجعه را بگویید.")
 q.Kind="secretary_review";q.Expires=time.Now().UnixMilli()+45000;q.BootExpires=q.BootIssued+45000
 b,_:=json.Marshal(q);if e:=os.WriteFile(requestPath,b,0600);e!=nil{t.Fatal(e)}
 _,s,e:=readRequestTool(ctx,nil,struct{}{});if e!=nil||s.State!="pending"||s.Kind!=q.Kind||s.Text!=q.Text{t.Fatal(s,e)}
 if _,_,e=proposeActionTool(ctx,nil,ActionArgs{ID:q.ID,Action:"battery"});e==nil{t.Fatal("caller gained device action")}
 if _,_,e=readActionTool(ctx,nil,struct{ID string `json:"id"`}{ID:q.ID});e==nil{t.Fatal("caller gained device action result")}
 _,s,e=replyRequestTool(ctx,nil,Reply{ID:q.ID,Text:"ساعت مراجعه مشخص نیست."});if e!=nil||s.State!="reply_written"{t.Fatal(s,e)}
 q.BootExpires=q.BootIssued+120000;b,_=json.Marshal(q);if e=os.WriteFile(requestPath,b,0600);e!=nil{t.Fatal(e)}
 _,s,e=readRequestTool(ctx,nil,struct{}{});if e!=nil||s.State!="empty_or_expired"{t.Fatal("excessive review lifetime accepted",s,e)}
}

func TestChatBoundConnectionProof(t *testing.T){
 t.Chdir(t.TempDir());ctx:=context.Background()
 q:=testRequest(t,"12121212-1212-1212-1212-121212121212","34343434-3434-3434-3434-343434343434");q.Kind="connection_probe";q.Conversation="/c/fixture-one"
 b,_:=json.Marshal(q);if e:=os.WriteFile(requestPath,b,0600);e!=nil{t.Fatal(e)}
 if _,r,e:=readRequestTool(ctx,nil,struct{}{});e!=nil||r.Kind!=q.Kind||r.Conversation!=q.Conversation{t.Fatal(r,e)}
 if _,_,e:=proposeActionTool(ctx,nil,ActionArgs{ID:q.ID,Action:"storage"});e==nil{t.Fatal("probe may only read battery")}
 reply:=Reply{ID:q.ID,Text:q.Text,Conversation:q.Conversation}
 if _,_,e:=replyRequestTool(ctx,nil,reply);e==nil{t.Fatal("false proof without device receipt")}
 if _,_,e:=proposeActionTool(ctx,nil,ActionArgs{ID:q.ID,Action:"battery"});e!=nil{t.Fatal(e)}
 a:=DeviceActionResult{ID:q.ID,Action:"battery",State:"completed",Text:"شارژ باتری: 75٪"}
 b,_=json.Marshal(a);if e:=os.WriteFile(actionResultPath,b,0600);e!=nil{t.Fatal(e)}
 if _,_,e:=replyRequestTool(ctx,nil,Reply{ID:q.ID,Text:"wrong",Conversation:q.Conversation});e==nil{t.Fatal("wrong nonce")}
 if _,_,e:=replyRequestTool(ctx,nil,Reply{ID:q.ID,Text:q.Text,Conversation:"/c/other"});e==nil{t.Fatal("wrong conversation")}
 if _,r,e:=replyRequestTool(ctx,nil,reply);e!=nil||r.State!="reply_written"{t.Fatal(r,e)}
 // Reconfirm the exact committed receipt, without rewriting or re-running.
 before,e:=os.ReadFile(replyPath);if e!=nil{t.Fatal(e)}
 if _,r,e:=replyRequestTool(ctx,nil,reply);e!=nil||r.State!="already_answered_exact"{t.Fatal(r,e)}
 after,e:=os.ReadFile(replyPath);if e!=nil||string(before)!=string(after){t.Fatal("receipt changed",e)}
 if _,_,e:=replyRequestTool(ctx,nil,Reply{ID:q.ID,Text:"wrong",Conversation:q.Conversation});e==nil{t.Fatal("wrong repeated nonce")}
 if e=os.Remove(actionResultPath);e!=nil{t.Fatal(e)}
 if _,_,e:=replyRequestTool(ctx,nil,reply);e==nil{t.Fatal("repeat without battery evidence")}
 if e=os.Remove(requestPath);e!=nil{t.Fatal(e)}
 if _,_,e:=replyRequestTool(ctx,nil,reply);e==nil{t.Fatal("revoked probe receipt")}
}

// Evidence for an expired test remains displayable but cannot authorize a new action.
func TestLocalSelfTestHistoricalReceipt(t *testing.T){
 t.Chdir(t.TempDir());ctx:=context.Background()
 q:=testRequest(t,"12121212-1212-1212-1212-121212121212","34343434-3434-3434-3434-343434343434")
 q.Kind="local_self_test";q.Expires=time.Now().UnixMilli()+45000;q.BootExpires=q.BootIssued+45000
 b,_:=json.Marshal(q);if e:=os.WriteFile(requestPath,b,0600);e!=nil{t.Fatal(e)}
 r:=Reply{ID:q.ID,Text:q.Text}
 if _,_,e:=replyRequestTool(ctx,nil,r);e==nil{t.Fatal("missing battery accepted")}
 a:=DeviceActionResult{ID:q.ID,Action:"battery",State:"completed",Text:"شارژ باتری: 101٪"}
 b,_=json.Marshal(a);if e:=os.WriteFile(actionResultPath,b,0600);e!=nil{t.Fatal(e)}
 if _,_,e:=replyRequestTool(ctx,nil,r);e==nil{t.Fatal("invalid battery accepted")}
 a.Text="شارژ باتری: 37٪";b,_=json.Marshal(a);if e:=os.WriteFile(actionResultPath,b,0600);e!=nil{t.Fatal(e)}
 if _,s,e:=replyRequestTool(ctx,nil,r);e!=nil||s.State!="reply_written"{t.Fatal(s,e)}
 var receipt struct{Reply;ReceiptKind string `json:"receipt_kind"`;Battery string `json:"battery"`;Recorded int64 `json:"recorded_at_ms"`}
 if e:=readLimited(replyPath,&receipt);e!=nil||receipt.Reply!=r||receipt.ReceiptKind!="local_self_test"||receipt.Battery!=a.Text||receipt.Recorded>=q.Expires||receipt.Recorded<q.Expires-60000{t.Fatal("bad receipt",receipt,e)}
 q.Expires=time.Now().UnixMilli()-1;b,_=json.Marshal(q);if e:=os.WriteFile(requestPath,b,0600);e!=nil{t.Fatal(e)}
 if _,s,e:=readRequestTool(ctx,nil,struct{}{});e!=nil||s.State!="empty_or_expired"{t.Fatal("expired task became live",s,e)}
 if _,_,e:=proposeActionTool(ctx,nil,ActionArgs{ID:q.ID,Action:"battery"});e==nil{t.Fatal("expired receipt authorized action")}
 if _,_,e:=replyRequestTool(ctx,nil,r);e==nil{t.Fatal("expired reply accepted")}
 if e:=readLimited(replyPath,&receipt);e!=nil||receipt.Battery!=a.Text{t.Fatal("historical receipt missing",e)}
}

func TestQueueEscapedTextRoundTrip(t *testing.T){
 t.Chdir(t.TempDir());ctx:=context.Background()
 q:=testRequest(t,"aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa",strings.Repeat("<",2048))
 b,e:=json.Marshal(q);if e!=nil||len(b)<=8192{t.Fatal("request fixture",len(b),e)}
 if e=os.WriteFile(requestPath,b,0600);e!=nil{t.Fatal(e)}
 if _,s,e:=readRequestTool(ctx,nil,struct{}{});e!=nil||s.Text!=q.Text||s.State!="pending"{t.Fatal("request round trip",e)}
 r:=Reply{ID:q.ID,Text:strings.Repeat("<",4096)}
 if _,s,e:=replyRequestTool(ctx,nil,r);e!=nil||s.State!="reply_written"{t.Fatal(s,e)}
 var saved Reply;if e:=readLimited(replyPath,&saved);e!=nil||saved!=r{t.Fatal("escaped reply unreadable",e)}
 if _,s,e:=readRequestTool(ctx,nil,struct{}{});e!=nil||s.State!="answered"{t.Fatal("reply lost",s,e)}
 if e:=os.WriteFile(replyPath,[]byte(strings.Repeat(" ",maxSlotBytes+1)),0600);e!=nil{t.Fatal(e)}
 if e:=readLimited(replyPath,&saved);e==nil{t.Fatal("oversized slot accepted")}
}
