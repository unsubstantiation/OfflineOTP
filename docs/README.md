# Documentation

## Current status

Earlier non-iOS builds/platform checks were user-reported verified. The iOS build
failed; fixes and the latest dependency refresh still need full platform validation.
Shared Compose UI is in place, but the iOS Kotlin engine/host cutover is incomplete.
Only a minimal Swift YubiKit SDK bridge is intended to remain. See
[dependency versions and validation limits](dependency-refresh.md).

This index and the status/ownership pages describe current intent and evidence.
Per-chunk handoffs retain implementation-time test snapshots. Historical audits
below describe their reviewed revisions, not current shipping behavior. Use Git
history for removed batch journals rather than treating them as active instructions.

## Start here

- [Project guide](../README.md)
- [iOS build guide](../ios/README.md)
- [Desktop packaging](../scripts/packaging/README.md)
- [Sandbox checks and limitations](../scripts/kotlin-sandbox/README.md)

## Status, architecture and acceptance

- [Full GUI ownership audit and remaining convergence work](gui-audit.md) — source/configuration review with a [reproducible inventory](gui-source-inventory.json); not native certification.

- [Shared GUI convergence: confirmed exceptions and corrective direction](shared-gui-convergence.md)

- [Current migration and verification status](shared-ui-migration-status.md)
- [Active shared UI completion plan](shared-ui-completion-plan.md)
- [Incomplete features and their chunks — 2026-11-20](incomplete-feature-chunks-2026-11-20.md) (first pass, measured at #203; re-measured by the second pass below)
- [Translation coverage](translation-coverage.md) (what each language covers, and the decisions that keep the still-English names English)
- [Android's secondary pages in the one vault frame](android-page-overlay-plan.md) (two pages moved, two planned; the page stack and the device checklist)
- [The phone's settings rows, measured on the other builds — 2026-11-20](settings-feature-parity-2026-11-20.md) (which Android-only settings rows another build already draws, and which are platform surfaces)
- [Cross-build inconsistencies that have no reason to be — 2026-11-20](cross-build-inconsistency-audit-2026-11-20.md) (words, durations, bounds, validators and catalogs that exist three times; the measured pass over everything that should be one rule)
- [Cross-build inconsistencies, second pass — 2026-11-20](cross-build-inconsistency-audit-2026-11-20-second-pass.md) (the rules kept in each build's own source: the iPhone's copy of the input limits, three tables of export names, two XML parsers, the LinSCP rule in two modules, and the iPhone's list rule stated twice)
- [Cross-build inconsistencies, third pass — 2026-11-20](cross-build-inconsistency-audit-2026-11-20-third-pass.md) (what is left once the rules moved: the list rule in two Kotlin modules, 36 sentences the shared layer already names, three iPhone words that have already drifted, two collation intents, and the countdown's numbers typed in four files)
- [Cross-build inconsistencies, fourth pass — 2026-11-20](cross-build-inconsistency-audit-2026-11-20-fourth-pass.md) (what must not differ: the preferences file's keys stated three times, the import bound stated four times with one of them double, 68 near-miss sentences in 47 groups, the desktop's own copy of the shared size bounds — and the measurement that says the UI itself does not differ)
- [Cross-build inconsistencies, fifth pass — 2026-12-08](cross-build-inconsistency-audit-2026-12-08-fifth-pass.md) (the passes after the fourth: the desktop and iPhone About libraries tabs serving a shared placeholder list instead of their real dependencies, three outbound-link trust decisions with the iPhone's allowlist typed three times, the build-version rule stated twice and never compared, an appearance contract only Android half-implements — and the fourth pass's open findings re-measured, still open. All nine findings are now resolved on the branch — implemented or recorded as accepted — with the fixed-vs-accepted table in the document; the fourth pass's findings remain open)
- [Cross-build inconsistencies, sixth pass — 2026-12-09](cross-build-inconsistency-audit-2026-12-09-sixth-pass.md) (the appearance contract's desktop half resolving `system` to Dark while the iPhone followed the OS for the same stored value, the three builds encoding the same otpauth:// into different QR matrices with nothing stating the intended ECC level or quiet zone, thirty-two unreferenced drawables packaged by the release build, a citation guard that checked a line existed rather than that it matched the claim, and the readers measured as accepting L+M+Q+H by construction. All five findings are now resolved on the branch — implemented, with guards — and the fourth pass's findings remain open)
- [Cross-build inconsistencies, seventh pass — 2026-12-09](cross-build-inconsistency-audit-2026-12-09-seventh-pass.md) (what ships that nothing reads: forty-one public constants and one public function in the iPhone kit no production path references — eight are named by no guard, and five public types (the whole `TokenCalculator` enum, `BoundedFileReader`, `JSONField`, `EmailMaterial.Detail`) have zero callers — plus three dead privates in the JVM `core` module. All action pins re-verified online against their tags; the transient notice lifetime, toolchain, host GUI literals and Android component wiring measured consistent; both findings fixed on this branch — the dead iPhone-kit vocabulary and types and the three dead JVM privates are deleted)
- [Cross-build inconsistencies, eighth pass — 2026-12-09](cross-build-inconsistency-audit-2026-12-09-eighth-pass.md) (what the catalogues still shipped: the typed-resource census blind spot — the backup-type `string-array` pair in 31 catalogues, dead dimens and generated colour aliases, the superseded iPhone settings writers and LinSCP file-import entries. Findings 1–3 executed on this branch with guards re-pinned; the `.java-version` nit recorded, not acted on)
- [Cross-build inconsistencies, ninth pass — 2026-12-09](cross-build-inconsistency-audit-2026-12-09-ninth-pass.md) (what should have been one thing and still is not: the F-Droid About page ships two donate links the generated link gate can never open, the dead Android dependencies and the alias colours kept alive only for them, the letter tiles painted two palettes with one of them unreachable in production, 954,691 bytes of release resources re-shipped by the debug source set — recorded, nothing applied)
- [Cross-build inconsistencies, tenth pass — 2026-12-09](cross-build-inconsistency-audit-2026-12-09-tenth-pass.md) (the post-merge sweep: the iPhone's unlock-failure path naming Face ID on Touch ID devices and five `BiometricWording` declarations with no consumer, the wrong-password sentence typed independently in four homes with no shared catalogue entry, the translation-coverage page's stale counts against the live report, the manifest's query for the removed OpenPGP provider, the Compose-desktop validation workflow's missing concurrency group and Gradle cache, two unread generator outputs — all eight findings applied on this branch, with the banner SVG/PNG made enforceable via `--check`)
- (No eleventh-pass document was published; the eleventh pass is recorded in CHANGELOG.md.)
- [Cross-build inconsistencies, twelfth pass — 2026-12-09](cross-build-inconsistency-audit-2026-12-09-twelfth-pass.md) (the hardware-OATH and copy wordings moved to the catalogue — the copy-failure notice existed in six shapes, three wordings, the seed-copy done/uncertain/HOTP/operation sentences in three trees, the rekey follow-up clause, the used-tokens notice, the empty-picker and completion notices — the five never-wired iPhone Compose bridges deleted, and the eight locales that still carried the English "don't show this message again" hint translated; the FIDO enrollment wording family and the 89 framework-string dialogs recorded, not converted)
- [Completion work list for the shared Compose codebase](shared-compose-completion-chunks.md) (current; the ordered chunks that close the 2026-12-05 audit below)
- [What remains for the shared Compose codebase — 2026-12-05](shared-compose-remaining-audit-2026-12-05.md) (read at `3e76998`; its remaining gaps are the chunks above; supersedes the two 2026-11-20 pages below)
- [What remains for the shared Compose codebase — 2026-11-20](shared-compose-remaining-audit-2026-11-20.md) (read at `59a5520`)
- [Shared Compose completion audit — 2026-11-20](shared-compose-completion-audit-2026-11-20.md) (read at `9b12eef`)
- [Historical shared UI completion checklist](shared-ui-completion-checklist.md)
- [Historical shared UI completion baseline](shared-ui-completion-baseline.md)
- [Incomplete-feature audit — 2026-11-20](incomplete-feature-audit-2026-11-20.md)
- [Incomplete-feature audit, second pass — 2026-11-20](incomplete-feature-audit-2026-11-20-second-pass.md) (second pass, re-measured at #205; the gap list the passes work through)
- [Shared UI ownership](shared-ui-ownership.md)
- [Shared-code consolidation plan](shared-code-migration.md)
- [iOS Kotlin cutover — in progress](ios-kotlin-cutover.md)
- [Swift kit inventory (chunk 7a)](ios-swift-kit-inventory.md)
- [Native validation handoff](shared-ui-native-validation.md)
- [Dependency refresh and validation limits](dependency-refresh.md)
- [Shared Compose device-verification checklist](shared-ui-device-checklist.md)
- [Migration cleanup and release handoff](shared-migration-release.md)

## Contracts and focused guides

- [Feature access in the UI](ui-feature-access.md)
- [About content and navigation](about-parity.md)
- [Automatic vault backups and encrypted exports](automatic-backups.md)
- [Compose desktop cutover](compose-desktop-cutover.md)
- [Shared Compose UI plan](compose-unified-ui-plan.md)
- [Desktop camera QR capture](desktop-camera.md)
- [Full backup restore](full-backup-restore.md)
- [iOS architecture and compatibility contract](ios-client-plan.md)
- [iOS hardware-key support: NFC and USB-C](ios-hardware.md)
- [Kotlin pilot: a validated OTP URI boundary](kotlin-otp-parser-pilot.md)
- [Kotlin vault, session and task contracts](kotlin-vault-session-task-contracts.md)
- [SSHBoss Key/Sessions interoperability](sshboss-key-session-interchange.md)
- [OpenPGP retirement and SSHBoss independence](openpgp-client-parity.md)
- [Shared automatic-backup decisions — chunk 8](portable-automatic-backup.md)
- [Chunk 2 — portable entry contract and document adapters](portable-entry-documents.md)
- [Chunk 2a — portable entry metadata](portable-entry-metadata.md)
- [Portable import/export — chunk 7](portable-interchange-workflow.md)
- [Portable persistence/migration sequencing (chunk 6)](portable-persistence-workflow.md)
- [Shared restore workflow — chunk 4](portable-restore-workflow.md)
- [Portable session/unlock authority (chunk 5)](portable-session-authority.md)
- [One portable UI renderer — chunk 9](portable-ui-presentation.md)
- [Portable encrypted vault container (version 1)](portable-vault-container.md)
- [Portable vault and backup wire policy — chunk 3](portable-vault-protocol.md)
- [Self-audit — 2026-12-10](self-audit-2026-12-10.md) (a labeled self-review of this checkout by the AI coding agent that maintains it — **not** an independent or external audit; verification boundary stated; findings register F1–F10)
- [No-logs convention](no-logs-convention.md) (production code never writes to a log, console or stack-trace sink — the guard enforces it; this states what to do instead, and what reviewers reject)
- [Signed release APKs](release-signing.md)
- [Vault security hardening](vault-security-hardening.md)
- [Supply-chain integrity](supply-chain-integrity.md) (what pins the release inputs — wrapper checksum, plugin pins, action SHAs, the repository allowlist, the dependency inventory, and the one documented one-command path to artifact sha256 verification, `./gradlew --write-verification-metadata sha256 writeDependencyInventory`; `gradle/verification-metadata.xml` does not exist yet — generating it needs a networked host)

## Historical reports

Findings and paths may have been superseded. Security findings in an old audit are
neither proof of a current vulnerability nor proof that later code is safe.

- [OfflineOTP upstream-issue carry-over pass — issue #39 (2026-10-19)](andotp-carryover-issue-pass-2026-10-19.md)
- [OfflineOTP triage of upstream andOTP open issues](andotp-open-issues-triage.md)
- [Bug hunt pass, 2026-10-25 (tag drawer and per-tag counts)](bughunt-2026-10-25-tag-drawer.md)
- [OfflineOTP bug hunt — historical findings](bughunt-findings.md)
- [Comprehensive bug and unfinished-work audit follow-up](bughunt-follow-up-2026-10-17.md)
- [Bug hunt and unfinished-feature follow-up, 2026-10-18](bughunt-follow-up-2026-10-18.md)
- [Bug hunt and fix pass, 2026-10-25](bughunt-follow-up-2026-10-25.md)
- [Cross-build consolidation — 2026-11-07](build-unification-audit.md)
- [Android / desktop parity review — 2026-11-02](client-parity-2026-11-02.md)
- [Cross-build feature and UI audit — 2026-11-07](cross-build-feature-audit.md)
- [Cross-platform feature parity and legacy-retirement audit — 2026-11-20](cross-platform-parity-audit-2026-11-20.md)
- [Email editor parity audit](email-parity-audit.md)
- [Existing-feature audit — 2026-10-26](feature-audit-2026-10-26.md)
- [Incomplete-feature audit — 2026-11-01](incomplete-feature-audit-2026-11-01.md)
- [Incomplete-feature audit — 2026-11-06 (fourth pass)](incomplete-feature-audit-2026-11-06-fourth-pass.md)
- [Incomplete-feature audit — 2026-11-06 (third pass)](incomplete-feature-audit-2026-11-06-third-pass.md)
- [Incomplete-feature audit — 2026-11-06](incomplete-feature-audit-2026-11-06.md)
- [Kotlin extraction record](kotlin-extracted-helpers.md)
- [Language conversion assessment: security and Android compatibility](language-security-assessment.md)
- [Layout and UI consistency audit — 2026-11-20](layout-consistency-audit-2026-11-20.md)
- [OTP and note parity audit](otp-note-parity-audit.md)
- [Scaffold audit — 2026-11-06 (second pass)](scaffold-audit-2026-11-06-second-pass.md)
- [UI decomposition plan](ui-decomposition-plan.md)

## Notices and maintenance

The [project license](../LICENSE.txt), the [Inter OFL 1.1 notice](../assets/fonts/inter/OFL.txt)
(Inter is the only typeface in every build; see [assets/fonts/inter/README.md](../assets/fonts/inter/README.md)),
the [thumbnail monogram font attribution](../assets/thumbnails/DEJAVU-LICENSE.md)
and [artwork sources](../assets/thumbnails/README.md) retain their original legal text.
The [changelog](../CHANGELOG.md) is chronological, not a current feature matrix.
Generated About/theme content comes from `shared/`; edit its sources, then regenerate.
Do not include vaults, passwords, token seeds or revealed-secret screenshots in evidence.
