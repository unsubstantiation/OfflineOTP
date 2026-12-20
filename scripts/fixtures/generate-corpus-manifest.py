#!/usr/bin/env python3
"""Deterministic manifest of the cross-platform golden corpus (corpus/golden).

`MANIFEST.sha256` lists every checked-in fixture exactly once, as `<sha256>  <name>`, sorted by
name — the sha256sum format, so it can be verified with standard tooling. The manifest exists so
a corpus edit is never accidental: guards compare working tree against the manifest, and the
desktop CI gate regenerates it with --check.

Regeneration after a deliberate fixture change:

    python3 scripts/fixtures/generate-corpus-manifest.py            # rewrite manifest
    python3 scripts/fixtures/generate-corpus-manifest.py --check    # fail if stale

The manifest never lists itself.
"""
import hashlib
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
GOLDEN = ROOT / "corpus/golden"
MANIFEST = GOLDEN / "MANIFEST.sha256"


def entries():
    rows = []
    for path in sorted(GOLDEN.iterdir()):
        if not path.is_file() or path.name == MANIFEST.name:
            continue
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        rows.append((path.name, digest))
    return rows


def render() -> str:
    return "".join(f"{digest}  {name}\n" for name, digest in entries())


def check() -> int:
    expected = render()
    if not MANIFEST.is_file():
        print("corpus/golden/MANIFEST.sha256 is missing; run without --check", file=sys.stderr)
        return 1
    actual = MANIFEST.read_text(encoding="utf-8")
    if actual != expected:
        print("corpus/golden/MANIFEST.sha256 is stale; regenerate it after a deliberate fixture change",
              file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    if "--check" in sys.argv[1:]:
        sys.exit(check())
    MANIFEST.write_text(render(), encoding="utf-8")
    print(f"wrote {MANIFEST.relative_to(ROOT)}")
