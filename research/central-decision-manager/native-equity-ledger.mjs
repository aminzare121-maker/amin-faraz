// Native replay equity trace -> daily acceptance input. Integer cents; chronological observed equity. Source labels do not establish provenance; completeness of every tick and actual fills must be independently audited. No order API.
export function buildDailyLedger({sessions,snapshots}={}){
 const integer=Number.isSafeInteger;
 const fail=(reason,index)=>({status:"BLOCKED",reason,index});
 if(!Array.isArray(sessions)||!sessions.length||!Array.isArray(snapshots)||!snapshots.length)return fail("MISSING_NATIVE_EQUITY_TRACE");
 if(!sessions.every((s,i)=>s&&typeof s.date==="string"&&/^\d{4}-\d{2}-\d{2}$/.test(s.date)&&integer(s.startMs)&&integer(s.endMs)&&s.startMs<s.endMs&&(!i||(s.startMs>sessions[i-1].endMs&&s.date>sessions[i-1].date))))return fail("INVALID_SESSION_CALENDAR");
 let j=0,prev=null,locked=false,breached=false,high=20000,globalLow=20000,globalDD=0;
 const days=[];
 for(const s of sessions){
  let d=null,dayPeak=null;
  while(j<snapshots.length&&snapshots[j].timeMs<=s.endMs){
   const x=snapshots[j];
   if(!x||!integer(x.timeMs)||x.timeMs<s.startMs||!integer(x.sequence)||x.sequence<0||!integer(x.balanceCents)||!integer(x.equityCents)||x.cashflowCents!==0||x.source!=="NATIVE_REPLAY")return fail("INVALID_SNAPSHOT",j);
   if(prev&&(x.timeMs<prev.timeMs||(x.timeMs===prev.timeMs&&x.sequence<=prev.sequence)))return fail("UNORDERED_OR_DUPLICATE_SNAPSHOT",j);
   if(!d){
    if(x.timeMs!==s.startMs)return fail("MISSING_SESSION_OPEN",j);
    if(prev&&(x.balanceCents!==prev.balanceCents||x.equityCents!==prev.equityCents))return fail("UNACCOUNTED_SESSION_GAP",j);
    if(!prev&&(x.balanceCents!==20000||x.equityCents!==20000))return fail("WRONG_INITIAL_CAPITAL",j);
    d={date:s.date,complete:true,externalCashflowCents:0,openingBalance:x.balanceCents,openingEquity:x.equityCents,minEquity:x.equityCents,maxEquity:x.equityCents,minEquityAfterLock:null,intradayDrawdown:0};
    dayPeak=x.equityCents;
   }
   high=Math.max(high,x.equityCents);globalLow=Math.min(globalLow,x.equityCents);globalDD=Math.max(globalDD,high-x.equityCents);
   if(high>=26000)locked=true;
   const floor=locked?20000:14000;
   if(x.equityCents<floor)breached=true;
   d.minEquity=Math.min(d.minEquity,x.equityCents);d.maxEquity=Math.max(d.maxEquity,x.equityCents);
   if(locked)d.minEquityAfterLock=d.minEquityAfterLock===null?x.equityCents:Math.min(d.minEquityAfterLock,x.equityCents);
   dayPeak=Math.max(dayPeak,x.equityCents);d.intradayDrawdown=Math.max(d.intradayDrawdown,dayPeak-x.equityCents);
   d.closingBalance=x.balanceCents;d.closingEquity=x.equityCents;prev=x;j++;
  }
  if(!d||prev.timeMs!==s.endMs)return fail("MISSING_SESSION_CLOSE",j);
  days.push(d);
 }
 if(j!==snapshots.length)return fail("SNAPSHOTS_OUTSIDE_CALENDAR",j);
 return {status:"LEDGER_BUILT",days,expectedDates:sessions.map(s=>s.date),capitalLocked:locked,principalBreached:breached,highWaterEquityCents:high,minimumEquityCents:globalLow,maxDrawdownCents:globalDD,sourceCoverageProven:false};
}
function test(){
 const make=(vals)=>({sessions:[{date:"2026-11-02",startMs:1,endMs:4},{date:"2026-11-03",startMs:10,endMs:12}],snapshots:vals.map(([timeMs,equityCents,balanceCents],sequence)=>({timeMs,sequence,equityCents,balanceCents,cashflowCents:0,source:"NATIVE_REPLAY"}))});
 const a=()=>make([[1,20000,20000],[2,14000,20000],[3,26000,25000],[4,25000,25000],[10,25000,25000],[11,20000,25000],[12,30000,30000]]);
 const cases=[["allowed dip and lock",()=>{},r=>r.status==="LEDGER_BUILT"&&!r.principalBreached&&r.days[0].minEquity===14000&&r.days[0].minEquityAfterLock===25000&&r.days[1].minEquityAfterLock===20000],["140 breach",x=>x.snapshots[1].equityCents=13999,r=>r.principalBreached],["same day post-lock breach",x=>{x.snapshots[3].equityCents=19999;x.snapshots[4].equityCents=19999},r=>r.principalBreached&&r.days[0].minEquityAfterLock===19999],["next day breach",x=>x.snapshots[5].equityCents=19999,r=>r.principalBreached],["missing close",x=>x.snapshots.pop(),r=>r.reason==="MISSING_SESSION_CLOSE"],["missing open",x=>x.snapshots.shift(),r=>r.reason==="MISSING_SESSION_OPEN"],["deposit",x=>x.snapshots[2].cashflowCents=5000,r=>r.reason==="INVALID_SNAPSHOT"],["gap",x=>x.snapshots[4].balanceCents=24000,r=>r.reason==="UNACCOUNTED_SESSION_GAP"],["unordered",x=>x.snapshots[2].timeMs=1,r=>r.reason==="UNORDERED_OR_DUPLICATE_SNAPSHOT"],["wrong capital",x=>x.snapshots[0].balanceCents=100000,r=>r.reason==="WRONG_INITIAL_CAPITAL"],["extra snapshot",x=>x.snapshots.push({...x.snapshots.at(-1),timeMs:13}),r=>r.reason==="SNAPSHOTS_OUTSIDE_CALENDAR"],["synthetic source rejected",x=>x.snapshots[2].source="OHLC",r=>r.reason==="INVALID_SNAPSHOT"],["equity peaks correctly",()=>{},r=>r.highWaterEquityCents===30000&&r.maxDrawdownCents===6000]];
 return cases.map(([name,mut,ok])=>{const x=a();mut(x);const r=buildDailyLedger(x);if(!ok(r))throw Error(name+JSON.stringify(r));return name;});
}
if(process.argv.includes('--selftest')) console.log(JSON.stringify({passed:test()}));
else if(process.argv[2]){const {readFileSync}=await import('node:fs');console.log(JSON.stringify(buildDailyLedger(JSON.parse(readFileSync(process.argv[2],'utf8'))),null,2));}
