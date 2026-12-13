# Native validation handoff

The user reports all non-iOS builds/platform checks verified. The iOS build is
confirmed failing; later workflow/source fixes have not been validated by a
successful native run. Local source and stub checks are not native evidence.
That report concerns the previously tested candidate, not the later GUI-convergence
candidate published below. The current candidate has no candidate-specific native
build/device evidence; its source/stub results must not be promoted to native
verification. Do not dispatch a historical remote ref and count it as testing
later source changes.

## Run the workflows

Select the branch under review, not a historical session branch:

```sh
gh workflow run ios.yml --ref <branch>
gh workflow run compose-desktop-validation.yml --ref <branch>
gh workflow run android.yml --ref <branch>
```

- **iOS build:** provisions Java/Android dependencies, checks Xcode/Swift 6.1+,
  builds the Compose XCFramework, runs shared Kotlin presentation tests,
  builds the unsigned ARM64 device app and checks the IPA. No standalone legacy
  SwiftPM tests, simulator XCTest, signing or publishing.
- **Compose desktop validation:** real Gradle tests/distribution checks on the
  workflow's configured Linux, Windows and macOS runners.
- **Android build:** manual migration validation selects 51 tests across eight
  classes on F-Droid/API 28 and Play/API 36. The report checker rejects missing,
  skipped, failed and errored cases. Release signing remains separately gated.

The integration's last dispatch attempt returned HTTP 403; it did not start a run.
An authorized user can dispatch manually. Never add tokens to the repository or
weaken permissions to bypass missing Actions access.

## Record evidence

For each result, retain the commit/artifact hash, run URL, toolchain, target OS,
device/architecture and checks actually executed. Distinguish a compile from tests
running, and tests running from physical hardware validation. SDK/deployment minima
and runner labels do not establish coverage of a requested OS version.

## iOS follow-up

1. Rerun `:ui-foundation:compileIosMainKotlinMetadata` and unchanged CodeQL autobuild
   after the [source fixes](ios-kotlin-cutover.md#metadata-compilation-follow-up).
2. Confirm framework compilation and Swift exports against the real Apple SDK.
3. Confirm the Xcode app links required Compose code and bundles resources.
4. Run relevant integration tests on simulator/device; app compilation alone does not run them.
5. Exercise lifecycle/privacy, Files-provider cancellation, password recovery,
   interrupted writes, biometric cancellation and NFC/USB-C capabilities separately.
6. Continue the [Kotlin cutover](ios-kotlin-cutover.md); a green legacy Swift suite
   is not an acceptance criterion for the shared implementation.

Use the [device checklist](shared-ui-device-checklist.md),
[iOS build guide](../ios/README.md) and [release ledger](shared-migration-release.md).


## GUI-convergence publication and dispatch receipt (2026-11-20)

The user authorized committing/pushing the current branch and dispatching
verification-only workflows, without merge/release/signing-policy changes.

- Branch: `arena/d2445968-offlineotp` (base `45ae2e4ee571eca6e34277362082e6986fbad9cc`).
- Published implementation commit: `cd17514d51d67f65b70b3ff8c560bebb015dc893`
  (`Converge application presentation under common GUI owners`). Remote ref was
  checked against this full hash after the push. This receipt is a subsequent
  documentation-only update, not a new implementation candidate.
- Local evidence: 2129 Python guards pass without skips; sandbox passes all checks,
  65 contracts and 466 artwork checks; desktop 491 passed / 2 existing packaged-
  artwork assumption skips; UI 411 frame + 3 AWT passed; 24 Android instrumentation
  sources stub-compiled. No native execution is implied.
- Attempted `compose-desktop-validation.yml` on this branch: rejected with HTTP 403,
  `Resource not accessible by integration`.
- Attempted `android.yml` on this branch with `backup-only=false`: same HTTP 403.
  The existing branch guard excludes release signing on this non-master branch.
- Attempted `ios.yml` on this branch with `runner=macos-26`: same HTTP 403.
  This workflow builds an unsigned candidate; no release publication was requested.
- `gh run list --branch arena/d2445968-offlineotp` returned an empty list after all
  attempts. No run URLs exist and no CI job was started by these dispatches.
- No PR, merge, release, signing or CodeQL configuration change was performed.

Next: the GitHub connection needs Actions-dispatch permission attention, or an
already-authorized repository user can run the commands above against this exact
branch. Use the current branch head when recording results; do not count the
failed dispatches as failed builds or native test results. Real packaged/device
scenarios remain open even after future build workflows pass.
