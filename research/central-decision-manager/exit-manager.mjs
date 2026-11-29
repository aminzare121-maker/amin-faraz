// Offline research planner only. No broker calls, order execution or guarantee of capital floor. All money integer cents; close costs must be incremental to marked equity. Native exits retained; optional learned hold and daily profit lock are hypotheses for separate evaluation.
export function planExit(x){
 const result=(action,reason,extra={})=>({mode:"SHADOW_ONLY",action,reason,ordersSent:0,goalProven:false,...extra});
 const ids=["AminTwinDemo","AminSARDemo","AminSMACrossDemo"];
 const int=Number.isSafeInteger;
 const {now,account,market,positions,closeQuotes,policy,nativeExits,holdEstimates}=x??{};
 if(!int(now)||!int(policy?.maxAgeMs)||policy.maxAgeMs<=0||!account||account.verified!==true||!int(account.asOf)||account.asOf>now||now-account.asOf>policy.maxAgeMs||!market||market.symbol!=="XAUUSD.st"||!int(market.asOf)||market.asOf>now||now-market.asOf>policy.maxAgeMs)return result("BLOCKED","STALE_OR_UNVERIFIED_STATE");
 if(!["balanceCents","equityCents","highWaterEquityCents","dailyRealizedNetCents","externalCashflowCents"].every(k=>int(account[k]))||account.externalCashflowCents!==0||account.highWaterEquityCents<Math.max(20000,account.equityCents)||account.historyVerified!==true||typeof account.principalBreached!=="boolean"||account.capitalLocked!==(account.highWaterEquityCents>=26000))return result("BLOCKED","UNKNOWN_CAPITAL_HISTORY");
 const floor=account.capitalLocked?20000:14000;
 const base={floorCents:floor,capitalLocked:account.capitalLocked,principalBreached:account.principalBreached||account.equityCents<floor};
 if(!Array.isArray(positions)||!Array.isArray(closeQuotes)||!Array.isArray(nativeExits)||!Array.isArray(holdEstimates)||account.completePositionInventory!==true)return result("BLOCKED","INCOMPLETE_PORTFOLIO",base);
 if(!positions.every(p=>p&&typeof p.ticket==="string"&&p.ticket&&ids.includes(p.engineId)&&/^[0-9a-f]{64}$/.test(p.version)&&p.symbol===market.symbol&&["BUY","SELL"].includes(p.side)&&Number.isFinite(p.lot)&&p.lot>0&&int(p.remainingStressLossCents)&&p.remainingStressLossCents>=0&&p.stressVerified===true)||new Set(positions.map(p=>p.ticket)).size!==positions.length)return result("BLOCKED","INVALID_POSITION",base);
 if(!positions.length)return result("FLAT","NO_OPEN_POSITION",base);
 const byTicket=new Map(positions.map(p=>[p.ticket,p]));
 const fresh=q=>q&&int(q.asOf)&&q.asOf<=now&&now-q.asOf<=policy.maxAgeMs&&int(q.expiresAt)&&q.expiresAt>=now;
 if(closeQuotes.length!==positions.length||new Set(closeQuotes.map(q=>q?.ticket)).size!==closeQuotes.length||!closeQuotes.every(q=>{const p=byTicket.get(q?.ticket);return p&&fresh(q)&&q.engineId===p.engineId&&q.version===p.version&&q.lot===p.lot&&q.verified===true&&q.costsVerified===true&&q.closeCheckPassed===true&&int(q.projectedRealizedNetCents)&&int(q.incrementalEquityCostCents)&&q.incrementalEquityCostCents>=0;}))return result("BLOCKED","CLOSE_PRICE_OR_COST_NOT_VERIFIED",{...base,requiresUrgentReview:true});
 const stress=positions.reduce((s,p)=>s+p.remainingStressLossCents,0), closeCost=closeQuotes.reduce((s,q)=>s+q.incrementalEquityCostCents,0);
 if(!int(stress)||!int(closeCost))return result("BLOCKED","RISK_OVERFLOW",base);
 const closeAll=reason=>result("PROPOSE_CLOSE",reason,{...base,tickets:positions.map(p=>p.ticket).sort(),estimatedEquityAfterCloseCents:account.equityCents-closeCost,requiresExecutionRecheck:true});
 // A stress estimate is not a guaranteed loss bound. No new or widened stop is proposed.
 if(base.principalBreached||account.equityCents-stress<=floor||account.equityCents-closeCost<=floor)return closeAll("CAPITAL_PROTECTION");
 if(!nativeExits.every(n=>{const p=byTicket.get(n?.ticket);return p&&fresh(n)&&n.engineId===p.engineId&&n.version===p.version&&n.nativeParity===true&&["HOLD","EXIT"].includes(n.action)})||new Set(nativeExits.map(n=>n.ticket)).size!==positions.length||nativeExits.length!==positions.length)return result("BLOCKED","NATIVE_EXIT_STATE_MISSING",base);
 if(!holdEstimates.every(h=>{const p=byTicket.get(h?.ticket);return p&&fresh(h)&&h.engineId===p.engineId&&h.version===p.version&&h.trainingOnly===true&&h.costsVerified===true&&int(h.expectedIncrementalNetCents)&&int(h.uncertaintyCents)&&h.uncertaintyCents>=0})||new Set(holdEstimates.map(h=>h.ticket)).size!==holdEstimates.length)return result("BLOCKED","INVALID_HOLD_ESTIMATE",base);
 const exits=new Set(nativeExits.filter(n=>n.action==="EXIT").map(n=>n.ticket));
 // Research hypothesis: exit if a trained hold forecast remains negative even after adding its uncertainty.
 for(const h of holdEstimates)if(h.expectedIncrementalNetCents+h.uncertaintyCents<0)exits.add(h.ticket);
 if(policy.testLockDailyProfit===true&&account.dailyRealizedNetCents+closeQuotes.reduce((s,q)=>s+q.projectedRealizedNetCents,0)>=5000&&account.equityCents-closeCost>=floor)return closeAll("DAILY_TARGET_LOCK_HYPOTHESIS");
 if(!exits.size)return result("HOLD","NO_VALIDATED_EXIT_TRIGGER",base);
 const tickets=[...exits].sort();
 return result("PROPOSE_CLOSE","NATIVE_OR_LEARNED_EXIT",{...base,tickets,estimatedEquityAfterCloseCents:account.equityCents-closeQuotes.filter(q=>exits.has(q.ticket)).reduce((s,q)=>s+q.incrementalEquityCostCents,0),requiresExecutionRecheck:true});
}
function selftest(){
 const engineId="AminTwinDemo",version="a".repeat(64),ticket="1",asOf=99,expiresAt=110;
 const fixture=()=>({now:100,policy:{maxAgeMs:10},market:{symbol:"XAUUSD.st",asOf},account:{verified:true,asOf,balanceCents:20000,equityCents:21000,highWaterEquityCents:21000,dailyRealizedNetCents:0,externalCashflowCents:0,historyVerified:true,principalBreached:false,capitalLocked:false,completePositionInventory:true},positions:[{ticket,engineId,version,symbol:"XAUUSD.st",side:"BUY",lot:.01,remainingStressLossCents:1000,stressVerified:true}],closeQuotes:[{ticket,engineId,version,lot:.01,asOf,expiresAt,verified:true,costsVerified:true,closeCheckPassed:true,projectedRealizedNetCents:900,incrementalEquityCostCents:100}],nativeExits:[{ticket,engineId,version,asOf,expiresAt,nativeParity:true,action:"HOLD"}],holdEstimates:[]});
 const cases=[
 ["hold",()=>{},"HOLD"],
 ["native exit",x=>x.nativeExits[0].action="EXIT","PROPOSE_CLOSE"],
 ["learned exit",x=>x.holdEstimates.push({ticket,engineId,version,asOf,expiresAt,trainingOnly:true,costsVerified:true,expectedIncrementalNetCents:-200,uncertaintyCents:50}),"PROPOSE_CLOSE"],
 ["uncertain hold",x=>x.holdEstimates.push({ticket,engineId,version,asOf,expiresAt,trainingOnly:true,costsVerified:true,expectedIncrementalNetCents:-10,uncertaintyCents:50}),"HOLD"],
 ["initial floor",x=>x.account.equityCents=14999,"PROPOSE_CLOSE"],
 ["permanent floor",x=>Object.assign(x.account,{capitalLocked:true,highWaterEquityCents:26000,equityCents:20500}),"PROPOSE_CLOSE"],
 ["reset lock",x=>x.account.highWaterEquityCents=26000,"BLOCKED"],
 ["unknown quote",x=>x.closeQuotes[0].costsVerified=false,"BLOCKED"],
 ["wrong quote identity",x=>x.closeQuotes[0].engineId="AminSARDemo","BLOCKED"],
 ["native state missing",x=>x.nativeExits=[],"BLOCKED"],
 ["stale account",x=>x.account.asOf=80,"BLOCKED"],
 ["stress reaches floor",x=>x.positions[0].remainingStressLossCents=7000,"PROPOSE_CLOSE"],
 ["daily lock candidate",x=>{x.policy.testLockDailyProfit=true;x.account.dailyRealizedNetCents=4100},"PROPOSE_CLOSE"],
 ["daily rule optional",x=>x.account.dailyRealizedNetCents=5000,"HOLD"],
 ["flat",x=>{x.positions=[];x.closeQuotes=[];x.nativeExits=[]},"FLAT"],
 ["unknown inventory",x=>x.account.completePositionInventory=false,"BLOCKED"],
 ["historic breach",x=>x.account.principalBreached=true,"PROPOSE_CLOSE"]
 ];
 return cases.map(([name,mut,want])=>{const x=fixture();mut(x);const r=planExit(x);if(r.action!==want||r.ordersSent!==0||r.goalProven!==false)throw Error(name+JSON.stringify(r));return name});
}
export function exitSelftest(){return selftest();}
if(process.argv.includes('--selftest'))console.log(JSON.stringify({passed:selftest()}));
