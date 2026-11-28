// Research only. USD integer cents. Daily realized net after all costs; floating equity tracked separately. No broker/order interface. The selftest fixture is synthetic, never market evidence.
export function assess(r) {
 const fail=(reason,metrics)=>({status:"BLOCKED",reason,metrics,goalProven:false});
 const ids=["AminTwinDemo","AminSARDemo","AminSMACrossDemo"];
 const int=Number.isSafeInteger;
 if(!r||r.initialCents!==20000||r.targetDailyCents!==5000||!Array.isArray(r.engines)||r.engines.length!==3||!ids.every(x=>r.engines.includes(x)))return fail("FIXED_SCOPE");
 const dates=r.expectedDates, days=r.days;
 if(!Array.isArray(dates)||!dates.length||!Array.isArray(days)||days.length!==dates.length||!dates.every((d,i)=>typeof d==="string"&&/^\d{4}-\d{2}-\d{2}$/.test(d)&&Number.isFinite(Date.parse(d))&&new Date(d+"T00:00:00Z").toISOString().slice(0,10)===d&&(!i||d>dates[i-1])))return fail("SESSION_COVERAGE");
 let balance=20000,equity=20000,peak=20000,min=20000,dd=0,hits=0,worst=Infinity;
 for(let i=0;i<days.length;i++){
  const d=days[i];
  if(!d||d.date!==dates[i]||d.complete!==true||d.externalCashflowCents!==0||!["openingBalance","closingBalance","openingEquity","closingEquity","minEquity","maxEquity","intradayDrawdown"].every(k=>int(d[k]))||d.openingBalance!==balance||d.openingEquity!==equity||d.minEquity>Math.min(equity,d.closingEquity)||d.maxEquity<Math.max(equity,d.closingEquity)||d.intradayDrawdown<Math.max(0,equity-d.minEquity,d.maxEquity-d.closingEquity)||d.intradayDrawdown>d.maxEquity-d.minEquity)return fail("INVALID_LEDGER");
  const profit=d.closingBalance-balance;
  if(profit>=5000)hits++;
  worst=Math.min(worst,profit);dd=Math.max(dd,peak-d.minEquity,d.intradayDrawdown);peak=Math.max(peak,d.maxEquity);min=Math.min(min,d.minEquity);balance=d.closingBalance;equity=d.closingEquity;
 }
 const metrics={principalFloorCents:20000,principalBreached:min<20000,days:days.length,targetDays:hits,missedDays:days.length-hits,realizedNetCents:balance-20000,endingEquityCents:equity,minEquityCents:min,maxDrawdownCents:dd,worstRealizedDayCents:worst};
 const e=r.evidence??{};
 const flags=["realBidAsk","nativeParity","allCostsVerified","completeSessions","freshHoldout","frozenParameters","independentAudit"];
 const hashes=["ticks","engines","costs","sessions","holdout","replay"];
 if(!flags.every(k=>e[k]===true)||!hashes.every(k=>typeof e.hashes?.[k]==="string"&&/^[0-9a-f]{64}$/.test(e.hashes[k])))return fail("EVIDENCE_NOT_VERIFIED",metrics);
 const p=r.policy??{};
 if(p.ownerApproved!==true||!int(p.minSessions)||p.minSessions<2||!int(p.maxDrawdownCents)||p.maxDrawdownCents<0||!int(p.minEquityCents)||p.minEquityCents!==20000)return fail("CAPITAL_LIMITS_NOT_APPROVED",metrics);
 const reasons=[];
 if(days.length<p.minSessions)reasons.push("INSUFFICIENT_SESSIONS");
 if(hits!==days.length)reasons.push("DAILY_TARGET_MISSED");
 if(balance<20000||equity<20000||min<20000||dd>p.maxDrawdownCents)reasons.push("CAPITAL_PROTECTION_FAILED");
 return {status:reasons.length?"REJECTED":"DECLARED_GATES_MET",reasons,metrics,goalProven:false,note:"Declared evidence requires independent verification; future profitability is not proven."};
}
function selftest(){
 const fixture=()=>({initialCents:20000,targetDailyCents:5000,engines:["AminTwinDemo","AminSARDemo","AminSMACrossDemo"],expectedDates:["2026-11-02","2026-11-03"],days:[{date:"2026-11-02",complete:true,externalCashflowCents:0,openingBalance:20000,closingBalance:25000,openingEquity:20000,closingEquity:25000,minEquity:20000,maxEquity:25500,intradayDrawdown:500},{date:"2026-11-03",complete:true,externalCashflowCents:0,openingBalance:25000,closingBalance:30000,openingEquity:25000,closingEquity:30000,minEquity:24500,maxEquity:30500,intradayDrawdown:500}],evidence:{realBidAsk:true,nativeParity:true,allCostsVerified:true,completeSessions:true,freshHoldout:true,frozenParameters:true,independentAudit:true,hashes:Object.fromEntries(["ticks","engines","costs","sessions","holdout","replay"].map(k=>[k,"a".repeat(64)]))},policy:{ownerApproved:true,minSessions:2,maxDrawdownCents:1000,minEquityCents:20000}});
 const cases=[
 ["declared pass",r=>{},"DECLARED_GATES_MET"],
 ["wrong capital",r=>r.initialCents=100000,"BLOCKED"],
 ["extra engine",r=>r.engines.push("other"),"BLOCKED"],
 ["missing session",r=>r.days.pop(),"BLOCKED"],
 ["deposit",r=>r.days[0].externalCashflowCents=50,"BLOCKED"],
 ["missing native parity",r=>r.evidence.nativeParity=false,"BLOCKED"],
 ["missing real costs",r=>r.evidence.allCostsVerified=false,"BLOCKED"],
 ["unfrozen parameters",r=>r.evidence.frozenParameters=false,"BLOCKED"],
 ["unapproved limits",r=>r.policy.ownerApproved=false,"BLOCKED"],
 ["cannot lower capital floor",r=>r.policy.minEquityCents=19999,"BLOCKED"],
 ["one cent below principal then recovery",r=>Object.assign(r.days[0],{minEquity:19999,intradayDrawdown:501}),"REJECTED"],
 ["drawdown",r=>r.policy.maxDrawdownCents=999,"REJECTED"],
 ["missed day",r=>r.days[1].closingBalance=29999,"REJECTED"],
 ["no trade day",r=>Object.assign(r.days[1],{closingBalance:25000,closingEquity:25000,minEquity:25000,maxEquity:25000,intradayDrawdown:0}),"REJECTED"],
 ["broken equity chain",r=>r.days[1].openingEquity=24999,"BLOCKED"],
 ["short sample",r=>r.policy.minSessions=30,"REJECTED"],
 ["unverified hash",r=>delete r.evidence.hashes.ticks,"BLOCKED"]
 ];
 return cases.map(([name,mut,expected])=>{const r=fixture();mut(r);const a=assess(r);if(a.status!==expected||a.goalProven!==false)throw Error(name+":"+JSON.stringify(a));return name;});
}
if(process.argv.includes('--selftest')) console.log(JSON.stringify({passed:selftest()}));
else if(process.argv[2]) { const {readFileSync}=await import('node:fs'); console.log(JSON.stringify(assess(JSON.parse(readFileSync(process.argv[2],'utf8'))),null,2)); }
