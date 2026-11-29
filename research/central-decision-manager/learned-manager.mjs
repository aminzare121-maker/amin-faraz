// Experimental integration of existing learning and principal guard. No execution API. The ranking policy is a hypothesis, not a fixed owner trading rule. Inputs require native evidence; flags alone are not provenance.
import {learnEdges} from './context-learning.mjs';
import {principalGate} from './principal-guard.mjs';
function selectCandidate(input, learn, protect) {
 const no=(reason,extra={})=>({mode:"SHADOW_ONLY",action:"NO_TRADE",reason,ordersSent:0,goalProven:false,...extra});
 const {now,registry,signals,observations,trainingCutoffMs,learningPolicy,market,account,preflight,reservations,policy}=input??{};
 const positive=x=>Number.isFinite(x)&&x>0;
 const ids=["AminTwinDemo","AminSARDemo","AminSMACrossDemo"];
 if(!Number.isSafeInteger(now)||!positive(policy?.maxAgeMs)||!market||market.symbol!=="XAUUSD.st"||!Number.isSafeInteger(market.asOf)||market.asOf>now||now-market.asOf>policy.maxAgeMs||!positive(market.bid)||!positive(market.ask)||market.ask<market.bid||market.sessionOpen!==true)return no("MARKET_NOT_READY");
 if(!Array.isArray(reservations)||!Array.isArray(preflight)||!Array.isArray(signals)||!Array.isArray(registry))return no("INPUT_MISSING");
 if(reservations.some(r=>!r||typeof r.signalId!=="string"||!ids.includes(r.engineId)||!["RESERVED","SENT","OPEN","CLOSED","CANCELLED"].includes(r.state)))return no("INVALID_RESERVATION_LEDGER");
 const ranking=learn({registry,observations,signals,trainingCutoffMs,decisionMs:now,policy:learningPolicy});
 if(ranking.status!=="RESEARCH_RANKING")return no(ranking.reason??"LEARNING_BLOCKED");
 const candidates=[];
 for(const r of ranking.ranks){
  if(!positive(r.scoreR))continue;
  const signal=signals.find(s=>s.engineId===r.engineId&&s.signalId===r.signalId&&s.version===r.version);
  if(!signal||reservations.some(x=>x.engineId===r.engineId&&x.signalId===r.signalId&&x.state!=="CANCELLED"))continue;
  const eligible=preflight.filter(c=>c&&c.engineId===r.engineId&&c.version===r.version&&c.signalId===r.signalId&&c.timeframe===r.timeframe&&c.symbol===market.symbol&&c.side===r.side&&positive(c.lot)&&positive(c.entry)&&positive(c.stop)&&Number.isSafeInteger(c.checkedAt)&&c.checkedAt<=now&&now-c.checkedAt<=policy.maxAgeMs&&Number.isSafeInteger(c.expiresAt)&&c.expiresAt>=now&&Number.isFinite(c.costUsd)&&c.costUsd>=0&&c.costUsd<=c.maxLossUsd&&Number.isFinite(c.freeMarginAfter)&&c.freeMarginAfter>=0&&((r.side==="BUY"&&c.entry===market.ask&&c.stop<c.entry)||(r.side==="SELL"&&c.entry===market.bid&&c.stop>c.entry)));
  const gate=protect({symbol:market.symbol,now,policy,registry,account,preflight:eligible});
  if(!gate.allowed)continue;
  for(const c of gate.preflight)candidates.push({rank:r,c,floor:gate.principalFloorCents,buffer:gate.riskCapacityCents});
 }
 if(!candidates.length)return no("NO_EVIDENCE_BACKED_FEASIBLE_CANDIDATE",{ranking});
 // Hypothesis: rank by net risk-normalized training edge; tie-break by lower stressed loss.
 candidates.sort((a,b)=>b.rank.scoreR-a.rank.scoreR||a.c.stressLossUsd-b.c.stressLossUsd||a.c.lot-b.c.lot||a.rank.engineId.localeCompare(b.rank.engineId)||a.rank.signalId.localeCompare(b.rank.signalId));
 const {rank:r,c,floor,buffer}=candidates[0];
 return {mode:"SHADOW_ONLY",action:r.side,reason:"RESEARCH_CANDIDATE",engineId:r.engineId,version:r.version,timeframe:r.timeframe,signalId:r.signalId,lot:c.lot,entry:c.entry,stop:c.stop,stressLossUsd:c.stressLossUsd,scoreR:r.scoreR,principalFloorCents:floor,principalRiskCapacityCents:buffer,expiresAt:Math.min(c.expiresAt,signals.find(s=>s.engineId===r.engineId&&s.signalId===r.signalId).expiresAtMs),requiresAtomicReservation:true,ordersSent:0,goalProven:false};
}
export function decideLearned(input){return selectCandidate(input,learnEdges,principalGate);}
function selftest(learn,protect){
 const ids=["AminTwinDemo","AminSARDemo","AminSMACrossDemo"],version="b".repeat(64);
 const fixture=()=>({now:200,trainingCutoffMs:100,learningPolicy:{shrinkSessions:2,uncertaintyPenalty:1,minTrainingSessions:2},policy:{maxAgeMs:20},registry:ids.map(id=>({id,version})),market:{symbol:"XAUUSD.st",asOf:199,bid:4000,ask:4000.2,sessionOpen:true},account:{verified:true,asOf:199,equity:200,balance:200,highWaterEquityUsd:200,capitalLocked:false,openRisk:0,externalCashflowUsd:0,principalHistoryVerified:true,principalBreached:false},reservations:[],signals:ids.map((engineId,i)=>({engineId,version,signalId:"new"+i,timeframe:"M3",side:"BUY",regime:"RANGE",symbol:"XAUUSD.st",knownAtMs:190,expiresAtMs:210,nativeParity:true})),observations:ids.flatMap((engineId,i)=>[1,2,3].map(j=>({engineId,version,signalId:"old"+j,sessionId:"d"+j,timeframe:"M3",side:"BUY",regime:"RANGE",symbol:"XAUUSD.st",signalAtMs:j*10,closedAtMs:j*10+1,nativeParity:true,costsVerified:true,shadow:true,netUsd:[1,3,-1][i],initialRiskUsd:1}))),preflight:ids.map((engineId,i)=>({engineId,version,signalId:"new"+i,timeframe:"M3",symbol:"XAUUSD.st",side:"BUY",lot:.01,entry:4000.2,stop:3995,checkedAt:199,expiresAt:208,verified:true,costsVerified:true,orderCheckPassed:true,stressEvidenceVerified:true,maxLossUsd:6,stressLossUsd:10,costUsd:1,freeMarginAfter:170}))});
 const cases=[
 ["best engine selected",()=>{},r=>r.engineId===ids[1]&&r.action==="BUY"],
 ["fallback when highest edge exceeds buffer",x=>x.preflight[1].stressLossUsd=61,r=>r.engineId===ids[0]],
 ["no viable candidate",x=>x.preflight.forEach(c=>c.stressLossUsd=61),r=>r.action==="NO_TRADE"],
 ["duplicate signal excluded",x=>x.reservations.push({engineId:ids[1],signalId:"new1",state:"OPEN"}),r=>r.engineId===ids[0]],
 ["wrong preflight identity",x=>x.preflight[1].signalId="wrong",r=>r.engineId===ids[0]],
 ["wrong bid ask price",x=>x.preflight[1].entry=4000,r=>r.engineId===ids[0]],
 ["future outcome ignored",x=>x.observations.push({...x.observations[0],signalId:"future",signalAtMs:110,closedAtMs:120,netUsd:999999}),r=>r.engineId===ids[1]],
 ["capital lock respected",x=>Object.assign(x.account,{capitalLocked:true,highWaterEquityUsd:260}),r=>r.action==="NO_TRADE"],
 ["stale market",x=>x.market.asOf=170,r=>r.reason==="MARKET_NOT_READY"],
 ["no orders",()=>{},r=>r.ordersSent===0&&r.goalProven===false&&r.requiresAtomicReservation===true],
 ["version mismatch",x=>x.preflight[1].version="c".repeat(64),r=>r.engineId===ids[0]],
 ["unknown costs",x=>x.preflight[1].costsVerified=false,r=>r.engineId===ids[0]],
 ["no negative edge entry",x=>x.observations.forEach(o=>o.netUsd=-1),r=>r.action==="NO_TRADE"],
 ["lot tie lower stress",x=>x.preflight.push({...x.preflight[1],lot:.02,stressLossUsd:20}),r=>r.lot===.01],
 ["missing lock history",x=>delete x.account.highWaterEquityUsd,r=>r.action==="NO_TRADE"]
 ];
 return cases.map(([name,mut,ok])=>{const x=fixture();mut(x);const r=selectCandidate(x,learn,protect);if(!ok(r))throw Error(name+JSON.stringify(r));return name;});
}
export function integrationSelftest(){return selftest(learnEdges,principalGate);}
