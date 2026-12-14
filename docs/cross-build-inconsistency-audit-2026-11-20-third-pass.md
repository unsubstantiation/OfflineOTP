# Cross-build inconsistencies, third pass — 2026-11-20

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

Read at `5aff4ad` (merge of PR #237) on branch `arena/3e353c61-offlineotp`. The two earlier passes
closed the *rules* they found: the image bounds, the export names, the artwork parser, the LinSCP
session name, the Swift list projection, the transient-message lifetime, the HOTP validator, the
preference catalogs. This pass looks at what is left over after those moves: the places where the
same *source of truth* still exists two or three times, so the next edit has to be made twice.

It is an inventory plus a cost, not a status report. Findings are ordered by what they cost to keep
wrong, and each one states what would have to be true for the split to be legitimate — which, for all
five below, it is not.

Method: source inspection and text measurement only. No Gradle build, no Xcode build, no device run.
The Kotlin sandbox (`scripts/kotlin-sandbox/run.sh`) compiles `:core`, `:ui-foundation`'s
common and iOS source sets and the projection tests; nothing here was compiled beyond that, and the
Swift is read, never compiled. Counts are text measurements with the rule stated beside them.

## Findings

### 1. The list rule is two Kotlin implementations, and nothing compares them

`core/…/Database/EntryList.kt` (233) and `core/…/View/EntryListPresentation.kt` (186) are what
Android and the desktop filter and order the vault with. `shared-domain/…/domain/EntryListPolicy.kt`
(110) is what the iPhone does the same jobs with. Both state, independently:

| Rule | `core` (Android + desktop) | `shared-domain` (iPhone) |
| --- | --- | --- |
| Search replaces the tag filter | `EntryListPresentation.refreshTags`, `getFilteredEntries` | `EntryListPolicy.visibleIndices` (`when { text.isNotEmpty() -> … }`) |
| Kind → tab | `EntryListPresentation.categoryOf` | `EntryListPolicy.category` |
| Five orders, stable ties | `EntryList.sortEntries` + four comparators | `visibleIndices`'s `sortedWith`, falling back to the source index |
| When a row may be dragged | `canDrag`: unsorted, no search, `displayed == all` | `canReorder`: unsorted, no search, no tags, no untagged |
| Tag list and counts | `getAllTags`, `EntryTagFilter.sortedNames` | `allTags`, `tags`, `tagCounts`, `sortedTags` |

The second-pass audit removed the *Swift* copy of this rule (the iPhone's `EntryListProjection` became
a test oracle). What it left is the Kotlin copy: `core` and `shared-domain` are two answers to the same
question, and each has its own test set — `core/src/test/…/SharedEntryListTest.kt` (85, which tests the
*policy*), `shared-domain/src/commonTest/…/EntryListPolicyTest.kt` (72), plus `core`'s own list and
comparator tests. Nothing in the tree compares one implementation to the other, so the day one of them
learns a rule the other does not, no test fails; the vault simply lists differently on the phone.

Why it does not need to differ: filtering, grouping and ordering are pure data over metadata. The one
platform part — comparing two strings — is already a port (`EntryTextPolicy`), which is the shape that
lets one implementation serve all three builds.

The shared move is cheaper than it looks: `core/build.gradle:19` is already
`api project(':shared-domain')`, so `EntryList` can call `EntryListPolicy` instead of restating it.
`core`'s job would shrink to the parts that really are the phone's and the desktop's — the `Entry`
objects, the revision counter, the search worker — and `EntryListPolicy` would be the one rule, tested
once, on every target.

Guard: a test that fails when `EntryList`/`EntryListPresentation` grows a second `visibleIndices`-shaped
rule, plus the existing `EntryListPolicyTest` run on all three targets.

### 2. The same failure is still worded per host — and 36 sentences the shared layer already names are typed again anyway

Measured with one rule (a quoted literal of at least three words that starts with a capital, is not an
identifier and carries no format specifier), in host source only:

| Build | Distinct sentences in host code | The same audit's count a pass ago |
| --- | --- | --- |
| Android (`app/src/main/kotlin`) | 89 | 95 |
| Desktop (`desktop/src/main` + `desktop-compose/src/main`) | 210 | 217 |
| iPhone (`ios/App/Sources`) | 173 | 170 |

Of those, **36 sentences appear verbatim in a host file and in `ui-contract`/`ui-foundation`** — the
shared layer already names the sentence and the host spells it anyway:

```
app/…/View/AndroidVaultController.kt:557   "Could not save email entry. Original retained."
ui-contract/…/portable/VaultControllerStrings.kt:186   val emailEntrySaveFailed = "Could not save email entry. Original retained."
```

Another **66 differ from a shared sentence only in wording** (similarity ≥ 0.72, Android 9, desktop 38,
iPhone 19). The same event, three vocabularies, all on live paths:

| Event | One build | Another |
| --- | --- | --- |
| Thunderbird CSV cannot be written | `VaultControllerStrings.kt:141` "The Thunderbird CSV could not be written." | `ios/App/Sources/VaultStore.swift:1893` "The Thunderbird CSV export could not be written." |
| A vault already exists | `VaultControllerStrings.kt:106` "A vault already exists here." | `VaultStore.swift:422` "A vault already exists in this folder." |
| The export's selection went stale | `VaultControllerStrings.kt:130` "The selection changed. Close and reopen the export." | `app/…/Activities/MainActivity.kt:2210` "The session changed. Close and reopen export." |
| An email entry cannot be saved | `ui-foundation/…/EmailDialogStrings.kt:78` "Could not save email settings. Check server, port and storage; original retained." | `desktop-compose/…/ComposeMain.kt:1923` "Could not save email entry. Check the fields and storage; original retained." |

This is the first audit's finding 1, still open, and the shape of the fix has not changed: a message
catalogue in `ui-contract` with keys and argument *kinds*, hosts supplying the words. What this pass
adds is a measurement of how far apart the two halves are, and the cheap first step: the 36 verbatim
duplicates are a mechanical migration — the value already exists, the host just does not read it — and
they are the ones a guard can forbid today without any new catalogue. The 66 drifted ones need a
decision per sentence (which wording wins) before they move.

Why it does not need to differ: the *event* is the platform's; the *sentence* is the product's. The
recorded decision that the iPhone and the desktop stay English (`docs/translation-coverage.md`) is
about translating, not about which words.

Guard for the first step: no host file may contain a sentence literal that a shared `*Strings` value
already names. That is one Python check over the three trees, and it bites today on the 36.

### 3. The iPhone's vault page words three of its states in Swift, and one has already drifted

`SharedVaultScreenRoot` is the frame for all three builds now — `VaultScreen.kt:29` and
`PortableVaultScreen.kt:44` both call it — so the remaining differences are what each host puts in the
slots. Three of those are words the iPhone's host decides, and one of them disagrees with the other two
builds in a way a person can see:

| Slot | Android + desktop | iPhone |
| --- | --- | --- |
| The tag-rule action in the tag bar | `VaultScreen.kt:79` → `VaultStrings.tagRuleTitle` → "Rule: Any tag" (`VaultStrings.kt:62`, Android `strings_compose.xml:104`) | `ComposeVaultHost.swift:324-326` → `"Any tag"` |
| The title of an entry whose issuer is hidden | `VaultCards.kt:61` empties the issuer, `VaultCardState.kt:59` falls back to the label | `ComposeVaultHost.swift:293` → `"Concealed"`, also used as the tile's text |
| The title of an entry with no issuer and no label | `title = issuer.ifBlank { label }` → empty | `ComposeVaultHost.swift:252` → `"Untitled entry"` |
| The untagged pseudo chip | `compose_tag_chip_untagged` = "Untagged", translatable | `ComposeVaultHost.swift:321` → `"Untagged"` |
| A chip's count | `strings.tagCount(name, count)` (`VaultComponents.kt:88`) | `"\(label) (\(count))"` built in the page (`PortableVaultScreen.kt:103,112`) |

The cause is the state's shape, not carelessness: `PortableVaultState` takes display strings
(`tagRule: String`, `concealedTitle: String`) where `VaultUiState` takes state and lets the shared
string layer word it. A page that is handed a sentence cannot disagree with itself; a page that is
handed a rule can — and "Rule: Any tag" against "Any tag" is what that looks like after one edit to one
of them.

Why it does not need to differ: which word names a filter mode, and what an entry with no name shows,
are the same questions on every screen. Only `"Concealed"` vs blank is a genuine product decision, and
it should be made once, in the contract, for all three.

The shared move: `PortableVaultState` carries the *state* (tag functionality, whether the issuer is
hidden, whether the entry is named) and the page asks `PortableVaultScreenStrings` — which already
exists — for the words, exactly as the JVM side does. The iPhone then passes `store.tagFunctionality`
instead of a sentence.

Guard: a Swift literal scan for the four words today (they must not appear in `ios/App/Sources`), and a
test that `PortableVaultScreen` reads the words from a `*Strings` value rather than `state.tagRule`.

### 4. The two collation ports disagree about whether the device language is part of the order

Sorting by issuer or by account name is a port on both sides, which the second pass recorded as
legitimate. The two implementations do not implement the same intent:

* Android and the desktop: `core/…/Database/EntryList.kt:196,210` — `Collator.getInstance()`, the
  **device's default locale**, at PRIMARY strength.
* The iPhone: `ios/App/Sources/SharedEntryListAdapter.swift:11-15` — `folding(options: [.caseInsensitive,
  .diacriticInsensitive, .widthInsensitive])` then a plain comparison, `locale: nil` — **locale-blind**.

The same vault therefore lists in a different order depending on the phone's language: in Swedish,
`Åsa`/`Ärlig`/`Öberg` collate after `Z` under `sv_SE`'s collator and land near `A` under the iPhone's
fold-then-compare. Turkish (`i`/`İ`), Czech and Danish have the same property.

Nothing measures the shipping rule, because the JVM test double pins the other one:
`core/src/test/…/SharedEntryListTest.kt:19` builds its `Collator` from `Locale.ROOT`, so the suite
asserts the locale-blind order while the desktop and the phone run the locale-aware one. That is how a
port can look tested and still be two rules.

Why it does not need to differ: a port may own *how* to compare; the product has to own *what* the
order means. "Primary strength, device language" and "primary strength, fixed language" are two
different answers, and only one of them can be true.

The shared move is a decision, then one line: either both read `Collator.getInstance()`-equivalent
locale data (the iPhone passing its current locale), or both are locale-blind (the JVM passing
`Locale.ROOT`). `EntryTextPolicy`'s KDoc should state which, and the JVM test should use the same
locale the shipping code uses.

Guard: a test that fails when the shipping comparators and the test doubles disagree about the locale —
for example asserting `EntryList`'s collator is built from the same constant the test uses.

### 5. The countdown's two numbers are typed in four files

The vault's global progress ring is 30 s per rotation with the last 8 s drawn in the warning colour.
Five statements of those two numbers:

* `ui-model/…/VaultProjection.kt:135-136` — `30_000L` and `30_000f` (Android + desktop);
* `ios/App/Sources/ComposeVaultHost.swift:335-337` — `30_000` three times (iPhone);
* `ui-model/…/VaultUiState.kt:200` — `expiringSeconds: Int = 8`;
* `app/…/View/AndroidVaultController.kt:824` and `ui-model/…/VaultPresenter.kt:183` — `8`/`-1` chosen by
  the highlight preference;
* `ComposeVaultHost.swift:338` — `8_000`.

Thirty seconds also exists as `TokenCalculator.TOTP_DEFAULT_PERIOD = 30`
(`core/…/Utilities/TokenCalculator.kt:11`), which is what a TOTP entry defaults to, and that one
`ui-model` can already see.

Why it does not need to differ: the rotation and the warning window are one product rule each. A change
to either — 30 to 60, 8 to 5 — has to be made in four files today, and the iPhone's copy has no way to
notice that the preference-driven builds moved.

The shared move: `PortableCodeFormat` in `ui-contract` already holds the clipboard's `expirySeconds`;
the period and the warning window belong beside it as `periodSeconds` and `expiryWarningSeconds`, with
`TokenCalculator.TOTP_DEFAULT_PERIOD` delegating to the first the way `InputPolicy` delegates to
`ImageLimits`.

Guard: no host types `30_000`/`8_000`; the shared constant is the only place either number appears.

## Measured and found consistent — no finding, recorded so the next pass does not repeat the work

* **Colour, radius and type.** `shared/theme/forest.json` generates `ForestPalette`, `ForestShape`,
  `ForestTypeScale`, Android's `colors.xml` and the iPhone's `IosHostPalette`; every token matches on
  all three. `scripts/tests/test_shared_theme_consistency.py` and `test_android_dark_forest_theme.py`
  keep a component from choosing its own.
* **Tab titles and sort labels.** Android `tab_ssh_keys` = "Keys", `VaultStrings.categoryKeys` = "Keys",
  `EntryCategory.title(.sshKeys)` = "Keys"; "Unsorted"/"Issuer"/"Account"/"Last used"/"Most used" agree
  in `VaultStrings.kt:117-120` and `ios/Sources/OfflineOTPKit/EntryListVocabulary.swift:60-67`.
* **The count sentence.** `VaultCountLabel.of` in `ui-contract` is called by the JVM side
  (`VaultStrings.kt:188`) and by Swift (`ComposeVaultHost.swift:332`).
* **The empty-state words.** `PortableEmptyStateStrings` and `VaultStrings` carry the same six sentences
  ("No matches", "Nothing in this tab", "No entries yet" and their explanations).
* **The card's counter line.** `PortableCardText` words it for both (`VaultStrings.counterText` and the
  iPhone's card presentation).
* **Unlock.** One composable — `SharedUnlockScreen` — reached from `ComposeDialogViews.kt:1595`,
  `UnlockScreen.kt:12` and `UnlockViewController.kt:80`.
* **Clipboard lifetime.** `PortableClipboardPolicy.expirySeconds` is what `IosClipboard.expirySeconds`
  reads; the iPhone's sentence about it says the same 30 s the other builds enforce.
* **Letter tiles.** One `ForestPalette.letterTileTint`; the iPhone paints the shared Compose card, so it
  cannot pick a different colour for the same name.
* **Notice lifetime.** `SharedFeedback.DURATION_MS` is read by all three.

## What is *not* an inconsistency

The standing list holds and is not re-argued here: storage engines, preference stores, clipboard
mechanics, QR cameras, KeyStore/Keychain, SAF/UIDocumentPicker. This pass adds nothing to it.

Two things that look like candidates and are not:

* **`minimizeOnCopy` is Android-only.** `SharedCardLayoutDialog` takes it as `Boolean?` and draws the row
  only when a host supplies a value (`ui-foundation/…/SharedCardLayoutDialog.kt:58,340`). A phone has no
  window to minimize; the row's absence is the capability, and the parameter is how the shared dialog
  says so.
* **The iPhone and the desktop are English-only.** `docs/translation-coverage.md` records that decision.
  It explains why a word Android reads from `res/values` is a literal in Swift; it does not explain why
  the literal should say something different, which is finding 3.

## What this pass does not claim

* No build ran. Kotlin is compiled by the sandbox for `:core`, `:ui-foundation` and the projection
  tests; Android, Debian and Windows CI compile and package on master. The Swift in findings 2–5 is
  read, not compiled — the `iOS build` workflow is dispatch-only, so the iPhone halves of these
  findings are text.
* The sentence counts are text measurements under the rule stated in finding 2, not a linguistic
  judgement: a literal with a variable in the middle counts once, its interpolated form may count
  again as a different literal elsewhere, and a sentence that only differs in its full stop is counted
  as a near-miss, which is why "No compatible entries" appears in the drift list.
* Finding 1 measures *duplication*, not a present disagreement. The two list implementations agree on
  the rules in the table today — as far as reading them shows, and no differential test proves it, which
  is the finding.
* Finding 4's ordering example is reasoned from the two comparison strategies, not run against a
  Swedish or Turkish locale on all three builds.
* Finding 2's numbers move with any host edit; they are a snapshot at `5aff4ad`, and the first step
  (the 36 verbatim duplicates) is the part a guard can hold still.

## Status after the first fixes — 2026-11-20

Findings 3, 4 and 5 are implemented on the branch that follows this page, and finding 2's first step
is implemented with a shrinking list. Finding 1 is untouched.

| Finding | What changed | What holds it |
| --- | --- | --- |
| 5 | `OtpTiming` in `:shared-domain` states the 30 s step, the 10 s mOTP step and the 8 s warning window; the six Kotlin sites and the iPhone's four literals read it, `:ui-contract` gains a `:shared-domain` edge, and the contract's card stopped using its own 5 s window | `scripts/tests/test_otp_timing.py`, `OtpTimingTest` |
| 3 | `PortableVaultWording` states the tag rule, the untagged chip, the count format and the two card stand-ins; `PortableVaultState` carries `tagFunctionality` and `untaggedCount` instead of a sentence; the page words them | `scripts/tests/test_portable_vault_words.py`, `PortableVaultWordingTest` |
| 4 | The intent is `EntryTextPolicy`'s documentation (accents and case never reorder; the device's language decides where a letter sorts); `TextCollation.primary()` is the one JVM collator, the iPhone compares with `Locale.current`, and the suite asserts what ships instead of `Locale.ROOT` | `scripts/tests/test_entry_collation.py` |
| 2 | Every verbatim duplicate is gone, in two steps. First the Kotlin half: six sentences the catalogue already named are read from it on the phone (the four email messages, the two copy-picker titles), and the restore confirmation's title comes from `AndroidBackupDialogStrings`. Then the rest: `VaultSentences` in `:ui-contract` is the shipped English a host with no resource mapping reads, so `ComposeMain.kt` (nine sites), `DesktopEntryActions.kt`, `BiometricKeyStore.kt` and four Swift files (fifteen sites) stopped spelling their own copies. The count is now zero and the table that held the 26 may only stay empty | `scripts/tests/test_host_sentence_duplicates.py`, `scripts/tests/test_vault_sentences.py` |
| 1 | Not started | — |

Re-measured after the move, the same rule on the same trees gives **87** English literals in the
phone's host code, **208** in the desktop's and **150** on the iPhone — down from 95, 217 and 170.
The rest of what a host types is not a duplicate of anything shared: it is the near-misses below.

What finding 2 left undone is the other half of the same inventory: **66 near-misses** — 23 groups
of sentences that differ by a word. They are not duplicates by the rule the guard applies, so no
substitution settles them; each group needs one decision ("The Thunderbird CSV could not be written."
or "That file is not a valid Thunderbird CSV export.") and then one edit per host. That is a wording
pass, and it is what the message catalogue in the first audit exists to make possible.

The Swift half of the verbatim duplicates was moved without a compiler. What stands behind it is
that every reference names a real catalogue member (`test_vault_sentences.py` resolves the object,
the function and the member against the Kotlin source), that the sentences were byte-identical
before the change, and that the shape — a method on the shared instance, a property on the returned
class — is the one this codebase already uses in Swift (`OtpTiming.shared.periodSeconds()`,
`entry.issuer`). It is not a build.

## Suggested order

1. **Finding 2, first step** — forbid the 36 verbatim duplicates with one Python check and delete the
   host copies. No new catalogue, no wording decisions, and it stops the set growing.
2. **Finding 3** — move the three words into the contract so the iPhone passes state, not sentences; it
   fixes a visible divergence ("Rule: Any tag") at the same time as the duplication.
3. **Finding 5** — two constants in `ui-contract`, four call sites; small and mechanical.
4. **Finding 4** — one product decision, then one line on whichever side loses.
5. **Finding 1** — the largest: `EntryList` delegating to `EntryListPolicy`, then one test set. Worth
   doing once the smaller windows into the same data (findings 3 and 5) have stopped moving.
