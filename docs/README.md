# Documentation

Shared Compose presentation, the current SSHBoss importer and the shared wording
resolvers are merged, not certified across platforms. Earlier non-iOS verification
is user-reported; Swift host cutover work remains in progress and no iOS build
result is established here. A later dependency refresh and source edits have not
been validated by a native platform run. A source audit, stub compile or historical
test count does not establish that the current app compiles, packages or works on a
device.

## Start here

- [Project overview and build commands](../README.md)
- [iOS build and simulator workflows](../ios/README.md)
- [Desktop packaging and launch diagnosis](../scripts/packaging/README.md)
- [Sandbox checks and their limits](../scripts/kotlin-sandbox/README.md)
- [Draft Android store listing](../fastlane/README.md)

## Current status and acceptance

- [Shared GUI/UI ownership review: six remaining consolidation areas](shared-ui-ownership-review.md)
- [Cross-platform code-sharing audit — 2026-12-15](cross-platform-code-sharing-audit-2026-12-15.md)
- [Code-sharing follow-up — 2026-12-15](code-sharing-follow-up-2026-12-15.md)
- [Unshared-code audit: what is not shared and should be — 2026-12-15](unshared-code-audit-2026-12-15.md)
- [UI consolidation audit: what is not shared, and what should be — 2026-12-15](unshared-ui-consolidation-audit-2026-12-15.md)
- [Shared UI audit follow-up — 2026-12-14](shared-ui-audit-followup-2026-12-14.md)
- [Shared GUI gaps audit: guard drift, wording and host adapters](gui-shared-gaps-audit.md)

Shared Compose presentation and the current SSHBoss importer are merged, not
certified across platforms. Recent inspected CI failures and unrun fixes are
summarized below. A source audit, stub compile or historical test count does not
establish that the current app compiles, packages or works on a device.

- [Current migration and verification status](shared-ui-migration-status.md)
- [Shared presentation consolidation — 2026-11-20](shared-presentation-consolidation-2026-11-20.md)
- [Shared Compose device-verification checklist](shared-ui-device-checklist.md)
- [Native validation handoff](shared-ui-native-validation.md)

## Contracts and focused guides

- [Feature access in the UI](ui-feature-access.md)
- [About content and navigation](about-parity.md)
- [Automatic vault backups and encrypted exports](automatic-backups.md)
- [Full backup restore](full-backup-restore.md)
- [Desktop camera QR capture](desktop-camera.md)
- [iOS hardware-key support: NFC and USB-C](ios-hardware.md)
- [SSHBoss backup import](sshboss-key-session-interchange.md)
- [OpenPGP retirement](openpgp-client-parity.md)
- [Signed release APKs](release-signing.md)
- [The no-logs convention](no-logs-convention.md)
- [Supply-chain integrity](supply-chain-integrity.md)
- [Vault security hardening](vault-security-hardening.md)
- [Translation coverage: what is translated, what is English by decision](translation-coverage.md)
- [Dependency refresh — 2026-11-20](dependency-refresh.md)

## Portable contracts and implementation handoffs

These retain slice-specific evidence; follow current source and status where later
changes supersede them. In particular, tags and LinSCP are not supported features.

- [Shared automatic-backup decisions](portable-automatic-backup.md)
- [Chunk 2 — portable entry contract and document adapters](portable-entry-documents.md)
- [Chunk 2a — portable entry metadata](portable-entry-metadata.md)
- [Portable import/export — chunk 7](portable-interchange-workflow.md)
- [Portable persistence/migration sequencing (chunk 6)](portable-persistence-workflow.md)
- [Shared restore workflow — chunk 4](portable-restore-workflow.md)
- [Portable session/unlock authority (chunk 5)](portable-session-authority.md)
- [One portable UI renderer — chunk 9](portable-ui-presentation.md)
- [Portable encrypted vault container (version 1)](portable-vault-container.md)
- [Portable vault and backup wire policy — chunk 3](portable-vault-protocol.md)
- [Kotlin vault, session and task contracts](kotlin-vault-session-task-contracts.md)
- [Kotlin pilot: a validated OTP URI boundary](kotlin-otp-parser-pilot.md)

## Historical reports, reviews, plans and migration records

These describe their reviewed revisions, not a current feature matrix. Preserve
their evidence; do not treat old passes, open findings or completion claims as a
fresh verdict. The [GUI inventory](gui-source-inventory.json) is a generated snapshot,
not a runtime or call-graph proof.

- [OfflineOTP upstream-issue carry-over pass — issue #39 (2026-10-19)](andotp-carryover-issue-pass-2026-10-19.md)
- [OfflineOTP triage of upstream andOTP open issues](andotp-open-issues-triage.md)
- [Android's secondary pages in the one vault frame](android-page-overlay-plan.md)
- [Bug hunt pass, 2026-10-25 (tag drawer and per-tag counts)](bughunt-2026-10-25-tag-drawer.md)
- [OfflineOTP bug hunt — historical findings](bughunt-findings.md)
- [Comprehensive bug and unfinished-work audit follow-up](bughunt-follow-up-2026-10-17.md)
- [Bug hunt and unfinished-feature follow-up, 2026-10-18](bughunt-follow-up-2026-10-18.md)
- [Bug hunt and fix pass, 2026-10-25](bughunt-follow-up-2026-10-25.md)
- [Cross-build consolidation — 2026-11-07](build-unification-audit.md)
- [Android / desktop parity review — 2026-11-02](client-parity-2026-11-02.md)
- [Compose desktop cutover](compose-desktop-cutover.md)
- [Shared Compose UI plan](compose-unified-ui-plan.md)
- [Cross-build feature and UI audit — 2026-11-07](cross-build-feature-audit.md)
- [Cross-build inconsistencies, fourth pass — 2026-11-20](cross-build-inconsistency-audit-2026-11-20-fourth-pass.md)
- [Cross-build inconsistencies, second pass (2026-11-20)](cross-build-inconsistency-audit-2026-11-20-second-pass.md)
- [Cross-build inconsistencies, third pass — 2026-11-20](cross-build-inconsistency-audit-2026-11-20-third-pass.md)
- [Cross-build inconsistencies that have no reason to be (2026-11-20)](cross-build-inconsistency-audit-2026-11-20.md)
- [Cross-build inconsistencies, fifth pass — 2026-12-08](cross-build-inconsistency-audit-2026-12-08-fifth-pass.md)
- [Eighth pass: the typed-resource and call-graph sweep (2026-12-09)](cross-build-inconsistency-audit-2026-12-09-eighth-pass.md)
- [Cross-build inconsistencies, ninth pass — 2026-12-09](cross-build-inconsistency-audit-2026-12-09-ninth-pass.md)
- [Seventh pass: what ships that nothing reads (2026-12-09)](cross-build-inconsistency-audit-2026-12-09-seventh-pass.md)
- [Sixth pass: one shared contract, or none (2026-12-09)](cross-build-inconsistency-audit-2026-12-09-sixth-pass.md)
- [Cross-build inconsistencies, tenth pass — 2026-12-09](cross-build-inconsistency-audit-2026-12-09-tenth-pass.md)
- [Cross-build inconsistencies that have no reason to be (twelfth pass)](cross-build-inconsistency-audit-2026-12-09-twelfth-pass.md)
- [Cross-platform feature parity and legacy-retirement audit — 2026-11-20](cross-platform-parity-audit-2026-11-20.md)
- [Email editor parity audit](email-parity-audit.md)
- [Existing-feature audit — 2026-10-26](feature-audit-2026-10-26.md)
- [Full GUI ownership audit](gui-audit.md)
- [Incomplete-feature audit — 2026-11-01](incomplete-feature-audit-2026-11-01.md)
- [Incomplete-feature audit — 2026-11-06 (fourth pass)](incomplete-feature-audit-2026-11-06-fourth-pass.md)
- [Incomplete-feature audit — 2026-11-06 (third pass)](incomplete-feature-audit-2026-11-06-third-pass.md)
- [Incomplete-feature audit — 2026-11-06](incomplete-feature-audit-2026-11-06.md)
- [Incomplete features, second pass: what the app still cannot do](incomplete-feature-audit-2026-11-20-second-pass.md)
- [Incomplete-feature audit — 2026-11-20](incomplete-feature-audit-2026-11-20.md)
- [Incomplete features, and the chunks that finish them](incomplete-feature-chunks-2026-11-20.md)
- [iOS architecture and compatibility contract](ios-client-plan.md)
- [iOS Kotlin cutover — in progress](ios-kotlin-cutover.md)
- [The Swift kit inventory (`ios/Sources/OfflineOTPKit`)](ios-swift-kit-inventory.md)
- [Kotlin extraction record](kotlin-extracted-helpers.md)
- [Language conversion assessment: security and Android compatibility](language-security-assessment.md)
- [Layout and UI consistency audit — 2026-11-20](layout-consistency-audit-2026-11-20.md)
- [OTP and note parity audit](otp-note-parity-audit.md)
- [Scaffold audit — 2026-11-06 (second pass)](scaffold-audit-2026-11-06-second-pass.md)
- [OfflineOTP self-audit — 2026-12-10](self-audit-2026-12-10.md)
- [The phone's settings rows, measured on the other builds (2026-11-20)](settings-feature-parity-2026-11-20.md)
- [Shared-code consolidation plan](shared-code-migration.md)
- [Shared Compose completion audit — 2026-11-20](shared-compose-completion-audit-2026-11-20.md)
- [Shared Compose: what is left, and the chunks that close it](shared-compose-completion-chunks.md)
- [What remains before the shared Compose codebase is complete — 2026-11-20](shared-compose-remaining-audit-2026-11-20.md)
- [What remains before the shared Compose codebase is complete — 2026-12-05](shared-compose-remaining-audit-2026-12-05.md)
- [Shared GUI convergence: confirmed exceptions and corrective direction](shared-gui-convergence.md)
- [Migration cleanup and release handoff](shared-migration-release.md)
- [Shared UI completion baseline — chunk 1](shared-ui-completion-baseline.md)
- [Shared UI completion checklist — historical starting audit](shared-ui-completion-checklist.md)
- [Shared UI completion — active plan](shared-ui-completion-plan.md)
- [Shared UI ownership](shared-ui-ownership.md)
- [UI decomposition plan](ui-decomposition-plan.md)

## Notices and maintenance

[LICENSE.txt](../LICENSE.txt), [Inter OFL](../assets/fonts/inter/OFL.txt) and
[thumbnail font attribution](../assets/thumbnails/DEJAVU-LICENSE.md) retain their
legal text. See [font sources](../assets/fonts/inter/README.md),
[artwork sources](../assets/thumbnails/README.md) and the chronological
[changelog](../CHANGELOG.md).

Generated About/theme content comes from `shared/`; edit its source and regenerate
rather than patching generated output. Never include real vaults, passwords, token
seeds or revealed-secret screenshots in documentation or evidence.
