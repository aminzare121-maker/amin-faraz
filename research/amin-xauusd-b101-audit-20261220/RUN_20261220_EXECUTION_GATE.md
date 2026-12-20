# XAUUSD execution gate — 2026-12-20

## Scope and immutable constraints
Research-only. Exactly three signal engines: Twin (27,1.6,55,2), SMA (21,100), SAR (0.02,0.20). No fourth signal engine. Branch A and branch B remain independent. No MT5 order, no demo/live deployment, no account modification, no raw-tick upload, no parameter optimization.

Owner policy: initial equity $200; hard equity floor $140; fixed 0.01 lot for current research; up to four concurrent positions only when independently valid; average net target >=$2 per trading day including no-trade days; win rate >=55%; average winner / absolute average loser >=2; repeatability >=6 months. Branch B must preserve the owner's losing-position exit rule.

## Newly reconciled evidence
1. GitHub Issue amin-mt5-review#10, comment 7200063635, reports owner-local ePlanet demo archive: 6,952,761 ticks in 18 daily files, 2026-10-27 through 2026-11-19. It explicitly prohibits raw upload absent permission. This is owner-reported local evidence, not independently materialized data in this environment.
2. Issue comment 7200114225 reports the data exists locally but says the executable engine mismatch is the blocker: deployed file volume 0.03; SAR rule not verified as the required three-point rule; central manager PR #124 not connected to complete order/exit/cost path.
3. Issue comment 7201240702 reports SAR alignment diagnostic: 361 opportunities (171 buy, 190 sell), but full_replay_certified=false and financial_replay=false. It is not a financial backtest.
4. Issue comment 7201612872 reports 18-day modeled outcomes: Twin +$18.85 / 13 trades / DD $16.76; SAR -$266.71 / 149 / DD $285.44; SMA -$108.74 / 32 / DD $109.19. These are owner-provided image-derived results, not independently rerun. The same comment says the 48-combination search had 0/48 positive candidates and was not a tick replay or untouched OOS test.
5. The latest B101 audit (comment 7882232115) was reproduced with python test_guard.py: B100 net -$60.27, min equity $139.73, DD $60.27, 1 trade; B101 net $0, min equity $200, DD $0, 0 trades, 1 denied entry. The four input ticks are synthetic. B101 entry and stop checks use $145, not the owner's $140 floor. It is a single-case guard regression, not a B-cycle or profitability validation.
6. Amin_Frozen_Validation_Ready_FA.md says Jan-Feb 2023 control replay was reproducible but not independent OOS; 2023 H1 has been consumed. The one-year M15 file is not tick data. export_ticks.zip and export_ticks_new.zip lacked authorized raw-byte materialization in the previous audit. Six fresh monthly archives Jul-Dec 2023 were not found in the approved Windows folder search; that search did not cover the whole machine.

## PR #124 status
PR #124 is open and draft, not merged. Its own description states that real three-engine adapters, actual broker costs/ticks, outcome generator, atomic reservation, and exit/execution integration remain unverified or unimplemented. Its 22 synthetic logic tests do not establish financial replay or executable readiness. Do not merge or deploy on this evidence.

## Execution decision
- Keep B100 and B101 immutable as separate comparison artifacts.
- Keep StopEngineered_66 and Fixed001_FourSlots unchanged.
- Do not adjust the $145 internal B101 guard in this audit; do not relabel it as a $140-certified guard.
- Do not change B's losing-position exit rule.
- Do not repeat optimization on consumed data.
- Next valid work requires an authorized local replay path for the owner-held tick archive plus exact engine-version/rule provenance and complete replay dependencies. If raw transfer remains prohibited, run only on the owner's machine and export non-reconstructable aggregate evidence after permission review.
- Before any market replay, resolve the exact production-version discrepancies (0.03 vs 0.01 lot; SAR three-point semantics; Twin/SMA applied-price/timeframe; cost and exit integration) against owner-approved code. No guessed substitutes.

## Acceptance status
NOT ACCEPTED. No evidence currently proves the $140 floor under all paths, >=$2 average net per trading day, >=55% win rate, >=2 payoff ratio, or six-month repeatability for either branch. No candidate is authorized for MT5 demo.