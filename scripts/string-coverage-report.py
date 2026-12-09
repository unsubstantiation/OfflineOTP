#!/usr/bin/env python3
"""Locale coverage: what each `values-*` directory is missing from the base catalogue.

R1's exit gate asks for "a locale-coverage report naming missing keys per language". This is that
report. It reads `app/src/main/res/values/` as the base catalogue and every `values-*` directory as a
translation, and prints, per language, how much of the base it names — with the shared Compose roster
(`compose_*`, the Android face of the wording the shared screens hand out) called out separately,
because that one is at zero everywhere and is the decision this report exists to make visible.

Usage:

    python3 scripts/string-coverage-report.py            # the summary table
    python3 scripts/string-coverage-report.py --missing de   # every key `values-de` lacks

Nothing here translates anything. It measures, so the gap cannot be argued about, and
`scripts/tests/test_locale_coverage.py` pins the numbers it prints so they can only improve.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app/src/main/res"


def names_in(path):
    return set(re.findall(r'<(?:string|string-array|plurals) name="([\w.]+)"',
                          path.read_text(encoding="utf-8")))


def base_names():
    names = set()
    for path in sorted((RES / "values").glob("*.xml")):
        names |= names_in(path)
    return names


def locale_names(directory):
    names = set()
    for path in sorted(directory.glob("*.xml")):
        names |= names_in(path)
    return names


# `values-*` also names qualifier directories that are not languages; they hold overrides, not
# translations, so they are reported apart.
QUALIFIERS = {"values-night", "values-land", "values-sw600dp"}


def locales():
    return sorted(path for path in RES.glob("values-*")
                  if path.is_dir() and path.name not in QUALIFIERS)


def qualifiers():
    return sorted(path for path in RES.glob("values-*")
                  if path.is_dir() and path.name in QUALIFIERS)


def shared_roster(names):
    return {name for name in names if name.startswith("compose_")}


def report():
    base = base_names()
    roster = shared_roster(base)
    rows = []
    for directory in locales():
        translated = locale_names(directory)
        rows.append((directory.name, translated & base, roster & translated))
    return base, roster, rows


def main(argv):
    base, roster, rows = report()
    if len(argv) > 2 and argv[1] == "--missing":
        wanted = argv[2]
        directory = RES / wanted
        if not directory.is_dir():
            print("no such locale directory: %s" % directory, file=sys.stderr)
            return 2
        missing = sorted(base - locale_names(directory))
        print("%s is missing %d of %d base names:" % (wanted, len(missing), len(base)))
        for name in missing:
            print("  " + name)
        return 0
    print("base catalogue: %d names, of which %d are the shared Compose roster"
          % (len(base), len(roster)))
    print("locales: %d" % len(rows))
    print()
    print("%-14s %8s %8s %8s" % ("locale", "named", "of base", "compose_*"))
    for name, translated, shared in rows:
        print("%-14s %8d %8d %8d" % (name, len(translated), len(base), len(shared)))
    untranslated = [name for name, _t, shared in rows if not shared]
    if untranslated:
        print()
        print("no language locale names any of the %d `compose_*` names: %s"
              % (len(roster), ", ".join(untranslated)))
    others = qualifiers()
    print()
    if others:
        print("qualifier directories (overrides, not translations): %s"
              % ", ".join(path.name for path in others))
    else:
        print("qualifier directories (overrides, not translations): none present")
    shared_counts = {len(shared) for _name, _t, shared in rows}
    print()
    print("`compose_*` names named per language locale: %s"
          % (", ".join(str(count) for count in sorted(shared_counts))))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
