#!/usr/bin/env python3
"""Accept only a complete single-platform ARM64 CI XCFramework; rebuild bad caches."""
import argparse
from pathlib import Path
import plistlib
import shutil
import sys


def usable(root, mode):
    try:
        libraries = plistlib.loads((root / 'Info.plist').read_bytes())['AvailableLibraries']
        if len(libraries) != 1:
            return False
        library = libraries[0]
        expected = 'simulator' if mode == 'simulator-debug' else None
        if (library['SupportedPlatform'] != 'ios'
                or library.get('SupportedPlatformVariant') != expected
                or library['SupportedArchitectures'] != ['arm64']):
            return False
        framework = root / library['LibraryIdentifier'] / library['LibraryPath']
        # Never traverse outside the cache package from a malformed plist.
        if not framework.resolve().is_relative_to(root.resolve()):
            return False
        return all(p.is_file() and p.stat().st_size > 0 for p in (
            framework / 'OfflineOTPPresentation', framework / 'Info.plist',
            framework / 'Headers/OfflineOTPPresentation.h', framework / 'Modules/module.modulemap'))
    except (OSError, ValueError, KeyError, TypeError, plistlib.InvalidFileException):
        return False


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('mode', choices=('device-release', 'simulator-debug'))
    args = parser.parse_args()
    root = Path('ios/Frameworks/OfflineOTPPresentation.xcframework')
    valid = usable(root, args.mode)
    if not valid and root.exists():
        print('Incomplete or wrong-platform framework cache; rebuilding.', file=sys.stderr)
        if root.is_symlink():
            root.unlink()
        else:
            shutil.rmtree(root)
    print('usable=' + str(valid).lower())


if __name__ == '__main__':
    main()
