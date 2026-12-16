#!/usr/bin/env bash
# Accept legacy and new apksigner reports, but only one signer and one unique SHA-256 identity.
set -euo pipefail
[[ $# == 1 && -f "$1" ]] || exit 2
awk '
  /^Number of signers: / { counts++; if ($NF != "1") bad=1 }
  /^(Signer #[0-9]+|V[1234]([.][0-9]+)? Signer):? certificate SHA-256 digest: / {
    value=tolower($NF)
    if (length(value)!=64 || value !~ /^[0-9a-f]+$/) bad=1
    if (found && value!=digest) bad=1
    digest=value; found++
  }
  END { if (counts!=1 || !found || bad) exit 1; print digest }
' "$1"
