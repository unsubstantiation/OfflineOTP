# Cross-build inconsistencies, fourth pass — 2026-11-20

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

Read at `5195c41` (the finding-2 branch, one commit past `120476d` on `master`). The three earlier
passes closed what they found: the wording of the vault page, the countdown's numbers, the collation,
the verbatim sentences a host retyped. This pass asks a narrower question than the third did — not
"what is stated twice", but **"what is stated twice and is not allowed to differ"**: a file key, a
bound, a validator, a menu title. Those are the statements where a second copy is not redundancy but
a latent bug, because the two copies have no reason to drift and no test that says they agreed.

Method: source inspection and text measurement only. No Gradle build, no Xcode build, no device. Every
count below states the rule it was measured with. The Kotlin sandbox compiles `:core`,
`:ui-foundation`, `:ui-contract` and the app's host seam, but nothing here depends on that.

## Findings

### 1. The preferences file is one contract stated three times, with no guard

The portable preferences file (what `Export preferences` writes) carries 24 `ui_*` keys with a type
each. That catalogue is written out three times:

| Where | Shape | Count |
| --- | --- | --- |
| `core/.../Utilities/PreferencesExport.kt` | `Setting(UI_X, Kind.Y)` + `const val UI_X = "ui_x"` | 24 |
| `shared-domain/.../domain/IosPreferencesCodec.kt:14-37` | `PreferenceRule("ui_x", "Y")` string literals | 23 |
| `ios/App/Sources/VaultStore.swift:167-190` | `static let xSettingKey = "ui_x"` string literals | 23 |
| `ios/Sources/OfflineOTPKit/EntryListVocabulary.swift:58` | `SortMode.settingsKey` | 1 (the 24th) |

Measured today, they agree: the three sets are equal apart from `ui_minimize_on_copy`, which only the
phone has (it is the background-copy setting, and the vocabulary says the other two builds have no
such gesture), and no key's *kind* differs between `PreferencesExport` and `IosPreferencesCodec`.
That agreement is currently a coincidence of care, not a rule: nothing compares them, and
`test_preference_token_parsing.py` parses the tokens rather than the catalogues. Rename a key in
`PreferencesExport` and the phone keeps writing the old name — the exported file still parses, and the
one setting it carries silently stops travelling.

Two smaller examples of the same shape sit inside the same contract:

* `ui_inactivity_lock_seconds` is stated **four** times in shipping code —
  `PreferencesExport.UI_INACTIVITY_LOCK_SECONDS`, `VaultStoragePorts.VaultSettingsKeys
  .UI_INACTIVITY_LOCK_SECONDS`, `VaultStore.inactivitySettingKey`,
  `PreferencesSettings.inactivityLockKey` — and a fifth time as an `IosPreferencesCodec` rule.
* The eight vault-settings keys (`auth_method`, `auth_kdf`, `auth_salt`, `auth_credentials`,
  `auth_iterations`, `auth_memory_kib`, `auth_parallelism`, `encryption`) exist as
  `VaultStoragePorts.VaultSettingsKeys` **and** as `ios/Sources/OfflineOTPKit/PasswordVault.swift:46-55`
  `VaultSettingsKeys`. These are the keys inside the vault's own settings; a mismatch does not degrade
  a preference, it makes a vault created on one build unopenable on another. The values match today.
  `test_credential_settings_publication.py` checks the *shape* of that file and not the names.

Why the split is not legitimate: neither place is a platform type. Both are strings, and Kotlin can
expose them the way it now exposes `VaultSentences` and `OtpTiming`; `ThumbnailCatalog.swift` is the
existing proof — it is generated from the Kotlin catalog, and a guard fails when they disagree. What
would have to be true for the copy to be right is a `Localizable`-style reason, and a file key is the
one kind of string that has none.

### 2. The import size bound: one rule, four statements, one of them double

`BrowserCsvCodec.MAX_FILE_BYTES` is 4 MiB and `ThunderbirdCsvCodec.MAX_FILE_BYTES` aliases it; Android
and the desktop bound their reads with those constants
(`MainActivity.kt:1961`, `DesktopEmailImport.kt:18`). The iPhone states its own bound first, at
**8 MiB**, in three places:

* `ios/App/Sources/SharedEmailEntryAdapter.swift:12` — `importThunderbird`
* `:29` — `backupNeedsPassword`
* `:36` — `importBackup`

The first and third are the gate in front of two Kotlin codecs that refuse at their own limits
(Thunderbird 4 MiB, FairEmail 8 MiB). So a 5–8 MiB Thunderbird CSV passes the iPhone's guard, reaches
`ThunderbirdEntryCodec`, and comes back `null` — which the adapter turns into
`EmailCredentialError.invalidThunderbirdCsv`, the *"That file is not a valid Thunderbird CSV"*
sentence, where the same file on Android says it was too large. Two builds, two sentences, one file:
the third pass's finding-2 shape again, but this time the divergence is caused by the duplicate rather
than merely accompanied by it.

The FairEmail bound is stated twice more, both at 8 MiB and both correct today:
`shared-domain/.../FairEmailImport.kt:19` (`MAX_BYTES`) and
`desktop/.../control/EmailAccounts.kt:9` (`MAX_IMPORT_BYTES`).

What would have to be true for this to be legitimate: the phone would have to accept a larger file
than the codec does, which it does not. The fix is to read the codec's bound — expose it through the
framework, or ask the codec first and map its `TOO_LARGE` — and then the sentence a person reads
depends on the answer, not on the build.

### 3. Sixty-eight near-miss sentences in forty-seven groups

The verbatim duplicates are gone (finding 2 of the third pass, finished in #239 and #240). What is
left is the part a substitution cannot settle: sentences that differ by a word, a plural, a period or
a name, where the *situation* is the same. Measured with the guard's own rule — a quoted literal of
three words or more, starting with a capital, no format specifier, comments stripped — across the
host trees against the shared ones, then matched pairwise with `difflib` at a 0.72 cut-off:

| Build | Host sentences with a near-match in the shared layer |
| --- | --- |
| Android (`app/src/main/kotlin`) | 13 |
| Desktop (`desktop/src/main` + `desktop-compose/src/main`) | 36 |
| iPhone (`ios/App/Sources`) | 19 |

68 pairs, 47 shared sentences. The desktop holds more than half of them because it is the build whose
dialogs and pickers were written last. Fifteen of the clearest, with the verdict:

| Shared says | A host says | Where | Verdict |
| --- | --- | --- | --- |
| `A vault already exists here.` | `A vault already exists in this folder.` | `VaultStore.swift:422` (the same file uses the shared one at `:359`) | same event, two sentences — the sentence is chosen by which call threw |
| `The selection changed. Close and reopen the export.` | `The session changed. Close and reopen export.` / `…import.` | `MainActivity.kt:1863`, `:1789`, `:1819` | same rule, three nouns: selection / session, export / import |
| `The entry or session changed. Close and reopen the editor.` | `The vault session changed. Close and reopen this dialog.` | `ComposeVaultHost.swift:1292` | same rule, two nouns |
| `Export Thunderbird CSV` | `Export Thunderbird CSV (plaintext)` | `ComposeMain.kt:1384` | the same action, one build, two titles |
| `Export Thunderbird CSV` | `Export plaintext Thunderbird CSV` | `DesktopSavePicker.kt:58` | and a third |
| `Export password archive` | `Export password archive (plaintext)` / `Export plaintext password archive` | `ComposeMain.kt:1536`, `DesktopSavePicker.kt:15` | same, for the archive |
| `No compatible entries.` | `No compatible entries` | `DesktopLinScpExport.kt:13` | the period; this one is a `require` message and never ships, but it is the same sentence |
| `No compatible entries.` | `No importable entries` | `MainActivity.kt:1811` | same empty state, different adjective |
| `Remove local hardware unlock…` | `Remove local hardware unlock` | `ComposeMain.kt:1217` | the menu ellipsis: shared uses `…` for "opens a dialog", the desktop does not |
| `Could not save email settings. Check server, port and storage; original retained.` | `Could not save email entry. Check the fields and storage; original retained.` | `ComposeMain.kt:1907`, `:1921`, `:1934` | same failure, different fields named |
| `Could not save email credentials. Original entry retained; re-enter changes to retry.` | `Could not save changes. The original entry was retained; re-enter any secret changes to retry.` | `ComposeMain.kt:2015` | same failure, two registers (terse / written out) |
| `Could not save email entry. Original retained.` | `Could not save the password entry. Original retained.` | `AndroidVaultController.kt:740` | same failure, different entry kind |
| `The Thunderbird CSV could not be written.` | `The Thunderbird CSV export could not be written.` | `VaultStore.swift:1893` | same failure, "export" added |
| `The Thunderbird CSV could not be written.` | `The browser password CSV could not be written.` | `ComposeVaultHost.swift:2102`, `:2115`, `VaultStore.swift:1677` | the same file called by a third name |
| `There are no eligible credentials to export.` | `There are no email credentials in this vault to export.` | `VaultStore.swift:1890` | same empty state, one specific |

The remaining 53 pairs are the same kind of thing at lower similarity (`The backup could not be
restored.` against `The backup file could not be selected.` — different failures that share a stem, and
the audit's rule cannot tell them apart from the ones that are the same event). That is why this
finding is a decision list and not a substitution: each pair needs one of three answers — *same
sentence, read the shared one*; *different sentence, keep both and say why*; or *the shared one is
wrong, fix it and re-read it everywhere*. Finding 2 of the third pass cannot be called closed until
this list is answered, which is why it is the first item under "suggested order".

### 4. The desktop re-derives the shared size bounds, and clamps them differently

`PortablePresentation:701/744/747` owns three bounds: thumbnail 20..96, label size 12..24, reveal
timeout 5..600, each with a normalizer that reads a stored value and **clamps** it (`coerceIn`).

`desktop/.../control/VaultController.kt` states the same three ranges as rejections — once as a batch
(`:293-295`), then again per setter (`:342`, `:412`, `:431`) — and one of them re-implements the
normalization as a filter rather than calling the shared function:

```kotlin
// VaultController.kt:427 — the shared normalizer clamps 200 to 96; this returns 0, "no explicit size"
if (raw == 0 || raw in 20..96) raw else 0
```

So a settings file carrying `ui_thumbnail_size_dp = 200` normalizes to **96** on the phone and the
iPhone and to **0** on the desktop. Both are defensible readings of an out-of-range value; only one of
them can be the rule, and today the build decides which one a person gets. The restatements are also
the reason the two can drift: half the call sites call `PortableTapMode.normalizeRevealTimeoutSeconds`
(`:408`) and the others compare literals.

### 5. The list rule still has one shared implementation and two private ones (third pass's finding 1)

Unchanged, and still the largest item. `shared-domain/.../EntryListPolicy.kt` (130 lines) is the rule:
categories, ordering, filtering, tag counts. It is implemented against in exactly one shipping place —
`ios/App/Sources/SharedEntryListAdapter.swift:8` provides the `EntryTextPolicy` it needs — and in three
test files. The phone and the desktop do not use it: `core/.../Database/EntryList.kt` (224 lines) sorts
with its own `IssuerComparator`/`LabelComparator`/`LastUsedComparator`/`MostUsedComparator`, and
`core/.../View/EntryListPresentation.kt` (186 lines) derives the visible rows again.

Nothing in this pass shows the two disagreeing on a rule today; what is shown is that the iPhone would
notice a change to `EntryListPolicy` and the other two would not.

### 6. What is *not* a finding: the UI

The question "does the UI differ per build" has a measured answer, and it is no:

* Every colour, radius, dimension and type step comes from `shared/theme/forest.json` through
  `scripts/generate-theme.py`, into `ForestPalette`/`ForestShape`/`ForestTypeScale` **and** the
  Android XML (`colors.xml`, `forest_dimens.xml`, `forest_type.xml`), with
  `test_shared_theme_consistency.py` comparing them.
* Layout literals live in the shared widgets: 66 `.dp` and 6 `.sp` in `ui-foundation`, **zero** in
  `app/src/main/kotlin`, `desktop/src/main` and `ui/src`, two in `desktop-compose`.
* The brand artwork catalog is generated the same way (`ThumbnailCatalog.swift` from
  `ThumbnailCatalog.kt`, guarded by `test_ios_app.py`), and the 466 artwork marks are checked by
  `run.sh`.
* Words that used to be per build now come from `PortableVaultWording`, `VaultSentences` and the
  `*Strings` catalogues; the countdown from `OtpTiming`; the transient-message lifetime from
  `SharedFeedback`; the render contract from `:ui-contract`'s `Portable*` surfaces.

The per-build work that is left is the *shell*: `ios/Sources/OfflineOTPKit` (2,532 lines) is 26
hand-written adapters plus one generated file, and each is a lock, a protocol boundary or a value
type conversion. `PasswordVault.swift` is the clearest case — 214 lines, and every operation delegates
to `SharedPersistenceAdapter` (Kotlin); it adds the `NSLock` and the `Data`/`KotlinByteArray`
translation, not a second vault.

## What this pass does not claim

* Finding 3's pairs are a text measurement. Two sentences that read alike can describe different
  failures — the cut-off is stated, and the list is a decision queue, not a verdict.
* Finding 2's behavioural consequence is reasoned from the two bounds and the adapter's error mapping,
  not run on a device. `ThunderbirdEntryCodec.importFile` returning `null` for a too-large file is
  read, not observed.
* Finding 5 does not show the three list implementations disagreeing. It shows that only one build
  reads the shared rule, which is a different and cheaper claim to check and the one that matters for
  the next edit.
* Counts move with any host edit. They are a snapshot at `5195c41` with the rules stated beside them.

## Suggested order

1. **Finding 3, as a decision pass** — 15 pairs above are unambiguous; answer those first, replace
   the shared sentence, delete the host copy, and let the near-miss measurement in the audit be
   re-run. This is the only finding whose cost is paid by a person reading the app.
2. **Finding 2** — one bound, read from the codec it guards, and the iPhone's too-large sentence
   follows from the answer rather than from the file size the host guessed.
3. **Finding 1** — the preference catalogue stated once: expose the keys (and the vault settings keys)
   the way `VaultSentences` is exposed, or generate the Swift mirror the way `ThumbnailCatalog.swift`
   is generated, and guard the set. A rename is the failure mode, and it fails silently.
4. **Finding 4** — call the shared normalizers from all five desktop sites; the clamp-versus-reject
   question gets one answer.
5. **Finding 5** — the largest and the least urgent: the rules agree today, so this is the cleanup
   that makes the next rule change safe rather than a fix.
