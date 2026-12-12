#!/usr/bin/env python3
"""Reproducible GUI source/resource census, not a compiler call graph or device audit.

Includes all repository module production *Main/main/fdroid/play source sets plus
Swift app and kit sources. Excludes tests, debug tooling, generated build outputs
and third-party dependency implementations. Reports syntactic signals, including
calls in unused functions: caller/route evidence must be reviewed separately.
"""
import argparse
from collections import Counter
import hashlib
import json
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
OUTPUT = ROOT / "docs/gui-source-inventory.json"
CODE = {".kt", ".java", ".swift"}
LEXICAL = re.compile(r'//[^\n]*|/\*[\s\S]*?\*/|"""[\s\S]*?"""|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'')
COMPOSE_PRIMITIVES = {"Text", "Button", "TextButton", "OutlinedButton", "IconButton", "OutlinedTextField",
                      "TextField", "BasicTextField", "BasicSecureTextField", "Row", "Column", "Box",
                      "Canvas", "AlertDialog", "Dialog", "LazyColumn", "LazyRow", "DropdownMenu"}
NATIVE = {"Toast.makeText", "AndroidView", "TextView", "EditText", "TextInputEditText", "TextInputLayout",
          "JFrame", "JDialog", "JOptionPane.showMessageDialog", "JOptionPane.showConfirmDialog",
          "FileDialog", "UILabel", "UIButton", "UIStackView", "UIAlertController", "UIView",
          "UIDocumentPickerViewController", "DataScannerViewController", "BiometricPrompt",
          "FrameLayout", "setContentView", "setTheme"}
CALL = re.compile(r"(?<![\w])([A-Za-z_]\w*(?:\.[A-Za-z_]\w*)*)\s*\(")
COMPOSABLE = re.compile(r"@Composable\s+(?:(?:private|internal|public|inline|override|actual|expect)\s+)*fun\s+(?:\w+\.)?(\w+)\s*\(")
ANDROID = "{http://schemas.android.com/apk/res/android}"


def strip_noncode(text):
    # Preserve offsets/line numbers. Nested comments/raw Swift strings and string interpolation
    # need compiler parsing for full fidelity; this scanner intentionally does not claim that.
    return LEXICAL.sub(lambda m: "".join("\n" if c == "\n" else " " for c in m[0]), text)


def source_roots():
    roots = [p for p in ROOT.glob("*/src/*") if p.is_dir() and
             (p.name in {"main", "fdroid", "play"} or p.name.endswith("Main"))]
    roots += [ROOT / "ios/App/Sources", ROOT / "ios/Sources"]
    return sorted(set(roots))


def source_paths():
    return sorted({p for root in source_roots() for p in root.rglob("*") if p.suffix in CODE})


def collect():
    paths = source_paths()
    declarations = {}
    for path in paths:
        code = strip_noncode(path.read_text(encoding="utf-8"))
        declarations[path] = COMPOSABLE.findall(code)
    common = {name for path, names in declarations.items() if "/commonMain/" in str(path) for name in names}
    records = []
    for path in paths:
        raw = path.read_bytes()
        code = strip_noncode(raw.decode("utf-8"))
        calls = []
        for match in CALL.finditer(code):
            name = match[1]
            leaf = name.rsplit(".", 1)[-1]
            kind = ("native_or_host" if name in NATIVE or leaf in NATIVE else
                    "primitive_name_candidate" if leaf in COMPOSE_PRIMITIVES else
                    "common_composable_name" if leaf in common else None)
            if kind:
                calls.append({"name": name, "kind": kind, "line": code.count("\n", 0, match.start()) + 1})
        records.append({"path": path.relative_to(ROOT).as_posix(), "sha256": hashlib.sha256(raw).hexdigest(),
                        "composables": sorted(declarations[path]), "signals": calls})
    manifest = ET.parse(ROOT / "app/src/main/AndroidManifest.xml").getroot()
    activities = [{"name": e.get(ANDROID + "name"), "theme": e.get(ANDROID + "theme")}
                  for e in manifest.findall("application/activity")]
    styles = []
    for path in sorted((ROOT / "app/src").glob("*/res/values*/styles*.xml")):
        for style in ET.parse(path).getroot().findall("style"):
            styles.append({"file": path.relative_to(ROOT).as_posix(), "name": style.get("name"),
                           "parent": style.get("parent"),
                           "font_refs": sorted({e.text for e in style if e.text and "@font/" in e.text})})
    fonts = []
    for path in sorted((ROOT / "ui-foundation/src/commonMain/composeResources/font").glob("*.ttf")):
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        copies = [ROOT / "app/src/main/res/font" / path.name,
                  *sorted((ROOT / "ios/App/ComposeResources").rglob(path.name))]
        fonts.append({"name": path.name, "sha256": digest,
                      "copies": [{"path": p.relative_to(ROOT).as_posix(),
                                  "identical": p.is_file() and hashlib.sha256(p.read_bytes()).hexdigest() == digest}
                                 for p in copies]})
    resource_paths = {p for root in source_roots() for p in root.rglob("*")
                      if p.is_file() and p.suffix not in CODE}
    resource_paths |= {p for name in ("ios/App/Resources", "ios/App/ComposeResources", "assets/fonts/inter", "shared/theme")
                       for p in (ROOT / name).rglob("*") if p.is_file()}
    build_paths = {p for pattern in ("*/build.gradle", "*.gradle", ".github/workflows/*.yml", "ios/project.yml", "ios/Package.swift")
                   for p in ROOT.glob(pattern) if p.is_file()}
    inputs = [{"path": p.relative_to(ROOT).as_posix(), "sha256": hashlib.sha256(p.read_bytes()).hexdigest()}
              for p in sorted(resource_paths | build_paths) if "build" not in p.relative_to(ROOT).parts]
    totals = Counter(s["kind"] for entry in records for s in entry["signals"])

    return {"scope": [p.relative_to(ROOT).as_posix() for p in source_roots()],
            "limits": "Syntactic census, not resolved imports/call graph, liveness proof, dependency UI census or runtime verification. Signals can match declarations. Brace-only trailing lambda calls are not all captured. See gui-audit.md for manual review.",
            "summary": {"source_files": len(records), "modules": dict(sorted(Counter(p.parts[0] for p in (x.relative_to(ROOT) for x in paths)).items())),
                        "resource_and_build_inputs": len(inputs),
                        "composable_declarations": sum(len(r["composables"]) for r in records),
                        "signal_counts": dict(sorted(totals.items()))},
            "android_activities": activities,
            "android_layout_files": sorted(p.relative_to(ROOT).as_posix() for p in (ROOT / "app/src").glob("*/res/layout*/*") if p.is_file()),
            "android_styles": styles, "fonts": fonts, "resource_and_build_inputs": inputs, "sources": records}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    text = json.dumps(collect(), ensure_ascii=False, indent=2) + "\n"
    if args.check:
        if not OUTPUT.is_file() or OUTPUT.read_text(encoding="utf-8") != text:
            sys.exit("GUI census is stale: run python3 scripts/audit_gui_sources.py and review the changes")
        print("GUI census is current")
    else:
        OUTPUT.write_text(text, encoding="utf-8")
        print(OUTPUT.relative_to(ROOT))


if __name__ == "__main__":
    main()
