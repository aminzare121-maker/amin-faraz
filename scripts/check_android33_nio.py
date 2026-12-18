"""Reject the NIO convenience calls that caused a real Android 13 test failure.
This is a focused compatibility regression check, not a complete Android API audit.
Host-only Java tests under tests/ are intentionally outside the Android source set.
"""
from pathlib import Path
import re
import sys

roots = [Path("app/src"), Path("gecko-shell/app/src"), Path("unified-shell/app/src")]
files = sorted(p for root in roots for p in root.rglob("*.java"))
if not files:
    raise SystemExit("No Android Java sources found")
pattern = re.compile(r"\bFiles\s*\.\s*(?:writeString|readString)\s*\(")
findings = []
for path in files:
    for number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        if pattern.search(line):
            findings.append(f"{path}:{number}: {line.strip()}")
if findings:
    print("\n".join(findings), file=sys.stderr)
    raise SystemExit("ANDROID33_NIO_COMPATIBILITY=FAIL")
print(f"ANDROID33_NIO_COMPATIBILITY=PASS; scanned {len(files)} Java files for Files.writeString/readString")
