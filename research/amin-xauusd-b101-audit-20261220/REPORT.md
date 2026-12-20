# Amin XAUUSD B101 audit — 2026-12-20

## Scope
Audit only. No market replay, no parameter optimization, no MT5 order, no account modification. The three allowed signal engines remain Twin (27,1.6,55,2), SMA (21,100), SAR (0.02,0.20). No fourth engine.

## Artifact provenance
Library archive: Amin_B101_PostCostGuard.zip (9,723 bytes)
Archive SHA256: 174125f6e0881d9dc029850d5c0d9d429739c59273964f47c6206a448de4cc32

Extracted files:
- run_b.py SHA256: 73142cbab562cae5268bdbf5fdc019b9ad815a8848a08bd43d5d9e82d020c4d6
- run_b_b100.py SHA256: 07ed4cd47fd9f3e456e294778b15f640fb669880ac4d56a074198230716a655a
- test_guard.py SHA256: d2a05620c61a3b2edde7d687a59fcf16433291faf087180550dee7ebfb6e7d45
- guard.patch SHA256: 27b6cd456c2473537167193fcb344dae638dcc4d69c98f2ea85b26c11a465539

## Reproduced command
`python test_guard.py`

Output:
- B100: net -60.26999999999981; minimum equity 139.7300000000002; max DD 60.26999999999981; trades 1; wins 0; denied 0.
- B101: net 0.0; minimum equity 200.0; max DD 0.0; trades 0; wins 0; denied 1.

## Code-level finding
B101 changes the entry pre-check from `equity > 145` to `equity - (2*sl + 0.07 + spread) > 145`. The stop and post-entry checks remain at `equity <= 145`. This is a $145 internal stop/entry buffer, not the owner's $140 floor. It is not changed in this audit.

The test uses four synthetic ticks with Bid=1970 and Ask=2030. It proves only that this single wide-spread entry is denied before it breaches the internal guard. It does not validate the full hedge/replacement cycle or profitability.

## Research blocker
The full runner imports `/mnt/data/amin_frozen_validation/locked_validate.py`, which is not included in this archive; this audit therefore did not execute the full B replay. Existing Issue #10 evidence reports no authorized independent raw-tick transfer and no fresh untouched six-month dataset presently available to this environment. M15 history is not a substitute for tick replay. No raw tick, reconstructable quote, account identifier, or broker credential is included here.

## Decision
- Keep B100 and B101 immutable as separate comparison artifacts.
- Do not call B101 a $140-floor-certified guard; it currently has a $145 threshold.
- No changes to the losing-position exit rule.
- No changes to StopEngineered_66 or Fixed001_FourSlots.
- No deployment to demo/live.
- No financial acceptance claim: six-month repeatability, >=55% win rate, >=2 payoff ratio, >=$2 average net per trading day, and equity floor >=$140 remain unproven.
