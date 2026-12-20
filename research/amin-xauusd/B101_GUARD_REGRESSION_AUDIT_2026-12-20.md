# Amin XAUUSD — B101 guard regression audit
Date: 2026-12-20
Branch: research/amin-xauusd-b101-audit-20261220

## Scope
Audit only the B101 post-cost entry guard against its archived B100 predecessor. This is a deterministic unit/regression test, not a market backtest. No MT5 terminal, account, demo order, or live order was touched.

## Preserved constraints
- Strategy engines remain Twin (27,1.6,55,2), SMA (21,100), SAR (0.02,0.20) only.
- Research lot remains 0.01; initial equity $200; hard equity floor $140.
- A and B remain independent parallel research branches. This audit changes neither A nor the B losing-position exit rule.
- StopEngineered_66 and Fixed001_FourSlots remain immutable baselines.

## Reproduction
Source archive: Library /موتور ترید امین/Amin_B101_PostCostGuard.zip
Files inspected: run_b.py, run_b_b100.py, test_guard.py, guard.log, guard.patch.
Command: python test_guard.py
Test input is a four-tick synthetic wide-spread edge case (Bid=1970, Ask=2030), not broker history.

## Observed result
| Version | Net P/L | Minimum equity | Max drawdown | Trades | Wins | Denied entries |
|---|---:|---:|---:|---:|---:|---:|
| B100 | -60.27 | 139.73 | 60.27 | 1 | 0 | 0 |
| B101 | 0.00 | 200.00 | 0.00 | 0 | 0 | 1 |

B101 adds estimated immediate spread/slippage/commission to the pre-entry equity guard. It rejects the test entry that B100 accepts and that breaches the $140 floor in this synthetic case.

## Interpretation
- Regression assertion passed for this one edge case.
- B101 is not shown profitable; the test is passed by rejecting the entry.
- No historical performance metrics (win rate, payoff ratio, six-month repeatability) can be inferred from this test.
- The guard uses modeled costs and cannot guarantee floor preservation across gaps or execution slippage.
- This test does not validate the A branch, Twin/SMA/SAR integration, the A-to-B trigger chain, or the full B hedge cycle.

## Validation gate / blockers
The frozen validation note in Library (Amin_Frozen_Validation_Ready_FA.md) says the 2023 Jan-Feb control reproduced prior outputs but is consumed data; the 2025-11-05 to 2026-11-05 M15 file is candle data, not tick replay; and the later tick archives were not available for authorized raw-byte materialization. It explicitly reports no fresh out-of-sample result. Issue #10 comment 7201612872 also records that its 18-day modeled comparison had no accepted candidate and was not a fresh tick replay.

Next valid step: acquire/locally validate authorized, untouched tick periods totaling at least six months, then run locked A and B implementations unchanged in separate ledgers. Do not optimize on consumed periods. Keep raw ticks and reconstructable prices out of GitHub.
