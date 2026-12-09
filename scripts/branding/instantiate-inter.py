#!/usr/bin/env python3
"""Instantiate the checked-in Inter master into the static weights the builds ship.

Master: assets/fonts/inter/InterVariable.ttf (Inter 4.1, SIL OFL 1.1, no Reserved Font Name
declared). The variable font itself stays in the repo as the source of truth; the static
instances are generated artifacts, checked in like the forest.json outputs, and never
hand-edited.

Targets (written identical; both are asserted by `--check`):
  ui-foundation/src/commonMain/composeResources/font/inter_{regular,medium,semibold,bold}.ttf
  app/src/main/res/font/inter_{regular,medium,semibold,bold}.ttf

Usage: instantiate-inter.py [--check]
"""
import argparse
import io
import sys
from pathlib import Path

TRY_IMPORT = None
try:
    from fontTools.ttLib import TTFont
    from fontTools.varLib import instancer
except ImportError:  # pragma: no cover - reported, never silently passed
    TRY_IMPORT = sys.exc_info()[1]

ROOT = Path(__file__).resolve().parents[2]
MASTER = ROOT / 'assets/fonts/inter/InterVariable.ttf'
TARGETS = (
    ROOT / 'ui-foundation/src/commonMain/composeResources/font',
    ROOT / 'app/src/main/res/font',
)
WEIGHTS = (('regular', 400), ('medium', 500), ('semibold', 600), ('bold', 700))
OP_SZ = 14.0  # text optical instance; the fvar default, pinned so all outputs agree
MIN_FONTTOOLS = (4, 61, 0)


def instance_bytes(master_glyphs, weight):
    # recalcTimestamp=False keeps head.modified stable; the instancer's fontRevision stamp is
    # pinned back to the master's values below, so identical master bytes produce identical output.
    font = TTFont(io.BytesIO(master_glyphs), recalcTimestamp=False)
    # fontTools re-stamps head.modified with the current time and the instancer derives
    # fontRevision from wall-clock seconds; pin both to the master so the output is stable
    # for CI equality checks instead of drifting with every regeneration.
    pin = (font['head'].fontRevision, font['head'].created, font['head'].modified)
    instancer.instantiateVariableFont(font, {'wght': float(weight), 'opsz': OP_SZ},
                                      inplace=True, updateFontNames=True)
    font['head'].fontRevision, font['head'].created, font['head'].modified = pin
    font['OS/2'].usWeightClass = weight
    if weight >= 700:
        font['head'].macStyle |= 0x1
        font['OS/2'].fsSelection = (font['OS/2'].fsSelection & ~0x40) | 0x20  # clear REGULAR, set BOLD
    else:
        font['head'].macStyle &= ~0x1
        font['OS/2'].fsSelection = (font['OS/2'].fsSelection & ~0x20) | 0x40  # clear BOLD, set REGULAR
    out = io.BytesIO()
    font.save(out)
    return out.getvalue()


def outputs():
    master = MASTER.read_bytes()
    return {name: instance_bytes(master, weight) for name, weight in WEIGHTS}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()

    if TRY_IMPORT is not None:
        raise SystemExit(f'fontTools >= {".".join(map(str, MIN_FONTTOOLS))} is required '
                         f'(pip install fonttools): {TRY_IMPORT}')
    from fontTools import __version__ as version
    parts = tuple(int(part) for part in version.split('.')[:3])
    if parts < MIN_FONTTOOLS:
        raise SystemExit(f'fontTools >= {".".join(map(str, MIN_FONTTOOLS))} required, found {version}')

    generated = outputs()
    stale = []
    for target in TARGETS:
        target.mkdir(parents=True, exist_ok=True)
        for name, payload in generated.items():
            path = target / f'inter_{name}.ttf'
            if args.check:
                if not path.is_file() or path.read_bytes() != payload:
                    stale.append(str(path.relative_to(ROOT)))
            else:
                path.write_bytes(payload)
    if stale:
        raise SystemExit('Run scripts/branding/instantiate-inter.py; stale output: ' + ', '.join(stale))


if __name__ == '__main__':
    sys.exit(main())
