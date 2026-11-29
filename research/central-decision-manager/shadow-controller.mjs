// Shadow-only orchestration. Shared risk and account snapshot are checked before decisions; proposals are not execution. Exit precedence is a testable research policy, not an added owner rule. Atomic execution and source provenance are not supplied.
import {decideLearned} from './learned-manager.mjs';
import {planExit} from './exit-manager.mjs';
function coordinate(input, decideEntry, decideExit){
 const result=(action,reason,extra={})=>({mode:"SHADOW_ONLY",action,reason,ordersSent:0,goalProven:false,...extra});
 const {entry,exit}=input??{};
 const e=entry?.account,p=exit?.account;
 if(!e||!p||entry.now!==exit.now||entry.market?.symbol!==exit.market?.symbol||entry.market?.asOf!==exit.market?.asOf||e.asOf!==p.asOf||!Number.isFinite(e.balance)||!Number.isFinite(e.equity)||Math.round(e.balance*100)!==p.balanceCents||Math.round(e.equity*100)!==p.equityCents||Math.round(e.highWaterEquityUsd*100)!==p.highWaterEquityCents||e.capitalLocked!==p.capitalLocked||e.principalBreached!==p.principalBreached||e.principalHistoryVerified!==p.historyVerified||e.externalCashflowUsd!==0||p.externalCashflowCents!==0||e.verified!==true||p.verified!==true)return result("BLOCKED","INCONSISTENT_SHARED_STATE");
 if(!Array.isArray(exit.positions)||!Number.isFinite(e.openRisk)||e.openRisk<0||!Number.isSafeInteger(e.pendingRiskCents)||e.pendingRiskCents<0||e.pendingRiskVerified!==true)return result("BLOCKED","MISSING_AGGREGATE_RISK");
 const stressed=exit.positions.reduce((sum,v)=>sum+(v?.remainingStressLossCents??NaN),e.pendingRiskCents);
 if(!Number.isSafeInteger(stressed)||stressed<0||Math.ceil(e.openRisk*100)<stressed)return result("BLOCKED","UNDERSTATED_PORTFOLIO_RISK");
 const out=decideExit(exit);
 if(out?.mode!=="SHADOW_ONLY"||out.ordersSent!==0)return result("BLOCKED","INVALID_EXIT_RESULT");
 if(out.action==="PROPOSE_CLOSE")return result("PROPOSE_CLOSE",out.reason,{exitProposal:out});
 if(out.action==="BLOCKED")return result("BLOCKED",out.reason,{exitProposal:out});
 if(!["HOLD","FLAT"].includes(out.action))return result("BLOCKED","UNKNOWN_EXIT_STATE");
 const candidate=decideEntry(entry);
 if(candidate?.mode!=="SHADOW_ONLY"||candidate.ordersSent!==0)return result("BLOCKED","INVALID_ENTRY_RESULT");
 if(candidate.action==="NO_TRADE")return result(out.action==="HOLD"?"HOLD":"NO_TRADE",candidate.reason,{entryProposal:candidate});
 if(!["BUY","SELL"].includes(candidate.action)||candidate.requiresAtomicReservation!==true)return result("BLOCKED","INVALID_ENTRY_CANDIDATE");
 return result("PROPOSE_ENTRY",candidate.reason,{entryProposal:candidate,requiresAtomicReservation:true,requiresExecutionRecheck:true});
}
export function decideShadow(input){return coordinate(input,decideLearned,planExit);}
function selftest(){
 const fixture=()=>({entry:{now:100,market:{symbol:"XAUUSD.st",asOf:99},account:{asOf:99,balance:200,equity:205,highWaterEquityUsd:205,capitalLocked:false,principalBreached:false,principalHistoryVerified:true,externalCashflowUsd:0,verified:true,openRisk:12,pendingRiskCents:200,pendingRiskVerified:true}},exit:{now:100,market:{symbol:"XAUUSD.st",asOf:99},account:{asOf:99,balanceCents:20000,equityCents:20500,highWaterEquityCents:20500,capitalLocked:false,principalBreached:false,historyVerified:true,externalCashflowCents:0,verified:true},positions:[{remainingStressLossCents:1000}]}});
 const ex=(action)=>()=>({action,mode:"SHADOW_ONLY",ordersSent:0,reason:"test"});
 const en=()=>({action:"BUY",mode:"SHADOW_ONLY",ordersSent:0,requiresAtomicReservation:true,reason:"test"});
 const cases=[
 ["entry when holding",()=>{},en,ex("HOLD"),"PROPOSE_ENTRY"],
 ["exit wins",()=>{},()=>{throw Error("must not call entry")},ex("PROPOSE_CLOSE"),"PROPOSE_CLOSE"],
 ["blocked exit blocks entry",()=>{},()=>{throw Error("must not call entry")},ex("BLOCKED"),"BLOCKED"],
 ["understated risk",x=>x.entry.account.openRisk=11.99,en,ex("HOLD"),"BLOCKED"],
 ["unverified pending risk",x=>x.entry.account.pendingRiskVerified=false,en,ex("HOLD"),"BLOCKED"],
 ["account mismatch",x=>x.entry.account.equity=206,en,ex("HOLD"),"BLOCKED"],
 ["lock mismatch",x=>x.entry.account.capitalLocked=true,en,ex("HOLD"),"BLOCKED"],
 ["wrong time",x=>x.exit.now=101,en,ex("HOLD"),"BLOCKED"],
 ["no trade while holding",()=>{},()=>({mode:"SHADOW_ONLY",action:"NO_TRADE",ordersSent:0,reason:"test"}),ex("HOLD"),"HOLD"],
 ["no reservation",()=>{},()=>({mode:"SHADOW_ONLY",action:"BUY",ordersSent:0}),ex("HOLD"),"BLOCKED"],
 ["reject claimed order execution",()=>{},()=>({mode:"SHADOW_ONLY",action:"BUY",ordersSent:1}),ex("HOLD"),"BLOCKED"]
 ];
 return cases.map(([name,mut,entry,exit,want])=>{const x=fixture();mut(x);const r=coordinate(x,entry,exit);if(r.action!==want||r.ordersSent!==0||r.goalProven!==false)throw Error(name+JSON.stringify(r));return name});
}
export function controllerSelftest(){return selftest();}
