# UI ownership audit: what is not shared, and what should be consolidated

**Repository:** `unsubstantiation/OfflineOTP` · **Commit:** `959b9c7` (single root commit, merge PR #283)
**Audit date:** 2026-12-15
**Scope:** Android (`app/`, `ui/src/androidMain`), desktop/JVM (`desktop-compose/`, `ui/src/jvmHostMain`, `ui-model/src/jvmHostMain`), iOS (`ios/App/Sources` Swift plus the `ui-foundation/src/iosMain` Compose bridges). Rendering, dialogs, platform adapters, strings, artwork and host integration.
**Status:** findings and recommendations only. No refactor was performed or is authorized by this document.

---

## 0. Verdict

The shared spine is real and mostly single-owner. The vault screen assembly, the card renderer, the dialog frame, the card-decision policy, the theme and the artwork fallback chain are each implemented once in `:ui-foundation` or `:ui-contract` and consumed by all three hosts. The `:ui-foundation` commonMain tree contains one `AlertDialog` instantiation (`SharedDialogFrame`), and the shared vault screen is a generic value/action boundary (`SharedVaultScreenContent<T>`) rather than a host-supplied layout slot. The entry-dialog router is also single-owner, but its consumers differ: the desktop adapter and the portable surface's delete branch use `SharedVaultEntryDialog`, while Android's PIN/counter dialogs use the sibling `EntryActionSurface` family.

What is **not** shared falls into four distinct kinds, and they need different treatment:

1. **Legitimate platform adapters.** Rasterisation (Android `VectorDrawable` via AppCompat, desktop Java2D), NFC/USB-C readers, camera capture, file pickers, KeyStore/Keychain, biometric prompts, schedulers, the OS clipboard and platform collation are capability boundaries. Consolidating them would be wrong.
2. **Host-owned state and orchestration.** Persistence, session generation, reveal persistence, the desktop's `VaultPresenter`/`VaultSessionState`, the iOS `VaultStore` and the Swift surface-key dispatcher are legitimately per-host. They share *decisions* through `:ui-contract` but not *state*.
3. **Parallel state projections.** The JVM hosts project the vault into `VaultUiState` (`:ui-model`, `jvmHostMain`); iOS projects it into `PortableVaultState` (`:ui-contract`, commonMain). The renderers are shared, but the two frames, their empty-state copy and their card-string catalogues are separate. This is the largest structural split in the codebase.
4. **Duplicated or unreachable wording.** A small number of English literals sit inside shared or host code where a localized value already exists; conversely, several shared dialog defaults are module-private English values that no host can replace, so iOS renders them untranslated even though Android and desktop resolve the same types from resources.

The translation gap is the largest *volume* item but not a host-divergence item: it is a catalogue-wide decision recorded in `docs/translation-coverage.md`. The host-specific defects are narrower and easier to enumerate: two hardcoded hardware errors in Swift, two hardcoded field labels in Android, four module-private English defaults inside the shared portable renderer, a surface-key grammar maintained in two languages, and an unlock title that exists in only one of the three unlock paths.

---

## 1. Method and evidence boundary

**Source-level evidence.** Every finding below was reached by reading the current tree and tracing call sites, not by diffing against an earlier commit (the repository has one root commit; `git show 959b9c7^1` fails). The syntactic census in `docs/gui-source-inventory.json` (835 production source files, 249 composable declarations at this commit) was used for scale only; it explicitly is not a call graph or a liveness proof.

**Static measurements reproduced for this report.** Counts marked *measured* were recomputed from the tree on 2026-12-15; the method is described where they appear and summarised in Appendix A. Where an older document carries a different number, the difference is noted rather than silently reconciled. The `compose_*` roster is now reconciled explicitly (382 names, of which 380 are `<string>` entries and 2 are plural arrays; §3.3 and Appendix A), and the per-file buckets in `docs/translation-coverage.md` remain dated to their own measurement rather than being re-derived here.

**Guard tests.** The repository's Python guards were run directly for this report: `test_compose_string_catalogue`, `test_compose_locales_generation`, `test_android_vault_strings`, `test_card_wording`, `test_card_command_vocabulary`, `test_compose_settings_boundary` (38 tests), `test_shared_progress_strings`, `test_shared_dialog_frame`, `test_confirmation_ownership`, `test_import_surface_ownership`, `test_settings_surface_ownership` (26 tests) and `test_compose_translations` (7 tests) all pass at this commit. Earlier guard failures listed in `docs/gui-shared-gaps-audit.md` are therefore stale for this tree; several of those guards now *encode* the gaps described below rather than catch them (for example, `test_compose_string_catalogue` explicitly accepts a locale file that holds only the words that locale already carries elsewhere).

**Not performed.** No Gradle build, Kotlin/Native compile, Xcode build, Android instrumentation run or device test was executed. Nothing here establishes that the tree compiles or renders; it establishes what the source says and who owns it. The sandbox checks referenced by earlier audits (`scripts/kotlin-sandbox/Checks.kt`) were not re-run for this report.

**Deliberate exclusions.** Native capability bridges (NFC/USB-C OATH and FIDO2, camera capture, save/open file pickers, KeyStore/Keychain, biometric prompts, `ScheduledExecutorService` timers, OS clipboard lease semantics, platform collation and locale handling), generated or generator-pinned mirrors, and wire formats with genuinely different contracts are outside the consolidation question. They are listed again in §6 so that no reader mistakes their presence for a finding.

---

## 2. The shared spine (single-owner surfaces)

| Surface | Owner | Evidence |
| --- | --- | --- |
| Vault screen assembly | `SharedVaultScreenContent` (`ui-foundation/.../vault/SharedVaultScreenContent.kt`) | Generic over `T`; `VaultScreenAction` is a value boundary; both `ui/src/jvmHostMain/.../VaultScreen.kt` and `ui-foundation/.../PortableVaultScreen.kt` supply values and callbacks |
| Card rendering | `SharedVaultRenderedCard` / `SharedVaultList` in `SharedVaultComponents.kt` | Consumed by both screen assemblies |
| Card decisions | `VaultCardPolicy` (`ui-contract`) | `VaultCards` (JVM) and the Swift `vaultState(at:)` both delegate; no local re-derivation of `isOtp`/`pinRequired`/`previousAllowed`/`showCountdown`/`copyable` |
| Card detail line | `PortableCardDetail` | Used by `VaultCards.revealedContent` and by Swift `revealedContent` |
| Code grouping and countdown | `PortableCodeFormat` | `TokenDisplay` (JVM) is a thin wrapper whose tests assert equality with `PortableCodeFormat.grouped`; Swift calls `PortableCodeFormat.shared` |
| Dialog chrome | `SharedDialogFrame` (`DialogComponents.kt`) | The only `AlertDialog` in `ui-foundation` commonMain; `SearchFieldsFlowContent` routes through `ConfirmationSurfaceContent`, so the older note that `SharedSearchFieldsDialog` draws its own chrome is stale at this commit |
| Entry-action dialogs | `EntryActionSurface` → `EntryActionSurfaceContent` | PIN, counter/number, artwork, details, QR; used by Android (`ComposeDialogViews`) and iOS (`SharedPortableSurface`) |
| Entry-dialog router | `SharedVaultEntryDialog` (`PortableEntryDialogKind`) | Used by the desktop adapter `VaultEntryDialog` and by the portable surface's `delete` branch |
| Theme | `ForestPalette`, `ForestShape`, `ForestTypeScale`, `ForestTheme` | Generated from `shared/theme/forest.json`; `app/src/main/res/colors.xml` is generated by the same script; `styles.xml` declares no application widget typography or shape catalogue |
| Artwork fallback chain | `SharedIssuerArtwork` / `SharedCatalogArtworkIcon` | bitmap → `loadVector` → `VaultLetterTile`; `VaultArtwork` is a `fun interface` with an optional `loadVector` defaulting to `null` |
| Action ordering | `VaultCardCommandProjection` (`ui-contract`) | Explicitly documented as the sole action-order/visibility owner for both portable and JVM cards |

Two of these deserve a note because they look like duplication and are not:

- **`VaultCards` (`:ui-model`) vs `VaultCardPolicy` (`:ui-contract`).** `VaultCards` is the JVM-side assembly that borrows an `Entry`, reads its cached token and produces `VaultCardState`; every decision it takes is delegated to `VaultCardPolicy` or `PortableCardDetail`. The shared policy is the owner; the JVM object is a projection.
- **`TokenDisplay` (`:ui-model`) vs `PortableCodeFormat`.** `TokenDisplay.group` calls `PortableCodeFormat.grouped`; its desktop tests pin parity for every host. It is a compatibility wrapper, not a second grouping rule.

---

## 3. The non-shared surfaces, by axis

### 3.1 Screens and state projections

There are **two vault-screen state models**, not three:

- **JVM projection — `VaultUiState`.** Built by `VaultProjection.snapshot` (`:ui-model`, `jvmHostMain`) from `EntryListPresentation` and `VaultCards`, consumed by `VaultScreen` (desktop) and `VaultComposeView` (Android). The screen's empty-state copy and action labels come from the 86-field `VaultStrings` roster (`emptyTitle`, `emptyDescription`, `noMatchesTitle`, `noMatchesDescription`, `emptyTabTitle`, `emptyTabDescription`, `copyContent`, `revealAction`, …); the card body itself is built by `VaultCards` from shared policy.
- **Portable projection — `PortableVaultState`.** Built in Swift by `vaultState(at:)` in `ComposeVaultHost.swift`, consumed by `PortableVaultScreen`. Its empty-state copy comes from `PortableEmptyStateStrings`, its card copy from `PortableCardStrings` (`wording.surface.card`), and its tab/count vocabulary from `PortableVaultWording` and `VaultCountLabel`.

Both feed `SharedVaultScreenContent`, so the *widgets* are one implementation. The *frames* are not: `VaultUiState` carries `filter`, `categories`, `sortOptions` and `totalEntries`; `PortableVaultState` carries `tabs`, `query`, `sortLabel`, `toast`, `toolGroups`, `tapSingleName`, `tapDoubleName` and `globalProgress`. Neither is a superset of the other, and no shared projection function produces a portable frame from JVM data (or the reverse). Desktop builds both: `VaultPresenter` produces `VaultUiState` for the screen, while `PortableVaultController` produces `PortableSurfaceState` for dialogs.

**Card assembly is parallel, card rules are shared.** The Swift closure that builds each `PortableCard` re-derives the same sequence as `VaultCards.of` — kind, `hasCode`, `pinRequired`, `previous`, `secondsLeft`, `showCountdown`, title, metadata, counter label, detail label, revealed content, capability flags — but obtains each rule from `VaultCardPolicy`, `PortableCardDetail`, `PortableCodeFormat` or `PortableVaultWording`. The rules are centralized; the assembly order and the selection of which shared helper applies are maintained twice. That is a consistency risk (F11), not a rule duplication.

**Empty-state copy is duplicated and has already drifted.** `VaultStrings.emptyDescription` reads *"Add an account and it will appear in this tab."*; `PortableEmptyStateStrings.noEntriesMessage` reads *"Add an entry and it will appear in this tab."* The same situation is described with two different nouns on the two hosts. `PortableEmptyStateStrings` is explicitly designed to be assigned wholesale ("A host assigns [PortableVaultState.strings]"), but iOS assigns only `addEntry` (`strings: wording.surface.emptyState` is a `PortableEmptyStateStrings` copy whose title and message are still the English defaults).

### 3.2 Dialogs and surface families

The dialog layer has three families, and they do not map one-to-one onto hosts:

1. **`ComposeDialogViews` (Android host seam).** A 1,793-line `AbstractComposeView` hierarchy rooted at `ComposeDialogHost`, which owns `Activity` attachment, dismissal bookkeeping and `dismiss()`. Subclasses (`PinEntryComposeView`, `CounterEntryComposeView`, `ThumbnailPickerComposeView`, `EmailDetailsComposeView`, `DeleteConfirmationComposeView`, hardware and import views, …) pass strings and callbacks into shared surfaces. The length is a host-seam property, not a second Material dialog body: `SharedDialogFrame` remains the only `AlertDialog`.
2. **`EntryActionSurface` family (shared).** PIN entry, numeric/counter entry, artwork picker, details, QR. Android's `ComposeDialogViews` and iOS's portable renderer both use it; the JVM `VaultEntryDialog` adapter uses `SharedVaultEntryDialog` instead.
3. **`SharedPortableSurface` (portable page/dialog renderer).** `PortableSurfaceLayersContent` is wired **only** by `ui-foundation/src/iosMain/.../PortableVaultViewController.kt` (`PortablePageRequest` / `PortableDialogRequest`). Android and desktop do not render portable pages through this path; they render their own tools/settings pages through `SharedVaultToolsScreen` and host page components. The portable renderer is therefore exercised by one host, which explains why its module-private defaults went unnoticed (F3).

`SharedVaultEntryDialog` is used by the desktop adapter and by the portable surface's `delete` branch. Android's PIN/counter dialogs go through `EntryActionSurface` with labels passed from `EntryActionDialogs.kt` (`dialog_title_pin`, `dialog_title_counter`, `button_accept`, `button_save`) and `AndroidSharedProgressStrings` for busy verbs; its delete confirmation goes through `DeleteConfirmationComposeView` with `R.string.dialog_title_remove` / `R.string.dialog_msg_confirm_delete`. The *kinds* of dialog are shared; the *wording paths* are not (F5, F6).

### 3.3 Strings and translation

Three distinct string layers cover the vault, and they do not have the same coverage; the unlock screen adds a fourth path (below):

**(a) The JVM roster — `VaultStrings` (`:ui-model`, `jvmHostMain`).** 86 fields covering the vault screen chrome, tool labels, card actions, empty states, unlock copy and accessibility descriptions (the four unlock fields are resolved but consumed only by desktop; Android's unlock screen reads resources directly, see below). Every Compose host resolves it through the same resolver: Android via `AndroidVaultStrings.of(context)` → `SharedVaultStrings.of(AndroidLocale.of(context))`, desktop via `DesktopStrings.vault` → `SharedVaultStrings.of(locale)`. `SharedVaultStrings` reads `ComposeLocales`; the Android mapper is a locale adapter, not a second key source (its guard suite asserts it contains no `R.string.` references and delegates to the shared resolver, whose field-by-field mappings are checked against the resources). The roster is therefore *one* implementation with two locale inputs: the Activity configuration and the desktop's stored locale. iOS does not resolve it at all — the portable path uses `PortableVaultState` and `PortableVaultScreenStrings` instead — so "one implementation" here means one implementation shared by the two JVM hosts, not by all three.

**(b) The portable catalogue — `VaultSurfaceStrings` and its sub-catalogues (`:ui-contract`).** Nine sub-catalogues: `operations`, `preferences`, `sshBoss`, `hardware`, `exports`, `settings`, `automaticBackup`, `card`, `emptyState`. `VaultLocalizedWording.of(locale)` resolves a subset of them from `ComposeLocales` and leaves the rest at their English defaults.

**(c) The Compose locale face — `ComposeLocales` (`:ui-contract`).** Generated from the Android `compose_*` resources by `scripts/generate-shared-compose-locales.py`; 29 locale blocks, one per Android language directory (including `pt-BR` and `zh-CN`/`zh-TW`). All three hosts read this face: Android's mapper delegates to the same resolver, the desktop reads it directly, and iOS's `VaultLocalizedWording` reads it for the portable catalogues. The Android resource files remain the source of truth; the generated file is the shared copy.

**Coverage, measured at this commit:**

- `values/strings_compose.xml` holds 340 `compose_*` `<string>` names plus two `compose_*` plural arrays (`compose_auto_lock_minutes`, `compose_auto_lock_seconds`); `strings_main.xml` holds 9 and `strings_settings.xml` holds 31, for **382 `compose_*` names across the base catalogues**. The 382 figure in `docs/translation-coverage.md` is therefore correct under the roster's definition, which counts plurals as well as strings; a count of 380 would include `<string>` elements only. The two plural arrays are not mirrored into `ComposeLocales`; Android resolves them through `AndroidAutoLockStrings`, so the generated face carries the surrounding labels but not the pluralized duration itself. One separate artefact inflates the *base* total, not the roster: the header comment of `strings_compose.xml` contains a literal `<string name="...">` that the matcher counts as a name, so the reported 972 base names is really 971.
- **Seven** of those names are translated anywhere: `compose_counter_label`, `compose_email_password_field`, `compose_backup_mode_title`, `compose_backup_confirm_password_field`, `compose_sshboss_confirm_field`, `compose_cancel` and `compose_auto_lock_save`, in `values-de` and `values-ar` (and mirrored into `ComposeLocales` by the generator). The other **375** have no translation in any locale directory.
- `ComposeLocales` carries **34 keys in each of 29 locale blocks**, and the key set is **identical across all 29**. The 34 are the seven `compose_*` keys above plus 27 keys copied from other translated catalogues by the generator's `EXTRA_KEYS` list. The uniformity is structural, not a coincidence of translation: the generator copies a key only when that locale's own files define it, and the Android resource files omit untranslated keys.
- Of the 86 roster fields, **17 resolve to a translation in German** (`button_add`, `button_cancel`, `button_card_copy`, `button_save`, `backup_activity_title`, `compose_counter_label`, `label_issuer`, `label_label`, `menu_main_settings`, `menu_main_sort`, `menu_popup_edit`, `menu_popup_establish_pin`, `menu_sort_last_used`, `menu_sort_most_used`, `menu_sort_none`, `settings_title_card_layout`, `settings_title_hide_issuer`); the other **69 fall back to English**. The same 17 are translated in every one of the 29 locales; the per-locale count is 17 across the board. Because Android and desktop both resolve the same generated face, **the two JVM hosts have identical roster coverage**; the gap is catalogue-wide, not a desktop regression. iOS does not consume the roster at all — its empty-state and card wording come from `PortableEmptyStateStrings` and `PortableCardStrings` (§3.1) — so this is a JVM-side measurement, not a three-host one. Android's resource files are the source of the face, so a future translation added to `values-<lang>/strings_*.xml` reaches every host only after the generator is re-run — which `test_compose_locales_generation` enforces.
- `VaultLocalizedWording` maps **26 keys**; 17 of them resolve in German. Two — `compose_pin_required` and `compose_no_code` — exist in the base catalogue but in no locale, so they always fall back. The resolver touches five of the nine sub-catalogues (operations, preferences, settings, card, emptyState) and leaves the other four (`hardware`, `exports`, `sshBoss`, `automaticBackup`) at their English defaults; within `settings`, only three fields are mapped.

Unlock wording follows a separate path. The roster resolves the four unlock fields (`unlockTitle`, `passwordLabel`, `unlockAction`, `unlocking`) to `compose_unlock_title`, `compose_password_label`, `auth_button_unlock` and `compose_unlocking`, but Android's unlock screen does not consume them: `AuthenticateActivity` passes `auth_activity_title`, `auth_button_unlock`, `compose_unlocking` and `auth_hint_password` straight from the resources. Desktop derives `UnlockStrings` from the roster; iOS's `UnlockWordingResolver` resolves three of those four keys and leaves the title at the `UnlockStrings` default (`"OfflineOTP"`). The title is the sharpest divergence: German Android shows `Authentifizieren` from `auth_activity_title`, while `compose_unlock_title` exists only in the base catalogue, so the desktop lock screen keeps "Unlock OfflineOTP" in German.

This coverage is a deliberate policy, not an accident: `docs/translation-coverage.md` records that the untranslated names stay English, are not machine-translated and are not marked `translatable="false"`. The audit's finding is therefore not "desktop forgot to translate"; it is that the shared renderer and the generated face make the same deliberate fallback visible on all three hosts, and that the fallback is silent.

### 3.4 Artwork

Artwork is where the platform differences are most obviously capability-driven, and where a real (if minor) divergence exists.

- **One fallback chain.** `SharedIssuerArtwork` tries `artwork.load(name)`; if that returns null it tries `artwork.loadVector(name)`; if that returns null it draws `VaultLetterTile`. `SharedCatalogArtworkIcon` does the same for the thumbnail picker.
- **Android — bitmap-only adapter.** `AndroidIssuerArtwork` implements `load()` only, backed by `EntryThumbnail.loadBundledMark(context, 96, thumbnail)` and a bounded 64-entry `LinkedHashMap`. `loadBundledMark` rasterises `VectorDrawable`s through AppCompat (`AppCompatDelegate.setCompatVectorFromResourcesEnabled(true)` plus `Canvas`), and falls back to `BitmapFactory` for raster assets. Android therefore exercises the shared chain's *bitmap* stage and never the vector stage.
- **iOS — parsed-vector adapter.** `BundledVectorVaultArtwork` returns `null` from `load()` and parses documents in `loadVector()` via `PortableVectorDocument.parse`, caching up to 512 documents and clearing the cache wholesale at the cap. Parsing, bounds checking and Canvas rendering are shared.
- **Desktop — Java2D rasteriser.** `IssuerIcons` maps a thumbnail name to a classpath file via `PortableThumbnailAssets`, renders it with `VectorArtwork.render(..., SIZE = 96)` and caches `BufferedImage`s in a `HashMap<String, BufferedImage?>`. `VectorArtwork` explicitly does not parse XML; it consumes `PortableVectorDocument` and documents that the previous second parser was removed. `ComposeMain` wraps the result in `VaultArtwork { name -> … }`, which supplies only `load()`, so desktop also reaches the shared chain's bitmap stage rather than its vector stage.
- **The divergence:** the desktop cache is **unbounded** (`HashMap`, no eviction), while Android bounds at 64 and iOS at 512 (whole-map clear). The desktop comment justifies caching by repaint frequency but does not bound growth; a vault with many distinct issuers can retain every rasterised mark for the process lifetime. Android's eviction deliberately does not recycle bitmaps because composed rows may still reference them; the desktop cache has no equivalent statement. This is a small memory-lifecycle difference, not a correctness defect (F13).

### 3.5 Host integration and orchestration

**State machines.** Two presentation state machines remain, by design and they are *not* duplicates:

- `VaultPresenter` (`:ui-model`, `jvmHostMain`) owns the JVM filter (`VaultFilter`), the revealed-id set with tap-to-reveal expiry, frame assembly and `VaultActions` wiring. `VaultActions` has 53 parameters, 46 of them optional; each optional callback is wrapped by `guarded(isActive)`, and `VaultFrameHost.render` returns false once the session has ended.
- `PortableVaultController` (`:ui-contract`) owns the portable draft/surface/submit lifecycle: `begin*` guards for entry, email, artwork, backup, import, restore, rekey, PIN and counter operations, plus `navigation` and `surfaceStrings`.

They answer different questions (which rows and how they are revealed vs which surface may be opened and what it submits). The coherence question is real: both decide when a write is allowed, and a change to one guard does not automatically change the other. Desktop uses both simultaneously; Android and desktop reach `PortableVaultController` through the shared preference-flow helpers (`AutoLockFlow`, `CardDisplayFlow`, `SearchFieldsFlow`, `AppearanceFlow`, `PreferencesTransferSubmission`), each of which constructs its own controller; iOS constructs one and assigns `wording` to it. Android and desktop still render their vault frames from `VaultPresenter`/`VaultUiState`.

**Persistence and session.** `VaultSessionState` (`:ui-model`) and `VaultStore` (`ios/App/Sources`) are both host-owned: encryption-key lifetime, auto-lock timers, generation counters and file layout differ by platform. They share mutation *adapters* (`SharedEntryMutationAdapter`, `entryCommits`, `SharedEntryListAdapter`, `CounterAdvance`) but not session objects. This is correct ownership; the audit found no duplicated cryptographic or persistence logic beyond what the shared adapters already cover.

**Swift orchestration.** `ComposeVaultHost.swift` (2,839 lines) and `ComposeUnlockHost.swift` (347 lines) own orchestration, surface dispatch and lifecycle. They contain no SwiftUI screens and do not re-render card widgets; the rendering is Compose. Two genuine duplications remain inside this orchestration:

- **Surface-key grammar.** `ComposeVaultHost.surfaceState(_:)` parses `details:`, `copySelect:password:` and `copySelect:` prefixes and switches on `hardwareSeedCopy`; `SharedPortableSurface.kt` parses the same prefixes around lines 1148–1174. The *rendering* is shared; the *string contract* is maintained in two languages.
- **Two hardcoded hardware errors.** `ComposeUnlockHost.swift` writes `"No enrolled local record. Use the vault password."` and `"The local hardware record is unreadable. Use the vault password."` inline. The shared module already exposes `VaultHardwareStrings.unlockRecordInvalid` (`"The local hardware-unlock record is invalid. Use the vault password."`), and `HardwareFidoReader.swift` uses `VaultSentences.shared.hardwareStrings().unlockRecordInvalid` for the same condition. The inline copies differ in wording from the shared one.

A separate case, just outside this orchestration: the unlock screen's copy is not routed through a single resolver either. Android reads `auth_activity_title`, `auth_button_unlock`, `compose_unlocking` and `auth_hint_password` directly from resources; desktop projects four fields out of the `VaultStrings` roster; iOS resolves three keys in `UnlockWordingResolver` and leaves the title at the default. The title is where the split becomes visible (F21).

**Engine boundary.** `SharedTokenAdapter.swift` converts an `Entry` to a `SharedEntryDocument` and calls the `OfflineOTPKit` engine; the comment states plainly that Kotlin owns record interpretation and token generation and that the app never falls back to the legacy Swift calculator. This is a bridge, not a duplicate calculator. Card facts are likewise assembled from shared policy functions; the Swift code does not implement TOTP/HOTP arithmetic.

---

## 4. Findings register

Classification key: **L** legitimate platform adapter · **H** host-owned state or wiring · **D** duplicated behaviour or wording · **G** shared abstraction not wired / not localized · **R** consistency risk between two live paths.

| # | Finding | Class | Evidence |
| --- | --- | --- | --- |
| F1 | Two vault-screen state projections (`VaultUiState` for Android+desktop, `PortableVaultState` for iOS) with separate frame shapes and separate card/empty-state catalogues; only a generic renderer is shared. | H/R | `ui-model/.../VaultProjection.kt`; `ui-contract/.../PortablePresentation.kt`; `ComposeVaultHost.swift` `vaultState(at:)`; `SharedVaultScreenContent.kt` |
| F2 | Empty-state copy exists twice and has drifted: *"Add an account…"* (`VaultStrings.emptyDescription`) vs *"Add an entry…"* (`PortableEmptyStateStrings.noEntriesMessage`); iOS assigns only the add-button label. | D/G | `VaultStrings.kt:96–101`; `PortableEmptyStateStrings.kt`; `ComposeVaultHost.swift:355` |
| F3 | `SharedPortableSurface` uses four module-private English defaults that no host can replace: `SharedEmailDetailsStrings()`, `SharedManualEntryStrings()` (used only for the edit form's QR overlay title and close label), `AutoLockStrings()` and `StorageLocationStrings()`. iOS renders these surfaces in English while Android (`AndroidAutoLockStrings`, `AndroidStorageLocationStrings`, `AndroidEmailDetailsStrings`) and desktop (`AutoLockStrings`, `StorageLocationWording`, `SharedEmailDetailsWording`) localize the same types. | G | `SharedPortableSurface.kt:82–92`, `:367`, `:775`, `:1095–1098`, `:1160` |
| F4 | The portable renderer's email-details wording is hardcoded English (`private val emailDetailsStrings = SharedEmailDetailsStrings()`), while Android (`AndroidEmailDetailsStrings`) and desktop (`DesktopStrings.emailDetails` → `SharedEmailDetailsWording`) both supply localized values to the same `SharedEmailDetailsDialog`. | G | `SharedPortableSurface.kt:82,1160`; `SharedEmailDetailsDialog.kt`; `AndroidEmailDetailsStrings.kt`; `SharedEmailDetailsWording.kt` |
| F5 | PIN/counter/delete wording has three host-owned paths. Desktop constructs `VaultDialogStrings(...)` inline with English literals (`pinTitle`, `counterMessage`, delete message assembled from `deleteConfirmationMessage`); Android passes resource labels from `EntryActionDialogs.kt` (`dialog_title_pin`, `dialog_title_counter`, `button_accept`, `button_save`) and `AndroidSharedProgressStrings` for busy verbs, with `R.string` delete labels; iOS takes titles and labels from `PortableSurfaceState` rows (`VaultOperationStrings` defaults) and renders the delete branch through `SharedVaultEntryDialog`. Only the Android path is resource-localized; the desktop path is inline English and the iOS path inherits shared English defaults. | D/G | `ComposeMain.kt:1915–1921`; `VaultDialogs.kt`; `EntryActionDialogs.kt:49–110`; `AndroidSharedProgressStrings.kt`; `SharedPortableSurface.kt:419–427,447–470` |
| F6 | Delete prompts diverge in wording, not just in path. `EntryActionDialogs.kt` states the Android confirmation is "the same confirmation form the desktop host and the iOS Compose host use", but the strings differ: Android's `R.string.dialog_msg_confirm_delete` is `Are you sure you want to remove the account "%1$s"?` with no "cannot be undone" clause; the shared `VaultOperationStrings.deleteQuestion` adds `This cannot be undone.`; desktop appends a host-specific cost sentence; iOS uses the shared question with the entry name. | D | `EntryActionDialogs.kt:94–110`; `strings_main.xml:140`; `VaultDeletePrompt.kt`; `VaultOperationSurfaces.kt:159–172`; `ComposeMain.kt` `deleteConfirmationMessage` |
| F7 | Operation and controller strings fall back to English defaults on Android and desktop. `AndroidVaultController` binds `VaultSentences.controller`/`VaultSentences.operations`; desktop references `VaultSentences` in 30 places. Android's only resource mapping for the operation catalogue, `AndroidCredentialExportStrings`, covers 7 of 221 `VaultOperationStrings` fields. iOS uses a different source again — `VaultSentences.shared` from the `OfflineOTPPresentation` framework — for controller and hardware-reader messages. | D/G | `AndroidVaultController.kt:91–92`; `ComposeMain.kt` (30 refs); `AndroidCredentialExportStrings.kt`; `VaultSentences.kt`; `ios/App/Sources/VaultStore.swift`, `HardwareFidoReader.swift` |
| F8 | `VaultLocalizedWording` localizes operations, preferences, settings, card and empty-state copy; `hardware`, `exports`, `sshBoss` and `automaticBackup` are left at English defaults, so iOS's hardware and export surfaces are English even where Android has `AndroidHardwareCopyStrings`, `AndroidHardwareOathDialogStrings`, `AndroidBackupDialogStrings`. The same gap reaches the preference forms: `AutoLockFlow`, `CardDisplayFlow` and `AppearanceFlow` construct their controllers from `VaultHostWording` defaults, and Android's `AndroidSearchFields.flow` overrides only the `preferences` catalogue (search titles and labels) while leaving the rest of `VaultHostWording.surface` English; desktop passes no surface strings at all. | G | `VaultLocalizedWording.kt:24–60`; `VaultSurfaceStrings.kt`; `VaultHostWording.kt`; `AndroidSearchFields.kt`; `ComposeMain.kt` `SearchFieldsFlow`/`AppearanceFlow`; Android mappers |
| F9 | Two hardcoded labels in `AndroidVaultController.choosePasswordFieldToCopy`: `"Password"` and `"Username"`. The adjacent SSH and email choosers use `R.string` labels. | D | `AndroidVaultController.kt:1485–1497` |
| F10 | Two hardcoded hardware-error literals in `ComposeUnlockHost.swift`, differing from the shared `VaultHardwareStrings.unlockRecordInvalid`; the same condition is also reported through `VaultSentences.shared.hardwareStrings()`. | D | `ComposeUnlockHost.swift:102,116`; `VaultHardwareStrings.kt:142`; `HardwareFidoReader.swift:82` |
| F11 | The surface-key grammar (`details:`, `copySelect:`, `copySelect:password:`, `hardwareSeedCopy`) is parsed in both Swift and Kotlin; a change to one side is not caught by the other. | R | `ComposeVaultHost.swift` `surfaceState(_:)`; `SharedPortableSurface.kt:1148–1174` |
| F12 | `PortableVaultScreenStrings` resolves only `add`, `sort` and `settings`; `lock`, `clear`, `searchHint` and every accessibility description remain English defaults on the portable screen. | G | `PortableVaultScreenStrings.kt`; `PortableVaultScreenWording.of` |
| F13 | Desktop artwork caching is unbounded (`HashMap<String, BufferedImage?>`), unlike Android's 64-entry and iOS's 512-document caches; Android's eviction deliberately does not recycle bitmaps, desktop has no equivalent statement. | R | `IssuerIcons.kt:28–40`; `AndroidIssuerArtwork.kt:16–31`; `SharedVectorArtwork.kt:50–57` |
| F14 | Desktop constructs several dialogue wordings inline instead of in `DesktopStrings`: `UriImportStrings()` (two call sites in one composable), `VaultDialogStrings(...)` with literal pin/counter copy, five `VaultFailureStrings()` default constructions, and one `SharedProgressStrings()` default in the preferences-export dialog. | D | `ComposeMain.kt:1388–1389, 1585, 1611, 1721, 1731, 1848, 1915–1921` |
| F15 | `VaultStrings` documentation still states that "the desktop client is English-only"; `DesktopStrings` has resolved the roster from `ComposeLocales` since the shared-locale work. | G (documentation) | `VaultStrings.kt:1–12`; `DesktopStrings.kt` |
| F16 | The portable renderer is wired only on iOS; Android and desktop render equivalent pages through separate host paths, so portable-surface defects are exercised by one host. | H/R | `PortableVaultViewController.kt:140–162`; `SharedVaultToolsScreen.kt`; `ComposeMain.kt` tools pages |
| F17 | Card assembly is parallel in Swift and Kotlin even though every rule it calls is shared; the sequence and helper selection are maintained twice. | R | `ComposeVaultHost.swift` `vaultState(at:)`; `VaultCards.of` |
| F18 | `ComposeDialogViews.kt` is 1,793 lines; the length is host-seam (Activity attachment, dismissal, subclass wiring), not a second dialog body. | Not a finding (recorded to prevent misreading) | `ComposeDialogViews.kt`; `DialogComponents.kt` |
| F19 | `PortableSurfaceRendererStrings.Ios` hardcodes iOS sandbox wording ("Files live inside this app's private iOS sandbox container…"). | L | `PortableSurfaceRendererStrings.kt:16–19` |
| F20 | Android's `loadBundledMark` mutates a global AppCompat flag (`setCompatVectorFromResourcesEnabled(true)`) as a side effect of artwork lookup. | L (with a caveat) | `EntryThumbnail.kt:45` |
| F21 | Unlock-screen wording resolves through three different paths, and one field diverges visibly: Android uses `auth_activity_title` (translated as "Authentifizieren" in German); desktop uses the roster's `compose_unlock_title`, which exists only in the base catalogue; iOS's `UnlockWordingResolver` resolves three keys (`compose_password_label`, `auth_button_unlock`, `compose_unlocking`) and leaves the title at the `UnlockStrings` default (`"OfflineOTP"`). | D/G | `AuthenticateActivity.kt:109`; `SharedVaultStrings.kt:101–104`; `UnlockWordingResolver.kt`; `values-de/strings_auth.xml:3` |

---

## 5. What is not a finding (and should not be "consolidated")

The following were examined and deliberately excluded. Several are the first things a grep for "same name" returns.

- **`ComposeDialogViews.kt`'s size.** It is a host seam: `ComposeDialogHost` manages `Activity` attachment and dismissal; subclasses supply strings and callbacks. Removing it would not remove a dialog body, because `SharedDialogFrame` is the only `AlertDialog`.
- **`VaultCards` vs `VaultCardPolicy` and `TokenDisplay` vs `PortableCodeFormat`.** Delegation, not duplication; parity is pinned by tests.
- **`SharedTokenAdapter.swift` vs `OtpEngine`.** A value-conversion bridge to an engine this repository does not own; the Swift side performs no arithmetic.
- **`IssuerIcons` + `VectorArtwork` vs `BundledVectorVaultArtwork` + `SharedVectorBadge`.** Three renderers (Java2D, Compose Canvas, Android `VectorDrawable` rasteriser). The Java2D and Canvas paths share the portable document model and its parser; Android's rasteriser consumes the platform drawable instead. The rasteriser is the platform part; parsing and bounds are shared where both use the same model.
- **`AndroidIssuerArtwork` vs `BundledVectorVaultArtwork`.** Bitmap cache vs parsed-vector cache; different capabilities, same fallback contract.
- **`VaultPresenter` vs `PortableVaultController`.** Different responsibilities (frame/reveal vs draft/surface/submit); desktop legitimately uses both.
- **`VaultSessionState` vs `VaultStore`.** Persistence and session lifetime are platform concerns; the shared mutation adapters already centralize the writes.
- **`VaultSentences.shared` (OfflineOTPPresentation) vs `VaultSentences` (`:ui-contract`).** Two modules with different dependency directions; consolidating them is a module-boundary decision, not a UI-duplication fix. The audit flags the *lack of a locale path*, not the existence of two classes.
- **Native capability boundaries.** NFC/USB-C OATH and FIDO2 readers, camera capture, file pickers, KeyStore/Keychain, biometric prompts, schedulers, clipboard lease semantics, platform collation and OS locale selection. These differ because the OS APIs differ.
- **`PortableSurfaceRendererStrings.Ios`.** iOS sandbox wording is platform-specific by definition; the shared type exists so Android/desktop could supply their own, not so the strings should be identical.
- **A `SharedVaultTagBar`.** No such type exists at this commit; tag rendering lives in `SharedSurfaceRows.kt`. Any earlier note about a missing shared tag bar is stale.
- **Raw `Checkbox` inside `BiometricEnrollmentOption`.** It is a shared commonMain component, not a host leak; using Compose's `Checkbox` is the intended abstraction. The same applies to `SharedSurfaceRows.kt`'s checkbox rows.
- **`SharedNumericSettingsFlow` calling `EntryCounterDialog` directly.** Shared composition of a shared dialog; not a host-owned dialog path.

---

## 6. Recommendations

None of these are applied; they are ordered by the ratio of user-visible inconsistency to effort.

**R1 — Settle the screen-state boundary (F1, F2, F17).** Either document `VaultUiState` and `PortableVaultState` as two deliberate projections of one card policy (the current renderer already makes this survivable), or introduce a shared projection step that produces the portable frame from JVM data. Until one is chosen, the two empty-state sentences should be made identical at minimum; today a user moving between desktop and iOS sees different wording for the same empty vault.

**R2 — Make the portable renderer's defaults injectable (F3, F4).** `SharedPortableSurface` should not own private `SharedEmailDetailsStrings()`, `SharedManualEntryStrings()`, `AutoLockStrings()` or `StorageLocationStrings()` values. The dialog functions already accept `strings`; the renderer should take them from the caller (or from `VaultSurfaceStrings`) instead of constructing English defaults. This is the cheapest fix with the widest reach: it lets iOS use `AndroidAutoLockStrings`-equivalent resolution and removes a class of "shared but untranslated" defects.

**R3 — Extend `VaultLocalizedWording` to the remaining catalogues (F8).** Hardware, export, SSHBoss and automatic-backup copy are exposed as assignable `VaultSurfaceStrings` members but are not resolved from `ComposeLocales`. Either add keys and mappings or record explicitly that those surfaces are English-only on iOS; the current state is the worst of both (the type advertises assignability, the resolver does not).

**R4 — Give operation strings a resource path (F7).** `AndroidCredentialExportStrings` proves the pattern for seven fields; the controller's copy confirmations, field-chooser titles and failure sentences still read `VaultSentences.operations`. Extending that mapper (or assigning `VaultLocalizedWording.of(locale).surface.operations` at controller construction) would align Android with the export flows that already do it. Desktop's 30 `VaultSentences` references should be reviewed the same way; its `DesktopStrings.controller` currently overrides only `copiedToClipboard`.

**R5 — Route the two Swift hardware errors through the shared wording (F10).** `VaultHardwareStrings.unlockRecordInvalid` already exists and `HardwareFidoReader.swift` uses its sibling; the two literals in `ComposeUnlockHost.swift` should be replaced by that value (or by a shared message), which also removes the wording divergence.

**R6 — Single-source the surface-key grammar (F11).** At minimum, a shared fixture of keys parsed by both the Kotlin and Swift implementations would catch drift; better, the Kotlin side could emit a typed key or an enum the Swift host switches on, leaving only the prefix syntax in one language.

**R7 — Replace the two hardcoded field labels (F9).** `"Password"`/`"Username"` in `choosePasswordFieldToCopy` should use the existing `R.string` labels used by the SSH and email choosers.

**R8 — Move desktop's inline dialogue wording into `DesktopStrings` (F14).** `UriImportStrings()`, `VaultDialogStrings(...)`, the `VaultFailureStrings()` defaults and the `SharedProgressStrings()` default all have natural homes beside `emailDetails`, `hardwareCopy`, `storageLocation` and `autoLock`. This is not cosmetic: `SharedProgressStrings` is localized on Android (`AndroidSharedProgressStrings`) and default-constructed on desktop, so "Saving…" is translated on one host and not the other.

**R9 — Bound or document the desktop artwork cache (F13).** A small eviction policy (or an explicit statement that the working set is bounded by the shipped catalogue) would match Android's and iOS's behaviour. The 96 px raster size is already shared with Android's loader.

**R10 — Refresh stale documentation (F15, F21).** `VaultStrings`' "desktop client is English-only" sentence is contradicted by `DesktopStrings`; `docs/translation-coverage.md`'s catalogue count is dated 2026-12-14 and the tree has moved since. Neither is a behaviour defect, but both mislead the next reader. The same goes for the unlock title: `compose_unlock_title` is the only title in any of the three unlock paths that has no translation, and nothing in the docs records that the desktop lock screen therefore stays English in locales where Android's `auth_activity_title` is translated.

**R11 — Treat the translation coverage as a product decision, not a host defect.** The 375 untranslated `compose_*` names and the 69/86 roster fallback are recorded policy. The audit's concern is only that the same fallback is presented identically on Android, desktop and iOS, which makes the gap easy to attribute to whichever host a user happens to be on. A single line in the host-facing docs ("the shared catalogue is English for keys not listed in `translation-coverage.md`") would prevent that misattribution.

---

## 7. Open questions

1. **Is `VaultUiState` intended to remain a JVM-only projection?** If iOS is to stay on `PortableVaultState`, the empty-state and card wording should be reconciled now; if iOS is to migrate, the shared projection is the missing piece.
2. **Should the portable page/dialog renderer be used by Android and desktop?** It is currently iOS-only, which means its defaults and layout are exercised by one host. Either broaden its use or delete the host-specific page components it duplicates.
3. **Is `VaultSentences.shared` (OfflineOTPPresentation) a permanent second wording source?** If so, its English defaults need a documented relationship to `ComposeLocales`; if not, the controller strings should be resolved through the same resolver as the surfaces.
4. **Does the desktop need per-locale `AutoLockStrings`/`StorageLocationStrings` beyond `save`/`cancel`?** `DesktopStrings.autoLock` currently overrides only those two fields; the rest of the dialog remains English even where the Android mapper translates all seven.
5. **Which key should own the unlock title?** `auth_activity_title` is translated in German and `compose_unlock_title` is not, so the choice is between unifying on `compose_unlock_title` (and translating it everywhere) or unifying on `auth_activity_title` (and moving desktop and iOS onto it). Leaving the split means the three hosts show three different titles for the same screen.

---

## Appendix A — Measurements used in this report

All counts were recomputed from the working tree at `959b9c7` on 2026-12-15; commands are ordinary `grep`/Python over the checked-in sources.

- `compose_*` names in the base catalogues: 340 `<string>` entries in `values/strings_compose.xml` plus 2 plural arrays there, 9 in `values/strings_main.xml`, 31 in `values/strings_settings.xml` (382 total; 380 if plurals are excluded).
- Translated `compose_*` names: 7, in `values-de/strings_compose.xml` and `values-ar/strings_compose.xml`.
- `ComposeLocales` blocks: 29; keys per block: 34; key sets identical across blocks.
- `VaultStrings` fields: 86; translated in German: 17; not translated: 69.
- `VaultLocalizedWording` mapped keys: 26; present in German: 17; absent from every locale: 2 (`compose_pin_required`, `compose_no_code`).
- `VaultOperationStrings` fields: 221; mapped by `AndroidCredentialExportStrings`: 7.
- Unlock wording paths: Android resources (`auth_activity_title`, `auth_button_unlock`, `compose_unlocking`); desktop roster (4 fields); iOS `UnlockWordingResolver` (3 keys).
- `VaultSurfaceStrings` sub-catalogues: 9; resolved by `VaultLocalizedWording`: 5 (operations, preferences, settings, card, emptyState), with settings only partially mapped.
- Module-private string defaults in `SharedPortableSurface.kt`: 4 (`emailDetailsStrings`, `manualEntryStrings`, `autoLockStrings`, `storageLocationStrings`).
- Hardcoded literals: 2 in `AndroidVaultController.choosePasswordFieldToCopy`; 2 in `ComposeUnlockHost.swift`.
- Artwork cache bounds: Android 64 entries (`AndroidIssuerArtwork`), iOS 512 parsed documents (`BundledVectorVaultArtwork`), desktop unbounded (`IssuerIcons`).
- Guard suites run: 38 + 26 + 7 tests, all passing (see §1).

## Appendix B — Principal files

- Shared rendering: `ui-foundation/src/commonMain/.../vault/SharedVaultScreenContent.kt`, `SharedVaultComponents.kt`, `DialogComponents.kt`, `SharedPortableSurface.kt`, `SharedVaultEntryDialog.kt`, `EntryActionSurface.kt`, `VaultArtwork.kt`, `SharedVectorArtwork.kt`.
- Shared contracts: `ui-contract/src/commonMain/.../ui/portable/` (`PortableVaultState`, `PortableCardPresentation`, `PortableCardDetail`, `PortableCardStrings`, `PortableVaultController`, `VaultCardPolicy`, `VaultSurfaceKeys`, `VaultDeletePrompt`, `VaultLocalizedWording`, `VaultOperationStrings`, `VaultHardwareStrings`, `VaultSurfaceStrings`).
- JVM projection: `ui-model/src/jvmHostMain/.../vault/` (`VaultPresenter.kt`, `VaultProjection.kt`, `VaultCards.kt`, `VaultUiState.kt`, `VaultSessionState.kt`, `VaultDialogs.kt`, `VaultStrings.kt`).
- Hosts: `ui/src/jvmHostMain/.../vault/` (desktop adapters), `ui/src/androidMain/.../vault/VaultComposeView.kt`, `ui/src/androidMain/.../ui/host/ComposeDialogViews.kt`, `desktop-compose/src/main/.../compose/ComposeMain.kt`, `DesktopStrings.kt`, `ios/App/Sources/ComposeVaultHost.swift`, `ComposeUnlockHost.swift`, `VaultStore.swift`, `SharedTokenAdapter.swift`.
- Wording: `ui-contract/.../ComposeLocales.kt`, `app/src/main/res/values*/strings_compose.xml`, `app/src/main/kotlin/.../ui/Android*Strings.kt`, `ui-model/.../vault/SharedVaultStrings.kt`, `ui-foundation/.../vault/*Wording.kt`.
- Unlock wording: `ui-foundation/src/commonMain/.../unlock/UnlockStrings.kt`, `UnlockWordingResolver.kt`, `ui/src/jvmHostMain/.../unlock/UnlockScreen.kt`, `app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/AuthenticateActivity.kt`, `ui-foundation/src/iosMain/.../unlock/UnlockViewController.kt`.
