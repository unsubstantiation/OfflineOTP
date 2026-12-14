# Eighth pass: the typed-resource and call-graph sweep (2026-12-09)

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

Asked for: *"audit what inconsistencies exist in our codebase, ui, gui, and anything else that doesn't
need to be different per build."* Same question as the seventh pass. Started from `cb27012` (the
merged seventh pass, PR #243). This pass covered the two areas the seventh pass did not reach: the
typed (non-`<string>`) Android catalogues, and the call graph underneath the iPhone's app and kit
modules (the seventh pass measured constants; this one measures *functions*).

Method: reading the tree — no Gradle build, no Kotlin/Native link, no Xcode. Swift call counts use
`git grep -Iw` over all tracked files minus the declaration file; guards, tests and docs count as
usage. Consumer counts for resources are repo-wide `git grep -Inw` minus declaration hits. On
2026-12-09 the user approved the deletions (*"If the code is all truly dead then we can get rid of
them"*); findings 1–3 were then executed on this branch. Three corrections were made while
executing it (see finding 2). Nothing has been committed or pushed.

Baseline guard suite at `cb27012`: **1895 tests**, 3 skipped. After the deletions and guard updates:
**1895 tests**, 3 skipped, green.

## Findings, most valuable first

### 1. The Android catalogues shipped dead typed resources the census cannot see — deleted

`scripts/tests/test_unreferenced_strings.py` censuses `<string name=` only, so `<string-array>`,
`<plurals>`, `<integer>`, `<dimen>` and `<color>` escape it — the blind spot the seventh pass
flagged. Measured under the consumer rule, four groups of dead typed declarations:

**A. The backup-type string-array pair.** `backup_list_type_names` (one item, "Full Encrypted
Backup") in the base catalogue and 30 locales; `backup_list_type_values` (`<item>crypt</item>`,
`translatable="false"`) in base only. Zero `R.array.*`/`getStringArray` consumers; the one
out-of-catalogue mention is CHANGELOG prose. Leftovers of a deleted backup-type chooser.
**B. Two label-size ints.** `settings_min_label_size` (12) / `settings_max_label_size` (24); the
live bounds are the shared Kotlin (`VaultPreferenceSurfaces.kt` `12L..24L`), not `R.integer`.
**C. 23 dead dimens.** 18 hand-maintained (AOSP-template and About-Libraries-era, incl. a duplicate
avatar pair `author_image_size`/`about_author_img_size`) and 5 generated in `forest_type.xml`
(`forest_text_code`, `forest_text_section`, `forest_text_tab`, `forest_text_previous_code`,
`forest_text_mono`) — emitted by `generate-theme.py` but referenced by no text appearance.
**D. 15 generated colour aliases** in `values/colors.xml` (via `forest.json` `androidResources`)
with zero `@color/` consumers: `forest_surface_variant`, `forest_scrim`, `forest_otp_amber_muted`,
`github_light`, `dark_thumbnail_background`, `fab_small_label_background`, `expiring_red_light`,
five `about_libraries_*_dark` mirrors, the `about_libraries_special_button_openSource` accent,
`opensource_divider`, `description_divider`.

**Resolved 2026-12-09.** A deleted from base + 30 locales (31 files); B and the 18 hand-maintained
dimens deleted from `values/dimens.xml` / `values/settings.xml`; D's 15 aliases deleted from
`forest.json`; the 5 generated sp dims are no longer emitted (`generate-theme.py` narrowed to the
`title`/`navAction`/`body`/`subtitle`/`label` consumers; freshness gate green). `forest.json` and
the XML artifacts were regenerated; `styles.xml` references only the five live `@dimen/forest_text_*`.
Guard re-pins: the two contrast tests now iterate `#263F30` (the `surfaceVariant` token) instead of
the retired `forest_surface_variant` name; `test_build_unification.py` no longer pins
`forest_scrim`; `test_locale_coverage.py` floors re-measured and re-pinned (every floor dropped by
exactly one); `test_shared_theme_consistency.py` now expects exactly the five emitted dims. All 711
resource XMLs still parse.

### 2. The iPhone store and kit carried dead settings-write and LinSCP surfaces — deleted, with three corrections

Rule: a `public func` in `VaultStore.swift` (app module) or `OfflineOTPKit` whose name occurred
nowhere outside its own declaration file. **Twenty-one functions** (eleven + three LinSCP + two
one-off = sixteen in `VaultStore.swift`; five in the kit). The original text's "twenty" / "four kit
functions" miscounted its own list.

**A. Eleven superseded per-toggle settings writers** — `setLabelDisplay`, `setLabelSizeSp`,
`setShowThumbnails`, `setThumbnailSizeDp`, `setFocusSearchOnStart`, `setRelockOnBackground`,
`setHighlightToken`, `setTapSingle`, `setTapDouble`, `setHideGlobalTimeout`,
`setTapToRevealTimeoutSeconds`. The live path is the shared Compose screen →
`saveCardDisplaySettings` / `saveAutoLockSettings` → one validated `PreferencesPort.writeBatch`.
**B. Three LinSCP file-import entries** — `isLinScpEncryptedVault`, `needsLinScpMasterKey` and
`importLinScp` (the whole file-picker import entry: zero Swift call sites; the name is shared with
shared Kotlin `onImportLinScp`, which is what the word-boundary rule measures). The live LinSCP
paths are the selection import/export in `ComposeVaultHost` and the store's `linScpOpen:` hook.
**C. Two one-off helpers** — `displayEntry` and `clearMessage`.
**D. Five kit functions, three files** — `InputPolicy.swift` `validateTokenParameters`,
`validateNote`, `validateJSONDepth` (only `textTooLong` remains in `InputPolicyError`);
`EmailCredentials.swift` `AddedEmailIdentityInput.withoutSecret()` (the JVM twin stays);
`VaultContainer.swift` static `fromSettings(_:crypto:)`. `SharedLinScp.swift` lost its
`isEncryptedVault` (its only wrapper died with it); `InputPolicy.swift` also lost
`maxPeriodSeconds` (zero references).

Corrections made during execution (recorded honestly):

* `InputPolicy.maxNoteCharacters` is **not** dead — `GoldenBackupTests.swift` reads it. It and its
  two parity-guard rows were kept/restored; only `maxPeriodSeconds` (zero references) was deleted.
* `storedTapToken` was deleted with the dead setters, then restored and wired into the **live**
  `saveCardDisplaySettings`: the tap-mode guard had been satisfied by the dead `setTapSingle`/
  `setTapDouble`, while the live write path overwrote a stored `copy_background`/`send_keystrokes`
  with plain `COPY`. The live path now preserves the stored spelling, matching the Android and
  desktop writers (`PortableTapMode.storeToken`). A small, deliberate in-scope behaviour fix; the
  guard's expectations are unchanged.
* `SharedLinScp.openDocument` was deleted then restored — it is the `linScpOpen:` hook for
  encrypted-backup restore (four `VaultStore.swift` call sites via `EncryptedBackup`), pinned by
  `test_linscp_support.py` (count == 4) and `test_shared_restore_workflow.py`.

Guard re-pins: `test_linscp_support.py` (importData asserted in `ComposeVaultHost.swift`),
`test_credential_settings_publication.py` (fromSettings → assert-absence),
`test_shared_restore_workflow.py` (confirmation-body split re-anchored to `/// Exports SSH keys`),
`test_settings_feature_parity.py` citations re-pinned (`applySharedAppearance` 694→685,
`tapSingleSettingKey` 179→175). **Swift code is not type-checked here** — no Swift toolchain; the
`ios.yml` workflow is user-dispatched and has not run for this pass. Whether the LinSCP
file-import *sheet* should exist on iPhone remains a product decision.

### 3. Dead privates in the JVM test layer and the sandbox — deleted

`app/src/androidTest/.../AndroidThemeDeviceTest.kt`: `private fun assertListReadable` (zero callers;
its sibling `assertDialog` is used) plus its then-unused `ListView` import.
`scripts/kotlin-sandbox/Checks.kt`: `FLOAT_TYPE` (never used by a Float reflection probe),
`expectProtectedMethodArity` (never invoked), `fragmentKey` (no callers).
`scripts/kotlin-sandbox/stubs/androidx/appcompat/app/ActionBarDrawerToggle.kt`: the whole stub had
zero constructor call sites — deleted.

### 4. `.java-version` vs CI — nit, not acted on

`.java-version` pins `17.0.21.1`; every workflow's `setup-java` installs floating `17`; all modules
target `jvmTarget 11`. Not drift — coherent builds, cosmetic disagreement on patch releases.
Out of scope of the deletion approval; recorded, not changed.

## What this pass measured as consistent

* The backup XML rules are referenced once each by the manifest; `test_manifest_source_policy.py`
  pins both. No `.java` files exist. Drawable/vector resources: zero unreferenced.
* Host GUI literals hold from the seventh pass: desktop window sizes only (`520.dp`/`820.dp`); zero
  `Color(0x…)`/`UIColor`/`NSColor` literals outside palette-definition files and vector assertions.
* Theme parity is generator-owned (`shared/theme/forest.json` → Android XML + Compose palettes +
  the iPhone's `IosHostPalette.kt`), freshness-gated in `test_build_unification.py` and
  `test_shared_theme_consistency.py`. Finding 1 was residue around that mechanism, not a failure of it.
* Export filenames are one table (`:shared-domain` `ExportFileNames`; Swift restated), guarded.
* The 41 pinned unreferenced `<string>` keys remain tracked in `test_unreferenced_strings.py`; the
  census gap (no `<string-array>`/`<integer>`/`<dimen>`/`<color>`) is now measured, not assumed.
* Bridge-witness functions (Kotlin-interface witnesses in the iPhone build) are not dead code —
  call sites are in the framework, not the app.
* CI pins and toolchain: all ten `setup-java` uses install `17`; action pins were re-verified in the
  seventh pass, not redone.

## What this pass does not claim

* No compile, no Gradle, no Xcode. Scans, not proofs; nothing rejects a hypothetical reflection or
  string-concatenated lookup (none found).
* Deleting dead resources is hygiene and census coverage, not a user-visible fix; `minifyEnabled`
  is `false`, so the dead weight was packaged.
* No `ios.yml` dispatch for this pass. The iPhone half of finding 2 awaits it — see What remains.
* The fourth pass's findings (1 preference catalogues, 2 the 8 MiB/4 MiB guard, 3 the near-miss
  sentence queue, 4 the desktop thumbnail bound, 5 the `EntryListPolicy` bridge) remain open, in
  their own order. The `theme` row and the fifth pass's appearance-resolution row remain undecided.

## Status

| Finding | State |
| --- | --- |
| 1 (dead typed catalogue declarations incl. 15 generated colour aliases) | deleted on this branch (2026-12-09); guards re-pinned |
| 2 (16 VaultStore + 5 kit functions; three corrections) | deleted on this branch (2026-12-09); iPhone not type-checked |
| 3 (4 dead privates + the ActionBarDrawerToggle stub) | deleted on this branch (2026-12-09) |
| 4 (`.java-version` pin vs CI `17`) | recorded, nit — not acted on |

Guard suite after the edits: **1895 tests**, 3 skipped, green. Nothing committed or pushed.

## What remains

1. The `ios.yml` dispatch (user-only) covering the sixth-pass edits, the seventh-pass deletions and
   this pass's finding 2 — first stop on a red Swift build is `saveCardDisplaySettings`' new
   stored-token branch and the restored `storedTapToken`.
2. The fourth-pass queue, in order: near-miss sentence decisions (3), iPhone 8 MiB guard (2),
   preference-vocabulary catalogues (1), desktop thumbnail bound (4), `EntryListPolicy` bridge (5).
3. The `theme` row decision, and the fifth pass's appearance-resolution row.
4. Whether the iPhone should gain a LinSCP file-import sheet — a new feature on
   `SharedLinScp.importData`, not a restoration.
5. Committing and pushing this branch (only with the user's say-so).
