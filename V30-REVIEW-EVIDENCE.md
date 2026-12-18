# V30 consolidated review handoff — 2026-12-18

Scope: retain the existing owner V30 code and all original requirements; no V31 publication. Base original V30: 180c8630ae620ac35b87797317c4c25f28509e7e. The 26 prior numbered corrections are ancestors of c940387fa26226d90b5939c93e58a259f3370bd2. The grouped correction at that commit adds shared preflight cancellation, current file handoff metadata, bounded JS IPC/cleanup and an explicit SIP archive acceptance marker. This follow-up retains source-vs-acceptance failure classification and adds an inventory gate.

## Verified prior evidence, not the latest source
- GitHub Actions 50256483748 (178e2a9ef89c70d9139dc956d4430d7647691ab1): completed success, includes correction 23, actual API33 x86_64 disposable emulator acceptance and ARM64 build. Temporary laboratory signing, not owner production signature or a physical phone.
- GitHub Actions 50256096300 (7d22f3536cca7edd09c1add35b0cbfd6c93d3899): completed success, correction 22.
- The latest consolidated revision requires its own CI results. Do not copy a previous run's PASS to a new source hash.

## Explicitly outstanding
- The original JARVIS-ACCEPTANCE-MATRIX.md remains authoritative: 110 main criteria, recorded 45 PARTIAL, 63 OPEN, 1 DEFERRED, 1 BLOCKED. No criterion is promoted by this inventory.
- Actual phone/ChatGPT exchange, mobile internet recovery, file download/upload, physical installation/launch, stable owner signature, actual call/consent/audio, full project construction beyond isolated JS, authorized live service/account integrations, payment and customer isolation, backup/restore and other open matrix items need criterion-specific implementation and evidence. They are not certified by an emulator.
- Direct Amin Codex session status check in this conversation: MCP SSE probe returned HTTP 429 from openai.org. This is separate from the local Android bridge; cause and fix are unverified.
- No production signing key, live payment or real call was used. No existing phone app was removed or updated. Voice enrollment remains deferred per owner.
- Internal candidate version code is 31 solely to test an in-place upgrade from V30. This is not authorization to release V31.

The workflow checks every Java test is scheduled and original source/asset paths are retained. The check is not a proof of all functionality or a complete manual source audit. The release acceptance matrix remains open until the corresponding evidence exists.

## Additional exact-package acceptance gate
The unified workflow now runs the same staged ARM64 APK payload in two separate disposable translated emulator environments after the regular API33 x86 upgrade test. It checks the source/native digest, exact payload and installed bytes, and then runs pinned instrumentation. API35 does not replace API33; neither substitutes for physical ARM64 hardware or owner-signature acceptance. A missing ABI or runtime failure remains a failed/blocked gate. The original source candidate and the owner certificate are not changed by the test. A transient retry of the same GOAL revision also retains initial alternative eligibility; a new revision consumes it. These changes require their own test results.

## Download-to-update grouped implementation
The browser now computes SHA-256 while saving and reads the selected document back. A mismatch or denied readback is not reported as a verified download. A verified APK may enter the existing owner-authorized update screen using a non-exported same-app entry and a short-lived, single-use in-memory ticket; the APK is copied and its exact digest, package, higher version and installed signer are checked again. The official installer remains mandatory. A private receipt is saved before handoff and checked against the actually installed APK on the next launch of Jarvis. No automatic launch or real owner installation is claimed. This route and the new digest/receipt tests require CI and physical acceptance.
