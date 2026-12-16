# Jarvis browser 0.1.4 — owner release gate

The public CI APK is a **debug review artifact**, not an update-safe owner release. The repair package is `com.amin.jarvis.browserreview.repair`; the original browser remains untouched. A fresh browser package has separate account/session data.

For a stable release, use the existing owner-controlled keystore and certificate pin. On an authorized build host, build the unsigned ARM64 release with `gradle --no-daemon :app:assembleRelease` from gecko-shell, then use `bash sign_owner_browser.sh app/build/outputs/apk/release/app-release-unsigned.apk <new-output.apk>`. The environment variables match the existing main-app owner signing process. Never send the keystore/passwords through chat or commit them. The signer fails closed if keys or pin are missing or mismatched.

If a debug repair package has already been installed, an owner release with a different signature cannot update it. Do not remove the user's existing browser without explicit approval.

Acceptance: identical package and owner signer across releases; increment versionCode for subsequent updates; test the actual owner's phone and selected live conversation (opening tools, request/reply, permitted device action, stop/revoke). Synthetic Android 13 and JS bridge tests do not establish this final acceptance. The current bridge exposes only status/battery/storage/connection; it does not provide general phone control or remote screen capture.
