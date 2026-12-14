# Incomplete features, second pass: what the app still cannot do

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

Audited at `c71a107` (the merge of PR #205). This page re-asks the question the first pass asked in
`incomplete-feature-chunks-2026-11-20.md` — not "what is left of the shared-UI migration" but "what does
the product not do, or do worse on one build than another" — because #205 changed the answer: the
secondary surfaces now share one inventory (`VaultSurfaceCatalogue`) and one page body, which makes the
remaining gaps easier to *name* and, in two cases, cheap to close.

Every number below was produced by a command at this commit. Where a gap can only be closed by a build,
a device or a translator, the chunk says so before it starts.

## What is incomplete

**The phone's tools bar hides three rows the phone can already perform.** `test_ui_feature_reachability`
pins the Android callbacks the shared bar cannot offer: `onEnrollHardwareUnlock`, `onRemoveHardwareUnlock`,
`onHardwareCopy` (and `onAutomaticBackup`, which is a settings row by design). But Android *does* enrol,
remove and copy: `HardwareKeyActivity` renders `HardwarePageAction.ENROLL` / `REMOVE` / `COPY` and calls
`HardwareFidoClient.enroll`. The bar cannot open them because `HardwareKeyActivity` has no way to start on a
page action — the row exists, the capability exists, and no path connects them. This is the cheapest real
feature gap in the tree.

**The iPhone renders English dialog text.** Eight contract catalogues (`VaultControllerStrings` 133,
`VaultOperationStrings` 121, `VaultSettingsStrings` 57, `VaultPreferenceStrings` 53,
`PortableAutomaticBackupStrings` 21, `VaultLinScpStrings` 14, `PortableCardStrings` 9,
`PortableEmptyStateStrings` 9) are assigned by nobody (`grep "strings =" ios/App/Sources` → 0 hits), so
`PortableVaultController` hands every surface it builds the English defaults. The first pass scoped this as a
Swift mapping problem; it is not. Kotlin/Native can build the eight values itself in `ui-foundation`'s
`iosMain` and export one factory, which turns a several-thousand-line Swift mapping the workspace cannot
compile into one Kotlin object it can read.

**The Compose half of Android's UI is translated in 0 of 32 locales.** `strings_compose.xml` holds 347
keys; `strings_settings` and `strings_backup` are translated in 30. That is the largest user-visible
incompleteness left, and the one chunk an agent must not fake: translations cannot be invented.

**The shared UI modules have no tests.** `ui-contract` (5,965 lines) and `ui-foundation` (10,198) have
`commonMain` and nothing else; the 47 test files live in `ui-model`. The catalogues, the inventory and the
page bodies are the most-shared code in the repo and the least tested.

**The contract names surfaces but not actions.** `VaultSurfaceKeys` names the 41 `openSurface` keys, so a
surface can no longer appear on one host and not another unnoticed. The strings a surface sends *back*
(`"copy"`, `"reveal"`, `"confirm"`, …) have no vocabulary at all, and three hosts spell them by hand.

**Android hosts each secondary page in its own activity.** Settings, Backups, About and the hardware key
screen are separate activities that each mount a shared Compose view, where desktop swaps the body into its
window (the one item #205 left open on purpose).

**The tools list is drawn twice on Android.** The shared bar (`VaultToolsBar`) and the settings page's own
grouping both come from `VaultTool`, and Android keeps a `ConfirmedSecretPreferenceDialog` the other builds
do not have.

**Twenty-nine translated names and seventeen untranslated ones are read by nothing** (`DORMANT` 29,
`DEAD` 17 in `test_unreferenced_strings`). Small, but it is the same drift the earlier slices deleted.

## The chunks, in priority order

Priority is: a capability the user can already reach on one build and not another, then text the user
reads, then the proof that keeps either from regressing.

| # | Chunk | Size | Exit gate here? |
| --- | --- | --- | --- |
| C1 | Wire Android's three hardware rows to the page that performs them | small | **landed** |
| C2 | Give the iPhone its eight catalogues from Kotlin, not Swift | medium | **landed** (no Xcode here) |
| C3 | Name the hosts' action vocabulary in the contract | medium | **landed** |
| C4 | Seed `commonTest` for `ui-contract` and `ui-foundation` | medium | **landed** (runs in CI) |
| C5 | Make the Compose catalogue's existing translations reach it | medium | **landed**, for the reuse; the rest needs a translator |
| C6 | Retire the Android-only tools duplication | small | **landed** (the duplicated prompt; the page/bar grouping is C7's) |
| C7 | Fold Android's secondary pages into one frame | large | **started**: the page model is shared; the Activity shell still needs a build |
| C8 | Clear the dormant and dead names | small | **landed** |

Each chunk is committed separately with its own evidence, and each guard is rewritten to the new surface
rather than dropped.

## What each chunk changed

### C1 — Android's hardware rows (landed)

`HardwareKeyActivity` now accepts `Constants.EXTRA_HARDWARE_PAGE_ACTION` and, on a first creation only,
dispatches that command through the same `dispatchHardwarePageAction` a tap uses — so confirmations, the
session guard, the PIN buffer and its wipe are unchanged. The vault frame supplies `onEnrollHardwareUnlock`,
`onRemoveHardwareUnlock` and `onHardwareCopy`, each opening the page on its own command.

Consequences: the bar shows the same rows on Android as on desktop; the three catalogue rows moved from
`DESKTOP`-only to `JVM`; the reachability guard's known-gap set fell from four callbacks to one
(`onAutomaticBackup`, which is a settings row by design); and `test_vault_surface_catalogue` now requires
*every* `VaultTool` to have an Android row. Evidence: Python 1578 (3 skipped, 358 subtests).

### C2 — the iPhone assigns its catalogues (landed)

The first pass called this a Swift mapping problem: 139 controller members, 121 operation members, and
Kotlin/Native exporting only prefix constructors, so a Swift file would have to spell out every member
before the one it wanted. The shorter path was to stop writing the mapping in Swift at all. `VaultHostWording`
in the contract holds the eight catalogues and one assignment per surface, and the phone now builds its
controller and its three hand-built surfaces through it:

```swift
private let controller = VaultHostWording.shared.assignController(to: PortableVaultController())
private let preferenceSurfaces = VaultHostWording.shared.assignPreferences(to: VaultPreferenceSurfaces())
```

The object is also where a translation starts: `surface` and `controller` are the values every assignment
reads, so replacing them there reaches every host that assigns through it, and a host with its own
translated catalogue passes it to `VaultSurfaceStrings.copy(...)`.

`test_ios_string_surface.py` gained the check that matters — each surface may be constructed **once**, as
the argument of that assignment — because a bare `VaultPreferenceSurfaces()` is exactly how the phone
rendered English without anything failing. `test_portable_surface_navigation.py` was retargeted to the new
construction. Evidence: Python 1579.

What this does **not** do: translate anything. The phone still has no `.lproj` and no `NSLocalizedString`;
what it no longer has is a surface that silently falls back to English because nobody assigned it.

### C3 — one vocabulary for card actions (landed)

A card sends its host a key: `"copy"`, `"reveal"`, `"step"`, `"confirm"`. The contract built them, three
hosts matched them in a `when`/`switch`, and both ends spelled them by hand — `command("copyPassword", …)`
here, `case "copyPassword"` there. A typo in either spelling failed silently in the worst way: the row still
rendered, and the tap did nothing. `PortableCardCommands` in `ui-contract` now names the seventeen keys once,
`ALL` holds the set, and every sender and every dispatch site refers to the constant:

```kotlin
if (card.detailsVisible && card.canCopyPassword) command(PortableCardCommands.COPY_PASSWORD, strings.copyPassword)
...
PortableCardCommands.COPY_PASSWORD -> actions.onCopyPassword?.invoke(card)
```

The set is a union rather than a rule that each host answers all of it: the phone answers the reorder pair
from a different surface, and a host with no password copy answers nothing for `COPY_PASSWORD` — but no host
may invent a key. `test_card_command_vocabulary.py` pins the seventeen names, checks `ALL` covers them,
forbids the literals in the three card senders (comments stripped first, because the false positives here are
real: `doubleTap` is also a settings preference, `delete` is also a surface key), requires the Swift card
cases to be a subset of the declared keys, and requires the JVM dispatch to answer every key its own frame
sends — the exact asymmetry that made a key editable in one place and dead in another.

Four pre-existing guards pinned the literal spelling (`command("moveUp", "Move up"`, `longPress = "counter"`,
`PortableTapMode.REVEAL -> "reveal"`). They were retargeted to the constant, which is the point: the guard now
fails when a key *changes*, not when its spelling is reformatted. Evidence: Python 1584 (3 skipped, 358
subtests).

What this does **not** do: give the Swift side constants. Kotlin/Native exports the object, but the phone's
switch on `case "a", "b":` is string syntax in Swift; the guard holds the two sides together instead.

### C4 — the shared modules get tests of their own (landed)

`ui-contract` holds the seventeen-key card vocabulary, the 43 surface keys, the settings/backups inventory
and the whole controller; `ui-foundation` holds every shared Compose body. Both had `commonMain` and nothing
else — 47 test files lived in `ui-model`, so a rule the contract *states* was only ever asserted through the
JVM adapter that consumes it, and the Apple path had no test at all. Both modules now declare a `commonTest`
with `kotlin-test`, and the first tests are written against rules, not widgets:

| File | What it asserts |
| --- | --- |
| `ui-contract/.../PortableCodeRulesTest.kt` | right-aligned grouping at the configured size, the "never chosen means 3" rule, mOTP's ten-second step against TOTP/STEAM's period, HOTP having no countdown, a clock sampled before the epoch, the ring fraction, and a clipboard expiry that refuses NaN or infinite timestamps |
| `ui-contract/.../PortableContractVocabularyTest.kt` | the 17 card keys and their exact spellings, 43 surface keys all `isKnown`, hardware/import sets inside the declared keys, every page row shown by at least one build, no page drawing a way into itself, every host filter keeping its page's rows, and `VaultHostWording` assigning `controller`, `surfaceStrings` and the module-scoped card labels |
| `ui-contract/.../PortableContractGeometryTest.kt` | the reorder step crossing the neighbour's midpoint and only then, the first/last entries moving inwards only, an id outside the order staying put, the ten input caps, and the brand index resolving to `thumb_*` stems |
| `ui-foundation/.../SharedFrameRulesTest.kt` | the viewport auto-scroll at both edges and with a host's own step, `IMAP`/`POP3` under their stored values, the third encryption choice staying the words the host supplied, and every About link being a whole address with a unique id |

The split is deliberate: **nothing that needs a composition is in these files.** A `ui-foundation` test may
not import `androidx.compose.`, and a `ui-contract` test may not import `androidx`, `android.content`,
`java.` or `platform.` — `test_shared_module_tests.py` fails on either, and on a `commonTest` that is empty
or thinner than five tests, because an empty source set satisfies Gradle and proves nothing.

The tests only mean something if CI runs them, so `:ui-contract:desktopTest` and `:ui-foundation:desktopTest`
joined the three gates that already run `:ui-model:desktopTest` — the desktop validation job, `ios.yml` and
`kotlin-native-ios-validation.yml` — and `test_compose_desktop_validation.py`'s pinned task list grew with
them. Evidence: Python 1590 (3 skipped, 358 subtests).

What this does **not** do: run them here. There is no JDK, no Gradle and no Android SDK in this workspace, so
the Kotlin is verified by source review and by the Python guards above; the first real execution is the CI
gate. `scripts/kotlin-sandbox/compile-ui.sh` still covers `ui-model` only — it has a JUnit shim, not
`kotlin-test`.

### C5 — eight words of the Compose catalogue reach their translations (landed, mostly not)

The first pass framed this as "347 keys, 0 of 32 locales" and left it to a translator. Both numbers were
slightly wrong and the framing hid the part that needed nobody's language skill: the tree already translates
a lot, and some of the Compose catalogue's words are the same English as a translated resource.

Matching the catalogue's English against every other `values/*.xml` string, exactly and after normalising
whitespace and escaped apostrophes, finds **seven** words that a translated resource already says:

| Compose name | English | Already translated as | Locales |
| --- | --- | --- | --- |
| `compose_cancel` | Cancel | `button_cancel` | 30 |
| `compose_counter_label` | Counter | `label_counter` | 30 |
| `compose_email_password_field` | Password | `auth_hint_password` | 30 |
| `compose_backup_mode_title` | Restore backup | `backup_button_restore` | 30 |
| `compose_backup_confirm_password_field` | Confirm password | `settings_hint_password_confirm` | 30 |
| `compose_linscp_confirm_field` | Confirm password | `settings_hint_password_confirm` | 30 |
| `compose_auto_lock_save` | Save | `button_save` | 30 |

Each got `values-<lang>/strings_compose.xml` — 30 new files, 210 entries — with every value copied verbatim
from the locale's own resource and a comment naming that resource. Nothing was translated here; `compose_cancel`
alone is read by ten dialog mappers, so "Cancel" is now in the user's language wherever the shared dialogs
are drawn.

`test_compose_translations.py` is what keeps this honest: a value must be byte-for-byte one this locale
already carries for a resource with the same English; a reusable pair that is missing fails (so a future
translation of a matching word cannot stop at the catalogue); a locale may define only words the catalogue
defines; and format handles must survive the copy.

What is left is the rest of the catalogue: **348 words have no translation anywhere in this tree**, and this
chunk cannot supply them without inventing text. That is a translator's task, and the guard above is the
contract they work to — add a value to `values-<lang>/strings_compose.xml` and it is accepted; reuse an
existing one and provenance is checked. Evidence: Python 1597.

### C6 — one confirmed-secret prompt instead of two (landed)

The layout audit's F9 asked why `ConfirmedSecretPreferenceDialog` is used by Android alone. The answer was
not that the desktop needs it: the desktop changes the vault password through `PasswordChangeDialog`, which is
already shared. The Android-only part was that **Android wrote the prompt out twice** — once for the vault
credentials and once for the separate backup password — with 60-odd identical lines in each: the
`component_password` inflation, `isSaveEnabled = false` on both fields, the password keyboard type, the
accessibility and autofill blocking when the settings ask for them,
`ConfirmedPasswordTransformationHelper.setup`, hiding the layout's own buttons, the host construction, the
watcher, the wipe on close and the wipe on dismiss. Every one of those had to be edited twice, and the two
copies had already drifted (one started invalid, the other valid, and they used different validity rules).

There is one `showConfirmedSecretPrompt(title, description, initiallyValid, canConfirm, onSave)` now. The two
preferences are three lines of delegation each, and the differences that are real stay visible at the call
site: the vault credentials start invalid and are judged by `CredentialPolicy.canSaveCredentials` with
`AUTH_MIN_PASSWORD_LENGTH`; the backup password starts *valid*, because blank-in-both-fields clears it, and is
judged by the input cap plus equality.

Four guards pinned the old duplicated bodies — `test_shared_ui_feedback`, `test_ui_surface_regressions`,
`test_bugfix_2026_10_26`, `test_kotlin_credential_gating`. They were retargeted to the one prompt rather than
weakened: the markers they require (protected field, no remembered state, accessibility and autofill blocking,
release on dismiss, the session check before the write) are all still asserted, and
`test_android_confirm_secret_prompt.py` adds the structural half — one inflation, one host construction, no
`TextWatcher` in either delegator — so a third copy cannot appear.

What this does **not** do: the other half of F9 — the tools list drawn as a bar *and* as a settings-page
grouping, with three group titles in one place and the inventory's sections in the other. Converging those two
presentations moves rows between groups on every host, which needs a device and a screenshot, so it stays in
C7 with the rest of the page shell. Evidence: Python 1606.

### C7 — the page model is shared, the Activity shell is not (started)

Android hosts Settings, Backups, About and the hardware key screen each in its own Activity, where the desktop
swaps a page body into its window. Folding those into one frame means moving four Activities' mount, back
handling and result plumbing at once — a change this workspace cannot compile, let alone screenshot. What
*could* be done here is the half that was missing and that the fold needs: the pages had no shared model at
all.

Which rows a page draws was decided in two places and stated nowhere. The desktop kept a list of section
constants in `ui`; Android kept another inline in `SettingsActivity`, plus a `section == BACKUP` filter in
`BackupActivity`. That is why the two builds group the same inventory differently:

| Build | Settings page rows | Backups page rows |
| --- | --- | --- |
| desktop (shared page) | `TOOLS` rows, five sections | `TOOLS` rows, three sections |
| Android | its own `SETTINGS` rows, four sections | its own `BACKUPS` rows, two sections |

`VaultPageBody` in `ui-contract` is that decision, once per build and page: host, page, the inventory page the
rows come from, and the sections drawn in order. `SettingsActivity` derives its groups from
`SETTINGS_ANDROID.sections` and `rows()` (the words stay the host's, in one `when`); `BackupActivity` reads
`BACKUPS_ANDROID.rows()`; `VaultSecondaryPage` lost its own list and delegates to `SETTINGS_DESKTOP` /
`BACKUPS_DESKTOP`. Adding a section to the inventory now means stating it in the model, and
`test_vault_page_bodies.py` refuses any host that builds a second list of sections while
`VaultPageBodyTest` (in the contract's new `commonTest`) checks that every section holds a row, that inside a
section the inventory's order is kept (which section comes first is the page's own decision — the shared
settings page opens with security where the inventory reaches hardware first), that no row is drawn twice, and
that a build offers no row its pages do not draw.

What this does **not** do: one Activity. That remains the fold, and its exit gate is an Android build plus a
device pass over Settings, Backups, About and the hardware key screen — none of which this workspace can run.
The model above is what makes that fold mechanical: every page a build shows is now a value, so the single
frame has a list to draw instead of four Activities to merge by hand. Evidence: Python 1613.

### C8 — the census learns to read `@string/` (landed)

`test_unreferenced_strings.py` pinned 29 dormant (translated, unread) and 17 dead (untranslated, unread) names.
The first thing that came out of looking at them is that the census was wrong about one: a name used only from
another resource is read by the platform and never by Kotlin, and the scan only looked at Kotlin, Java,
layouts, menus and Swift. `settings_entries_lang` opens with `@string/settings_lang_sys_default`, so the
language picker had been *showing* that string in thirty locales while the guard filed it as dormant.

The scan counts `@string/NAME` now, over every XML under `res/`, and reports names as tokens instead of
re-walking a multi-megabyte blob once per name — the whole suite went from 28 s to 7 s with that change.

The deletions are the six names the deleted native shell had left behind and which no locale ever translated:
`button_add_secure_note`, `button_add_ssh_key`, `menu_main_card_display`, `menu_main_hardware`,
`password_export_all`, `password_import`. They are gone from `values/strings_main.xml`, and `DEAD` now holds
only the eleven generated `about_*` names.

Those eleven stay, and so do the 27 remaining dormant names, for the reasons the guard's own docstring gives:
the `about_*` names are live *data* in `shared/about/content.json` that the shared About screen does not read,
so deleting them means editing the generator and ten locale families together; and a dormant name is finished
translation work for a concept a `compose_*` name now owns in English, so the honest fix is to point a screen
back at it — which is what C5 did for seven of them, and what three About link labels (`about_label_changelog`,
`about_label_source`, `about_label_contributors`) are next in line for, once `AboutStrings` grows the
`linkLabel(id)` hook they need. That is a shared-UI change with no build here, so it is written down rather
than attempted. Evidence: Python 1613.

## Where this pass leaves the tree

Eight chunks, each committed with its own evidence, and every guard that pinned the old shape rewritten to the
new one rather than dropped. What a user can do now that they could not before:

* reach the three hardware rows on Android (C1) — enrol, remove, and copy an OTP to the key;
* have the iPhone assign every catalogue from Kotlin instead of rendering English because nobody assigned it
  (C2);
* see "Cancel", "Save", "Counter", "Password", "Restore backup" and the two "Confirm password" prompts in
  their own language wherever the shared Compose dialogs are drawn (C5);
* nothing else visibly — and that is the honest result, not a shortfall of effort. C3, C4, C6, C7 and C8 are
  structural: one vocabulary for card actions, tests where there were none, one prompt instead of two, one page
  model instead of two, and a census that no longer miscounts.

What is still incomplete, in the order the next pass should take it:

1. **Android's one-frame fold (C7's remainder).** The page model is shared; the four Activities are not. Exit
   gate: an Android build and a device pass over Settings, Backups, About and the hardware key screen.
2. **348 untranslated Compose words.** Needs a translator. The reuse rule is exhausted at seven; the About link
   labels (`about_label_changelog`, `about_label_source`, `about_label_contributors`) are three more once
   `AboutStrings` grows a `linkLabel(id)` hook.
3. **Eleven generated `about_*` names and 27 dormant translations.** Needs the generator and ten locale families
   edited together, or a screen pointed back at each name.
4. **The Swift card switch still spells its keys as strings.** Kotlin/Native exports `PortableCardCommands`, but
   `case "a", "b":` is Swift syntax; the guard holds the two sides together until someone writes the mapping.
5. **The tools list has two presentations** (bar and page, three group titles against the inventory's sections).
   Converging them moves rows between groups on every build, so it needs a screenshot, not a source review.
6. **The new tests are compiled and run, but no host was built.** There is no Gradle, Android SDK or Xcode in
   this workspace, so the work was first verified by source review and 1,613 Python assertions. The contract's
   `commonTest` was then compiled and executed with the plain compiler the sandbox can bootstrap
   (`scripts/kotlin-sandbox/bootstrap-toolchain.sh`, kotlinc 2.4.21 on a JRE 25): **31 tests pass, 0 fail**, and
   `ui-foundation`'s Compose-free rules were compiled and run the same way against the declarations they name
   (**6 tests pass**), the Compose files themselves staying uncompiled for want of the Compose artifacts. That
   exercise earned its keep: it caught a `Double?`/`Double` type mismatch and two wrong expectations in the new
   tests before CI did. What remains unbuilt is the Android/desktop/iOS application itself.
