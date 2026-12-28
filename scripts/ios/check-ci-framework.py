#!/usr/bin/env python3
"""Accept a cached XCFramework only when the requested slice is complete.

Each iOS job links only the slice its destination needs — the unsigned IPA
job the device slice (see build-ci-framework.sh), while local simulator
work links the simulator slice through build-compose-framework.sh — so the
cache is checked for that slice, not for whichever slices happen to be
present. The default, with no argument, is the device slice the IPA links.

"""

import plistlib
import sys
from pathlib import Path

REQUIRED = (
    'OfflineOTPPresentation',
    'Info.plist',
    'Headers/OfflineOTPPresentation.h',
    'Modules/module.modulemap',
)

# SupportedPlatformVariant value per slice; device slices carry no variant key.
SLICES = {'device': None, 'simulator': 'simulator'}


def usable(path, slice='device'):
    if slice not in SLICES:
        raise ValueError(f'unknown framework slice: {slice}')
    variant = SLICES[slice]
    try:
        with open(path / 'Info.plist', 'rb') as handle:
            libraries = plistlib.load(handle).get('AvailableLibraries', [])
        for library in libraries:
            if (library.get('SupportedPlatform') != 'ios'
                    or library.get('SupportedPlatformVariant') != variant
                    or library.get('SupportedArchitectures') != ['arm64']):
                continue
            framework = path / library['LibraryIdentifier'] / library['LibraryPath']
            if all((framework / name).is_file() for name in REQUIRED):
                return True
        return False
    except (OSError, ValueError, KeyError, TypeError, AttributeError):
        return False


if __name__ == '__main__':
    slice = sys.argv[1] if len(sys.argv) > 1 else 'device'
    if slice not in SLICES:
        sys.exit(f'usage: check-ci-framework.py [device|simulator]')
    result = usable(Path('ios/Frameworks/OfflineOTPPresentation.xcframework'), slice)
    print(f"usable={'true' if result else 'false'}")
