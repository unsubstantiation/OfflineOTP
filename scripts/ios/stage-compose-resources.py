#!/usr/bin/env python3
"""Stage canonical Compose resources for the static-XCFramework Xcode bundle.

The staging tree remains checked in so XcodeGen can resolve its folder reference before
building. --check is read-only and rejects missing, stale and extra payloads. This is
not a Compose resource compiler: qualified/localized resource packaging must be reviewed
before introducing qualifiers into the canonical tree.
"""
import argparse
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "ui-foundation/src/commonMain/composeResources"
DESTINATION = ROOT / "ios/App/ComposeResources/compose-resources/composeResources/com.fairuniversal.offlineotp.ui.theme.generated"


def differences(source, destination):
    expected = {p.relative_to(source): p.read_bytes() for p in source.rglob("*") if p.is_file()}
    actual = {p.relative_to(destination): p.read_bytes() for p in destination.rglob("*") if p.is_file()}
    return expected, sorted(p.as_posix() for p in expected.keys() | actual.keys()
                            if expected.get(p) != actual.get(p))


def stage(source=SOURCE, destination=DESTINATION, check=False):
    if not source.is_dir() or not any(source.rglob("*.ttf")):
        raise ValueError("Canonical Compose resources or font payloads are missing")
    # Do not traverse a staging symlink outside the designated tree.
    if destination.is_symlink() or any(p.is_symlink() for p in destination.parents if p != p.parent):
        raise ValueError("Resource staging destination must not be a symlink")
    if any(p.is_symlink() for tree in (source, destination) for p in tree.rglob("*")):
        raise ValueError("Resource trees must not contain symlinks")
    expected, changed = differences(source, destination)
    if check:
        return changed
    for relative, payload in expected.items():
        target = destination / relative
        target.parent.mkdir(parents=True, exist_ok=True)
        if not target.is_file() or target.read_bytes() != payload:
            target.write_bytes(payload)
    for path in destination.rglob("*"):
        if path.is_file() and path.relative_to(destination) not in expected:
            path.unlink()
    for path in sorted(destination.rglob("*"), reverse=True):
        if path.is_dir() and not any(path.iterdir()):
            path.rmdir()
    return changed


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    try:
        changed = stage(check=args.check)
    except (OSError, ValueError) as error:
        sys.exit(str(error))
    if args.check and changed:
        sys.exit("Stale iOS Compose resources: " + ", ".join(changed))
    print("iOS Compose resources are current" if args.check else f"Staged iOS Compose resources ({len(changed)} changed)")


if __name__ == "__main__":
    main()
