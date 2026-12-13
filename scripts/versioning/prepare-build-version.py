#!/usr/bin/env python3
"""Freeze the build clock once for embedded metadata and CI artifact filenames.

Retain a supplied SOURCE_DATE_EPOCH for reproducible builds. Otherwise capture the
current time before compilation, not at packaging time. Uses the iOS stamp's same
AKST label formatter; Gradle consumes the exported epoch independently.
"""
import importlib.util
import os
from pathlib import Path
import time


def build_environment(epoch=None):
    epoch = str(int(time.time()) if epoch is None else int(epoch))
    spec = importlib.util.spec_from_file_location('stamp_ios_version', Path(__file__).with_name('stamp-ios-version.py'))
    stamp = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(stamp)
    version = stamp.versions(epoch)['OfflineOTPBuildVersion']
    return {'SOURCE_DATE_EPOCH': epoch, 'BUILD_VERSION': version}


if __name__ == '__main__':
    values = build_environment(os.environ.get('SOURCE_DATE_EPOCH'))
    # GITHUB_ENV makes these available to all subsequent build/packaging/upload steps.
    with Path(os.environ['GITHUB_ENV']).open('a', encoding='utf-8') as output:
        for key, value in values.items():
            output.write(f'{key}={value}\n')
    print('Build version: ' + values['BUILD_VERSION'])
