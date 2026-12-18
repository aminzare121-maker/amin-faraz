"""V30 audit inventory: source preservation and test inclusion.
This does not certify feature behavior or physical-device acceptance.
"""
from pathlib import Path
import collections
import re
import subprocess

BASE = "180c8630ae620ac35b87797317c4c25f28509e7e"
workflow = Path(".github/workflows/jarvis-unified-public.yml").read_text(encoding="utf-8")
tests = sorted(Path("tests").rglob("*.java"))
if not tests:
    raise SystemExit("No Java tests")
missing = []
for p in tests:
    body = p.read_text(encoding="utf-8")
    package = re.search(r"^\s*package\s+([\w.]+)\s*;", body, re.M)
    qualified = (package.group(1) + "." if package else "") + p.stem
    if p.as_posix() not in workflow or not re.search(
        r"java\s+-cp\s+review-out\s+" + re.escape(qualified) + r"\b", workflow
    ):
        missing.append(p.as_posix())
if missing:
    raise SystemExit("Unscheduled Java tests: " + ", ".join(missing))
roots = ["app/src", "gecko-shell/app/src", "unified-shell/app/src", "native"]
original = subprocess.check_output(["git", "ls-tree", "-r", "--name-only", BASE, "--", *roots], text=True).splitlines()
removed = [p for p in original if not Path(p).is_file()]
if removed:
    raise SystemExit("Original source/asset paths missing: " + ", ".join(removed))
matrix = Path("JARVIS-ACCEPTANCE-MATRIX.md").read_text(encoding="utf-8")
rows = re.findall(r"^\|(\d{2,3})\|[^\n]*\|([A-Z]+)\|\s*$", matrix, re.M)
if sorted(int(n) for n, _ in rows) != list(range(1,111)):
    raise SystemExit("Acceptance matrix IDs missing or duplicated")
counts = collections.Counter(state for _, state in rows)
if set(counts) - {"PARTIAL", "OPEN", "DEFERRED", "BLOCKED", "PASS"}:
    raise SystemExit("Unrecognized acceptance status")
print("V30_REVIEW_INVENTORY=PASS")
print(f"Java test files included for compile and execution: {len(tests)}")
print(f"Original tracked source/asset paths retained: {len(original)}")
print("Acceptance matrix (documented state, not runtime certification):", dict(sorted(counts.items())))
print("Owner signing, live ChatGPT, physical-device, actual calls and payments are separate evidence gates.")
