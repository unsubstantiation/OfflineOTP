#!/usr/bin/env python3
"""Accept only a complete single-platform ARM64 iOS device XCFramework."""
import argparse
from pathlib import Path
import plistlib
import shutil
import sys


def usable(root):
    try:
        libraries = plistlib.loads((root / 'Info.plist').read_bytes())['AvailableLibraries']
        if len(libraries) != 1:
            return False
        library = libraries[0]
        if (library['SupportedPlatform'] != 'ios'
                or library.get('SupportedPlatformVariant') is not None
                or library['SupportedArchitectures'] != ['arm64']):
            return False
        framework = root / library['LibraryIdentifier'] / library['LibraryPath']
        if not framework.resolve().is_relative_to(root.resolve()):
            return False
        return all(p.is_file() and p.stat().st_size > 0 for p in (
            framework / 'OfflineOTPPresentation', framework / 'Info.plist',
            framework / 'Headers/OfflineOTPPresentation.h', framework / 'Modules/module.modulemap'))
    except (OSError, ValueError, KeyError, TypeError, plistlib.InvalidFileException):
        return False


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.parse_args()
    root = Path('ios/Frameworks/OfflineOTPPresentation.xcframework')
    valid = usable(root)
    if not valid and root.exists():
        print('Incomplete or wrong-platform framework cache; rebuilding.', file=sys.stderr)
        if root.is_symlink():
            root.unlink()
        else:
            shutil.rmtree(root)
    print('usable=' + str(valid).lower())


if __name__ == '__main__':
    main()
