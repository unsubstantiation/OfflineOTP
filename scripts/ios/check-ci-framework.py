#!/usr/bin/env python3
"""Accept a cached XCFramework only when its device slice is complete.

The Gradle XCFramework task also carries a simulator slice; the device
slice is the one the unsigned IPA links, so only that slice is required
to be present and complete.
"""

import plistlib
from pathlib import Path

REQUIRED = (
    'OfflineOTPPresentation',
    'Info.plist',
    'Headers/OfflineOTPPresentation.h',
    'Modules/module.modulemap',
)


def usable(path):
    try:
        with open(path / 'Info.plist', 'rb') as handle:
            libraries = plistlib.load(handle).get('AvailableLibraries', [])
        for library in libraries:
            if (library.get('SupportedPlatform') != 'ios'
                    or 'SupportedPlatformVariant' in library
                    or library.get('SupportedArchitectures') != ['arm64']):
                continue
            framework = path / library['LibraryIdentifier'] / library['LibraryPath']
            if all((framework / name).is_file() for name in REQUIRED):
                return True
        return False
    except (OSError, ValueError, KeyError, TypeError, AttributeError):
        return False


if __name__ == '__main__':
    print(f"usable={'true' if usable(Path('ios/Frameworks/OfflineOTPPresentation.xcframework')) else 'false'}")
