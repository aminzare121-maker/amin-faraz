#!/usr/bin/env bash
set -euo pipefail
: "${EXPECTED_SOURCE:?source pin}"
: "${LAB_CANDIDATE_NATIVE:?output path}"
mkdir -p lab-evidence
WORK="$(mktemp -d)"
git worktree add --detach "$WORK/source" "$EXPECTED_SOURCE"
trap 'git worktree remove --force "$WORK/source" || true; rm -rf "$WORK"' EXIT
ACTUAL_SOURCE="$(git -C "$WORK/source" rev-parse HEAD)"
test "$ACTUAL_SOURCE" = "$(git rev-parse "$EXPECTED_SOURCE^{commit}")"
printf '%s\n' "$ACTUAL_SOURCE" > lab-evidence/native-source-commit.txt
export GOTOOLCHAIN=local
test "$(go env GOVERSION)" = go1.27.5
GOROOT="$(go env GOROOT)"
# Independently reproduce upstream proposed one-line guard (Go issue 83279,
# PR 83280/CL 866343); no other source change. Do not mutate installed GOROOT.
python3 - "$GOROOT" "$WORK" <<'PY' | tee lab-evidence/vdso-patch.txt
import pathlib,sys,json,difflib
root,work=map(pathlib.Path,sys.argv[1:])
src=root/'src/runtime/vdso_linux.go'
old=src.read_text()
needle='func vdsoFindVersion(info *vdsoInfo, ver *vdsoVersionKey) int32 {\n\tif !info.valid {'
replacement='func vdsoFindVersion(info *vdsoInfo, ver *vdsoVersionKey) int32 {\n\tif !info.valid || info.verdef == nil {'
assert old.count(needle)==1
new=old.replace(needle,replacement,1)
dst=work/'vdso_linux.go'
dst.write_text(new)
(work/'overlay.json').write_text(json.dumps({'Replace':{str(src):str(dst)}}))
print(''.join(difflib.unified_diff(old.splitlines(True),new.splitlines(True),fromfile='original',tofile='candidate')))
PY
NDK="$(find "$ANDROID_HOME/ndk" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -1)"
ARM_CC="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android26-clang"
test -x "$ARM_CC"
# Match the original release workflow: resolve dependencies, test on the host,
# then select the NDK ARM compiler only for the Android ARM64 build.
(cd "$WORK/source/native"; go mod tidy; go mod verify; env -u CC -u GOOS -u GOARCH go test ./...; CC="$ARM_CC" CGO_ENABLED=1 GOOS=android GOARCH=arm64 go build -overlay="$WORK/overlay.json" -buildmode=pie -trimpath -o "$LAB_CANDIDATE_NATIVE" .) 2>&1 | tee lab-evidence/native-build.txt
go version -m "$LAB_CANDIDATE_NATIVE" > lab-evidence/candidate-go-build.txt
sha256sum "$LAB_CANDIDATE_NATIVE" > lab-evidence/candidate-native-sha256.txt
test -s "$LAB_CANDIDATE_NATIVE"
