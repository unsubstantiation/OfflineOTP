"""Hourly display versions and matching delivery filenames; no native build required."""
import datetime as dt
import importlib.util
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

import yaml

ROOT = Path(__file__).resolve().parents[2]
PREPARE = ROOT / 'scripts/versioning/prepare-build-version.py'


def load_prepare():
    spec = importlib.util.spec_from_file_location('prepare_build_version', PREPARE)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


class BuildArtifactVersionsTest(unittest.TestCase):
    def test_version_is_hourly_akst_without_prefix_and_preserves_explicit_epoch(self):
        prepare = load_prepare()
        for iso, expected in (
            ('2026-11-16T20:38:00+00:00', '26-11-16-11'),
            ('2026-07-01T08:30:00+00:00', '26-06-30-23'),
            ('2027-01-01T08:59:00+00:00', '26-12-31-23'),
            ('2027-01-01T09:00:00+00:00', '27-01-01-00'),
        ):
            epoch = str(int(dt.datetime.fromisoformat(iso).timestamp()))
            with self.subTest(iso=iso), patch.object(prepare.time, 'time', side_effect=AssertionError('must use override')):
                values = prepare.build_environment(epoch)
                self.assertEqual(epoch, values['SOURCE_DATE_EPOCH'])
                self.assertEqual(expected, values['BUILD_VERSION'])
                self.assertRegex(values['BUILD_VERSION'], r'^\d{2}-\d{2}-\d{2}-\d{2}$')
        with self.assertRaises(ValueError):
            prepare.build_environment('invalid')

    def test_default_clock_is_captured_once_and_exported_for_later_steps(self):
        prepare = load_prepare()
        epoch = int(dt.datetime.fromisoformat('2026-11-16T20:59:59+00:00').timestamp())
        with patch.object(prepare.time, 'time', return_value=epoch) as clock:
            values = prepare.build_environment()
            clock.assert_called_once_with()
        self.assertEqual('26-11-16-11', values['BUILD_VERSION'])
        self.assertEqual(str(epoch), values['SOURCE_DATE_EPOCH'])
        with tempfile.TemporaryDirectory() as directory:
            destination = Path(directory) / 'github-env'
            env = dict(os.environ, SOURCE_DATE_EPOCH=str(epoch), GITHUB_ENV=str(destination))
            subprocess.run([sys.executable, str(PREPARE)], env=env, check=True, capture_output=True)
            self.assertEqual(values, dict(line.split('=', 1) for line in destination.read_text().splitlines()))

    def test_all_deliverables_use_exact_requested_versioned_upload_paths(self):
        expected = {
            'android': ['offlineotp-android-fdroid', 'offlineotp-android-play'],
            'ios': ['offlineotp-ios-unsigned'],
            'windows': ['offlineotp-windows-x64'],
            'debian': ['offlineotp-debian12-x64'],
            'macos': ['offlineotp-macos-arm64'],
        }
        for platform, stems in expected.items():
            text = (ROOT / f'.github/workflows/{platform}.yml').read_text()
            workflow = yaml.safe_load(text)
            ext = {'android': 'apk', 'ios': 'ipa'}.get(platform, 'zip')
            uploads = []
            for job in workflow['jobs'].values():
                steps = job.get('steps', [])
                for index, step in enumerate(steps):
                    path = step.get('with', {}).get('path', '')
                    if not path.startswith('artifacts/offlineotp-'):
                        continue
                    uploads.append(path)
                    self.assertIs(step['with']['archive'], False)
                    earlier = steps[:index]
                    frozen = next(s for s in earlier if s.get('name') == 'Freeze build version')
                    self.assertIn('scripts/versioning/prepare-build-version.py', frozen['run'])
                    self.assertLess(steps.index(frozen), next(i for i, s in enumerate(steps)
                                    if ':packageDesktop' in s.get('run', '')
                                    or ':app:assembleFdroidRelease' in s.get('run', '')
                                    or 'build-ci-framework.sh' in s.get('run', '')))
            self.assertEqual(sorted(f'artifacts/{s}-${{{{ env.BUILD_VERSION }}}}.{ext}' for s in stems), sorted(uploads))

    def test_packaging_and_checksums_use_the_frozen_label(self):
        for platform in ('debian', 'macos', 'windows'):
            source = (ROOT / f'.github/workflows/{platform}.yml').read_text()
            self.assertIn('SHA256SUMS.txt', source)
            self.assertNotIn('.tar.gz', source)
            token = '${env:BUILD_VERSION}' if platform == 'windows' else '${BUILD_VERSION}'
            self.assertGreaterEqual(source.count(token + '.zip'), 3)
        debian = (ROOT / '.github/workflows/debian.yml').read_text()
        self.assertIn('zip -r -y', debian)
        self.assertIn('unzip -q', debian)
        self.assertIn('test -x build/unpacked/OfflineOTP/bin/OfflineOTP', debian)
