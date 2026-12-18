# JARVIS AMIN V31 — consolidated source candidate

Owner directive 2026-12-18: carry the entire existing V30 code and accumulated corrections into V31 after the grouped review. No fresh project, no file deletion, no new owner signing key.

## Exact lineage
- Original V30: 180c8630ae620ac35b87797317c4c25f28509e7e (jarvis-public-build-20261216).
- Final V30 review snapshot inherited verbatim: 7e93be7c7b79b9632438ae264c4fc720af5b6a99 (jarvis-v30-incremental-fixes-20261218).
- GitHub comparison at handoff: 38 commits ahead, 0 behind, 74 changed paths, no removed files. Includes all 26 numbered corrections and subsequent grouped changes, not just the first recovery candidate.
- V31 branch: jarvis-v31-consolidated-20261218. Existing V30 branches remain unchanged.
- Package: com.amin.v15.jarvisreview.unified. Version code: 31 (original installed V30 was 30); visible version: 0.1.31-unified-review. Extension 0.1.9 retained.
- This consolidation changes only release identity/test expectations and workflow routing; all application implementations inherit V30 review directly. No commercial feature is enabled by the rename.

## Acceptance and release restrictions
- Last fully successful prior unified build: 50258490340 (59894a12f150ba6c91731b46e228b1f6e77ca7c7), including API33 x86 emulator upgrade and staged ARM64 artifact. Subsequent grouped sources have separate ongoing runs. The exact ARM64 lab and new download-to-install path must pass their own tests; no prior PASS is reused as V31 acceptance.
- The V31 workflow uses the exact same-run unsigned ARM64 artifact in disposable translated Android 13 and 15 labs after the API33 x86 upgrade test. Temporary lab signatures are never released to the owner.
- No production APK signing, publication, installation, or physical phone acceptance is claimed. Original owner key and certificate pin must be verified, with an authorized signing path. Do not generate a replacement owner key or uninstall V30.
- Direct device access previously returned HTTP 429; real account chat, call/audio, payment, general-purpose autonomous builds, and other open requirements remain unverified or unimplemented. Preserve the authoritative 110-criterion JARVIS-ACCEPTANCE-MATRIX.md and V30-REVIEW-EVIDENCE.md without claiming all criteria passed. Voice enrollment remains last.
- Review status is a candidate, not an accepted commercial release. A failing CI gate blocks delivery, and the original source lineage must remain intact.

## Compile gate correction after consolidation
V30 review run 50260267850 failed the ARM64 Java compile step on three unresolved View constants in BrowserActivity. V31 imports android.view.View; no feature is removed and no runtime test is substituted for the compile gate. The updated V31 commit requires its own CI result. The preserved V30 snapshot is unchanged.
