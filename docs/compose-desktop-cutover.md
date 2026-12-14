# Compose desktop cutover

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

Compose replaced the Swing desktop UI; no in-tree Swing renderer or fallback tasks
remain. PR #125 (`3e8fb2700a5622f6c7e4062283190cf82ac7165d`) records that transition,
not the exact artifact tested later. Engine and AWT services remain in `:desktop`.

## Verification

The user initially reported a successful unspecified device/build check and later
confirmed all non-iOS builds/workflows and platform checks verified. That supersedes
earlier blanket claims that desktop runtime validation had never occurred. Detailed
per-scenario artifact logs are not recorded here. iOS is separately build-blocked.
See [current status](shared-ui-migration-status.md).

The desktop validation workflow runs real Gradle tests and assembles distributions;
it does not launch every UI route or prove hardware behavior. Local JVM/stub tests
are not substitutes for that workflow or the user's platform checks.

## Validation workflow follow-up

[Run 46130600564](https://github.com/unsubstantiation/OfflineOTP/actions/runs/46130600564)
at `e79cb2929299d8cd5e5dc932c494259c5eec5897` failed after that user report:
macOS 14's runner configuration was unsupported, and Linux/Windows compilation
reported an incompatible YubiKit `Credential` constructor. Later source/workflow
fixes still require a successful real Gradle matrix run.

The matrix now uses Ubuntu 24.04, Windows 2022 and macOS 15. Ordinary desktop tests
create OATH credentials through a test-only factory in the SDK's package using
YubiKit 3.2.1's package-private constructor; the SDK parses issuer/account/period
from the identifier. No invented public constructor is needed.

`HardwareKeyManagerTest` uses scripted OATH/FIDO SDK substitutes, not real SDK
transports. It lives under `scripts/kotlin-sandbox/desktop-tests/` and is still
compiled/executed by `compile-desktop.sh`. A separate, non-optional workflow job
runs that gate and uploads its log. The real Gradle matrix retains all existing
test/distribution tasks and does not load those substitutes. Neither job proves
physical-key behavior.

## Commands and rollback

```sh
./gradlew --no-daemon :desktop-compose:run
./gradlew --no-daemon :desktop-compose:packageDesktop
```

`:desktop:run` and package aliases forward to Compose. Rollback requires a prior
validated release and a tested vault backup. Never run two processes against one
active vault; use disposable copies when checking compatibility.

Desktop data defaults inside the program folder. `OFFLINEOTP_HOME` or
`-Dofflineotp.home` selects another writable directory. Package changes do not
justify dropping vault formats, unknown fields or recovery candidates.

## Candidate checks

For subsequent changes, record the artifact, OS/architecture and scope tested:
packaged launch/native libraries, recovery and interrupted writes, clipboard expiry,
lock/suspend/cancellation, import/export, hardware capabilities and accessibility.
Use the [device checklist](shared-ui-device-checklist.md),
[native validation guide](shared-ui-native-validation.md) and
[packaging guide](../scripts/packaging/README.md). Historical batch ledgers remain
in Git history rather than being presented as current unperformed work.

## Desktop test failure diagnosis — 2026-11-20

The supplied macOS Gradle log reached `:desktop:test` (446 tests, six failures):

- Four `IssuerIconsTest` failures used `app/src/main/res/drawable` relative to the
  test JVM directory. Gradle defaults to the `desktop` module, unlike the sandbox's
  repository root. Desktop Gradle tests now explicitly use the repository root;
  artwork rendering and classpath packaging assertions remain in place.
- Two `GoldenInteropTest` failures compared reserialized JSON object-key order.
  JVM org.json uses hash-map iteration, while the sandbox shim preserves insertion
  order. Document comparisons now sort object keys recursively, retaining array
  order, fields, types and values. Golden ciphertext/document SHA-256 pins and
  direct decrypted-fixture byte comparisons remain unchanged. A new negative
  regression verifies changed/missing/extra fields and reordered entries still fail.

All six failures were reproduced locally using the module working directory and a
HashMap-backed copy of the sandbox JSON shim, without changing production codecs.
The focused rerun with corrected root/order handling passed (14 tests: 12 passed,
2 classpath-artwork checks skipped before packaged resources were staged). This is
not a real Gradle/macOS run; CI must verify the Gradle configuration and packaging.
A subsequent full desktop sandbox rerun with the HashMap-backed shim and staged
classpath artwork passed **458/458, no skips**. The Python suite passed 815 tests;
52 affected architecture/branding checks were rerun after the final export syntax change.
Local real Gradle remains blocked while downloading its distribution (TLS handshake failure).

The same follow-up replaces Project-object framework exports with Gradle's
`DependencyHandler.project(String)` dependencies and the deprecated desktop
`painterResource` call with a remembered ImageIO/BitmapPainter classpath load.
No warning suppression, test exclusion or golden-fixture regeneration was used.
