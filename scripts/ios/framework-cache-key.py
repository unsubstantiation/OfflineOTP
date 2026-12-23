#!/usr/bin/env python3
"""Fingerprint production Apple inputs for the cached Release device framework."""
import argparse
import hashlib
from pathlib import Path
import platform
import subprocess

ROOT = Path(__file__).resolve().parents[2]
MODULES = ('ui-foundation', 'ui-contract', 'shared-domain')


def input_files(root=ROOT):
    files = set()
    # All build configuration can affect root Gradle configuration/dependency resolution.
    for pattern in ('*.gradle', '*.gradle.kts', 'gradle.properties', 'gradlew',
                    'gradle/**/*', 'buildSrc/**/*', 'build-logic/**/*'):
        files.update(p for p in root.glob(pattern) if p.is_file()
                     and not {'build', '.gradle', '.git'} & set(p.relative_to(root).parts))
    # Only the framework modules' own build files can change the framework; hashing every
    # module's (app, desktop, …) meant an unrelated edit needlessly busted this cache.
    for module in MODULES:
        for name in ('build.gradle', 'build.gradle.kts'):
            build_file = root / module / name
            if build_file.is_file():
                files.add(build_file)
    for module in MODULES:
        for source in (root / module / 'src').glob('*Main'):
            if source.name in ('androidMain', 'desktopMain', 'jvmMain'):
                continue
            files.update(p for p in source.rglob('*') if p.is_file())
    files.add(root / 'scripts/ios/framework-cache-key.py')
    files.add(root / 'scripts/ios/build-ci-framework.sh')
    files.add(root / 'scripts/ios/check-ci-framework.py')
    return sorted(files)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.parse_args()
    digest = hashlib.sha256()
    for value in ('device-release', platform.machine(),
                  subprocess.check_output(['xcodebuild', '-version'], text=True),
                  subprocess.check_output(['xcrun', '--sdk', 'iphoneos', '--show-sdk-version'], text=True),
                  subprocess.check_output(['java', '-version'], stderr=subprocess.STDOUT, text=True)):
        digest.update(value.encode() + b'\0')
    for path in input_files():
        digest.update(path.relative_to(ROOT).as_posix().encode() + b'\0')
        digest.update(path.read_bytes() + b'\0')
    print('digest=' + digest.hexdigest())


if __name__ == '__main__':
    main()
