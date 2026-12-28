"""Every build lane republishes its Gradle failure as check-run annotations.

This is a text guard over `.github/workflows`, not a CI run. It exists because of two outages.

The Android build failed for every `:app:compile*Kotlin` task on master (run 49967382259) and the raw
job log was unreachable from the sandbox — `gh run view --log-failed` and the job-log API both ended
in `EOF` from the Azure blob host. The check-run annotations were the only channel that carried the
compiler's own sentence, which is why `scripts/report-build-annotations.sh` publishes them.

The macOS lane had no such channel at all: it ran Gradle without keeping a log, so a failure reported
`Process completed with exit code 1` and nothing else (run 48473633825). It now writes
`reports/macos/build.log`, reports the three modes, and uploads the log, like Debian and Windows.

What this guard cannot do: run a workflow, prove a log is complete, or check that GitHub still keeps
ten annotations per step. It checks that each lane that can fail inside Gradle wires the same three
pieces — a captured log, a reporter over it, and a rule that the reported path is the written one.
"""
from pathlib import Path
import re
import unittest

import yaml

ROOT = Path(__file__).resolve().parents[2]
WORKFLOWS = ROOT / '.github/workflows'
LANES = ('android.yml', 'debian.yml', 'windows.yml', 'macos.yml', 'ios.yml')
REPORTER = 'scripts/report-build-annotations.sh'
MODES = {'errors', 'cause', 'tail'}


def text(name):
    return (WORKFLOWS / name).read_text(encoding='utf-8')


class WorkflowBuildDiagnosticsTest(unittest.TestCase):
    def test_every_build_lane_publishes_gradle_failures_as_annotations(self):
        for name in LANES:
            with self.subTest(workflow=name):
                self.assertIn(REPORTER, text(name))

    def test_each_reported_log_is_one_the_same_workflow_writes(self):
        for name in LANES:
            source = text(name)
            reported = set(re.findall(re.escape(REPORTER) + r'\s+(\S+)\s+(?:errors|cause|tail)', source))
            self.assertTrue(reported, f'{name} reports no log')
            # `tee`, `tee -a` and PowerShell's `Tee-Object -FilePath` all count as capturing the log.
            teed = [line for line in source.splitlines() if 'tee' in line.lower()]
            # The iOS lane tees through `$IOS_BUILD_LOG`, defined once in the job's `env:`.
            env_paths = dict(re.findall(r'(\w+): \$\{\{ github\.workspace \}\}/(\S+)', source))
            for log in reported:
                with self.subTest(workflow=name, log=log):
                    written = any(log in line for line in teed) or any(
                        f'${variable}' in line and path == log
                        for line in teed for variable, path in env_paths.items())
                    self.assertTrue(written, f'{name} reports {log} but never tee\'s it')

    def test_only_the_reviewed_reporter_modes_are_used(self):
        for name in LANES:
            source = text(name)
            used = set(re.findall(re.escape(REPORTER) + r'\s+\S+\s+(\w+)', source))
            self.assertTrue(used <= MODES, f'{name} uses {sorted(used - MODES)}')
            self.assertIn('cause', used, f'{name} never reports the Gradle cause')
            for mode in used:
                self.assertIn(f'    {mode})', (ROOT / REPORTER).read_text(encoding='utf-8'))

    def test_the_reporter_still_caps_annotations_per_step(self):
        # GitHub keeps ten annotations per step; a wider cap silently drops the lines after it.
        script = (ROOT / REPORTER).read_text(encoding='utf-8')
        self.assertIn('-ge 10', script)
        self.assertIn('::error title=Gradle', script)
        # A missing log must not fail the reporting step itself.
        self.assertIn('the build wrote no log at', script)
        self.assertIn('exit 0', script)

    def test_the_macos_lane_keeps_and_uploads_its_gradle_log(self):
        source = text('macos.yml')
        self.assertIn('mkdir -p reports/macos', source)
        self.assertIn(':desktop-compose:packageDesktop', source)
        self.assertIn('tee reports/macos/build.log', source)
        # --console=plain keeps the log grep-able; --stacktrace keeps the frames a cause report needs.
        self.assertIn('--console=plain --stacktrace', source)
        uploads = [step for job in yaml.safe_load(source)['jobs'].values()
                   for step in job.get('steps', [])
                   if step.get('uses', '').startswith('actions/upload-artifact@')]
        log_uploads = [step for step in uploads if step['with']['path'] == 'reports/macos/build.log']
        self.assertEqual(1, len(log_uploads))
        self.assertEqual('always()', log_uploads[0]['if'])
        self.assertEqual('warn', log_uploads[0]['with']['if-no-files-found'])

    def test_the_ios_lane_reports_the_gradle_cause_beside_xcodes_notices(self):
        source = text('ios.yml')
        self.assertIn('ios/build-log.txt', source)
        self.assertIn('Report the Gradle cause as annotations', source)
        self.assertIn(f'bash {REPORTER} ios/build-log.txt errors', source)
        # The Xcode-oriented step stays: xcodebuild's own diagnostics are not Gradle-shaped.
        self.assertIn('Report diagnostics', source)
        # Both diagnostics steps only run after a failure, so a green build pays nothing for them.
        workflow = yaml.safe_load(source)
        steps = workflow['jobs']['build']['steps']
        names = [step.get('name') for step in steps]
        for name in ('Report diagnostics', 'Report the Gradle cause as annotations'):
            self.assertIn(name, names)
        for step in steps:
            if step.get('name') in ('Report diagnostics', 'Report the Gradle cause as annotations'):
                self.assertEqual('${{ !success() }}', step['if'])

    def test_the_macos_lane_still_packs_the_app_image_like_the_other_desktop_lanes(self):
        macos = text('macos.yml')
        for shared in (':desktop-compose:packageDesktop', 'SHA256SUMS.txt', 'codesign --verify --strict'):
            self.assertIn(shared, macos)
        # The icon is generated on the runner and handed to the task through a property.
        self.assertIn('generate-macos-icon.py --output build/offlineotp.icns', macos)
        self.assertIn('-PmacIconFile="$PWD/build/offlineotp.icns"', macos)

    def test_apple_build_lanes_are_dispatch_only_and_never_gate_pull_requests(self):
        # The Apple lanes spend a macOS runner, which no pull request waits on: the Debian and
        # Windows lanes validate the shared code on every PR, and dispatch covers Apple on demand.
        for name in ('macos.yml', 'ios.yml'):
            workflow = yaml.safe_load(text(name))
            triggers = workflow[True] if True in workflow else workflow['on']
            self.assertIn('workflow_dispatch', triggers)
            self.assertNotIn('pull_request', triggers)
            self.assertNotIn('push', triggers)


if __name__ == '__main__':
    unittest.main()
