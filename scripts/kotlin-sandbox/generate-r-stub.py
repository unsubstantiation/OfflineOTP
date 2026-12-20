#!/usr/bin/env python3
"""Regenerate the sandbox-only R stand-in from the sources the sandbox compiles.

`scripts/kotlin-sandbox/run.sh` type-checks Kotlin sources against platform stubs;
`compile-android-tests.sh` adds the instrumentation and debug sources. Several of those
sources reference generated resource ids (`R.string.*`, `R.drawable.*`, ...). The stub exists so those references resolve. Scalar ids are distinct and
deterministic (an aapt-like 0x7fTTEEEE layout: type byte from the sorted type names, entry index
from the sorted names), so checks can tell one resource from another, e.g. which toast was shown.
They are NOT aapt's values: nothing may depend on a specific number, only on (in)equality.

This script recomputes the exact id set from the same source lists run.sh uses, so the checked-in
stub cannot drift behind (or silently grow beyond) what the sandbox actually compiles. It is a
source scan, not a build step: run it after changing the compiled sources, then commit the result.

Usage: python3 scripts/kotlin-sandbox/generate-r-stub.py [--check]
  --check exits non-zero when the checked-in stub is stale instead of rewriting it.
"""
from pathlib import Path
import glob
import re
import sys
import xml.etree.ElementTree as ET
from collections import defaultdict

SANDBOX = Path(__file__).resolve().parent
ROOT = SANDBOX.parents[1]
KOTLIN_APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"
KOTLIN_JVM_ADAPTERS = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp"

# Keep in sync with the APP_SOURCES list in run.sh. Parsing run.sh itself keeps the
# two from drifting apart.
RUN = (SANDBOX / "run.sh").read_text()


def source_lists(variable):
    """Every path in run.sh's list for ``variable``, with directory patterns expanded.

    An entry is one path per line, quoted or not: ``"$ROOT/x/Y.kt"`` is a file and
    ``"$ROOT"/dir/*.kt`` is every file in it. Directories are listed as a pattern so the list cannot
    fall behind the module it stands for — which is exactly how it drifted before.
    """
    match = re.search(rf"^{variable}=\((.*?)^\)", RUN, re.MULTILINE | re.DOTALL)
    if not match:
        raise SystemExit(f"could not find {variable} in run.sh")
    paths = []
    for line in match.group(1).splitlines():
        line = line.strip().rstrip("\\").strip()
        if not line or line.startswith("#"):
            continue
        entry = line.replace('"', "").strip()
        if not entry:
            continue
        if "*" in entry:
            paths.extend(sorted(glob.glob(expand(entry))))
        else:
            paths.append(expand(entry))
    return paths


def expand(path):
    return (str(path)
            .replace("$KOTLIN_APP", str(KOTLIN_APP))
            .replace("$KOTLIN_JVM_ADAPTERS", str(KOTLIN_JVM_ADAPTERS))
            .replace("$ROOT", str(ROOT)))


def extra_sources():
    # Checks.kt is compiled separately after APP_SOURCES and still uses the same sandbox R stub.
    # compile-android-tests.sh also compiles the instrumentation suite and the debug source set
    # (androidTest runs against the debug build). Their resource references must resolve in the
    # same checked-in stub, or the stand-in fails on names only those checks use.
    yield SANDBOX / "Checks.kt"
    for pattern in ("app/src/androidTest/kotlin", "app/src/debug/kotlin"):
        for path in sorted((ROOT / pattern).rglob("*.kt")):
            yield path


def collect():
    groups = defaultdict(set)
    for extra in extra_sources():
        for found in re.finditer(r"(?<![\w.])R\.(\w+)\.(\w+)", extra.read_text()):
            groups[found.group(1)].add(found.group(2))
    # Core sources are R-free, but scanning them too keeps this in lockstep with every list run.sh
    # compiles and fails loudly if a listed file disappears.
    for variable in ("JVM_ADAPTERS_SOURCES", "APP_SOURCES"):
        for entry in source_lists(variable):
            source = Path(entry)
            if not source.is_file():
                raise SystemExit(f"listed source is missing: {source}")
            # `android.R.*` is the framework, not this app's R class: a match whose `R` is
            # preceded by a dot (or any word char) belongs to the framework stub, never here.
            for found in re.finditer(r"(?<![\w.])R\.(\w+)\.(\w+)", source.read_text()):
                groups[found.group(1)].add(found.group(2))
    return groups


def styleable_declarations():
    # Styleable arrays are not scalar resource ids. Give each local attr a distinct, stable fake
    # slot so the picker checks can supply values by name. This does not emulate aapt ordering,
    # XML/reference resolution, themes, or real resource ids.
    declarations = {}
    for file in sorted((ROOT / "app/src/main/res/values").glob("*.xml")):
        for node in ET.parse(file).getroot().findall("declare-styleable"):
            declarations[node.attrib["name"]] = sorted(
                attr.attrib["name"].replace(":", "_") for attr in node.findall("attr"))
    return declarations


def render(groups):
    declarations = styleable_declarations()
    styleable_indexes = {
        f"{style}_{attr}": index
        for style, attrs in declarations.items() for index, attr in enumerate(attrs)
    }
    lines = [
        "// Sandbox-only stand-in for the generated resource class.",
        "// Regenerate with scripts/kotlin-sandbox/generate-r-stub.py after changing run.sh's",
        "// source lists. Ids are distinct stand-ins (0x7fTTEEEE), not aapt's resource ids.",
        "package com.fairuniversal.offlineotp",
        "",
        "object R {",
    ]
    scalar_types = [group for group in sorted(groups) if group != "styleable"]
    for group in sorted(groups):
        lines.append(f"    object {group} {{")
        for entry, name in enumerate(sorted(groups[group])):
            if group == "styleable":
                if name in declarations:
                    slots = ", ".join(str(i) for i in range(len(declarations[name])))
                    lines.append(f"        @JvmField val {name} = intArrayOf({slots})")
                elif name in styleable_indexes:
                    lines.append(f"        const val {name} = {styleable_indexes[name]}")
                else:
                    raise SystemExit(f"unknown styleable reference: {name}")
            else:
                type_id = scalar_types.index(group) + 1
                lines.append(f"        const val {name} = 0x7f{type_id:02x}{entry:04x}")
        lines.append("    }")
    lines.append("}")
    lines.append("")
    return "\n".join(lines)


def main():
    stub_path = SANDBOX / "stubs/com/fairuniversal/offlineotp/R.kt"
    rendered = render(collect())
    if "--check" in sys.argv[1:]:
        current = stub_path.read_text()
        if current != rendered:
            print("stale R stub: regenerate with "
                  "python3 scripts/kotlin-sandbox/generate-r-stub.py", file=sys.stderr)
            return 1
        print("R stub is up to date")
        return 0
    stub_path.write_text(rendered)
    print(f"rewrote {stub_path}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
