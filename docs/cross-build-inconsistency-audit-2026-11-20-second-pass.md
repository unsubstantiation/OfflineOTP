# Cross-build inconsistencies, second pass (2026-11-20)

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

The [first pass](cross-build-inconsistency-audit-2026-11-20.md) measured the differences a user would
notice from the outside: how long a message lives, how a failure is worded, how large a file may be,
how the counter field validates. Four of its nine findings are closed, one is corrected and guarded, and
the rest are still open.

This pass looks somewhere else — at the *rules* the three builds keep in their own source rather than at
their strings and numbers. The method was mechanical, not a reading: every named numeric constant was
extracted per build and compared where the same concept appeared twice; function bodies were normalised
and hashed to find the same implementation in two places; the Swift side was read for comments that
admit a mirror (`mirrors`, `the same as`, `kept in sync`) and each admission was then checked against
the Kotlin it names.

What that found is below. Each finding names the file and line behind it, says why the platform cannot
explain the difference, and says what the one rule would be.

All five are closed and their sections say what replaced them: finding 1 (`ImageLimits` in
`:shared-domain`, applied by all three readers), finding 2 (`ExportFileNames`, one table every save
sheet reads), finding 3 (`PortableVectorDocument` is the only reader of the bundled marks), finding 4
(`LinScpInterchangeCodec.sessionFilename`, which `:core` now calls instead of restating) and finding 5
(the projection left the shipped library for the test target). The sections stay as written — they
record what was measured.

## Findings

### 1. The iPhone's copy of the input limits is ten of twelve, and two of the missing ones are bounds

`InputPolicy.swift` (`ios/Sources/OfflineOTPKit/InputPolicy.swift:10-24`) states, by hand, the same
limits Kotlin states in `core/…/Utilities/InputPolicy.kt:5-49` and `shared-domain/…/domain/
EntryMetadata.kt:50-52` — and it is load-bearing: the vault password range (`VaultStore.swift:407`), the
document cap on every import (`SharedLinScp.swift:20`, `AppRootViewController.swift:199`), the PIN length
in the hardware reader (`HardwareFidoReader.swift:46`) and the vault snapshot export
(`ComposeVaultHost.swift:2793`) all read it.

Measured today, the ten that exist on both sides agree exactly: 2000 entries, JSON depth 32, 1024 text
characters, 32 tags, 128 characters per tag, 2048 secret bytes, 200 note characters, period ceiling
86400 s, 16 MiB document, 16384 URI characters. The vault password range agrees too — 6 to 1024
(`Constants.AUTH_MIN_PASSWORD_LENGTH`, `PortableRekeyInput.MIN_PASSWORD_CHARS`,
`CryptoPrimitives.kt:112`).

Two limits are missing from the iPhone entirely: `MAX_IMAGE_DIMENSION` (8192) and `MAX_IMAGE_PIXELS`
(4 000 000), with `InputPolicy.validImage` (`InputPolicy.kt:85-87`). The phone applies them before
decoding a picture (`ScanQRCodeFromFile.kt:87,94`), the desktop applies them on every candidate image
(`ZxingQrDecoder.kt:84-85`), and the iPhone's reader asks for nothing of the kind:
`IosQrImageReader.payload(image:)` (`ui-foundation/src/iosMain/…/ui/platform/IosQrImageReader.kt:15`)
hands UIKit's image straight to Vision. A 12 000-pixel-wide photo is refused on two builds and decoded
on the third — and "the third" is the build where the decode happens on the UI thread.

Why it does not need to differ: a limit on how much memory an image may cost is not a platform
capability; it is the same file arriving on three clients.

The one rule: the image bounds join the iPhone's copy, and the reader applies them before Vision runs.
The guard for what exists now is the one below — `scripts/tests/test_cross_build_second_pass.py` fails
the day the two sides disagree, which is the failure that matters more than the missing pair, because a
copy that agrees by care will stop agreeing by accident.

**Closed.** Not by copying the two numbers into a third place but by removing the reason they were
missing: the bounds are `ImageLimits` in `:shared-domain` (`MAX_DIMENSION` 8192, `MAX_PIXELS`
4 000 000, `valid`), which is the module `:ui-foundation` can see and `:core` cannot replace. `:core`'s
`InputPolicy.MAX_IMAGE_DIMENSION` / `MAX_IMAGE_PIXELS` / `validImage` delegate to it, so the phone's and
the desktop's two enforcement points are unchanged, and `IosQrImageReader.payload` reads the CGImage's
width and height and returns `null` before Vision is handed a picture the other two builds refuse.
`InputPolicy.swift` states the pair as well, because it exists to say what Kotlin says. The guard now
measures the one statement and the three readers rather than the absence.

### 2. Default export file names are three tables, and only the encrypted backup has a rule

| Export | Android | Desktop | iPhone |
| --- | --- | --- | --- |
| Browser passwords | `passwords.csv` (`MainActivity.kt:2346`) | `browser-passwords.csv` (`DesktopSavePicker.kt:27`) | `passwords.csv` (`ComposeVaultHost.swift:2437`) |
| Thunderbird CSV | `thunderbird-credentials.csv` (`MainActivity.kt:2044`) | `thunderbird-passwords.csv` (`DesktopSavePicker.kt:59`) | `thunderbird_logins_<stamp>.csv` (`BackupRestore.swift:44`) |
| FairEmail JSON | `fairemail-accounts.json` (`MainActivity.kt:1662`) | `fairemail-accounts.json` (`DesktopSavePicker.kt:38`) | `fairemail_backup_<stamp>.json` (`BackupRestore.swift:39`) |
| Preferences | `offlineotp-preferences.json` (`SettingsActivity.kt:1732`) | `offlineotp-preferences.json` (`DesktopSavePicker.kt:150`) | — no export |
| Encrypted backup | `otp_accounts_<stamp>.json.aes` | same | same |

The last row is the one that was decided: `BackupFileNames` (`core/…/Utilities/BackupFileNames.kt:20`)
states `yyyy-MM-dd_HH-mm-ss` once, the desktop uses the same templates so its files are interchangeable
with the phone's, and `BackupRestore.swift:12` keeps the same pattern and the same
`otp_accounts_` prefix — so a dated backup written by one build opens by name on the next. Everything
above it is a literal typed at the picker.

Two differences are visible to a user, not just to a reviewer: the same CSV arrives as
`passwords.csv` on the phone and `browser-passwords.csv` on the desktop, and the iPhone dates two of
its exports while the other builds overwrite the previous one. Dated names exist for a reason that
`BackupFileNames` already states — "so repeated exports never overwrite an earlier backup by accident" —
and that reason applies to a FairEmail backup exactly as much as to an encrypted one.

Why it does not need to differ: a file name is text. The picker is platform; the name is not.

The one rule: one table of default names, dated where the content is a backup, and each build's picker
reading it. Guarded as recorded evidence today — the audit's names are re-measured by
`test_cross_build_second_pass.py`, so this table cannot silently become wrong.

**Closed**, with the decision the audit declined to make. `ExportFileNames` in `:shared-domain` states
four names — `browser-passwords.csv`, `thunderbird-credentials.csv`, `fairemail-accounts.json`,
`offlineotp-preferences.json` — and every save sheet reads them: the phone's three exports and the
settings page, the desktop's four pickers, the iPhone through `ExportFileNames.swift`. The name that
won in each case is the one that says what the file holds: `browser-passwords.csv` distinguishes the
browser CSV from the Thunderbird one, and `thunderbird-credentials.csv` says credentials because that
CSV carries URL, username, password and realm, not passwords alone.

None of the four is dated, and that is the second decision. Dating exists so a *repeated* write does
not overwrite an earlier one; `BackupFileNames` already says so and keeps the stamp for the encrypted
backup, which the app writes on a timer without asking. A plaintext export happens when a user presses
the button, and on every build they name it in a save sheet before it is written — so the iPhone's
`fairemail_backup_<stamp>.json` and `thunderbird_logins_<stamp>.csv` became the shared names, and its
per-dialect `chrome-passwords.csv` became `browser-passwords.csv` like the other two builds. The
dialect is still in the file's content, which is the platform's business; it was only in the name.

Three strings that look like these names are *not* save-sheet names and were left alone: the label an
imported browser CSV is filed under when it arrived without a name (`MainActivity.kt:1879`,
`PasswordEntryCodec.kt:39`, `PortableFileImportRequest.filename`) still reads `passwords.csv` in three
places. That is the import-label question, not this one, and the guard records the three rather than
pretending they are gone.

### 3. Issuer artwork renders through three pipelines, and only one of the two XML parsers is bounded

The same bundled `thumb_*.xml` reaches three different renderers:

* Android rasterises it through `EntryThumbnail.getThumbnailGraphic` at 96 px, cached 64 deep
  (`app/…/View/AndroidIssuerArtwork.kt:10,12`);
* the iPhone parses it with the shared parser, `PortableVectorDocument`
  (`ui-contract/…/ui/portable/PortableVectorDocument.kt:29-31`), draws it with the shared Compose
  renderer, and caches 512 documents (`ui-foundation/…/ui/vault/SharedVectorArtwork.kt:65`) — constructed
  at `ui-foundation/src/iosMain/…/ui/vault/PortableVaultViewController.kt:94`;
* the desktop parses it with its own DOM parser, `desktop/…/desktop/ui/VectorArtwork.kt`, rasterises at
  96 px (`IssuerIcons.kt:22,48`) and renders that bitmap in Compose.

The two parsers state different limits, which is the part that is not a rendering-style choice:

| Bound | `PortableVectorDocument` | `VectorArtwork` |
| --- | --- | --- |
| XML size | 256 KiB (`MAX_VECTOR_XML_CHARS`) | none |
| tree depth | 16 (`MAX_TREE_DEPTH`) | none |
| path operations | 16 384 (`MAX_PATH_OPS`) | none |

The desktop's parser has one guard, on hex colour syntax (`VectorArtwork.kt:323`). Both read files that
ship inside the app, so today neither is fed a hostile document; the difference is that only one of them
would survive being fed one.

Why it does not need to differ: it is one stored artefact and one visual. Whether Android rasterises or
parses is a platform choice it is allowed to make; two XML parsers with different bounds is not.

The one rule: the desktop draws through `PortableVectorDocument` like the iPhone does (the shared
renderer is already a Compose one, and the desktop is a Compose app), leaving Android's rasteriser as
the one permitted difference. Until then the bounds table above is measured by the guard, and the guard
fails if the desktop's parser grows a bound (that would mean the parser was patched instead of shared)
or if a build stops using the renderer the table says.

**Closed.** The desktop parses through `PortableVectorDocument` now, so there is one XML reader and one
`pathData` reader for all three builds and the bounds are the shared ones by construction. What is left
in `desktop/…/ui/VectorArtwork.kt` is a rasteriser: 610 lines became 200, the DOM parser, the colour
and gradient parsing and the whole second `pathData` engine are deleted rather than given limits of
their own, and `VectorPaths.of` only turns the shared operations into a Java2D path. Android still
rasterises with its own `VectorDrawable` and the iPhone still draws on the shared Compose canvas; those
two were never the finding, and the renderer is the part that legitimately differs per build.

The change is measured, not assumed. A scratch harness rendered all 466 bundled marks through the old
and the new code at 96 px and 48 px: **892 of 932 renders are byte-identical**, and the 40 that differ
differ on 1–21 pixels with a maximum channel delta of 42/255 — antialiasing at edges, because the two
readers approximate arcs with different segment counts. The desktop's own `VectorArtworkTest` (seven
tests, including a new one that a document over the shared 256 KiB bound is refused) runs in
`scripts/kotlin-sandbox/compile-desktop.sh`, and `run.sh` gained a fourth phase that renders every
bundled mark through the Java2D path, so the desktop file is compiled and exercised by a gate that runs
here rather than by none.

One edge was added to the reviewed module graph to make that possible: `:desktop` now depends on
`:ui-contract` (`scripts/check_shared_boundaries.py`), which is where the model already lived for the
iPhone. That is the module-shape question finding 9 of the first pass records, decided in the smallest
form that closes this finding: `:desktop` gains `:ui-contract`, which itself has no dependencies.

### 4. The LinSCP rule is one rule in two Kotlin modules

The same import/export rule — vault detection by magic, the session column name, the calendar conversion
behind a session file's name, and the name itself — is implemented twice:

* `core/…/Utilities/LinScpCredentials.kt` — `exportFilename` at `:328`, `civilFromDays` at `:1301`.
  Used by the phone (`MainActivity.kt:2096,2227,2233`) and the desktop (`DesktopLinScpImport.kt:21`,
  `DesktopLinScpExport.kt:20`, `DesktopSavePicker.kt:140`).
* `shared-domain/…/domain/LinScpInterchangeCodec.kt` — `filename` at `:228`, `civilFromDays` at `:235`.
  Used by the iPhone (`ios/App/Sources/SharedLinScp.swift:47`).

The two agree today: both cap a document at 16 MiB, both name a session
`key_session_yyyy-MM-dd_HH-mm-ss.json[.aes]`, and the calendar arithmetic is the same Howard Hinnant
algorithm, character for character. That is exactly why it is worth recording: two copies that agree
today are two copies that will disagree after one edit, and the disagreement would be a file the phone
writes and the iPhone cannot open.

Why it does not need to differ: `shared-domain` is compiled for all three builds. The reason the phone
uses the `core` copy is that `core` is where it has always been, not that iOS cannot reach
`shared-domain`.

The one rule: `LinScpInterchangeCodec` is the rule, `LinScpCredentials` delegates to it, and the
`java.text` formatting inside the core copy goes away with the duplication. Guarded as recorded — the
guard asserts both copies still exist and still agree on the name pattern, so a half-migration fails
loudly instead of leaving one build on the old copy.

**Closed.** The name and the calendar arithmetic are `LinScpInterchangeCodec.Companion.sessionFilename`
(`civilFromDays` beside it, private) — in the companion rather than on an instance so a module compiled
without an instance can call it. `LinScpCredentials.exportFilename` keeps its name, its `@JvmStatic` and
its default arguments, because the desktop's picker and the phone's save intent call it, and becomes one
line that delegates; the `java.text` format string and the second `civilFromDays` are gone, not kept in
step. The iPhone still calls `LinScpInterchangeCodec().filename(…)`, which delegates to the same
statement. The guard flipped from "both copies exist and agree" to "one statement, no copy in `:core`,
three builds still calling it", so the half-migration it was written to catch is now the half-revert it
catches.

### 5. The iPhone's list rule is stated twice in Swift: once live, once as its own test oracle

The iPhone's live list path is Kotlin: `SharedEntryListAdapter.swift:48` bridges every query into
`EntryListPolicy` in `shared-domain`, and the tag ranks, counts and reorder admission come from the same
place. That is the fix that landed earlier and it holds.

Beside it, `ios/Sources/OfflineOTPKit/EntryListProjection.swift` is a full second implementation —
`EntryCategory` (`:9`), the five `SortMode` cases and their stored values (`:46`), `EntryTagFilter`
(`:92`), the search the projection applies (`:195`) and the ordering (`:213`) — with **no production
caller**: the only reference from `ios/App/Sources` is none, and the file's one audience is
`ios/App/Tests/SharedEntryListAdapterTests.swift:34`, which compares the Kotlin policy's answer against
this Swift one, case by case.

A differential oracle is a legitimate thing to own. The risk is what the file says about itself: its
comments claim parity with Kotlin in words ("the same match `contains(ignoreCase = true)`", "the
comparisons mirror the JVM comparators"), which is the shape of guard this project has already been
burned by — three guards in the first audit pinned text that had stopped being drawn. If the two
diverge, the test fails and someone must decide which is right, but nothing says which file is the
rule; the Swift one looks like an implementation and is not.

Why it does not need to differ: it is the same rule, measured twice in one build.

The one rule: the oracle keeps its job and loses its claim to be the rule — a file named
`EntryListProjectionOracle.swift` in the test target, or the same cases as data. Guarded by
`test_cross_build_second_pass.py`: the live path must still be the Kotlin policy, the mirror must still
have no production caller, and the oracle must still compare against it.

**Closed**, the first of the two ways. `ios/Tests/OfflineOTPKitTests/EntryListProjectionOracle.swift`
states the projection now, under a header that says what it is: an oracle with no production caller,
compared case by case against Kotlin's `EntryListPolicy` by `SharedEntryListAdapterTests` and by its own
`EntryListProjectionTests`. `ios/project.yml` adds the file to the app test bundle, so both of those
tests still see it, and `Package.swift` picks it up with the rest of the test directory.

The split is narrower than the finding, and the difference is worth recording: only the *engine* moved.
The file also held `EntryCategory`, `SortMode`, `SearchInclude`, `TagFunctionality`, `EntryTagFilter` and
`EntryListQuery`, and production reads most of them — the tab strip and the store take `EntryCategory`,
the settings store `SortMode`/`SearchInclude`/`TagFunctionality`, and `SharedEntryListAdapter` builds an
`EntryListQuery`. Those stay in the library as `ios/Sources/OfflineOTPKit/EntryListVocabulary.swift`,
which is what they are: the words and stored values the iPhone's UI speaks, not a second answer to the
list question.

## Measured and found consistent — no finding, recorded so the next pass does not repeat the work

* **Text, tag and entry caps.** One statement (`EntryMetadata`, `InputPolicy`), read by the phone, the
  desktop and the shared Compose code; the iPhone mirrors them (finding 1) and agrees.
* **Clipboard lifetime.** 30 s, stated once (`ExpiringClipboard.DEFAULT_TIMEOUT_MILLIS`), read by the
  phone's lease and the desktop's `ExpiringClipboard`; the iPhone's clipboard is the system's.
* **Automatic-backup defaults.** 15 minutes and 10 kept, one object
  (`PortableAutomaticBackupPolicy`), read by the desktop and the shared dialog; the phone's own settings
  screens resolve the same defaults.
* **Retention clamp.** 1..100 (`BackupRetention.MAX_KEEP`) with the default on an out-of-range stored
  value, and pruning planned by the shared `AutomaticBackupRetention`.
* **Vault password range.** 6..1024 on both sides of the bridge (`Constants.AUTH_MIN_PASSWORD_LENGTH`,
  `PortableRekeyInput`, `InputPolicy.swift:21,24`).
* **Encrypted backup names.** One pattern, one prefix, one suffix, on all three builds.
* **Preference keys.** The `ui_*` vocabulary is one list with two hand-kept copies (the first audit's
  finding 8), and they are compared now.

## What is *not* an inconsistency

The first audit's list stands and is not repeated here: storage engines, preference stores, clipboard
mechanics, QR cameras, KeyStore/Keychain, SAF/UIDocumentPicker. This pass adds one item to it —
**text collation**. `EntryListPolicy` takes its comparison as a port, and each build implements it with
its own platform's collator (`FoundationEntryText` on the iPhone, a `Collator` on the JVM). Sorting two
labels is a thing the platform genuinely does better than a shared implementation, and the two ports
document the same intent (primary strength; case-insensitive search that does not follow the device
language). That is a port, not a duplicate.

## What this pass does not claim

* No build was run. The Kotlin sandbox compiles `core` and a subset of `shared-domain`; the Android
  build compiles the rest; Android, Debian and Windows CI compile and package. The iPhone's Swift is
  compiled by no workflow reachable here — the `iOS build` workflow is `workflow_dispatch` only — so
  finding 1's `InputPolicy.swift` is read, not compiled, and its edits would be too.
* Counts here are text measurements. "Agrees exactly" means the numbers in the two files are equal, not
  that both are used the same way; finding 1's two missing bounds is precisely the case where equality
  of the shared list hid an absence outside it.
* The artwork equivalence above is a measurement taken once, by a throwaway harness, not a gate: what
  stays is the desktop's `VectorArtworkTest` in `compile-desktop.sh` and `run.sh`'s fourth phase, which
  prove the marks still parse and still draw, not that they draw the same pixels they used to.
* `compile-desktop.sh` reports four failures on this change and on `master` alike
  (`DesktopThunderbirdAndActionsTest.entryActionsEnforceLiveRevealAndRollBackFailedMutations`,
  `EntryEditorAndBackupTest.passwordImportIsAtomicAndPreservesTheOriginalFile`,
  `EntryEditorAndBackupTest.visibilityPersistsAcrossVaultAndEncryptedBackupAndFailsClosed`,
  `GoldenInteropTest.desktopRestoresSharedBackupsAndExportsTheSameDocument`). They are not this finding's,
  and this change neither fixes nor hides them: 488 tests with 4 failures before, 489 with the same 4
  after, the extra one being the new bound test.
* Finding 5's move is checked by reading, not by compiling: no Swift compiler is reachable here, so
  the claim that the two tests still see the oracle rests on `ios/project.yml` listing the file and on
  `import OfflineOTPKit` naming the module its vocabulary comes from. The next `iOS build` dispatch is
  the proof.
* Finding 1's Kotlin half is compiled here; its Swift half is not. `ImageLimits`, the delegating
  `InputPolicy` and the three readers' call sites are checked by `scripts/kotlin-sandbox/run.sh` and by
  the guard, but `IosQrImageReader.kt` is `iosMain` — no gate in this sandbox compiles it — so the
  `CGImageGetWidth`/`CGImageGetHeight` call is read, not built, until the iOS workflow runs.
* Finding 2's names are decided in code, but the decision is a product judgement the audit could not
  make from the source: `browser-passwords.csv` and `thunderbird-credentials.csv` won, and no plaintext
  export is dated. If that is the wrong call, it is one table plus one guard to change, not five sites.
