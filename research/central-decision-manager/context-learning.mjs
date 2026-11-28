// Experimental supervised contextual ranking of the three existing engines; uses closed native shadow outcomes, not indicator replacements. Research only. Session blocking and shrinkage are hypotheses, not fixed owner trading rules. No live orders.
export function learnEdges(input){
 const no=(reason)=>({status:"BLOCKED",reason,ordersSent:0});
 const ids=["AminTwinDemo","AminSARDemo","AminSMACrossDemo"],frames=["M3","M5","M10","M15","M30","H1","H4"];
 const {registry,observations,signals,trainingCutoffMs,decisionMs,policy}=input??{};
 const int=Number.isSafeInteger, positive=x=>Number.isFinite(x)&&x>0, str=x=>typeof x==="string"&&x.length>0;
 if(!Array.isArray(registry)||registry.length!==3||!ids.every(id=>registry.some(r=>r?.id===id&&/^[0-9a-f]{64}$/.test(r.version))))return no("INVALID_REGISTRY");
 const versions=new Map(registry.map(r=>[r.id,r.version]));
 if(!int(trainingCutoffMs)||!int(decisionMs)||trainingCutoffMs>=decisionMs||!Array.isArray(observations)||!Array.isArray(signals)||!signals.length)return no("MISSING_TRAINING_BOUNDARY");
 if(!policy||!positive(policy.shrinkSessions)||!Number.isFinite(policy.uncertaintyPenalty)||policy.uncertaintyPenalty<0||!int(policy.minTrainingSessions)||policy.minTrainingSessions<2)return no("UNDEFINED_RESEARCH_HYPERPARAMETERS");
 const validSide=s=>s==="BUY"||s==="SELL";
 const matches=x=>ids.includes(x.engineId)&&versions.get(x.engineId)===x.version&&frames.includes(x.timeframe)&&validSide(x.side)&&str(x.regime)&&x.symbol==="XAUUSD.st";
 if(!signals.every(s=>s&&matches(s)&&str(s.signalId)&&int(s.knownAtMs)&&s.knownAtMs<=decisionMs&&int(s.expiresAtMs)&&s.expiresAtMs>=decisionMs&&s.nativeParity===true))return no("INVALID_CURRENT_SIGNALS");
 if(new Set(signals.map(s=>JSON.stringify([s.engineId,s.signalId]))).size!==signals.length)return no("DUPLICATE_SIGNAL");
 // Only completed training examples, separated by native session. Holdout outcomes are never fitted.
 const eligible=[],seen=new Set();
 for(const x of observations){
  if(!x||!int(x.signalAtMs)||!int(x.closedAtMs)||x.closedAtMs<x.signalAtMs)return no("INVALID_OBSERVATION_TIME");
  if(x.closedAtMs>=trainingCutoffMs)continue;
  if(!matches(x)||!str(x.signalId)||!str(x.sessionId)||x.nativeParity!==true||x.costsVerified!==true||x.shadow!==true||!Number.isFinite(x.netUsd)||!positive(x.initialRiskUsd))return no("UNVERIFIED_TRAINING_OUTCOME");
  const key=JSON.stringify([x.engineId,x.version,x.signalId]);
  if(seen.has(key))return no("DUPLICATE_TRAINING_OUTCOME");
  seen.add(key);eligible.push({...x,r:x.netUsd/x.initialRiskUsd});
 }
 if(!eligible.length)return no("NO_TRAINING_OUTCOMES");
 // Session-block means: prevent a burst of correlated trades in one day from masquerading as many independent samples.
 const stats=rows=>{
  const groups=new Map();
  for(const r of rows){const a=groups.get(r.sessionId)??[];a.push(r.r);groups.set(r.sessionId,a);}
  const a=[...groups.values()].map(v=>v.reduce((s,x)=>s+x,0)/v.length);
  if(!a.length)return {sessions:0,trades:0,meanR:null,seR:null};
  const m=a.reduce((s,x)=>s+x,0)/a.length;
  const se=a.length>1?Math.sqrt(a.reduce((s,x)=>s+(x-m)**2,0)/(a.length-1)/a.length):null;
  return {sessions:a.length,trades:rows.length,meanR:m,seR:se};
 };
 const ranks=signals.map(s=>{
  const engine=eligible.filter(x=>x.engineId===s.engineId&&x.side===s.side);
  const parent=stats(engine.filter(x=>x.timeframe===s.timeframe));
  const local=stats(engine.filter(x=>x.timeframe===s.timeframe&&x.regime===s.regime));
  const d={engineId:s.engineId,version:s.version,signalId:s.signalId,timeframe:s.timeframe,side:s.side,regime:s.regime,local,parent};
  if(local.sessions<policy.minTrainingSessions||parent.seR===null||local.seR===null)return {...d,scoreR:null,reason:"INSUFFICIENT_SESSION_EVIDENCE"};
  const w=local.sessions/(local.sessions+policy.shrinkSessions);
  const mean=w*local.meanR+(1-w)*parent.meanR;
  // Conservative combined uncertainty; heuristic, not a calibrated probability or guaranteed lower bound.
  const score=mean-policy.uncertaintyPenalty*(w*local.seR+(1-w)*parent.seR);
  return {...d,scoreR:Number.isFinite(score)?score:null,shrunkMeanR:mean};
 });
 ranks.sort((a,b)=>(b.scoreR??-Infinity)-(a.scoreR??-Infinity)||a.engineId.localeCompare(b.engineId)||a.signalId.localeCompare(b.signalId));
 return {status:"RESEARCH_RANKING",trainingCutoffMs,decisionMs,trainingObservations:eligible.length,ranks,ordersSent:0,goalProven:false};
}
function test(){
 const id=["AminTwinDemo","AminSARDemo","AminSMACrossDemo"],version="b".repeat(64);
 const base=()=>({registry:id.map(id=>({id,version})),trainingCutoffMs:100,decisionMs:200,policy:{shrinkSessions:2,uncertaintyPenalty:1,minTrainingSessions:2},signals:id.map((engineId,i)=>({engineId,version,signalId:"new"+i,timeframe:"M3",side:"BUY",regime:"RANGE",symbol:"XAUUSD.st",knownAtMs:190,expiresAtMs:201,nativeParity:true})),observations:id.flatMap((engineId,i)=>[1,2,3].map(j=>({engineId,version,signalId:"old"+j,sessionId:"day"+j,timeframe:"M3",side:"BUY",regime:"RANGE",symbol:"XAUUSD.st",signalAtMs:j*10,closedAtMs:j*10+1,nativeParity:true,costsVerified:true,shadow:true,netUsd:i===1?3:i===0?1:-1,initialRiskUsd:1})))});
 const cases=[
 ["learn from three engines",()=>{},r=>r.status==="RESEARCH_RANKING"&&r.ranks[0].engineId===id[1]&&r.trainingObservations===9],
 ["future winning trade ignored",x=>x.observations.push({...x.observations[0],signalId:"future",signalAtMs:110,closedAtMs:150,netUsd:99999}),r=>r.ranks[0].engineId===id[1]&&r.trainingObservations===9],
 ["cutoff equality excluded",x=>x.observations[0].closedAtMs=100,r=>r.trainingObservations===8],
 ["future signal rejected",x=>x.signals[0].knownAtMs=201,r=>r.reason==="INVALID_CURRENT_SIGNALS"],
 ["expired signal",x=>x.signals[0].expiresAtMs=199,r=>r.reason==="INVALID_CURRENT_SIGNALS"],
 ["unverified costs",x=>x.observations[0].costsVerified=false,r=>r.reason==="UNVERIFIED_TRAINING_OUTCOME"],
 ["wrong version",x=>x.observations[0].version="c".repeat(64),r=>r.reason==="UNVERIFIED_TRAINING_OUTCOME"],
 ["unknown timeframe",x=>x.signals[0].timeframe="M1",r=>r.reason==="INVALID_CURRENT_SIGNALS"],
 ["duplicate history",x=>x.observations.push({...x.observations[0]}),r=>r.reason==="DUPLICATE_TRAINING_OUTCOME"],
 ["session correlation",x=>x.observations.filter(z=>z.engineId===id[1]).forEach(z=>z.sessionId="same"),r=>r.ranks.find(z=>z.engineId===id[1]).scoreR===null],
 ["unseen market",x=>x.signals[1].regime="HIGH_VOL",r=>r.ranks.find(z=>z.engineId===id[1]).scoreR===null],
 ["no data",x=>x.observations=[],r=>r.reason==="NO_TRAINING_OUTCOMES"],
 ["wrong scope",x=>x.registry[2].id="Artin",r=>r.reason==="INVALID_REGISTRY"],
 ["no holdout boundary",x=>x.trainingCutoffMs=200,r=>r.reason==="MISSING_TRAINING_BOUNDARY"],
 ["no orders",()=>{},r=>r.ordersSent===0&&r.goalProven===false]
 ];
 return cases.map(([name,mut,ok])=>{const x=base();mut(x);const r=learnEdges(x);if(!ok(r))throw Error(name+JSON.stringify(r));return name;});
}
if(process.argv.includes('--selftest')) console.log(JSON.stringify({passed:test()}));
else if(process.argv[2]){const {readFileSync}=await import('node:fs');console.log(JSON.stringify(learnEdges(JSON.parse(readFileSync(process.argv[2],'utf8'))),null,2));}
