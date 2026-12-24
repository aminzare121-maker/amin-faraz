"use strict";
// Explicit, time-limited consent for the visible, selected conversation.
// No cookies, credentials, private API endpoints, or arbitrary commands.
(()=>{
 let current=null,session=null,busy=false,resuming=false,pageActive=true,scopeGeneration=0;
 const attempted=new Set();
 const host=document.createElement("div");
 host.style.cssText="position:fixed;right:8px;top:80px;z-index:2147483647;display:none";
 let entry=null,controlsPath=null,controlPolling=false;
 const showControls=()=>{
  if(!visible()&&!(ordinaryPage()&&path()==="/"))return false;
  if(!host.isConnected)document.documentElement.append(host);
  controlsPath=path();host.style.display="block";
  if(entry?.isConnected){
   const r=entry.getBoundingClientRect();
   host.style.right=Math.max(8,Math.min(innerWidth-16,innerWidth-r.right))+"px";
   host.style.top=Math.max(8,Math.min(innerHeight-160,r.bottom+6))+"px";
   entry.setAttribute("aria-expanded","true");
  }
  return host.isConnected&&host.style.display==="block";
 };
 const hideControls=()=>{controlsPath=null;host.style.display="none";if(entry)entry.setAttribute("aria-expanded","false");};
 const root=host.attachShadow({mode:"closed"});
 const wrap=document.createElement("div");wrap.style.cssText="background:#fff;color:#111;border:1px solid #555;border-radius:8px;padding:6px;max-width:min(280px,calc(100vw - 24px));max-height:70vh;overflow:auto;box-shadow:0 6px 24px #0003;font:14px sans-serif;direction:rtl";
 const brand=document.createElement("strong");brand.textContent="JARVIS AMIN";brand.style.cssText="display:block;direction:ltr;font-size:15px;margin:3px 4px 8px";wrap.append(brand);
 const status=document.createElement("div");status.textContent="آماده اتصال گفتگو";
 function button(label,fn){const b=document.createElement("button");b.type="button";b.textContent=label;b.style.cssText="display:block;margin:4px;padding:6px";b.addEventListener("click",e=>{if(e.isTrusted)fn();});wrap.append(b);return b;}
 function path(){return location.pathname;}
 function post(message){return browser.runtime.sendMessage({...message,pagePath:path()});}
 function chatPath(){return location.origin==="https://chatgpt.com"&&/^\/(?:g\/[a-zA-Z0-9_-]+\/)?c\/[a-zA-Z0-9_-]+\/?$/.test(path());}
 function visible(){return pageActive&&document.visibilityState==="visible"&&chatPath();}
 function brandConversationHeader(){
  // Exact origin and ordinary composer only: never rename sign-in, messages,
  // account, billing, security disclosures, or model identities.
  if(location.origin!=="https://chatgpt.com"||document.visibilityState!=="visible"||(!chatPath()&&path()!=="/")||!uiComposer())return;
  const header=document.querySelector("header");
  for(const node of (header?.querySelectorAll("h1,h2,[data-testid='conversation-title'],[data-testid='model-switcher-dropdown-button'] span")||[])){
   if(node.childElementCount===0&&node.textContent.trim()==="ChatGPT"&&node.firstChild?.nodeType===3&&node.childNodes.length===1){
    // Replace only the label's existing text node. No moving, inserting, or styling web controls.
    node.firstChild.nodeValue="JARVIS AMIN";
   }
  }
  if(document.title==="ChatGPT")document.title="JARVIS AMIN";
  // Only exact composer labels, never a draft, user messages or account/security fields.
  const input=uiComposer();
  const labels=new Map([["Ask ChatGPT","Ask JARVIS AMIN"],["از ChatGPT بپرس","از JARVIS AMIN بپرس"],["بپرس از ChatGPT","از JARVIS AMIN بپرس"],["Ask ChatGPT anything","Ask JARVIS AMIN anything"],["از ChatGPT سؤال بپرس","از JARVIS AMIN سؤال بپرس"]]);
  for(const n of [input,...input.querySelectorAll("[data-placeholder],[placeholder],[aria-placeholder]")]){
   for(const attr of ["data-placeholder","placeholder","aria-placeholder","aria-label"]){
    const value=n.getAttribute(attr);if(value==null)continue;
    const clean=value.replace(/[\u200e\u200f\u2066-\u2069]/g,"").trim();
    if(labels.has(clean))n.setAttribute(attr,labels.get(clean));
   }
  }
  // Retain the warning and identify the upstream service.
  for(const area of document.querySelectorAll("footer,[data-testid='disclaimer']")){
   for(const node of [area,...area.querySelectorAll("span,p,div")]){
    if(node.childElementCount!==0||node.childNodes.length!==1||node.firstChild?.nodeType!==3)continue;
    const value=node.textContent.trim();
    if(/^ChatGPT can make mistakes\b/.test(value))node.firstChild.nodeValue=value.replace("ChatGPT","JARVIS AMIN (powered by ChatGPT)");
    else if(/^ChatGPT\s+ممکن است اشتباه کند/.test(value))node.firstChild.nodeValue=value.replace("ChatGPT","JARVIS AMIN (با استفاده از ChatGPT)");
   }
  }
 }
 // One clearly independent Jarvis entry, alongside an existing official Apps/Plugins control.
 // Never replace, move, or click the site's controls. If the Apps control is not visible,
 // attach beside the existing composer tools button, not an arbitrary message or account control.
 function uiComposer(){
  const nodes=[...new Set(document.querySelectorAll("#prompt-textarea,textarea[data-testid='prompt-textarea'],[contenteditable='true'][data-testid='prompt-textarea']"))].filter(n=>n.getBoundingClientRect().width>0&&n.getBoundingClientRect().height>0&&(n.isContentEditable||n.tagName==="TEXTAREA"));
  return nodes.length===1?nodes[0]:null;
 }
 function ordinaryPage(){return location.origin==="https://chatgpt.com"&&document.visibilityState==="visible"&&(chatPath()||path()==="/")&&!!uiComposer();}
 function findPluginAnchor(){
  const shown=n=>n?.isConnected&&n.getBoundingClientRect().width>0&&n.getBoundingClientRect().height>0;
  const labels=new Set(["apps","plugins","افزونه‌ها","افزونه ها","برنامه‌ها","برنامه ها"]);
  const nav=Array.from(document.querySelectorAll("nav a[href],nav button,aside a[href],aside button,[role='navigation'] a[href],[role='navigation'] button"));
  const apps=nav.filter(n=>shown(n)&&(labels.has((n.getAttribute("aria-label")||n.textContent||"").trim().toLowerCase())||["/apps","/plugins"].includes(n.getAttribute("href"))));
  if(apps.length===1)return apps[0];
  const plus=Array.from(document.querySelectorAll("#composer-plus-btn,button[data-testid='composer-plus-btn'],button[data-testid='composer-attachments-button'],button[data-testid='composer-add-button']"));
  const unique=[...new Set(plus)].filter(shown);
  if(unique.length===1)return unique[0];
  const form=uiComposer()?.closest("form,[data-testid='composer']");
  if(!form)return null;
  const toolLabels=new Set(["add files and more","add files","attach files","tools","افزودن فایل","افزودن فایل و موارد دیگر","افزودن فایل‌ها و موارد دیگر","افزودن فایل ها و موارد دیگر","ابزارها","پیوست فایل"]);
  const candidates=Array.from(form.querySelectorAll("button[aria-label],button[title]")).filter(n=>shown(n)&&toolLabels.has((n.getAttribute("aria-label")||n.getAttribute("title")||"").trim().toLowerCase()));
  return candidates.length===1?candidates[0]:null;
 }
 function syncPluginEntry(){
  const keepPanel=visible()&&controlsPath===path();
  if(!ordinaryPage()){entry?.remove();entry=null;if(!keepPanel)hideControls();return;}
  const anchor=findPluginAnchor();
  if(!anchor){entry?.remove();entry=null;if(!keepPanel)hideControls();return;}
  if(!entry){
   entry=document.createElement("button");entry.type="button";entry.id="jarvis-amin-plugin-entry";
   entry.textContent="افزونه جارویس";
   entry.setAttribute("aria-label","افزونه جارویس — امکانات مستقل JARVIS AMIN");
   entry.setAttribute("aria-expanded","false");
   entry.style.cssText="font:inherit;color:inherit;background:transparent;border:1px solid currentColor;border-radius:12px;padding:4px 8px;cursor:pointer;white-space:nowrap;flex-shrink:0";
   entry.addEventListener("click",e=>{if(!e.isTrusted||!ordinaryPage())return;e.preventDefault();e.stopPropagation();if(host.style.display==="none")showControls();else hideControls();});
  }
  if(anchor.nextElementSibling!==entry)anchor.insertAdjacentElement("afterend",entry);
 }
 function valid(q){return q&&q.path===path()&&q.expires>Date.now();}
 function auto(){return session&&session.path===path()&&session.until>Date.now()&&session.deadline>performance.now();}
 const ownerRole='[data-message-author-role="user"]';
 const ownerTurn='[data-testid^="conversation-turn-"][data-turn="user"]';
 function latestOwnerMessage(){
  const candidates=document.querySelectorAll(ownerRole+","+ownerTurn);
  return Array.from(candidates).at(-1)||null;
 }
 function ownerMessageId(node){
  const message=node?.closest("[data-message-id]")??node?.querySelector(ownerRole+"[data-message-id]");
  if(message)return message.getAttribute("data-message-id");
  return node?.closest(ownerTurn)?.getAttribute("data-turn-id")??null;
 }
 function ownerMessageText(node){
  if(!node)return "";
  if(node.matches(ownerRole))return node.innerText||"";
  const bodies=node.querySelectorAll(ownerRole);
  if(bodies.length===1)return bodies[0].innerText||"";
  if(bodies.length>1)return "";
  const text=node.querySelectorAll(".whitespace-pre-wrap");
  return text.length===1?text[0].innerText||"":"";
 }
 function latest(){return Array.from(document.querySelectorAll('[data-message-author-role="assistant"]')).at(-1)||null;}
 function generation(){return !!document.querySelector('[data-testid="stop-button"],[data-testid="stop-generating-button"]');}
 function composer(){const b=uiComposer();return b&&!b.disabled&&!b.readOnly?b:null;}
 function draftText(b){return b?(b.tagName==="TEXTAREA"?b.value:b.innerText||"").trim():"";}
 // Diagnose only local UI availability in the already selected chat. This
 // never claims a request, reads a draft into telemetry, or retries a send.
 function composerGate(){
  if(!visible())return "conversation_not_visible";
  if(generation())return "conversation_busy";
  const input=composer();
  if(!input)return "composer_unavailable";
  if(draftText(input))return "owner_draft";
  return "ready";
 }
 function connectionStatus(){
  if(!auto())return "نشست مجاز این گفتگو فعال نیست؛ اتصال واقعی هنوز تأیید نشده.";
  const gate=composerGate();
  if(gate==="conversation_not_visible")return "همین گفت‌وگو را در نمای اصلی باز کنید.";
  if(gate==="conversation_busy")return "پاسخ ChatGPT هنوز در حال تولید است؛ ارسال تازه انجام نمی‌شود.";
  if(gate==="composer_unavailable")return "کادر ارسال این گفتگو در دسترس نیست؛ درخواست ارسال نشده.";
  if(gate==="owner_draft")return "متن ارسال‌نشده در کادر هست؛ جارویس آن را نمی‌خواند، تغییر نمی‌دهد یا ارسال نمی‌کند.";
  if(current&&valid(current))return "منتظر رسید همین درخواست هستیم؛ بدون رسید، اتصال تأیید نشده.";
  return "نشست همین گفتگو مجاز و کادر خالی است؛ آزمون باتری هنوز تأیید نشده.";
 }
 async function put(text,submit,eligible){
  if(!eligible()||!visible()||generation())return false;
  const b=composer(),grant=session,before=path();if(!b||draftText(b))return false;
  b.focus();
  document.execCommand("insertText",false,text);
  if(draftText(b)!==text.trim()||!eligible())return false;
  if(submit&&auto()){
   // React may update the send control after the input event, not in the
   // same JavaScript turn. Wait for that update, never click a different draft.
   for(let i=0;i<20;i++){
    if(!eligible()||!visible()||session!==grant||!auto()||path()!==before||composer()!==b||draftText(b)!==text.trim()||generation()){
     status.textContent="ارسال متوقف شد؛ متن ارسال‌نشده در کادر را بررسی کن.";return false;
    }
    const buttons=Array.from(document.querySelectorAll('button[data-testid="send-button"],button[data-testid="composer-submit-button"]')).filter(x=>!x.disabled&&x.getAttribute("aria-disabled")!=="true"&&x.getBoundingClientRect().width&&x.getBoundingClientRect().height);
    if(buttons.length===1){
     if(!eligible())return false;
     buttons[0].click();status.textContent="درخواست به رابط ارسال تحویل شد؛ منتظر پاسخ همان گفتگو.";return true;
    }
    await new Promise(resolve=>setTimeout(resolve,100));
   }
  }
  status.textContent="متن در کادر آماده است؛ ارسال خودکار تأیید نشد.";
  return !submit;
 }
 function send(m){return post(session?{...m,sessionId:session.id}:m);}
 async function resumeGoal(){
  if(session||resuming||busy||!visible())return;
  resuming=true;const before=path(),ticket=scopeGeneration;
  try{
   const r=await post({op:"resume_goal_session"});
   if(ticket!==scopeGeneration||session||!visible()||path()!==before||!r?.ok||typeof r.sessionId!=="string"||!Number.isSafeInteger(r.until)||!Number.isSafeInteger(r.remaining))return;
   const left=Math.min(r.until-Date.now(),r.remaining);
   if(left<=0)return;
   session={id:r.sessionId,path:before,until:r.until,deadline:performance.now()+left,kind:"goal_project"};
   status.textContent="همان نشست مجاز GOAL بازیابی شد.";
  }catch(e){}finally{resuming=false;}
 }
 function stop(navigation=false){scopeGeneration++;const old=session;session=null;current=null;if(localTraceView)localTraceView.textContent="";localTrace=null;attempted.clear();if(old)post({op:navigation&&old.kind==="task"?"release_idle_conversation":"stop_session",sessionId:old.id}).catch(()=>{});status.textContent="نشست این گفتگو متوقف شد.";}
 // The native toolbar can issue fresh one-use approval for an idle ordinary
 // conversation, even if this content page still remembers the old grant.
 // Never replace a live request or a GOAL/secretary session.
 function canAcceptNativeTask(){
  return !busy&&(!session||(session.kind==="task"&&session.path===path()&&(!current||!valid(current))));
 }
 async function startSession(kind,nativeAuthorization){
  if(!visible()){status.textContent="ابتدا گفتگوی مشخص ChatGPT را باز کنید.";return;}
  if(nativeAuthorization!==undefined&&(kind!=="task"||!canAcceptNativeTask()))return;
  if(auto()&&nativeAuthorization===undefined){status.textContent="نشست همین گفتگو از قبل فعال است.";return;}
  const disclosure=kind==="goal_project"?"نشست GOAL پروژه محلی: فقط متن هدف غیرحساس تأییدشده و شناسه و تعداد آزمون‌های ناموفق برای اصلاح آن به همین گفتگو ارسال می‌شوند. پاسخ فقط به‌صورت طرح فایل‌های جدید به گوشی برمی‌گردد؛ هیچ فرمان گوشی، فایل، عکس، فیلم یا داده بانکی ارسال نمی‌شود.":kind==="secretary_review"?"نشست آزمایشی منشی: فقط متن فرضی مکالمه در همین گفتگو به ChatGPT فرستاده می‌شود. هیچ تماس واقعی، اطلاعات مشتری یا فرمان گوشی مجاز نیست.":"آزمون اولیه خواندن شارژ باتری و بازگشت یک شناسه تصادفی به همین گفتگو انجام شود؟ سپس تا پایان پل محلی مجاز (حداکثر ۲۴ ساعت و فقط تا قفل یا توقف)، درخواست‌های ثبت‌شده جارویس، پاسخ همان درخواست و نتیجه ابزارهای فقط‌خواندنی و عیب‌یابی چندمرحله‌ای، و باز کردن صفحات رسمی تنظیمات، برنامه یا فروشگاه (فقط با تأیید جداگانه مالک) در همین گفتگو مبادله شوند؟ هیچ تنظیمی خودکار تغییر نمی‌کند.";
  if(nativeAuthorization===undefined&&!confirm(disclosure))return;
  if(busy)return;
  const before=path(),ticket=scopeGeneration;busy=true;
  try{
   const r=await post(nativeAuthorization===undefined?{op:"bind_session",kind}:{op:"bind_session",kind,nativeAuthorization});
   if(ticket!==scopeGeneration){
    if(r?.ok&&typeof r.sessionId==="string")post({op:"stop_session",sessionId:r.sessionId}).catch(()=>{});
    return;
   }
   if(!r?.ok||typeof r.sessionId!=="string"||!Number.isSafeInteger(r.until)){
    if(r?.reason==="local_not_ready"&&path()===before&&visible()){
     status.textContent="در حال باز کردن راه‌انداز اتصال محلی گوشی؛ مجوز مالک لازم است.";
     const opened=await post({op:"open_native_connection"});
     if(!opened?.ok)status.textContent="راه‌انداز محلی در دسترس نیست؛ از امکانات گوشی وارد شوید.";
    }else status.textContent="اتصال این گفتگو تأیید نشد؛ وضعیت نشست را بررسی کنید.";
    return;
   }
   if(path()!==before||!visible()){post({op:"stop_session",sessionId:r.sessionId}).catch(()=>{});return;}
   const remaining=Math.min(r.until-Date.now(),kind==="secretary_review"?600000:86400000);
   if(remaining<=0){post({op:"stop_session",sessionId:r.sessionId}).catch(()=>{});return;}
   current=null;attempted.clear();session={id:r.sessionId,path:before,until:r.until,deadline:performance.now()+remaining,kind,lastOwnerMessage:ownerMessageId(latestOwnerMessage())};
   if(kind==="task")startLocalTrace();
   status.textContent=connectionStatus();hideControls();
  }catch(e){status.textContent="فعال‌سازی نشست ناموفق.";}finally{busy=false;}
 }
 button("اتصال JARVIS AMIN",()=>startSession("task"));
 button("بررسی وضعیت همین گفتگو",()=>{status.textContent=connectionStatus();});
 const extra=document.createElement("details");const extraTitle=document.createElement("summary");extraTitle.textContent="امکانات بیشتر";extra.append(extraTitle);wrap.append(extra);
 extra.append(button("شروع نشست GOAL پروژه",()=>startSession("goal_project")));
 extra.append(button("شروع نشست مستقل آزمون منشی",()=>startSession("secretary_review")));
 extra.append(button("توقف نشست همین گفتگو",()=>stop()));
 button("همه امکانات گوشی، پروژه‌ها و تنظیمات",async()=>{
  if(!ordinaryPage())return;
  try{
   const r=await post({op:"open_native_tools"});
   if(r?.ok)hideControls();else status.textContent="باز کردن امکانات گوشی ممکن نیست.";
  }catch(e){status.textContent="اتصال به امکانات گوشی برقرار نیست.";}
 });
 async function transfer(automatic){
  if(busy||current&&valid(current)||!visible()||generation()||!composer()||draftText(composer())||automatic&&!auto())return;
  const before=path(),grant=session,ticket=scopeGeneration;busy=true;
  try{
   const q=await send({op:"read"});
   if(ticket!==scopeGeneration||session!==grant||path()!==before||!visible()||automatic&&!auto()||!q?.ok||!JarvisProtocol.validId(q.id)||!Number.isSafeInteger(q.expires)||q.expires<=Date.now()){if(!automatic)status.textContent="درخواست یا اتصال موجود نیست.";return;}
   if((q.kind==="connection_probe"?"task":q.kind==="goal_repair"?"goal_project":q.kind??"task")!==(session?.kind??"task")||["secretary_review","goal_project","goal_repair","connection_probe"].includes(q.kind)&&(!automatic||!auto()))return;
   if(automatic&&attempted.has(q.id)&&!q.claimed)return;
   const text=JarvisProtocol.prompt(q),baseline=latest();
   if(["goal_project","goal_repair"].includes(q.kind)){
    const known=Array.from(document.querySelectorAll('[data-message-author-role="user"]')).some(n=>(n.innerText||"").includes(q.id));
    if(q.claimed||known){
     // A page reload may have occurred after clicking send. Never resend
     // uncertain input; recover only a reply with the exact request ID.
     current={id:q.id,kind:q.kind,path:before,expires:q.expires,baseline:null,marker:null,seenAt:0,actionAttempted:false,replyAttempted:false};
     return;
    }
    const claim=await send({op:"claim_goal_request",id:q.id});
    if(!claim?.ok||ticket!==scopeGeneration||session!==grant||!auto()||!visible()||path()!==before)return;
   }
   attempted.add(q.id);
   const eligible=()=>scopeGeneration===ticket&&session===grant&&visible()&&path()===before&&q.expires>Date.now()&&(!automatic||auto());
   if(!await put(text,automatic,eligible)){status.textContent="انتقال تأیید نشد؛ ارسال خودکار تکرار نمی‌شود.";return;}
   if(!eligible())return;
   current={id:q.id,kind:q.kind??"task",path:before,expires:q.expires,baseline,marker:null,seenAt:0,actionAttempted:false,replyAttempted:false};
  }catch(e){if(!automatic)status.textContent="ارتباط ناموفق.";}
  finally{busy=false;}
 }
 button("انتقال دستی درخواست تأییدشده",()=>transfer(false));
 button("تحویل پاسخ انتخاب‌شده",async()=>{
  if(busy||!valid(current)||!visible()){status.textContent="ابتدا درخواست همان گفتگو را منتقل کنید.";return;}
  const sel=getSelection(),role=n=>(n?.nodeType===1?n:n?.parentElement)?.closest('[data-message-author-role="assistant"]');
  const a=role(sel?.anchorNode),b=role(sel?.focusNode),text=sel?.toString();
  if(!a||a!==b||a===current.baseline||!text?.trim()||new TextEncoder().encode(text).length>4096){status.textContent="فقط متن پاسخ جدید دستیار را انتخاب کنید.";return;}
  const old=current;
  if(["secretary_review","goal_project","goal_repair"].includes(old.kind)){status.textContent="فقط پاسخ ساختاریافته و منطبق با شناسه درخواست پذیرفته می‌شود.";return;}
  busy=true;
  try{
   const r=await send({op:"reply",id:old.id,text});
   if(current===old&&r?.ok){current=null;status.textContent="پاسخ تحویل شد.";}else status.textContent="تحویل تأیید نشد.";
  }catch(e){status.textContent="ارتباط ناموفق.";}finally{busy=false;}
 });
 let uiReceipt="",uiReceiptAt=0,tickRunning=false;
 // Retry only the same receipt, not its device action. A connection probe
 // gets at most two retries under the original chat grant and deadline.
 function retryReceipt(old,frame){
  if(frame.op!=="reply"||!valid(old)||!auto())return false;
  if(["goal_project","goal_repair"].includes(old.kind))return true;
  if(old.kind!=="connection_probe"||old.probeReplyText!==frame.text||(old.probeRetries||0)>=2)return false;
  old.probeRetries=(old.probeRetries||0)+1;return true;
 }
 async function resumeTask(){
  const before=path(),ticket=scopeGeneration;
  const r=await post({op:"resume_task_session"});
  if(!r?.ok||session||ticket!==scopeGeneration||before!==path()||!visible())return;
  const remaining=Math.min(r.until-Date.now(),r.remaining);
  if(remaining>0){session={id:r.sessionId,path:before,until:r.until,deadline:performance.now()+remaining,kind:"task",lastOwnerMessage:ownerMessageId(latestOwnerMessage())};startLocalTrace();}
 }
 let tracedReceipt=null,localTrace=null,localTraceView=null;
 function inspectOwnerMessageShape(){
  if(!localTrace||localTrace.shapeSent||session?.kind!=="task"||!auto()||!visible()||!document.body||!document.createTreeWalker)return;
  const walker=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT);
  let element=null;
  while(walker.nextNode()){
   const node=walker.currentNode;
   if((node.nodeValue||"").trim().normalize("NFC")!=="باتری را بخوان")continue;
   const parent=node.parentElement;
   if(!parent||parent.closest("script,style,textarea,input,[contenteditable=true]")||
      !parent.getClientRects().length)continue;
   element=parent;
  }
  if(!element)return;
  const tags=new Set(["ARTICLE","SECTION","MAIN","DIV","P","SPAN","LI","OL","UL","BUTTON","BLOCKQUOTE","BODY","HTML"]);
  const attributes=["data-message-author-role","data-turn","data-turn-id","data-message-id","data-author-role","data-testid","role"];
  const chain=[];
  for(let n=element;n&&chain.length<32;n=n.parentElement){
   const parts=[tags.has(n.tagName)?n.tagName:"OTHER"];
   for(let i=0;i<attributes.length;i++){
    const value=n.getAttribute(attributes[i]);
    if(value===null)continue;
    const known=value==="user"?"user":value==="assistant"?"assistant":/^conversation-turn-[0-9]+$/.test(value)?"turn":value==="article"?"article":"present";
    parts.push(i+"="+known);
   }
   if(n.classList.contains("whitespace-pre-wrap"))parts.push("wrap");
   chain.push(parts.join(","));
  }
  localTrace.shapeSent=true;
  const shape=chain.join("/");
  localTrace.shape=shape;
  recordLocalTrace("message_shape_observed");
  void send({op:"trace_message_shape",trace:localTrace.id,shape}).catch(()=>{});
 }
 function startLocalTrace(){
  const last=latestOwnerMessage();
  localTrace={id:crypto.randomUUID(),last,lastId:ownerMessageId(last),events:[]};
  recordLocalTrace("extension_active");
 }
 function recordLocalTrace(stage){
  if(!localTrace||localTrace.events.some(event=>event.stage===stage))return;
  localTrace.events.push({stage,time:new Date().toISOString()});
  if(localTraceView)localTraceView.textContent=localTrace.events.map(event=>event.stage+" "+event.time+" "+localTrace.id).concat(localTrace.shape??[]).join("\n");
 }
 function observeLocalTrace(){
  if(!localTrace)return;
  const gate=session?.kind!=="task"?"no_task_session":!auto()?"session_invalid":!visible()?"page_not_visible":"session_ready";
  if(localTrace.gate!==gate){localTrace.gate=gate;recordLocalTrace(gate);}
  if(gate!=="session_ready")return;
  const message=latestOwnerMessage();
  if(!message){recordLocalTrace("no_owner_message_element");return;}
  if(message===localTrace.last){recordLocalTrace("unchanged_owner_element");return;}
  const id=ownerMessageId(message);
  if(id&&id===localTrace.lastId){recordLocalTrace("unchanged_owner_message_id");return;}
  localTrace.last=message;localTrace.lastId=id;
  recordLocalTrace("user_message_seen");
 }
 const batteryCommand="باتری را بخوان";
 let pendingOwnerBattery=null;
 function visibleBatteryBubbles(){
  return Array.from(document.querySelectorAll(".whitespace-pre-wrap")).filter(node=>
   !node.closest('form,[contenteditable="true"],[data-message-author-role="assistant"],[data-turn="assistant"]')&&
   node.getClientRects().length&&node.innerText?.trim().normalize("NFC")===batteryCommand);
 }
 window.addEventListener("click",event=>{
  if(!event.isTrusted||!visible()||!auto()||session.kind!=="task"||generation())return;
  const button=event.target?.closest?.('button[data-testid="send-button"],button[data-testid="composer-submit-button"]');
  if(!button||button.disabled||button.getAttribute("aria-disabled")==="true")return;
  pendingOwnerBattery=null;
  const input=composer();
  if(!input||draftText(input).normalize("NFC")!==batteryCommand)return;
  const form=input.closest("form");
  if(form&&!form.contains(button))return;
  pendingOwnerBattery={grant:session,deadline:performance.now()+8000,previous:new Set(visibleBatteryBubbles())};
 },true);
 function takeSubmittedOwnerBatteryId(){
  const pending=pendingOwnerBattery;
  if(!pending)return null;
  if(pending.grant!==session||performance.now()>=pending.deadline){
   pendingOwnerBattery=null;
   return null;
  }
  const input=composer();
  if(!input||draftText(input))return null;
  const bubbles=visibleBatteryBubbles();
  if(bubbles.length!==pending.previous.size+1||bubbles.filter(node=>!pending.previous.has(node)).length!==1)return null;
  pendingOwnerBattery=null;
  recordLocalTrace("user_message_seen");
  return crypto.randomUUID();
 }
 async function queueOwnerBatteryCommand(){
  if(session?.kind!=="task")return;
  const node=latestOwnerMessage(),messageId=ownerMessageId(node);
  let id;
  if(JarvisProtocol.validId(messageId)){
   if(generation())return;
   pendingOwnerBattery=null;
   if(messageId===session.lastOwnerMessage)return;
   session.lastOwnerMessage=messageId;
   if(ownerMessageText(node).trim().normalize("NFC")!==batteryCommand)return;
   id=messageId;
  }else{
   id=takeSubmittedOwnerBatteryId();
   if(!id)return;
  }
  recordLocalTrace("command_detected");
  const trace=localTrace?.id??crypto.randomUUID();
  const reply=await send({op:"request_chat_battery",messageId:id,trace});
  if(!reply?.ok)status.textContent="فرمان باتری پذیرفته نشد؛ اتصال و صف درخواست‌ها را بررسی کنید.";
 }
 async function deliverBatteryReceipt(){
  const grant=session;
  const eligible=()=>session===grant&&auto()&&visible()&&!generation();
  if(grant?.kind!=="task"||!eligible()||!composer()||draftText(composer()))return false;
  const receipt=await send({op:"claim_chat_battery_receipt"});
  if(!receipt?.ok||!JarvisProtocol.validId(receipt.id)||!Number.isInteger(receipt.percent)||
     receipt.percent<0||receipt.percent>100||!eligible())return false;
  const text="رسید جارویس: شارژ باتری "+receipt.percent+"٪ | شناسه: "+receipt.id;
  const submitted=await put(text,true,eligible);
  if(submitted&&JarvisProtocol.validId(receipt.trace))tracedReceipt={grant,text,trace:receipt.trace};
  status.textContent=submitted?"رسید باتری به رابط همین گفتگو تحویل شد.":"ارسال رسید باتری تأیید نشد.";
  return true;
 }
 async function tick(){
  // UI refresh is independent of bridge RPC progress.
  if(ordinaryPage()){
   const shown=!!(entry?.isConnected&&entry.getBoundingClientRect().width>0&&entry.getBoundingClientRect().height>0),key=path()+"|"+shown;
   if(key!==uiReceipt||performance.now()-uiReceiptAt>=10000)try{
    const r=await post({op:"page_ui_ready",entry:shown});
    if(r?.ok){uiReceipt=key;uiReceiptAt=performance.now();}
   }catch(e){}
  }else uiReceipt="";
  // Connection controls are polled independently from long device RPCs.
  if(session&&!auto()){stop();return;}
  if(!session&&visible()){await resumeGoal();if(!session)await resumeTask();}
  if(current&&!valid(current)){current=null;status.textContent="اعتبار پیام قبلی پایان یافته؛ وضعیت همان درخواست دوباره بررسی می‌شود.";}
  if(busy||!visible())return;
  if(tracedReceipt&&tracedReceipt.grant!==session)tracedReceipt=null;
  if(tracedReceipt&&Array.from(document.querySelectorAll(ownerRole+","+ownerTurn)).some(node=>ownerMessageText(node).trim()===tracedReceipt.text)){
   const observed=tracedReceipt;tracedReceipt=null;
   await send({op:"trace_chat_battery_receipt",trace:observed.trace});
  }
  if(auto()&&session.kind==="task"){
   await queueOwnerBatteryCommand();
   if(await deliverBatteryReceipt())return;
  }
  if(!current){if(auto())await transfer(true);return;}
  if(!auto())return;
  if(current.waitingAction&&!current.pendingResult){
   const old=current;busy=true;
   try{
    const r=await send({op:"device_action_result",id:old.id,action:old.waitingAction});
    if(current===old&&valid(old)&&r?.ok&&r.state!=="awaiting_owner"){
     old.waitingAction=null;
     old.pendingResult=JSON.stringify({jarvis_result:{id:old.id,action:r.action,state:r.state,text:r.text}});
     status.textContent="نتیجه فرمان دریافت شد؛ آماده انتقال به همین گفتگو.";
    }
   }catch(e){status.textContent="انتظار نتیجه همان فرمان؛ اجرای فرمان تکرار نمی‌شود.";}
   finally{busy=false;}
   return;
  }
  if(current.pendingResult){
   const old=current,grant=session,ticket=scopeGeneration;busy=true;
   try{if(await put(old.pendingResult,true,()=>scopeGeneration===ticket&&session===grant&&current===old&&valid(old)&&auto())&&current===old)old.pendingResult=null;}
   finally{busy=false;}
   return;
  }
  if(generation())return;
  const old=current,node=["goal_project","goal_repair"].includes(old.kind)&&old.baseline===null?Array.from(document.querySelectorAll('[data-message-author-role="assistant"]')).reverse().find(n=>JarvisProtocol.parse(JarvisProtocol.renderedFrameText(n,old.id),old.id)?.op==="reply")||latest():latest();
  if(!node||node===old.baseline)return;
  const raw=JarvisProtocol.renderedFrameText(node,old.id),frame=JarvisProtocol.parse(raw,old.id);
  if(!frame||["secretary_review","goal_project","goal_repair"].includes(old.kind)&&frame.op!=="reply")return;
  if(old.marker!==raw){old.marker=raw;old.seenAt=Date.now();return;}
  if(Date.now()-old.seenAt<750)return;
  if(frame.op==="device_action"&&old.actionAttempted||frame.op==="reply"&&(old.replyAttempted||old.retryAt>Date.now()))return;
  if(frame.op==="device_action"){old.actionAttempted=true;old.waitingAction=frame.action;old.baseline=node;old.marker=null;}else{
   if(old.kind==="connection_probe"){if(old.probeReplyText!==undefined&&old.probeReplyText!==frame.text)return;old.probeReplyText=frame.text;}
   old.replyAttempted=true;
  }
  busy=true;
  try{
   const r=await send(frame);
   if(current!==old||!valid(old))return;
   if(!r?.ok){if(retryReceipt(old,frame)){old.replyAttempted=false;old.retryAt=Date.now()+5000;status.textContent="در انتظار بازیابی اتصال برای تحویل همان پاسخ.";}else status.textContent="فرمان یا پاسخ تأیید نشد؛ تکرار خودکار انجام نمی‌شود.";return;}
   if(frame.op==="reply"){current=null;status.textContent=r.connectionVerified?"آزمون واقعی اتصال: پاسخ و رسید باتری به گوشی تحویل شد.":"پاسخ همان درخواست به گوشی تحویل شد.";if(r.connectionVerified)showControls();return;}
   if(r.state==="awaiting_owner"){status.textContent="در انتظار تأیید/نتیجه همین فرمان؛ برای فرمان تنظیمات به دستیار جارویس برگردید.";return;}
   old.waitingAction=null;
   old.pendingResult=JSON.stringify({jarvis_result:{id:old.id,action:r.action,state:r.state,text:r.text}});
   old.baseline=node;old.marker=null;
   status.textContent="نتیجه واقعی ابزار دریافت شد؛ آماده انتقال به همین گفتگو.";
  }catch(e){if(current===old&&retryReceipt(old,frame)){old.replyAttempted=false;old.retryAt=Date.now()+5000;status.textContent="ارتباط قطع شد؛ تحویل همان پاسخ در انتظار بازیابی است.";}else status.textContent="ارتباط قطع شد؛ تکرار خودکار انجام نمی‌شود.";}
  finally{busy=false;}
 }
 button("پنهان کردن ابزارها",hideControls);
 // Diagnostic build only: keep the readout available when the controls close.
 const traceReadout=document.createElement("aside");
 traceReadout.style.cssText="position:fixed;left:8px;top:8px;z-index:2147483647;pointer-events:none";
 localTraceView=document.createElement("pre");
 localTraceView.style.cssText="white-space:pre-wrap;font:10px monospace;direction:ltr;color:white;background:#202020;margin:0;max-width:calc(100vw - 16px)";
 traceReadout.attachShadow({mode:"closed"}).append(localTraceView);
 document.documentElement.append(traceReadout);
 wrap.append(status);root.append(wrap);document.documentElement.append(host);
 async function pollConnectionControls(){
  if(controlPolling||!visible())return;
  const before=path();controlPolling=true;
  try{
   if(canAcceptNativeTask()){
    const a=await post({op:"poll_native_task"});
    if(a?.ok&&JarvisProtocol.validId(a.request)&&visible()&&before===path()&&canAcceptNativeTask()){
     await startSession("task",a.request);return;
    }
   }
   const p=await post({op:"poll_controls"});
   if(p?.ok&&typeof p.request==="string"&&visible()&&before===path()&&showControls())await post({op:"controls_opened",request:p.request});
  }catch(e){}finally{controlPolling=false;}
 }
 browser.runtime.onMessage.addListener((m,sender)=>{
  if(sender.id!==browser.runtime.id||m?.op!=="show_controls"||m.path!==path()||!visible())return {ok:false};
  return pollConnectionControls().then(()=>({ok:host.isConnected&&host.style.display==="block"&&controlsPath===path()}));
 });
 let timer=null,uiTimer=null,controlsTimer=null;
 function refreshUi(){observeLocalTrace();inspectOwnerMessageShape();try{syncPluginEntry();}catch(e){status.textContent="نمایش افزونه در این صفحه تأیید نشد.";}try{brandConversationHeader();}catch(e){}}
 function startTimers(){if(timer!==null)return;refreshUi();uiTimer=setInterval(refreshUi,800);controlsTimer=setInterval(pollConnectionControls,500);pollConnectionControls();timer=setInterval(()=>{if(tickRunning)return;tickRunning=true;tick().catch(()=>{status.textContent="خطای پل؛ ارسال خودکار متوقف شد.";stop();}).finally(()=>{tickRunning=false;});},1500);}
 startTimers();
 window.addEventListener("pagehide",()=>{pageActive=false;scopeGeneration++;clearInterval(timer);clearInterval(uiTimer);clearInterval(controlsTimer);timer=null;uiTimer=null;controlsTimer=null;entry?.remove();entry=null;hideControls();if(session?.kind!=="goal_project")stop(true);});
 window.addEventListener("pageshow",()=>{pageActive=true;startTimers();});
})();
