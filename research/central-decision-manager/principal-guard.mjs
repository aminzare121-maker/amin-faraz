// Research-only wrapper. Two-stage owner-authorized equity floor is a test criterion, not an insurance guarantee. Stress loss estimates are not absolute bounds; gaps may exceed them. No live order interface. Existing manager is unchanged.
import {decide} from './manager.mjs';
export function principalGate(input) {
 const no=reason=>({allowed:false,reason,mode:"SHADOW_ONLY",ordersSent:0});
 const a=input?.account;
 if(input?.symbol!=="XAUUSD.st"||!a||a.verified!==true||!Number.isFinite(input.now)||!Number.isFinite(a.asOf)||a.asOf>input.now||!Number.isFinite(input.policy?.maxAgeMs)||input.policy.maxAgeMs<=0||input.now-a.asOf>input.policy.maxAgeMs)return no("ACCOUNT_NOT_VERIFIED");
 const ids=["AminTwinDemo","AminSARDemo","AminSMACrossDemo"];
 if(!Array.isArray(input.registry)||input.registry.length!==3||!ids.every(id=>input.registry.some(e=>e?.id===id)))return no("WRONG_ENGINE_SCOPE");
 if(![a.equity,a.balance,a.openRisk].every(x=>Number.isFinite(x)&&x>=0)||a.externalCashflowUsd!==0||a.principalHistoryVerified!==true||a.principalBreached!==false)return no("PRINCIPAL_HISTORY_NOT_VERIFIED");
 // The replay/ledger must persist the verified all-time equity high across restarts.
 if(!Number.isFinite(a.highWaterEquityUsd)||a.highWaterEquityUsd<Math.max(200,a.equity)||typeof a.capitalLocked!=="boolean"||a.capitalLocked!==(a.highWaterEquityUsd>=260))return no("LOCK_HISTORY_NOT_VERIFIED");
 const floor=a.capitalLocked?20000:14000;
 const cushion=Math.floor(Math.min(a.equity,a.balance)*100)-floor-Math.ceil(a.openRisk*100);
 if(cushion<=0)return no("NO_RISK_CAPACITY_ABOVE_PRINCIPAL");
 if(!Array.isArray(input.preflight))return no("NO_PREFLIGHT");
 const filtered=input.preflight.filter(c=>c&&c.verified===true&&c.costsVerified===true&&c.orderCheckPassed===true&&c.stressEvidenceVerified===true&&Number.isFinite(c.maxLossUsd)&&c.maxLossUsd>0&&Number.isFinite(c.stressLossUsd)&&c.stressLossUsd>=c.maxLossUsd&&Math.ceil(c.stressLossUsd*100)<=cushion);
 if(!filtered.length)return no("STRESS_LOSS_EXCEEDS_PRINCIPAL_BUFFER");
 return {allowed:true,mode:"SHADOW_ONLY",riskCapacityCents:cushion,principalFloorCents:floor,capitalLocked:a.capitalLocked,preflight:filtered,ordersSent:0};
}
export function decideProtected(input){const gate=principalGate(input);if(!gate.allowed)return {...gate,action:'NO_TRADE'};return {...decide({...input,preflight:gate.preflight}),principalRiskCapacityCents:gate.riskCapacityCents,principalFloorCents:gate.principalFloorCents,capitalLocked:gate.capitalLocked,ordersSent:0};}
function test(){
 const fixture=()=>({symbol:"XAUUSD.st",now:1000,policy:{maxAgeMs:100},registry:["AminTwinDemo","AminSARDemo","AminSMACrossDemo"].map(id=>({id})),account:{verified:true,asOf:999,equity:250,balance:250,highWaterEquityUsd:260,capitalLocked:true,openRisk:0,externalCashflowUsd:0,principalHistoryVerified:true,principalBreached:false},preflight:[{verified:true,costsVerified:true,orderCheckPassed:true,stressEvidenceVerified:true,maxLossUsd:5,stressLossUsd:10}]});
 const cases=[["profit buffer",()=>{},true],["initial 200 with allowance",x=>{x.account.balance=x.account.equity=x.account.highWaterEquityUsd=200;x.account.capitalLocked=false},true],["initial loss exceeds 60",x=>{x.account.balance=x.account.equity=x.account.highWaterEquityUsd=200;x.account.capitalLocked=false;x.preflight[0].stressLossUsd=60.01},false],["initial floor 140",x=>{x.account.balance=x.account.equity=140;x.account.highWaterEquityUsd=200;x.account.capitalLocked=false},false],["after lock at 200",x=>{x.account.balance=x.account.equity=200},false],["lock cannot reset",x=>{x.account.capitalLocked=false},false],["threshold reached but lock absent",x=>{x.account.equity=260;x.account.highWaterEquityUsd=260;x.account.capitalLocked=false},false],["missing high water",x=>{delete x.account.highWaterEquityUsd},false],["below principal",x=>x.account.equity=199.99,false],["unrealized gains only",x=>x.account.balance=200,false],["cash injection",x=>x.account.externalCashflowUsd=50,false],["earlier breach recovered",x=>x.account.principalBreached=true,false],["unknown history",x=>delete x.account.principalHistoryVerified,false],["stress beyond buffer",x=>x.preflight[0].stressLossUsd=50.01,false],["existing risk",x=>x.account.openRisk=45,false],["missing stress evidence",x=>delete x.preflight[0].stressEvidenceVerified,false],["stale account",x=>x.account.asOf=899,false],["wrong engine",x=>x.registry[2].id="other",false],["negative stress",x=>x.preflight[0].stressLossUsd=-1,false]];
 return cases.map(([name,mut,expect])=>{const x=fixture();mut(x);const r=principalGate(x);if(r.allowed!==expect||r.ordersSent!==0)throw Error(name);return name});
}
if(process.argv.includes('--selftest'))console.log(JSON.stringify({passed:test()}));
