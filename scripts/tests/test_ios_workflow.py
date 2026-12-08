"""iOS workflow wiring/preflight regressions. Does not execute Xcode or Kotlin/Native."""
from pathlib import Path
import subprocess
import unittest
from unittest.mock import patch

import yaml

ROOT = Path(__file__).resolve().parents[2]
WORKFLOW = ROOT / ".github/workflows/ios.yml"
KOTLIN_NATIVE = ROOT / ".github/workflows/kotlin-native-ios-validation.yml"


class IosWorkflowTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.text = WORKFLOW.read_text()
        cls.workflow = yaml.safe_load(cls.text)
        cls.job = cls.workflow["jobs"]["build"]
        cls.steps = cls.job["steps"]

    def step(self, name):
        return next(step for step in self.steps if step.get("name") == name)

    def test_apple_artifact_has_no_retired_engine_job(self):
        self.assertNotIn("openpgp-host", self.workflow["jobs"])
        self.assertNotIn("cargo ", self.text)
        self.assertGreater(self.job["timeout-minutes"], 35)
        for step in self.steps:
            self.assertNotIn("continue-on-error", step)

    def test_java_and_android_are_provisioned_before_gradle(self):
        java = next(s for s in self.steps if s.get("uses", "").startswith("actions/setup-java@"))
        android = next(s for s in self.steps if s.get("uses", "").startswith("android-actions/setup-android@"))
        self.assertEqual("temurin", java["with"]["distribution"])
        self.assertEqual("17", java["with"]["java-version"])
        self.assertEqual("15859902", android["with"]["cmdline-tools-version"])
        self.assertIn("platforms;android-37.0", android["with"]["packages"])
        self.assertIn("build-tools;37.0.0", android["with"]["packages"])
        compile_step = self.step("Build required Compose presentation XCFramework")
        self.assertLess(self.steps.index(java), self.steps.index(compile_step))
        self.assertLess(self.steps.index(android), self.steps.index(compile_step))

    def test_preflight_checks_the_actual_selected_apple_toolchain(self):
        script = self.step("Show the toolchain")["run"]
        self.assertIn("xcrun --sdk iphoneos --show-sdk-version", script)
        self.assertIn("xcrun swift --version", script)
        python = script.split("<<'PYTHON'\n", 1)[1].rsplit("\nPYTHON", 1)[0]
        for version in ("Apple Swift version 6.2 (swiftlang)", "Apple Swift version 6.3", "Apple Swift version 7.0"):
            with self.subTest(version=version), patch("subprocess.check_output", return_value=version):
                exec(compile(python, "<ios-toolchain-preflight>", "exec"), {})
        for version in ("Apple Swift version 6.1", "Apple Swift version 6.0.3", "Apple Swift version 5.10", "unknown"):
            with self.subTest(version=version), patch("subprocess.check_output", return_value=version):
                with self.assertRaisesRegex(SystemExit, "Swift 6.2 or later"):
                    exec(compile(python, "<ios-toolchain-preflight>", "exec"), {})

    def test_frameworks_are_built_and_checked_before_package_resolution(self):
        compose = self.step("Build required Compose presentation XCFramework")
        install = self.step("Install the Compose presentation XCFramework into the app")
        generate = self.step("Generate the Xcode project")
        self.assertLess(self.steps.index(compose), self.steps.index(install))
        self.assertLess(self.steps.index(install), self.steps.index(generate))
        self.assertIn("test -f ui-foundation/build/XCFrameworks/release/OfflineOTPPresentation.xcframework/Info.plist",
                      compose["run"])
        self.assertIn(":ui-foundation:assembleOfflineOTPPresentationReleaseXCFramework", compose["run"])
        self.assertIn("test -f ios/Frameworks/OfflineOTPPresentation.xcframework/Info.plist", install["run"])
        self.assertNotIn("swift test", self.text)
        self.assertNotIn("swift build -c release --build-tests", self.text)
        self.assertNotIn("path: ios/.build", self.text)

    def test_the_framework_link_has_a_budget_of_its_own(self):
        """A link that takes thirty minutes must not share a budget with anything else.

        The framework step once ran the four desktop test tasks and then the Release link, under a
        30-minute limit. On a cold runner the build finished at 30m06s — `BUILD SUCCESSFUL`,
        xcframework written — and the step was killed eleven seconds later, so the run failed after
        succeeding and the tests that had passed in that step were lost with it.
        """
        compose = self.step("Build required Compose presentation XCFramework")
        self.assertGreaterEqual(compose["timeout-minutes"], 45,
                                "the framework link's budget no longer clears a thirty-minute cold link")
        self.assertNotIn("desktopTest", compose["run"],
                         "the framework step runs the desktop tests again, so a slow link can eat their budget")

    def test_the_jvm_tests_are_not_paid_for_twice(self):
        """The four JVM test tasks used to run here and again in the Kotlin/Native workflow.

        iOS runners are the hard ones to get, and `Kotlin Native iOS validation` already runs those
        tasks for every pull request that touches their modules — the same Kotlin, on a runner that
        is not scarce. This workflow is dispatched by hand to prove the app, so it spends its runner
        on the app.
        """
        self.assertNotIn("desktopTest", self.text,
                         "the iOS run pays for JVM tests another workflow already ran")
        native = yaml.safe_load(KOTLIN_NATIVE.read_text())
        native_runs = " ".join(s.get("run", "") for s in native["jobs"]["kotlin-native"]["steps"])
        for task in (":ui-model:desktopTest", ":ui-contract:desktopTest",
                     ":ui-foundation:desktopTest", ":shared-domain:desktopTest"):
            self.assertIn(task, native_runs, f"{task} is now run by no workflow that is not scarce")

    def test_the_thirty_minute_link_is_reused_between_runs(self):
        """The link is a pure function of the Kotlin, so a second run with the same Kotlin reuses it.

        Apple runners are scarce, and every dispatch used to pay the whole link whatever changed.
        The cache is trusted only through the checker: a restored framework is linked against only
        when it holds the Info.plist and both Release slices, and nothing is saved unless the link
        that produced it succeeded.
        """
        restore = self.step("Restore the Compose presentation XCFramework")
        check = self.step("Check the restored Compose presentation XCFramework")
        compose = self.step("Build required Compose presentation XCFramework")
        save = self.step("Save the Compose presentation XCFramework")
        key = self.step("Compute the framework cache key")

        self.assertTrue(restore["uses"].startswith("actions/cache/restore@"), restore["uses"])
        self.assertTrue(save["uses"].startswith("actions/cache/save@"), save["uses"])
        self.assertEqual("ui-foundation/build/XCFrameworks/release", restore["with"]["path"])
        self.assertEqual("ui-foundation/build/XCFrameworks/release", save["with"]["path"])
        # A key that does not cover every Kotlin input would serve a framework nobody wrote.
        digest = key["run"]
        for glob in ("'**/*.kt'", "'**/*.kts'", "'**/*.gradle'", "'gradle/**'"):
            self.assertIn(glob, digest, f"the cache key ignores {glob}")
        self.assertIn("hashFiles(", digest)
        # The run id keeps a save from racing another run; the restore key drops it so earlier
        # entries with the same Kotlin still match.
        self.assertIn("${{ github.run_id }}", restore["with"]["key"])
        self.assertIn("${{ github.run_id }}", save["with"]["key"])
        self.assertNotIn("${{ github.run_id }}", restore["with"]["restore-keys"])

        self.assertLess(self.steps.index(key), self.steps.index(restore))
        self.assertLess(self.steps.index(restore), self.steps.index(check))
        self.assertLess(self.steps.index(check), self.steps.index(compose))
        self.assertLess(self.steps.index(compose), self.steps.index(save))
        # The link runs only when the checker could not vouch for a restored framework...
        self.assertIn("steps.framework-check.outputs.usable != 'true'", compose["if"])
        # ...and never saves the product of a failed or partial link.
        self.assertIn("success()", save["if"])
        self.assertIn("steps.framework-check.outputs.usable != 'true'", save["if"])
        self.assertIn('echo "usable=false"', check["run"])
        self.assertIn('echo "usable=true"', check["run"])
        self.assertIn("AvailableLibraries", check["run"])

    def test_the_kotlin_native_toolchain_is_cached(self):
        cache = self.step("Cache the Kotlin/Native toolchain")
        self.assertTrue(cache["uses"].startswith("actions/cache@"), cache["uses"])
        self.assertEqual("~/.konan", cache["with"]["path"])
        self.assertIn("hashFiles(", cache["with"]["key"])

    def test_a_swift_error_costs_a_simulator_compile_not_the_device_link(self):
        """The app is compiled for the simulator before the device Release link runs.

        `'init()' is unavailable` was found by the first Swift compile of the run, and that compile
        was the device Release link — twenty-seven minutes in, after nineteen green steps. A Debug
        simulator compile of the same sources answers the same question far earlier, and its objects
        are the ones the test step reuses, so it costs no second compile.
        """
        compile_step = self.step("Compile the app for the simulator before the device link")
        device = self.step("Build the unsigned Release app for iOS devices")
        app = self.step("Run the app unit tests against the real Kotlin framework")
        self.assertLess(self.steps.index(compile_step), self.steps.index(device))
        self.assertIn("-configuration Debug", compile_step["run"])
        self.assertIn("-destination 'generic/platform=iOS Simulator'", compile_step["run"])
        self.assertIn("-derivedDataPath build/SimulatorDerivedData", compile_step["run"])
        self.assertIn("-derivedDataPath build/SimulatorDerivedData", app["run"],
                      "the compile step and the test step build into different trees, so nothing is reused")
        self.assertIn("build 2>&1", compile_step["run"])
        self.assertIn('tee -a "$IOS_BUILD_LOG"', compile_step["run"])

    def test_both_builds_resolve_packages_once(self):
        device = self.step("Build the unsigned Release app for iOS devices")
        app = self.step("Run the app unit tests against the real Kotlin framework")
        for step in (device, app):
            self.assertIn("-clonedSourcePackagesDirPath build/SourcePackages", step["run"],
                          f"{step['name']} resolves the pinned packages again")

    def test_one_expensive_link_has_one_budget_in_both_workflows(self):
        native = yaml.safe_load(KOTLIN_NATIVE.read_text())
        native_steps = native["jobs"]["kotlin-native"]["steps"]
        native_link = next(s for s in native_steps
                           if "assembleOfflineOTPPresentationReleaseXCFramework" in s.get("run", ""))
        compose = self.step("Build required Compose presentation XCFramework")
        self.assertEqual(compose["timeout-minutes"], native_link["timeout-minutes"],
                         "the two workflows that link the same framework disagree about how long it may take")
        self.assertGreaterEqual(native["jobs"]["kotlin-native"]["timeout-minutes"],
                                sum(s.get("timeout-minutes", 0) for s in native_steps))

    def test_the_job_budget_clears_the_sum_of_its_step_budgets(self):
        bounded = sum(step.get("timeout-minutes", 0) for step in self.steps)
        self.assertGreaterEqual(self.job["timeout-minutes"], bounded,
                                "the job would be killed before its own step limits could expire")

    def test_long_builds_share_the_failure_diagnostic_log(self):
        self.assertEqual("${{ github.workspace }}/ios/build-log.txt", self.job["env"]["IOS_BUILD_LOG"])
        for name in ("Build required Compose presentation XCFramework",
                     "Build the unsigned Release app for iOS devices"):
            script = self.step(name)["run"]
            self.assertIn("set -euo pipefail", script)
            self.assertIn('tee -a "$IOS_BUILD_LOG"', script)
        diagnostics = self.step("Report diagnostics")["run"]
        self.assertIn("ios/build-log.txt", diagnostics)
        self.assertIn("^e: ", diagnostics)
        self.assertIn("FAILURE:", diagnostics)

    def test_every_embedded_bash_script_parses(self):
        for job in self.workflow["jobs"].values():
            for step in job["steps"]:
                if "run" not in step:
                    continue
                with self.subTest(step=step.get("name")):
                    result = subprocess.run(["bash", "-n"], input=step["run"], text=True, capture_output=True)
                    self.assertEqual(0, result.returncode, result.stderr)

    def test_native_tests_are_required_and_keep_device_artifact_build(self):
        device = self.step("Build the unsigned Release app for iOS devices")
        boot = self.step("Select and boot the native test simulator")
        domain = self.step("Run shared-domain tests on iOS simulator")
        app = self.step("Run the app unit tests against the real Kotlin framework")
        self.assertLess(self.steps.index(device), self.steps.index(boot))
        self.assertLess(self.steps.index(boot), self.steps.index(domain))
        self.assertLess(self.steps.index(domain), self.steps.index(app))
        self.assertIn('simctl bootstatus "$device" -b', boot['run'])
        self.assertIn(':shared-domain:iosSimulatorArm64Test --device "$IOS_TEST_DEVICE"', domain['run'])
        self.assertNotIn('deviceId', domain['run'])
        for step in (boot, domain, app):
            self.assertNotIn('if', step)
            self.assertNotIn('continue-on-error', step)
            self.assertIn('set -euo pipefail', step['run'])
            self.assertIn('tee -a "$IOS_BUILD_LOG"', step['run'])
        self.assertIn('-configuration Debug', app['run'])
        self.assertIn('-destination "platform=iOS Simulator,id=$IOS_TEST_DEVICE"', app['run'])
        self.assertIn('test 2>&1', app['run'])
        self.assertNotIn('-only-testing', app['run'])
        evidence = self.step('Upload Apple build and test evidence')
        self.assertEqual('${{ always() }}', evidence['if'])
        self.assertIn('OfflineOTPAppTests.xcresult', evidence['with']['path'])
        self.assertIn('test-results/iosSimulatorArm64Test', evidence['with']['path'])

    def test_the_test_device_is_one_xcodebuild_itself_offers(self):
        # `simctl list devices available` and `xcodebuild -showdestinations` do not always agree, and
        # naming a device xcodebuild does not offer fails the app test step with exit 70 after the
        # domain tests already ran on it. The boot step therefore asks xcodebuild, keeps its answer
        # in the uploaded evidence, and prefers the device the domain tests will use.
        boot = self.step('Select and boot the native test simulator')
        self.assertIn('xcodebuild -project ios/OfflineOTP.xcodeproj -scheme OfflineOTP -showdestinations', boot['run'])
        self.assertIn('> ios/build/xcode-destinations.txt 2>&1 || true', boot['run'])
        self.assertIn('select-xcode-destination.py --prefer "$device"', boot['run'])
        # The `simctl` answer is still what the step starts from, and a failure to read xcodebuild's
        # list is reported rather than silently regressing to a device nobody verified.
        self.assertIn('select-test-simulator.py < ios/build/simulators.json', boot['run'])
        self.assertIn('xcodebuild listed no usable iOS Simulator destination; keeping $device', boot['run'])
        evidence = self.step('Upload Apple build and test evidence')
        self.assertIn('ios/build/xcode-destinations.txt', evidence['with']['path'])

    def test_a_lost_simulator_is_rebooted_and_retried_once_before_reporting(self):
        app = self.step('Run the app unit tests against the real Kotlin framework')
        self.assertIn('run_app_tests || status=$?', app['run'])
        self.assertIn('grep -q "Unable to find a device matching the provided destination specifier"', app['run'])
        self.assertIn('xcrun simctl shutdown all', app['run'])
        # The retry must not reuse the first attempt's result bundle, and only that failure retries:
        # a compile error or a failing test has to be reported as it happened.
        self.assertIn('rm -rf build/OfflineOTPAppTests.xcresult', app['run'])
        # A device that vanished outright is replaced by another one xcodebuild offered, not by a
        # device nobody checked.
        self.assertIn('--prefer "$IOS_TEST_DEVICE" < build/xcode-destinations.txt)', app['run'])
        self.assertIn('exit "$status"', app['run'])
        self.assertEqual(2, app['run'].count('run_app_tests || status=$?'), 'one attempt, one retry')
