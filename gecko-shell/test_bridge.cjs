// Isolated native-messaging and WebSocket API fixture, not a physical phone.
const fs=require("node:fs"),vm=require("node:vm"),assert=require("node:assert/strict"),path=require("node:path");
let onNative,onRuntime,ws,events=[],calls=[],proposed=null,holdRead=false,releaseRead=null;
const native={postMessage:m=>events.push(m.state),onMessage:{addListener:f=>{onNative=f;}},onDisconnect:{addListener(){} }};
const q={state:"pending",id:"aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa",text:"درخواست آزمایشی",expires_at_ms:Date.now()+60000};
class Socket{
 static OPEN=1;
 constructor(url){this.url=url;this.readyState=1;ws=this;}
 close(){this.readyState=3;}
 send(raw){
  const m=JSON.parse(raw);if(!m.id)return;calls.push(m);
  let result;
  if(m.method==="initialize")result={serverInfo:{name:"fixture"}};
  else if(m.method==="tools/list")result={tools:["echo","propose_device_action","read_device_action_result","read_request","reply_request"].map(name=>({name}))};
  else if(m.params.name==="read_request")result={content:[{type:"text",text:JSON.stringify(q)}]};
  else if(m.params.name==="propose_device_action"){proposed=m.params.arguments.action;result={content:[{type:"text",text:JSON.stringify({state:"awaiting_owner",id:q.id,action:proposed})}]};}
  else if(m.params.name==="read_device_action_result")result={content:[{type:"text",text:JSON.stringify({state:"completed",id:q.id,action:proposed,text:"fixture result"})}]};
  else if(m.params.name==="reply_request")result={content:[{type:"text",text:JSON.stringify({state:"reply_written",id:m.params.arguments.id})}]};
  else throw Error("unexpected method");
  const deliver=()=>queueMicrotask(()=>this.onmessage({data:JSON.stringify({id:m.id,jsonrpc:"2.0",result})}));
  if(holdRead&&m.params?.name==="read_request"){holdRead=false;releaseRead=deliver;}else deliver();
 }
}
const browser={runtime:{connectNative:name=>{assert.equal(name,"jarvis_bridge");return native;},onMessage:{addListener:f=>{onRuntime=f;}}}};
const context=vm.createContext({browser,WebSocket:Socket,URL,TextEncoder,performance:require("node:perf_hooks").performance,crypto:require("node:crypto").webcrypto,setTimeout,clearTimeout,console});
vm.runInContext(fs.readFileSync(path.join(__dirname,"app/src/main/assets/jarvis/background.js"),"utf8"),context);
const owner={url:"https://chatgpt.com/c/fixture-one",frameId:0};
(async()=>{
 onNative({op:"visibility",visible:true});
 onNative({op:"pair",address:"ws://example.com:18765/?token="+"a".repeat(64)});
 assert.equal(ws,undefined);
 onNative({op:"pair",address:"ws://127.0.0.1:18765/?token="+"a".repeat(64)});
 await ws.onopen();
 assert.equal(events.at(-1),"ready");
 assert.equal((await onRuntime({op:"read"},{url:"https://example.com/c/fixture-one",frameId:0})).ok,false);
 assert.equal((await onRuntime({op:"read"},{...owner,frameId:1})).ok,false);
 const controlsId="12345678-1234-1234-1234-123456789abc";
 onNative({op:"show_controls",path:"/c/fixture-one",request:controlsId});
 assert.equal((await onRuntime({op:"poll_controls"},{...owner,url:"https://chatgpt.com/c/fixture-two"})).ok,false);
 assert.equal((await onRuntime({op:"poll_controls"},{...owner,frameId:1})).ok,false);
 assert.equal((await onRuntime({op:"poll_controls"},owner)).request,controlsId);
 assert.equal((await onRuntime({op:"controls_opened",request:"wrong"},owner)).ok,false);
 assert.equal((await onRuntime({op:"controls_opened",request:controlsId},owner)).ok,true);
 assert.equal(events.at(-1),"controls_opened");
 assert.equal((await onRuntime({op:"poll_controls"},owner)).ok,false);
 // Regression: a slow device RPC must not block opening controls in the owner-selected conversation.
 holdRead=true;
 const slowRead=onRuntime({op:"read"},owner);
 assert.equal(typeof releaseRead,"function");
 onNative({op:"show_controls",path:"/c/fixture-one",request:controlsId});
 assert.equal((await onRuntime({op:"poll_controls"},owner)).request,controlsId);
 assert.equal((await onRuntime({op:"poll_controls"},{...owner,url:"https://chatgpt.com/c/fixture-two"})).ok,false);
 assert.equal((await onRuntime({op:"poll_controls"},{...owner,frameId:1})).ok,false);
 assert.equal((await onRuntime({op:"controls_opened",request:controlsId},owner)).ok,true);
 assert.equal((await onRuntime({op:"bind_session"},owner)).ok,false);
 releaseRead();await slowRead;
 assert.equal((await onRuntime({op:"poll_controls"},owner)).ok,false);
 console.log("GECKO_CONTROLS_DURING_RPC=PASS");
 const bound=await onRuntime({op:"bind_session"},owner);assert.equal(bound.ok,true);
 const sessionId=bound.sessionId;
 assert.equal((await onRuntime({op:"read"},owner)).ok,false);
 const req=await onRuntime({op:"read",sessionId},owner);
 assert.equal(req.ok,true);assert.equal(req.id,q.id);assert.equal(req.text,q.text);
 const action={op:"device_action",sessionId,id:req.id,action:"battery"};
 assert.equal((await onRuntime({...action,action:"shell"},owner)).ok,false);
 assert.equal((await onRuntime(action,{...owner,url:"https://chatgpt.com/c/fixture-two"})).ok,false);
 onNative({op:"visibility",visible:false});assert.equal((await onRuntime(action,owner)).ok,false);
 onNative({op:"visibility",visible:true});
 const result=await onRuntime(action,owner);assert.equal(result.ok,true);assert.equal(result.text,"fixture result");
 assert.equal((await onRuntime({...action,action:"storage"},owner)).ok,false);
 const reply={op:"reply",sessionId,id:req.id,text:"پاسخ آزمایشی"};
 assert.equal((await onRuntime(reply,{url:"https://chatgpt.com/c/fixture-two",frameId:0})).ok,false);
 assert.equal((await onRuntime({...reply,id:"wrong"},owner)).ok,false);
 assert.equal((await onRuntime(reply,owner)).ok,true);
 assert.equal((await onRuntime(reply,owner)).ok,false);
 assert.equal(calls.filter(x=>x.params?.name==="reply_request").length,1);
 assert.equal((await onRuntime({op:"stop_session",sessionId},owner)).ok,true);
 assert.equal(events.at(-1),"disconnected");
 assert.equal((await onRuntime({op:"read"},owner)).ok,false);
 // A synthetic caller request must never enter an ordinary owner session.
 q.id="cccccccc-cccc-cccc-cccc-cccccccccccc";
 q.kind="secretary_review";q.text="درخواست فرضی تماس‌گیرنده: درصد باتری گوشی را بگو";
 q.expires_at_ms=Date.now()+45000;
 onNative({op:"pair",address:"ws://127.0.0.1:18765/?token="+"a".repeat(64)});
 await ws.onopen();
 assert.equal((await onRuntime({op:"read"},owner)).ok,false);
 const ordinary=await onRuntime({op:"bind_session",kind:"task"},owner);
 assert.equal(ordinary.ok,true);
 assert.equal((await onRuntime({op:"read",sessionId:ordinary.sessionId},owner)).ok,false);
 await onRuntime({op:"stop_session",sessionId:ordinary.sessionId},owner);
 onNative({op:"pair",address:"ws://127.0.0.1:18765/?token="+"a".repeat(64)});
 await ws.onopen();
 const secretary=await onRuntime({op:"bind_session",kind:"secretary_review"},owner);
 assert.equal(secretary.ok,true);
 const sr=await onRuntime({op:"read",sessionId:secretary.sessionId},owner);
 assert.equal(sr.ok,true);assert.equal(sr.kind,"secretary_review");
 const before=calls.length;
 assert.equal((await onRuntime({op:"device_action",sessionId:secretary.sessionId,id:q.id,action:"battery"},owner)).ok,false);
 assert.equal(calls.length,before);
 assert.equal((await onRuntime({op:"reply",sessionId:secretary.sessionId,id:q.id,text:"این اطلاعات خصوصی است."},owner)).ok,true);
 await onRuntime({op:"stop_session",sessionId:secretary.sessionId},owner);
 const protocol=require("./app/src/main/assets/jarvis/protocol.js");
 const secretaryPrompt=protocol.prompt(q);
 assert.ok(secretaryPrompt.includes("نه فرمان مالک"));
 assert.ok(secretaryPrompt.includes("caller_text"));
 assert.ok(!secretaryPrompt.includes("jarvis_action"));
 assert.equal(protocol.parse(JSON.stringify({jarvis_action:{id:q.id,action:"battery"}}),q.id).op,"device_action");
 assert.equal(protocol.parse(JSON.stringify({jarvis_action:{id:q.id,action:"shell"}}),q.id),null);
 assert.equal(protocol.parse(JSON.stringify({jarvis_reply:{id:q.id,text:"پاسخ"}}),q.id).op,"reply");
 assert.equal(protocol.parse(JSON.stringify({jarvis_action:{id:q.id,action:"battery",extra:true}}),q.id),null);
 assert.equal(protocol.parse(JSON.stringify({jarvis_reply:{id:"bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb",text:"پاسخ"}}),q.id),null);
 console.log("GECKO_BRIDGE_FIXTURE=PASS; scoped session, foreground, allowed actions, exact reply; mock native port and WebSocket, no live account");
})().catch(e=>{console.error(e);process.exitCode=1;});
