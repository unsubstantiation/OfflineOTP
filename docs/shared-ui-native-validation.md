# Native validation handoff

The native workflows have now completed for merged candidate
`011d1902643591534b3c0803c4a477a1227961e0`. Windows, Debian and macOS report success.
Android fails during Kotlin compilation. The iOS workflow also failed and produced
no IPA artifact: intermediate framework/app compilation steps passed, but app-test
compilation failed and the downstream packaging/upload steps were skipped. Do not
summarize that as a successful iOS build. See the candidate-specific evidence and
fixes below. Intermediate step results are not a completed build, packaged-launch
or physical-device certification. The test-source corrections remain unverified
by Xcode; no new tests or builds are being run at the user's direction.

## Run the workflows

Select the branch under review, not a historical session branch:

```sh
gh workflow run ios.yml --ref <branch>
gh workflow run compose-desktop-validation.yml --ref <branch>
gh workflow run android.yml --ref <branch>
```

- **iOS build:** provisions Java/Android dependencies, checks Xcode/Swift 6.2+,
  builds the Compose XCFramework, runs shared Kotlin presentation tests,
  builds the unsigned ARM64 device app, runs shared-domain simulator tests and the
  app's XCTest target against the real Kotlin framework, then checks the IPA.
  It does not use standalone legacy SwiftPM tests, signing or publishing.
- **Compose desktop validation:** real Gradle tests/distribution checks on the
  workflow's configured Linux, Windows and macOS runners.
- **Android build:** manual migration validation selects the configured ten device-
  test classes on F-Droid/API 28 and Play/API 36. The report checker rejects missing,
  skipped, failed and errored cases. Release signing remains separately gated.

Earlier integration dispatch attempts returned HTTP 403 and did not start runs;
that historical limitation must not erase the completed native workflows below.
An authorized user can dispatch the fix candidate manually. Never add tokens to the repository or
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


## G8 native workflow failures at 011d190

The following observed run results supersede earlier statements that no candidate-
specific native workflows had run. All links refer to the same merged commit
`011d1902643591534b3c0803c4a477a1227961e0`, the base of the current repair branch.

| Workflow | Observed result |
| --- | --- |
| [Windows 49074360422](https://github.com/unsubstantiation/OfflineOTP/actions/runs/49074360422) | Completed, success. |
| [Debian 49074360448](https://github.com/unsubstantiation/OfflineOTP/actions/runs/49074360448) | Completed, success. |
| [macOS 49074373951](https://github.com/unsubstantiation/OfflineOTP/actions/runs/49074373951) | Completed, success. |
| [CodeQL 49074359900](https://github.com/unsubstantiation/OfflineOTP/actions/runs/49074359900) | Completed, success; no configuration change made. |
| [Android 49074360439](https://github.com/unsubstantiation/OfflineOTP/actions/runs/49074360439) | Debug compile failed at `:ui:compileAndroidMain`, condition inferred as `Drawable` rather than `Boolean`. Release build step also failed; its available annotations do not identify a more specific cause. Manual-only Compose/backup validation jobs were skipped, not run. |
| [iOS 49074378801](https://github.com/unsubstantiation/OfflineOTP/actions/runs/49074378801) | XCFramework build/install, simulator app build, unsigned device app build and shared-domain simulator-test steps succeeded. App unit-test compilation failed on removed Swift APIs; unsigned IPA packaging was skipped. |

Run/job metadata and check-run annotations were retrieved through the GitHub API.
Full log downloads failed at the Actions results-receiver host in this sandbox;
the annotations, not an assumed runner shortage, identify the failures. iOS's
capacity notice and ICU deployment-target linker warnings are not the reported
cause of the app-test compilation failure. They are not silently reclassified as
runtime/deployment certification either.

### Repairs on arena/daaec3f4-offlineotp

- Android's protected credential child inherits `View.foreground`, a drawable.
  Unqualified `foreground` inside that child therefore shadowed the host Boolean.
  Rename the private lifecycle state to `hostForeground` throughout authentication
  admission/rendering/clearing, preserving the public `render(... foreground:)`
  argument, common field and OS policy container. Add the missing drawable property
  to the sandbox `View` stub so a future name collision is visible there too.
- A minimal mixed Java/Kotlin compiler reproduction with a Java `getForeground()`
  returning `Drawable` produces the same Boolean-condition error with the original
  nested name and compiles with `hostForeground`. This confirms the resolution issue
  without claiming an Android SDK build.
- Replace two obsolete Swift `Entry.code(unixTime:)` test calls with the real app's
  `SharedTokenAdapter().code(for:unixTime:)`. Both retain the exact expected code
  `324550`, and hidden-display assertions remain separate. Do not restore a parallel
  Swift OTP calculator or weaken the shared-engine checks.
- Replace two obsolete `displayedIndices` search assertions with the live
  `visibleIndices` projection, retaining the empty/nonempty search expectations.
- Add source regression guards and extend the sandbox authentication checks so a
  non-null drawable cannot authorize background autofill and a null drawable cannot
  suppress authorized foreground autofill.

Local validation: 2132 Python tests pass without skips, repeated after the final
edits. Sandbox passes all checks, 65 contracts and 466 artwork checks with the
corrected View stub; desktop passes 491/493 tests with the same two existing
packaged-artwork assumption skips; UI passes 411 frame + 3 AWT tests; all 24 Android
instrumentation source files stub-compile. GUI inventory/theme/iOS resource/R-stub
and whitespace checks pass. Real Android and Xcode app-test reruns are still required before declaring the
native failures resolved. No device assertions, signing-policy change, workflow
relaxation or native rerun is claimed for these repairs.


### Repair candidate publication and attempted native reruns

The repairs were committed and pushed on `arena/daaec3f4-offlineotp` as
`746669b69800db6c886d29f1941f901caa28cbc4` (`Fix Android foreground name collision
and stale iOS test APIs`). The remote branch was checked against that full hash.
This subsequent receipt changes documentation only.

Both native verification dispatches were attempted against this branch:

```sh
gh workflow run android.yml --ref arena/daaec3f4-offlineotp -f backup-only=false
gh workflow run ios.yml --ref arena/daaec3f4-offlineotp -f runner=macos-26
```

Each returned HTTP 403, `Resource not accessible by integration`. The branch run
list was empty afterwards; no rerun was started and there are no candidate run
URLs to report. These rejected dispatches do not invalidate the completed native
runs at the earlier base commit, and they are not results for the repair candidate.
Android release signing is excluded by the existing non-master branch guard.
No PR, merge, release or permission/signing-policy change was performed.

Next native action requires an authorized repository user to run the commands
above (or reconnect the Arena GitHub connection with Actions-dispatch access).
The current branch head must be recorded with the resulting evidence; do not
rerun only the old failing master candidate and count it as checking these fixes.


### Subsequent iOS test-source review (no test/build execution)

At the user's direction, no further tests or builds were run. Source review of the
app-test target found additional invalid fixtures beyond the reported removed-API
compile errors:

- The all-kind category test used base32-encoded `material` as PASSWORD/EMAIL
  payloads. `EntryModelSnapshot` calls `CredentialMaterialCodec.validateEncoded`,
  which rejects those unframed payloads before the category assertions are reached.
- The vault round-trip preservation test used `MZXW6===` (plain `foo`) as an EMAIL
  payload; the same shared validator rejects it before the save/reopen assertions.

A test-only `fixtureEntry(kind:)` helper now loads the independently generated
`portable-entry-documents.json` corpus already bundled in `OfflineOTPAppTests`,
then decodes the selected record through the unmodified production adapter.
Category coverage retains all previous kinds and now includes SSH keys. The email
round-trip case uses a valid corpus record, retains kind/count/label checks, and
additionally compares the complete canonical record after reopening to catch loss
of framed material, metadata and opaque extensions. The existing invalid-material
rejection tests remain unchanged. No validator was relaxed, and no test was skipped
or removed. These subsequent source changes have not been executed or Xcode-
compiled; earlier local pass counts do not validate them.

The overall iOS result remains a failed workflow with no IPA artifact. Native
packaging/upload must not be described as completed based on intermediate compile
steps. No workflow dispatch is requested while builds are paused.

### Follow-up failure on merged candidate `3e6d526`

[iOS run 49090589997](https://github.com/unsubstantiation/OfflineOTP/actions/runs/49090589997)
failed in app unit-test compilation. The reported concrete error was
`PropertyListSettingsAtomicTests.swift:29:39: cannot call value of non-function type 'Bool'`:
`settings.keys()` returns a Swift `Set<String>`, whose `isEmpty` is a property,
not a function. The test now reads `XCTAssertTrue(settings.keys().isEmpty)`;
the failed-write, cache-preservation and reopen-before-retry assertions remain.
A source guard records this regression. No tests or builds were run for this fix.

Framework compilation, simulator/device app compilation and shared-domain
simulator tests were successful intermediate steps. The overall workflow failed;
IPA packaging/upload were skipped and no IPA artifact was produced. Full logs
were inaccessible through the sandbox log endpoint (EOF); the compiler diagnostic
was retrieved from the job's check annotations. A separate linker warning reports
an ICU object built for simulator 18.5 while the app targets 17.0; this is not the
reported compilation failure and remains a compatibility concern to investigate.

### iOS delivery/validation separation (source changes, not yet executed)

The user approved moving simulator coverage off the IPA critical path. `ios.yml`
now links only the optimized device framework and builds/packages the device app.
`ios-simulator.yml` is a separate manual lane preserving simulator selection,
shared-domain tests, the complete app XCTest target, destination recovery and
failure evidence, using a Debug simulator framework instead of a Release slice.
The lanes are independently dispatchable and do not wait on each other. This is
an explicit validation-policy change, not evidence that simulator tests passed.

The framework fingerprint now scopes production common/Apple sources and resources
to the three actual framework modules; it retains Gradle/build configuration and
adds Apple SDK/Xcode, architecture and Java identity. Exact per-mode cache keys
replace repository-wide Kotlin hashing and broad restore behavior. A package is
validated before reuse and before saving. Android-only/sandbox/test changes no
longer force an Apple production-framework relink. Gradle cache writes are enabled
for manual branch runs and the Native cache can save despite later test failure.
Gradle `--info --profile` and uploaded profiles expose future task timings/cache
outcomes. Actual compiler-cache reuse is not yet verified.

No Release-device optimization, signing policy or IPA content/platform inspection
was removed. No speculative compiler flags or concurrent links on the same runner
were introduced: independent platform lanes remove the need to build/assemble both
slices on the IPA path. Cold device builds can still be slow; the new cache namespace
will miss on its first use. No builds/tests were executed for these changes and no
workflow was dispatched. Earlier test counts are not validation of this patch.

### First device-only delivery result: `b8618a8`

[iOS run 49097046536](https://github.com/unsubstantiation/OfflineOTP/actions/runs/49097046536)
completed successfully and uploaded `OfflineOTP-ios-unsigned.ipa` (22,991,044 bytes)
and `OfflineOTP-apple-validation`. This establishes delivery, not simulator-test
success. The job took 21m39s: framework build 15m19s, project generation 1m18s,
device app build 2m28s. The framework build ran rather than being skipped; the new
cache namespace was cold on its first use. Its save step succeeded. A future
identical-input cache hit has not yet been measured. Full logs remain inaccessible
through the sandbox log endpoint (EOF); timings and annotations came from the API.

Annotations contained a deprecated `actions/cache` `save-always` warning, the
informational bundle report, and a macOS ARM64 capacity notice. The job started
four seconds after dispatch, so queuing does not explain this run's long duration.
The bundle report states 21.9 MB compressed, 70.9 MB installed, ARM64/iphoneos and
an app icon; zero embedded frameworks is expected for static linkage.

Both Apple lanes now use explicit Kotlin/Native cache restore/save actions instead
of the deprecated input. Save happens after a successful framework build and
before Swift app compilation/tests, avoiding loss of that newly populated cache
when a later step fails. Existing exact toolchain cache keys are retained. No tests,
builds or workflow dispatches were run for this follow-up source change.
