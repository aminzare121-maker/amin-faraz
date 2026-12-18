package main
import("context";"encoding/json";"os";"testing")
func TestDeviceAction(t *testing.T){
 t.Chdir(t.TempDir());ctx:=context.Background()
 id:="aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"
 a:=ActionArgs{ID:id,Action:"battery"}
 if _,_,e:=proposeActionTool(ctx,nil,a);e==nil{t.Fatal("unapproved task")}
 q:=testRequest(t,id,"گوشی را بررسی کن")
 b,_:=json.Marshal(q);if e:=os.WriteFile(requestPath,b,0600);e!=nil{t.Fatal(e)}
 if _,_,e:=proposeActionTool(ctx,nil,ActionArgs{ID:id,Action:"shell"});e==nil{t.Fatal("arbitrary action")}
 if _,_,e:=proposeActionTool(ctx,nil,ActionArgs{ID:"wrong",Action:"status"});e==nil{t.Fatal("wrong task")}
 _,r,e:=proposeActionTool(ctx,nil,a);if e!=nil||r.State!="awaiting_owner"{t.Fatal(r,e)}
 _,r,e=readActionTool(ctx,nil,struct{ID string `json:"id"`}{id});if e!=nil||r.State!="awaiting_owner"{t.Fatal(r,e)}
 _,r,e=proposeActionTool(ctx,nil,a);if e!=nil||r.State!="already_proposed"{t.Fatal(r,e)}
 if _,_,e=proposeActionTool(ctx,nil,ActionArgs{ID:id,Action:"storage"});e==nil{t.Fatal("second action")}
 // Synthetic result fixture only, NOT physical device evidence.
 b,_=json.Marshal(DeviceActionResult{ID:id,Action:"battery",State:"completed",Text:"synthetic"})
 if e=os.WriteFile(actionResultPath,b,0600);e!=nil{t.Fatal(e)}
 _,r,e=readActionTool(ctx,nil,struct{ID string `json:"id"`}{id});if e!=nil||r.State!="failed"{t.Fatal("unreadable battery marked completed",r,e)}
 for _,value:=range []string{"شارژ باتری: 0٪","شارژ باتری: 53٪","شارژ باتری: 100٪","شارژ باتری: 101٪","شارژ باتری: -1٪","شارژ باتری: 01٪"}{
  b,_=json.Marshal(DeviceActionResult{ID:id,Action:"battery",State:"completed",Text:value})
  if e=os.WriteFile(actionResultPath,b,0600);e!=nil{t.Fatal(e)}
  _,r,e=readActionTool(ctx,nil,struct{ID string `json:"id"`}{id})
  valid:=value=="شارژ باتری: 0٪"||value=="شارژ باتری: 53٪"||value=="شارژ باتری: 100٪"
  if e!=nil||(r.State=="completed")!=valid{t.Fatal(value,r,e)}
 }
 os.Remove(requestPath)
 if _,_,e=readActionTool(ctx,nil,struct{ID string `json:"id"`}{id});e==nil{t.Fatal("revocation")}
}

func TestSettingsActionsAreExact(t *testing.T){
 for _,a:=range []string{"open_wifi_settings","open_jarvis_settings"}{if !allowedAction(a){t.Fatal(a)}}
 for _,a:=range []string{"open_settings","open_url","change_wifi","shell","screen_capture"}{if allowedAction(a){t.Fatal(a)}}
}

func TestExtendedExactActions(t *testing.T){
 for _,a:=range []string{"diagnose","open_chatgpt","open_github","store_chatgpt","store_github"}{if !allowedAction(a){t.Fatal(a)}}
 for _,a:=range []string{"install_apk","open_any_app","click","screen_capture","shell"}{if allowedAction(a){t.Fatal(a)}}
}

func TestGoalProjectReplyOnly(t *testing.T){
 t.Chdir(t.TempDir());ctx:=context.Background()
 id:="abababab-abab-abab-abab-abababababab"
 q:=testRequest(t,id,"create local text project");q.Kind="goal_project"
 b,_:=json.Marshal(q);if e:=os.WriteFile(requestPath,b,0600);e!=nil{t.Fatal(e)}
 if _,r,e:=readRequestTool(ctx,nil,struct{}{});e!=nil||r.Kind!="goal_project"||r.ID!=id{t.Fatal(r,e)}
 if _,_,e:=proposeActionTool(ctx,nil,ActionArgs{ID:id,Action:"battery"});e==nil{t.Fatal("planner attempted device action")}
 if _,_,e:=replyRequestTool(ctx,nil,Reply{ID:"wrong",Text:"wrong"});e==nil{t.Fatal("wrong reply")}
 if _,r,e:=replyRequestTool(ctx,nil,Reply{ID:id,Text:"=== README.md ===\ntext"});e!=nil||r.State!="reply_written"{t.Fatal(r,e)}
 if _,e:=os.Stat(actionPath);!os.IsNotExist(e){t.Fatal("unexpected action file")}
}

func TestGoalRepairReceiptAndIdempotence(t *testing.T){
 t.Chdir(t.TempDir());ctx:=context.Background()
 id:="dddddddd-dddd-dddd-dddd-dddddddddddd"
 parent:="aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"
 for _,bad:=range []string{parent+"|0|0|2",parent+"|01|0|2",parent+"|-3|0|2",parent+"|1|2|2",parent+"|1|0|17",parent+"|1|-1|2",parent+"|1|01|2","other|1|0|2",parent+"|1|0|2|private text"}{
  if validRepairReceipt(bad){t.Fatal("invalid receipt accepted")}
 }
 for _,round:=range []string{"1","2","3","100","100000000000000000000000000000000000000000000000"}{
  if !validRepairReceipt(parent+"|"+round+"|0|2"){t.Fatal("valid repair round refused",round)}
 }
 q:=testRequest(t,id,parent+"|100|0|2");q.Kind="goal_repair"
 b,_:=json.Marshal(q);if e:=os.WriteFile(requestPath,b,0600);e!=nil{t.Fatal(e)}
 if _,r,e:=readRequestTool(ctx,nil,struct{}{});e!=nil||r.Kind!="goal_repair"||r.ID!=id{t.Fatal(r,e)}
 if _,_,e:=proposeActionTool(ctx,nil,ActionArgs{ID:id,Action:"battery"});e==nil{t.Fatal("repair allowed device action")}
 reply:=Reply{ID:id,Text:"=== main.js ===\nfunction solve(){return 1;}"}
 if _,r,e:=replyRequestTool(ctx,nil,reply);e!=nil||r.State!="reply_written"{t.Fatal(r,e)}
 if _,r,e:=replyRequestTool(ctx,nil,reply);e!=nil||r.State!="already_answered_exact"{t.Fatal(r,e)}
 if _,r,e:=replyRequestTool(ctx,nil,Reply{ID:id,Text:"changed"});e!=nil||r.State!="already_answered"{t.Fatal(r,e)}
 var saved Reply;if e:=readLimited(replyPath,&saved);e!=nil||saved!=reply{t.Fatal("original reply changed")}
}

func TestGoalRepairConversationOrigin(t *testing.T){
 t.Chdir(t.TempDir());ctx:=context.Background()
 id:="dddddddd-dddd-dddd-dddd-dddddddddddd";path:="/c/fixture-one"
 q:=testRequest(t,id,"aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa|4|0|2");q.Kind="goal_repair";q.Conversation=path
 b,_:=json.Marshal(q);if e:=os.WriteFile(requestPath,b,0600);e!=nil{t.Fatal(e)}
 if _,r,e:=readRequestTool(ctx,nil,struct{}{});e!=nil||r.Conversation!=path{t.Fatal(r,e)}
 if _,_,e:=replyRequestTool(ctx,nil,Reply{ID:id,Text:"source",Conversation:"/c/other"});e==nil{t.Fatal("wrong origin")}
 if _,_,e:=replyRequestTool(ctx,nil,Reply{ID:id,Text:"source"});e==nil{t.Fatal("missing origin")}
 reply:=Reply{ID:id,Text:"source",Conversation:path}
 if _,r,e:=replyRequestTool(ctx,nil,reply);e!=nil||r.State!="reply_written"{t.Fatal(r,e)}
 if _,r,e:=replyRequestTool(ctx,nil,reply);e!=nil||r.State!="already_answered_exact"{t.Fatal(r,e)}
}

func TestBoundInitialGoalOrigin(t *testing.T){
 t.Chdir(t.TempDir());ctx:=context.Background()
 id:="eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee";path:="/c/fixture-one"
 q:=testRequest(t,id,"owner approved goal");q.Kind="goal_project";q.Conversation=path
 b,_:=json.Marshal(q);if e:=os.WriteFile(requestPath,b,0600);e!=nil{t.Fatal(e)}
 if _,r,e:=readRequestTool(ctx,nil,struct{}{});e!=nil||r.Conversation!=path{t.Fatal(r,e)}
 if _,_,e:=replyRequestTool(ctx,nil,Reply{ID:id,Text:"source",Conversation:"/c/other"});e==nil{t.Fatal("wrong origin")}
 if _,r,e:=replyRequestTool(ctx,nil,Reply{ID:id,Text:"source",Conversation:path});e!=nil||r.State!="reply_written"{t.Fatal(r,e)}
}
