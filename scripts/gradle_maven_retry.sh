#!/usr/bin/env bash
# Retry only confirmed Maven HTTP 429; retain the official repositories.
set -euo pipefail
log="$(mktemp)"
trap 'rm -f "$log"' EXIT
delay=30
while true; do
  set +e
  gradle --no-daemon --max-workers=2 "$@" 2>&1 | tee "$log"
  rc=${PIPESTATUS[0]}
  set -e
  if [[ "$rc" == 0 ]]; then exit 0; fi
  if ! grep -Eq 'Received status code 429 from server|HTTP (status )?429' "$log"; then exit "$rc"; fi
  echo "Maven rate limited this build. Retrying after ${delay}s within the CI job lifetime."
  sleep "$delay"
  delay=$((delay < 120 ? delay * 2 : 120))
done
