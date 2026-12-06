"""Exercise the annotation publisher the Apple validation job runs when its Gradle build fails."""
from pathlib import Path
import subprocess
import tempfile
import unittest

import yaml

ROOT = Path(__file__).resolve().parents[2]
SCRIPT = ROOT / 'scripts/report-build-annotations.sh'
WORKFLOW = ROOT / '.github/workflows/kotlin-native-ios-validation.yml'

LOG = "\n".join([
    "> Task :shared-domain:compileKotlinIosArm64",
    "w: file:///repo/shared-domain/src/iosMain/Foo.kt:1:1 This is a warning, not a cause",
    "e: file:///repo/shared-domain/src/iosMain/Bar.kt:103:5 Missing return statement.",
    "e: file:///repo/shared-domain/src/iosMain/Baz.kt:7:9 Unresolved reference 'qux'.",
    "> Task :shared-domain:compileKotlinIosArm64 FAILED",
    "FAILURE: Build failed with an exception.",
    "* What went wrong:",
    "Execution failed for task ':shared-domain:compileKotlinIosArm64'.",
    "Caused by: org.jetbrains.kotlin.backend.konan.KonanCompilationException: Compilation finished with errors",
    "BUILD FAILED in 2m 3s",
])


class BuildFailureAnnotationsTest(unittest.TestCase):
    def run_script(self, log_text, mode):
        with tempfile.TemporaryDirectory() as directory:
            log = Path(directory) / 'compile.log'
            log.write_text(log_text, encoding='utf-8')
            return subprocess.run(['bash', str(SCRIPT), str(log), mode],
                                  text=True, capture_output=True, check=False)

    def annotations(self, text):
        return [line for line in text.splitlines() if line.startswith('::error')]

    def test_errors_mode_reports_only_compiler_errors(self):
        result = self.run_script(LOG, 'errors')
        self.assertEqual(0, result.returncode, result.stderr)
        annotations = self.annotations(result.stdout)
        self.assertEqual(2, len(annotations))
        self.assertIn('Missing return statement.', annotations[0])
        self.assertIn('Unresolved reference', annotations[1])
        self.assertNotIn('warning, not a cause', result.stdout)

    def test_cause_mode_reports_the_failing_task_and_gradle_block(self):
        result = self.run_script(LOG, 'cause')
        self.assertEqual(0, result.returncode, result.stderr)
        joined = '\n'.join(self.annotations(result.stdout))
        for required in ('Execution failed for task', 'What went wrong', 'Caused by:'):
            self.assertIn(required, joined)
        self.assertNotIn('Missing return statement.', joined)

    def test_tail_mode_reports_the_end_of_the_log(self):
        result = self.run_script(LOG, 'tail')
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn('BUILD FAILED in 2m 3s', '\n'.join(self.annotations(result.stdout)))

    def test_tail_mode_skips_daemon_stack_frames(self):
        noisy = "\n".join([
            "* What went wrong:",
            "Task 'x' not found in project ':shared-domain'.",
            "\tat org.gradle.launcher.daemon.server.exec.BuildCommandOnly.execute(BuildCommandOnly.java:37)",
            "\tat org.gradle.internal.concurrent.ExecutorPolicy.onExecute(ExecutorPolicy.java:65)",
            "BUILD FAILED in 1m 49s",
        ])
        result = self.run_script(noisy, 'tail')
        joined = '\n'.join(self.annotations(result.stdout))
        self.assertIn("Task 'x' not found", joined)
        self.assertIn('BUILD FAILED', joined)
        self.assertNotIn('ExecutorPolicy', joined)

    def test_a_missing_log_or_unknown_mode_still_exits_cleanly(self):
        missing = subprocess.run(['bash', str(SCRIPT), '/nonexistent/compile.log', 'errors'],
                                 text=True, capture_output=True, check=False)
        self.assertEqual(0, missing.returncode, missing.stderr)
        self.assertIn('the build wrote no log', missing.stdout)
        unknown = self.run_script(LOG, 'nonsense')
        self.assertEqual(2, unknown.returncode)
        self.assertIn('unknown mode', unknown.stdout)

    def test_the_workflow_calls_every_mode_after_a_failure(self):
        workflow = yaml.safe_load(WORKFLOW.read_text(encoding='utf-8'))
        steps = workflow['jobs']['kotlin-native']['steps']
        calls = {}
        for step in steps:
            run = step.get('run') or ''
            for mode in ('errors', 'cause', 'tail'):
                if f'report-build-annotations.sh reports/kotlin-native-ios/compile.log {mode}' in run:
                    calls[mode] = step.get('if')
        self.assertEqual({'errors': 'failure()', 'cause': 'failure()', 'tail': 'failure()'}, calls)


if __name__ == '__main__':
    unittest.main()
