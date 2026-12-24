"use strict";
let native,ws=null,ready=false,task=null,seq=0,pending=new Map(),busy=false,nativeVisible=false,bound=null,pairDeadline=0,controlsRequest=null,nativeTaskAuthorization=null;
const validPath=url=>{try{const u=new URL(url);return u.origin==="https://chatgpt.com"&&/^\/(?:g\/[a-zA-Z0-9_-]+\/)?c\/[a-zA-Z0-9_-]+\/?$/.test(u.pathname)?u.pathname:null;}catch(e){return null;}};
const notice=state=>{try{native.postMessage({state});}catch(e){}};
// An expired ordinary request is not a reason to block a fresh explicit
// connection approval. GOAL recovery is deliberately not changed.
function discardExpiredOrdinaryTask(){if(!busy&&task&&["task","connection_probe"].includes(task.kind)&&task.expires<=Date.now())task=null;}
let nativePagePath=null;
let recoveryAddress=null,recoveryTimer=null,recoveryDelay=500;
function close(recover=false){
 const keepPair=recover&&recoveryAddress&&performance.now()<pairDeadline;
 const keepGoal=keepPair&&bound?.kind==="goal_project"&&performance.now()<bound.deadline&&bound.until>Date.now();
 const old=ws;ws=null;ready=false;busy=false;controlsRequest=null;nativeTaskAuthorization=null;localTestAttempt=null;
 if(recoveryTimer!==null){clearTimeout(recoveryTimer);recoveryTimer=null;}
 if(!keepGoal)task=null;
 if(!keepPair)bound=null;
 if(!keepPair){pairDeadline=0;recoveryAddress=null;recoveryDelay=500;}
 if(old)old.close();
 for(const p of pending.values()){clearTimeout(p.timer);p.reject(new Error("closed"));}
 pending.clear();notice("disconnected");
 if(keepPair)scheduleRecovery();
}
function scheduleRecovery(){
 if(!recoveryAddress||performance.now()>=pairDeadline){close();return;}
 if(!nativeVisible||ws||recoveryTimer!==null)return;
 recoveryTimer=setTimeout(()=>{
  recoveryTimer=null;
  if(!nativeVisible)return;
  if(!recoveryAddress||performance.now()>=pairDeadline){close();return;}
  if(bound&&(performance.now()>=bound.deadline||bound.until<=Date.now())){bound=null;task=null;}
  pair(recoveryAddress,0,true);
 },recoveryDelay);
 recoveryDelay=Math.min(recoveryDelay*2,30000);
}
function rpc(method,params={}){
 if(!ws||ws.readyState!==WebSocket.OPEN)return Promise.reject(Error("closed"));
 const id=++seq;
 return new Promise((resolve,reject)=>{
  const timer=setTimeout(()=>{pending.delete(id);reject(Error("timeout"));close(true);},8000);
  pending.set(id,{resolve,reject,timer});
  try{ws.send(JSON.stringify({jsonrpc:"2.0",id,method,params}));}catch(e){clearTimeout(timer);pending.delete(id);reject(e);}
 });
}
async function call(name,args){
 const r=await rpc("tools/call",{name,arguments:args});
 if(r.isError||r.content?.length!==1||r.content[0].type!=="text")throw Error("bad result");
 return JSON.parse(r.content[0].text);
}
function pair(address,durationMs=600000,resume=false){
 if(!resume)close();
 if(typeof address!=="string"||!/^ws:\/\/127\.0\.0\.1:18765\/\?token=[0-9a-f]{64}$/.test(address)){notice("error");return;}
 recoveryAddress=address;
 if(!resume)pairDeadline=performance.now()+Math.min(86400000,Number.isFinite(durationMs)&&durationMs>0?durationMs:600000);
 let s;try{s=new WebSocket(address);}catch(e){close(true);return;}ws=s;
 s.onmessage=e=>{
  if(ws!==s)return;
  try{
   if(typeof e.data!=="string"||e.data.length>65536||new TextEncoder().encode(e.data).length>65536)throw Error("invalid frame");
   const msg=JSON.parse(e.data),p=pending.get(msg.id);
   if(!p)return;
   pending.delete(msg.id);clearTimeout(p.timer);
   if(msg.error)p.reject(Error("rejected"));else p.resolve(msg.result);
  }catch(e){close();}
 };
 s.onerror=()=>{if(ws===s){close(true);notice("error");}};
 s.onclose=()=>{if(ws===s)close(true);};
 s.onopen=async()=>{
  try{
   await rpc("initialize",{protocolVersion:"2025-03-26",capabilities:{},clientInfo:{name:"jarvis-builtin",version:"0.1.0"}});
   if(ws!==s)return;
   s.send(JSON.stringify({jsonrpc:"2.0",method:"notifications/initialized"}));
   const list=await rpc("tools/list");
   if(ws!==s)return;
   const names=list.tools.map(t=>t.name).sort().join(",");
   if(names!=="echo,propose_device_action,read_device_action_result,read_request,reply_request")throw Error("unexpected server");
   ready=true;recoveryDelay=500;notice("ready");
   if(bound?.kind==="goal_project"&&nativeVisible&&performance.now()<bound.deadline&&bound.until>Date.now())try{native.postMessage({state:"goal_session_bound",path:bound.path});}catch(e){}
  }catch(e){if(ws===s){close(true);notice("error");}}
 };
}
let nativeAttempts=0,nativeRetry=null,localTestAttempt=null;
async function localSelfTest(request){
 const validId=x=>typeof x==="string"&&/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/.test(x);
 const report=state=>{try{native.postMessage({state,request});}catch(e){}};
 // The Activity can deliver the same callback twice during a resume. A
 // duplicate must neither run the battery command nor report a false failure.
 if(localTestAttempt?.request===request&&localTestAttempt.connection===ws)return;
 if(!validId(request)||!ready||!nativeVisible||busy||performance.now()>=pairDeadline){report("self_test_fail");return;}
 const connection=ws;
 localTestAttempt={request,connection};
 const live=()=>ws===connection&&ready&&nativeVisible&&performance.now()<pairDeadline;
 busy=true;
 try{
  const q=await call("read_request",{});
  if(!live()||q.kind!=="local_self_test"||q.id!==request||q.state!=="pending"||!validId(q.text)||q.expires_at_ms<=Date.now())throw Error("invalid self test");
  const e=await rpc("tools/call",{name:"echo",arguments:{message:q.text}});
  if(!live()||e.isError||e.content?.length!==1||e.content[0].text!==q.text)throw Error("echo mismatch");
  const p=await call("propose_device_action",{id:q.id,action:"battery"});
  if(!live()||p.id!==q.id||p.action!=="battery"||!["awaiting_owner","already_proposed"].includes(p.state))throw Error("proposal");
  for(let i=0;i<20;i++){
   if(!live()||q.expires_at_ms<=Date.now())throw Error("expired");
   const r=await call("read_device_action_result",{id:q.id});
   if(!live()||r.id!==q.id||r.action!=="battery")throw Error("wrong result");
   if(r.state==="completed"){
    if(typeof r.text!=="string"||!/^شارژ باتری: (?:100|[1-9]?[0-9])٪$/.test(r.text))throw Error("invalid battery result");
    const ack=await call("reply_request",{id:q.id,text:q.text});
    if(!live()||ack.id!==q.id||ack.state!=="reply_written")throw Error("wrong reply");
    report("self_test_pass");return;
   }
   if(r.state!=="awaiting_owner")throw Error("not completed");
   await new Promise(resolve=>setTimeout(resolve,300));
  }
  throw Error("result timeout");
 }catch(e){report("self_test_fail");}
 finally{if(ws===connection)busy=false;}
}
function connectNative(){
 nativeRetry=null;
 if(native||nativeAttempts>=12)return;
 nativeAttempts++;
 const retry=()=>{if(!native&&nativeRetry===null&&nativeAttempts<12)nativeRetry=setTimeout(connectNative,Math.min(6000,750*nativeAttempts));};
 try{
  const p=browser.runtime.connectNative("jarvis_bridge");native=p;
  p.onMessage.addListener(m=>{
   if(native!==p)return;
   if(m?.op==="chat_battery_result"){
    const pending=bound?.chatBattery;
    if(nativeVisible&&pending&&pending.id===m.id&&bound.path===m.path&&
       performance.now()<pending.deadline&&Number.isInteger(m.percent)&&m.percent>=0&&m.percent<=100)
     pending.percent=m.percent;
    return;
   }
   if(m?.op==="page_scope"){
    nativePagePath=validPath("https://chatgpt.com"+m.path);
    return;
   }
   if(m?.op==="visibility"){
    nativeAttempts=0;nativeVisible=m.visible===true;
    if(!nativeVisible){controlsRequest=null;nativeTaskAuthorization=null;return;}
    // Native Activity may miss ready/disconnected while paused. Reconcile only the
    // existing socket; do not bind a chat, extend a grant, or replay a task.
    const live=ready&&ws?.readyState===WebSocket.OPEN&&performance.now()<pairDeadline;
    notice(live?"local_ready_snapshot":"local_not_ready_snapshot");
    if(!ws&&recoveryAddress)scheduleRecovery();
    return;
   }
   if(m?.op==="conversation_navigated"){
    // Native Gecko navigation is trusted only to revoke the old scope, never to grant a new one.
    if(typeof m.from!=="string"||validPath("https://chatgpt.com"+m.from)!==m.from||m.to===m.from)return;
    if(controlsRequest?.path===m.from)controlsRequest=null;
    if(nativeTaskAuthorization?.path===m.from)nativeTaskAuthorization=null;
    if(bound?.kind==="task"&&bound.path===m.from){
     if(busy||task){close();return;}
     bound=null;notice("conversation_released");
    }
    return;
   }
   if(m?.op==="pair"&&nativeVisible)pair(m.address,m.duration_ms);else if(m?.op==="disconnect")close();
   else if(m?.op==="local_self_test"){return localSelfTest(m.request);}
   else if(m?.op==="authorize_task"&&nativeVisible){
    discardExpiredOrdinaryTask();
    const idleSame=bound?.kind==="task"&&bound.path===m.path&&!task&&!busy&&bound.until>Date.now()&&performance.now()<bound.deadline;
    if(!ready||busy||bound&&!idleSame||task||performance.now()>=pairDeadline||typeof m.path!=="string"||validPath("https://chatgpt.com"+m.path)!==m.path||typeof m.request!=="string"||!/^[a-f0-9-]{36}$/.test(m.request)){
     try{native.postMessage({state:"task_authorization_rejected",request:m.request});}catch(e){}return;
    }
    nativeTaskAuthorization={path:m.path,id:m.request,deadline:performance.now()+20000};
   }
   else if(m?.op==="show_controls"&&nativeVisible){
    if(!ready||performance.now()>=pairDeadline||typeof m.path!=="string"||validPath("https://chatgpt.com"+m.path)!==m.path||typeof m.request!=="string"||!/^[a-f0-9-]{36}$/.test(m.request)){notice("select_chat");return;}
    controlsRequest={path:m.path,id:m.request,deadline:performance.now()+8000};
    // Best-effort push to the single active, exact-origin conversation. Independent polling remains the fallback.
    if(browser.tabs?.query&&browser.tabs?.sendMessage){const expected=controlsRequest;
     Promise.resolve(browser.tabs.query({active:true})).then(tabs=>{
      const exact=tabs.filter(t=>validPath(t.url)===expected.path&&Number.isInteger(t.id));
      if(exact.length===1&&controlsRequest===expected&&nativeVisible&&ready&&performance.now()<expected.deadline)return browser.tabs.sendMessage(exact[0].id,{op:"show_controls",path:expected.path},{frameId:0});
     }).catch(()=>{});
    }
   }
  });
  p.onDisconnect.addListener(()=>{
   if(native!==p)return;
   close();native=null;nativeVisible=false;nativePagePath=null;retry();
  });
 }catch(e){native=null;retry();}
}
// Allow the native delegate to be registered after a built-in extension upgrade.
nativeRetry=setTimeout(connectNative,1500);
async function readActionResult(current,connection){
 const result=await call("read_device_action_result",{id:current.id});
 if(ws!==connection||!ready||!nativeVisible||task!==current||current.expires<=Date.now()||result.id!==current.id||result.action!==current.action)return {ok:false};
 if(result.state==="expired")return {ok:true,id:current.id,action:current.action,state:"failed",text:"مهلت تأیید فرمان پایان یافت؛ اجرا تأیید نشد."};
 if(result.state==="awaiting_owner")return {ok:true,id:current.id,action:current.action,state:"awaiting_owner",text:""};
 if(!["completed","declined","failed"].includes(result.state)||typeof result.text!=="string"||new TextEncoder().encode(result.text).length>2048)return {ok:false};
 return {ok:true,id:current.id,action:current.action,state:result.state,text:result.text};
}
browser.runtime.onMessage.addListener(async(m,sender)=>{
 let path=validPath(sender.url);
 // A Gecko sender can retain its original URL after client-side navigation.
 // Accept a live content path only when the native page independently agrees.
 if(nativeVisible&&sender.id===browser.runtime.id&&sender.frameId===0&&
    typeof sender.url==="string"&&sender.url.startsWith("https://chatgpt.com/")&&
    nativePagePath&&typeof m?.pagePath==="string")path=m.pagePath===nativePagePath?nativePagePath:null;
 // Navigation to Jarvis' own local tools is not a device command or an authorization.
 // It is accepted only from the visible top-frame official conversation/home page.
 if(m?.op==="open_native_tools"||m?.op==="open_native_connection"||m?.op==="page_ui_ready"){
  if(sender.frameId!==0||!nativeVisible||!native)return {ok:false};
  let u;try{u=new URL(sender.url);}catch(e){return {ok:false};}
  if(u.origin!=="https://chatgpt.com"||(!path&&u.pathname!=="/")||u.search||u.hash)return {ok:false};
  try{native.postMessage({state:m.op,path:path||"/",entry:m.op==="page_ui_ready"&&m.entry===true});return {ok:true};}catch(e){return {ok:false};}
 }
 if(!path||sender.frameId!==0)return {ok:false};
 if(m?.op==="trace_message_shape"){
  if(!nativeVisible||bound?.kind!=="task"||bound.path!==path||bound.id!==m.sessionId||
     Date.now()>=bound.until||performance.now()>=bound.deadline||
     typeof m.trace!=="string"||!/^[a-f0-9-]{36}$/.test(m.trace)||
     typeof m.shape!=="string"||m.shape.length>900||
     !/^(?:(?:ARTICLE|SECTION|MAIN|DIV|P|SPAN|LI|OL|UL|BUTTON|BLOCKQUOTE|BODY|HTML|OTHER)(?:,(?:[0-6]=(?:user|assistant|turn|article|present)|wrap))*)(?:\/(?:ARTICLE|SECTION|MAIN|DIV|P|SPAN|LI|OL|UL|BUTTON|BLOCKQUOTE|BODY|HTML|OTHER)(?:,(?:[0-6]=(?:user|assistant|turn|article|present)|wrap))*){0,31}$/.test(m.shape))return {ok:false};
  try{native.postMessage({state:"chat_message_shape",trace:m.trace,shape:m.shape});}catch(e){return {ok:false};}
  return {ok:true};
 }
 if(m?.op==="request_chat_battery"||m?.op==="trace_chat_battery_receipt"){
  if(typeof m.trace==="string"&&/^[a-f0-9-]{36}$/.test(m.trace))try{
   native?.postMessage({state:"chat_battery_trace",stage:m.op==="request_chat_battery"?"detected":"receipt_visible",trace:m.trace});
  }catch(e){}
  if(m.op==="trace_chat_battery_receipt")return {ok:true};
 }
 // On ordinary idle navigation, revoke the conversation grant but retain the
 // already authorized local socket. Pending actions keep the prior fail-closed behavior.
 if(m?.op==="release_idle_conversation"&&bound?.kind==="task"&&m.sessionId===bound.id&&path===bound.path){
  if(busy||task){close();return {ok:true,bridgeRetained:false};}
  bound=null;controlsRequest=null;notice("conversation_released");return {ok:true,bridgeRetained:true};
 }
 if(m?.op==="stop_session"&&bound&&m.sessionId===bound.id&&path===bound.path){close();return {ok:true};}
 if(!ready||!nativeVisible)return {ok:false,reason:"local_not_ready"};
 if(performance.now()>=pairDeadline||bound&&(bound.until<=Date.now()||performance.now()>=bound.deadline)){close();return {ok:false};}
 if(m?.op==="poll_native_task"){
  const a=nativeTaskAuthorization;
  discardExpiredOrdinaryTask();
  const idleSame=bound?.kind==="task"&&bound.path===path&&!task&&!busy;
  if(!a||bound&&!idleSame||performance.now()>=a.deadline||a.path!==path)return {ok:false};
  return {ok:true,request:a.id};
 }
 if(m?.op==="poll_controls"){
  const c=controlsRequest;
  if(!c||performance.now()>=c.deadline||path!==c.path)return {ok:false};
  return {ok:true,request:c.id};
 }
 if(m?.op==="controls_opened"){
  const c=controlsRequest;
  if(!c||performance.now()>=c.deadline||path!==c.path||m.request!==c.id)return {ok:false};
  controlsRequest=null;
  try{native.postMessage({state:"controls_opened",request:c.id});}catch(e){return {ok:false};}
  return {ok:true};
 }
 // Opening the owner-selected controls must not wait for an in-flight device RPC.
 if(m?.op==="resume_task_session"){
  if(bound?.kind!=="task"||bound.path!==path||!nativeVisible||task||busy)return {ok:false};
  const remaining=Math.floor(Math.min(pairDeadline,bound.deadline)-performance.now());
  return remaining>0&&bound.until>Date.now()?{ok:true,sessionId:bound.id,until:bound.until,remaining}:{ok:false};
 }
 if(m?.op==="resume_goal_session"){
  if(!bound||bound.kind!=="goal_project"||bound.path!==path)return {ok:false};
  const remaining=Math.floor(Math.min(pairDeadline,bound.deadline)-performance.now());
  if(remaining<=0||bound.until<=Date.now())return {ok:false};
  return {ok:true,sessionId:bound.id,until:bound.until,remaining};
 }
 if(busy)return {ok:false};
 if(m?.op==="bind_session"){
  discardExpiredOrdinaryTask();
  const kind=m.kind??"task";
  const replaces=bound?.kind==="task"&&kind==="task"&&bound.path===path&&!task&&m.nativeAuthorization!==undefined;
  if(bound&&!replaces||task&&task.path!==path)return {ok:false};
  if(!["task","secretary_review","goal_project"].includes(kind))return {ok:false};
  // A native authorization is short-lived, exact-conversation, and one-use.
  if(m.nativeAuthorization!==undefined){
   const a=nativeTaskAuthorization;
   if(kind!=="task"||!a||a.id!==m.nativeAuthorization||a.path!==path||performance.now()>=a.deadline)return {ok:false};
  }
  nativeTaskAuthorization=null;
  const remaining=Math.floor(pairDeadline-performance.now());
  const duration=Math.min(remaining,kind==="secretary_review"?600000:86400000,replaces?Math.floor(Math.min(bound.until-Date.now(),bound.deadline-performance.now())):Infinity);
  if(duration<=0){close();return {ok:false};}
  bound={id:crypto.randomUUID(),path,kind,until:Date.now()+duration,deadline:performance.now()+duration,batteryMessages:new Set()};
  if(kind==="goal_project")try{native.postMessage({state:"goal_session_bound",path});}catch(e){}
  if(kind==="task")try{native.postMessage({state:"task_session_bound",path});}catch(e){}
  return {ok:true,sessionId:bound.id,until:bound.until};
 }
 if(bound&&(path!==bound.path||m?.sessionId!==bound.id))return {ok:false};
 if(m?.op==="claim_chat_battery_receipt"){
  const pending=bound?.chatBattery;
  if(bound?.kind!=="task"||bound.path!==path||bound.id!==m.sessionId||
     !pending||performance.now()>=pending.deadline||!Number.isInteger(pending.percent))return {ok:false};
  bound.chatBattery=null;
  return {ok:true,id:pending.id,percent:pending.percent,trace:pending.trace};
 }
 if(m?.op==="request_chat_battery"){
  if(bound?.kind!=="task"||bound.path!==path||bound.id!==m.sessionId||
     (bound.chatBattery&&performance.now()<bound.chatBattery.deadline)||
     typeof m.messageId!=="string"||!/^[a-f0-9-]{36}$/.test(m.messageId)||
     bound.batteryMessages.has(m.messageId)||bound.batteryMessages.size>=512)return {ok:false};
  const id=crypto.randomUUID();
  bound.chatBattery={id,trace:m.trace,deadline:Math.min(bound.deadline,performance.now()+120000)};
  try{native.postMessage({state:"chat_battery_requested",path,id,trace:m.trace});}
  catch(e){bound.chatBattery=null;return {ok:false};}
  bound.batteryMessages.add(m.messageId);
  return {ok:true,id};
 }
 const connection=ws;
 busy=true;
 try{
  if(m?.op==="claim_goal_request"){
   if(!bound||bound.kind!=="goal_project"||!task||task.path!==path||task.id!==m.id||!["goal_project","goal_repair"].includes(task.kind)||task.expires<=Date.now())return {ok:false};
   if(task.claimed)return {ok:false};
   task.claimed=true;return {ok:true};
  }
  if(m?.op==="read"){
   const q=await call("read_request",{});
   if(ws!==connection||!ready||!nativeVisible||q.state!=="pending"||!/^[a-f0-9-]{36}$/.test(q.id)||typeof q.text!=="string"||!Number.isSafeInteger(q.expires_at_ms)||q.expires_at_ms<=Date.now())return {ok:false};
   const kind=q.kind??"task";
   if(kind==="connection_probe"){
    if(!bound||bound.kind!=="task"||bound.path!==path||q.conversation!==path||!/^[a-f0-9-]{36}$/.test(q.text)||q.expires_at_ms>Date.now()+180000)return {ok:false};
   }else if(kind==="goal_repair"){
    const m=/^([a-f0-9-]{36})\|([1-9][0-9]*)\|([0-9]{1,2})\|([0-9]{1,2})$/.exec(q.text);
    if(!m||bound?.kind!=="goal_project"||(q.conversation?typeof q.conversation!=="string"||q.conversation!==path:bound.lastGoal!==m[1])||Number(m[4])<1||Number(m[4])>16||Number(m[3])>=Number(m[4]))return {ok:false};
   }else if(kind!==(bound?.kind??"task")||!["task","secretary_review","goal_project"].includes(kind)||kind==="goal_project"&&!bound)return {ok:false};
   if(kind==="goal_project"&&q.conversation&&q.conversation!==path)return {ok:false};
   if(kind==="secretary_review"&&(!bound||q.expires_at_ms>Date.now()+60000))return {ok:false};
   if(task&&task.id===q.id&&(task.path!==path||task.kind!==kind))return {ok:false};
   if(!task||task.id!==q.id)task={id:q.id,path,kind,expires:q.expires_at_ms,action:null};
   else if(["goal_project","goal_repair"].includes(kind))task.expires=q.expires_at_ms;
   return {ok:true,id:q.id,text:q.text,kind,expires:q.expires_at_ms,claimed:task.claimed===true};
  }
  if(m?.op==="device_action"&&task&&["task","connection_probe"].includes(task.kind)&&task.path===path&&task.id===m.id&&task.expires>Date.now()){
   const allowed=["status","battery","storage","connection","open_wifi_settings","open_jarvis_settings","diagnose","open_chatgpt","open_github","store_chatgpt","store_github"];
   if(!allowed.includes(m.action)||task.kind==="connection_probe"&&m.action!=="battery"||task.action&&task.action!==m.action)return {ok:false};
   const current=task;
   const proposal=await call("propose_device_action",{id:current.id,action:m.action});
   if(ws!==connection||task!==current||proposal.id!==current.id||proposal.action!==m.action||!["awaiting_owner","already_proposed"].includes(proposal.state))return {ok:false};
   current.action=m.action;
   if(!nativeVisible)return {ok:false};
   return await readActionResult(current,connection);
  }
  if(m?.op==="device_action_result"&&task&&["task","connection_probe"].includes(task.kind)&&task.path===path&&task.id===m.id&&task.action===m.action&&task.expires>Date.now()){
   return await readActionResult(task,connection);
  }
  if(m?.op==="reply"&&task&&task.path===path&&task.id===m.id&&task.expires>Date.now()&&typeof m.text==="string"&&m.text.trim()&&new TextEncoder().encode(m.text).length<=4096){
   const current=task,args={id:current.id,text:m.text};
   if(["goal_project","goal_repair","connection_probe"].includes(current.kind))args.conversation=path;
   const r=await call("reply_request",args);
   if(ws!==connection||!nativeVisible||task!==current||!(r.state==="reply_written"||["goal_project","goal_repair","connection_probe"].includes(current.kind)&&r.state==="already_answered_exact")||r.id!==current.id)return {ok:false};
   if(current.kind==="goal_project"&&bound?.kind==="goal_project")bound.lastGoal=current.id;
   if(current.kind==="connection_probe")try{native.postMessage({state:"connection_probe_pass",path,id:current.id});}catch(e){}
   task=null;return {ok:true,connectionVerified:current.kind==="connection_probe"};
  }
  return {ok:false};
 }catch(e){return {ok:false};}
 finally{if(ws===connection)busy=false;}
});
