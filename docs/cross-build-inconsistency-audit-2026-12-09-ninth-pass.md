# Cross-build inconsistencies, ninth pass — 2026-12-09

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

Asked for: *"audit what inconsistencies exist in our codebase, ui, gui, and anything else that doesn't
need to be different per build."* Same question as the eighth pass. Started from `75fc45a` (PR #244,
the merged eighth pass). The eighth pass swept the typed Android catalogues and the iPhone call
graph; this pass swept what the eighth pass did not reach: the Android dependency set, the
manifest/themed-widget layer in `values/styles.xml`, the artwork pipeline's committed duplicates,
the About surface's per-flavor link trust, the stub trees, and the reproducibility provenance.

Method: reading the tree — no Gradle build, no Kotlin/Native link, no Xcode, no device. Swift and
Kotlin statements are scan-verified, not type-checked. Consumer counts are repo-wide
`git grep -Inw`/`-F` minus their own declaration files; guards, tests and docs count as usage unless
the finding says otherwise. Baseline guard suite at `75fc45a`: **1895 tests, 3 skipped — OK**
(run with `pyyaml` present; under the bare system interpreter, ten YAML-importing modules cannot
load and the suite reports 1782 tests with 10 environmental loader errors, all of which pass with
`pyyaml`). Nothing has been edited, compiled against Gradle, committed or pushed; every finding
below is a candidate for follow-up, and nothing in this document is a licence to delete anything
without the user's say-so.

## Applied 2026-12-09 — all eleven findings, one change set

Approved by the user ("fix all of these."). Applied in the working tree on the same branch; nothing
committed or pushed yet (see "What remains"). Guards moved in the same change as each removal.

* **1 — F-Droid extras gate.** `AboutPageHost.openLink` now admits the build's own declared extras
  alongside the catalog: `AboutLinkTrust.isKnownLink(url) || (AboutLinkTrust.isWebUrl(url) &&
  AboutFlavorLinks.extras().any { it.url == url })`. Donations stay F-Droid-only (play ships
  `emptyList()`), the catalog stays the trust root for the common links, and no second id list is
  typed anywhere. New guard `test_android_admits_the_flavor_its_own_extras_are_measured_against`
  pins the wiring and that the two donate URLs are not re-typed into the host.
* **2 — dead deps.** Removed `androidx.media:media`, `androidx.legacy:legacy-support-v4`,
  `androidx.constraintlayout:constraintlayout` (classpath), `androidTestImplementation
  androidx.recyclerview` (comment and all), `com.github.aakira:ExpandableLayout`,
  `me.zhanghai.android.materialprogressbar:library`, `com.leinardi.android:speed-dial` from
  `app/build.gradle`. `Checks.kt` lost the four unused imports and the single RecyclerView coupler
  (`DragViewHolder`); the `recyclerview`/`expandablelayout`/`materialprogressbar`/`speeddial` stub
  files were deleted; `run.sh` and `generate-r-stub.py` no longer name `LEGACY_FIXTURES` or those
  stub globs; `test_kotlin_sandbox_harness.py` and `test_compose_ui_module.py` moved with them
  (the "androidTestImplementation recyclerview present" pin is now "no recyclerview anywhere in
  `app/build.gradle`").
* **3 — stale aliases.** `sd_label_text_color`/`sd_label_background_color` (values + values-night)
  and the five `about_libraries_*` values were generated into `colors.xml` from `forest.json`
  `androidResources` and are now removed from both; `values-night/colors.xml` is gone;
  `forest.json` dropped from 31 to 24 `androidResources`; `forest_otp_amber` stays (styles.xml
  `colorOtp` consumes it). `test_build_unification.py` now pins only `forest_otp_amber`, with a
  comment saying why. The `values-night` branch of the night-contrast test in
  `test_android_dark_forest_theme.py` moved out with it.
* **4 — themed styles.** `AppTheme.AppBarOverlay`, `DialogTheme.Dark`, `CardViewStyle.Black`
  deleted (zero in-repo consumers beyond the guard pins; `DialogTheme` itself stays — it is the
  wired alert-dialog theme). `values-v27/styles.xml` deleted; at `minSdk = 28` its three
  `windowLightNavigationBar=false` items are folded into `AppTheme`, `AppTheme.Dark` and
  `AppTheme.Black` in the base catalogue. `test_documentation_accuracy.py` and
  `test_android_dark_forest_theme.py` moved; the `QUALIFIERS` list in `string-coverage-report.py`
  keeps only `values-night`/`values-land`/`values-sw600dp` semantics and the report now prints
  "qualifier directories …: none present" when the tree has none, so the locale-coverage guard
  keeps its literal expectation.
* **5 — one letter-tile palette.** The hand-written 8-colour `letter_tile_colors` array in
  `values/settings.xml` is deleted. `generate-theme.py` now emits
  `values/forest_letter_tile_colors.xml` (generated from `shared/theme/forest.json`
  `letterTileColors`, same set the shared Compose tiles hash from) in the checked-in generated
  artifact style, and `--check` enforces it. The legacy `LetterBitmap.kt` path is byte-compatible
  with before (same hash → index), just with forest colours. No hand-written copy of the palette
  remains anywhere.
* **6 — thumbnail fallback.** `dimens.xml card_thumbnail_size` moves 42dp → 46dp with a comment
  matching `settings_default_thumbnail_size` (46dp). `Settings.kt` still reads the dimen; the
  fallback now lies about size nowhere.
* **7 — artwork pair pinned.** `test_shared_app_icons.py` now pins
  `app/src/main/ic_launcher-web.png` byte-equal to `fastlane/metadata/android/en-US/images/icon.png`.
  The debug twin is gone (finding 8), so the unguarded triple is a guarded pair. SVG↔PNG linkage
  is still regeneration-owned, not guard-checked (unchanged).
* **8 — debug duplicates.** 15 byte-identical files (954,691 B) removed from `app/src/debug/`; the
  debug source set is now exactly `AndroidManifest.xml`, `kotlin/…/TestHostActivity.kt` and
  `res/values/strings_main.xml`. `generate_icons.py` writes launcher art to `main` only, so the
  duplication cannot grow back; its `fastlane` `icon.png` output is unchanged and now pinned
  (finding 7). Debug builds inherit every icon from `main`, as they already did semantically.
* **9 — iOS/inventory nits.** `ios/project.yml` pins now carry the resolved tags as comments
  (`# v1.5.0` for YubiKit `03fe66d…`, `# 1.17.2` for SwiftLog `c7413d9…` — resolved this run with
  `git ls-remote … refs/tags/…`, not guessed). `TARGETED_DEVICE_FAMILY` narrowed `"1,2"` → `"1"`
  on the user's explicit instruction, consistent with the iPhone-scoped `Info.base.plist`
  orientations and the absence of any iPad test/QA. `gradle/dependency-inventory.gradle` now
  records every resolvable `*CompileClasspath`/`*RuntimeClasspath` (excluding `kotlin*Tooling`,
  which has its own block) for the JVM-shaped modules `:core`, `:desktop`, `:ui-contract`,
  `:ui-foundation`, `:ui`, `:ui-model`, `:shared-domain`, `:desktop-compose` — a discovery rule,
  not a hand-kept name list, and it fails loudly if a module contributes no compile classpath.
  The `.java-version` 17.0.21.1 vs floating `17` nit, and `targetSdk 35` vs `compileSdk 37`, were
  recorded as non-defects and are unchanged.
* **10 — hygiene notes.** Stale `Widget.MaterialProgressBar…NoPadding` `LIBRARY_PROVIDED` allow-list
  entry and its now-inaccurate comment dropped from `test_resource_references.py`;
  `docs/README.md` "376" → "383 shared names"; the `values-v27` redundancy is gone with finding 4.
* **11 — security strings.** Recorded the decision in `translation-coverage.md`: the six
  `security_*` strings keep the same policy as the translated `compose_*` roster — reviewed
  translations only, no machine fill, `translatable` left default so the gap stays visible. Not
  machine-translated (import consent must not lie in any language), not marked false, no behaviour
  change.

Verification: guard suite **1898 tests, 3 skipped — OK** (three new tests: the link-trust extras
wiring, the byte-identical web/fastlane icon pin, the generated-tile-palette rail; two old pins
rewritten to the new reality). All
**711** resource XMLs parse; `generate-theme.py --check` and `generate-about.py --check` both pass.
**Not run:** any Gradle build, the Kotlin sandbox compile, Xcode — no JDK/kotlinc/Xcode exists in
this environment, so the removals in findings 2, 3, 4, 5 and 8 are scan-verified and guard-verified,
not compiler-verified. The inventory script's discovery rule is also untested against a real Gradle
run; it must be exercised by `./gradlew writeDependencyInventory` on an equipped host before the
provenance report is trusted.

## Findings, most valuable first

### 1. The F-Droid About page ships two donate links the link gate will never let open

`shared/about/content.json` is declared the whole truth about where an About link may lead:
`AboutLinkTrust.kt` (generated by `generate-about.py`) allows exactly the catalog's twelve
`https://github.com/…` URLs and `http://fairuniversal.com`, and every host gates its launcher on
`isKnownLink` — Android in `AboutPageHost.openLink` (`app/…/Activities/AboutPageHost.kt:126`,
before the `ACTION_VIEW` intent), the desktop in `ComposeMain.kt`, both iPhone paths. The F-Droid
flavor then renders the catalog **plus two extra links that are not in the catalog**:

* `app/src/fdroid/kotlin/com/fairuniversal/offlineotp/Utilities/AboutFlavorLinks.kt` returns
  `donateAuthor1` → `https://flocke.shadowice.org/donate.html` and `donateAuthor2` →
  `https://richyhbm.co.uk/donate`; the play flavor returns `emptyList()`. `AboutPageHost.open()`
  passes `AboutFlavorLinks.extras()` as the shared screen's `extraLinks`.
* `AboutContent` draws every link (catalog + extras) as the same `ForestTextAction`. Clicking it
  fires `onOpenLink(link.url)` → `AboutPageHost.openLink` → `AboutLinkTrust.isKnownLink(url)` →
  **false** for both donate URLs (neither is in `knownUrls`) → `openLink` returns false → the UI
  renders the "link failed" line instead of launching anything. The two buttons are permanently
  dead, deterministically, on the F-Droid build only.
* No guard catches this. `scripts/tests/test_about_section.py` (`test_flavor_metadata_preserves_donations_without_fragment_ui`) asserts
  the two URLs are present in the flavor file; `scripts/kotlin-sandbox/Checks.kt:4837` asserts
  `AboutFlavorLinks.extras().size == 2` ("F-Droid donations missing"). Both pin the static text
  and the presence of the links, never that the launcher would honour them.

So the per-build About surface is not one surface: Android-F-Droid shows two donate actions that
fail closed, Android-play does not, and the other two builds never see them. The shared comment in
`AboutLinkTrust.kt` — "The catalog is the whole truth about where an About link may lead" — is not
true of the shipping F-Droid build. Three coherent fixes, needs a product decision:

1. Add the two donate URLs to `shared/about/content.json` (trusted everywhere, not just F-Droid);
2. Drop `AboutFlavorLinks` and the `extraLinks` parameter (donate stays reachable only via the
   GitHub author pages that are already in the catalog);
3. Extend the trust mechanism to `extraLinks` (e.g. validate them in the host before gating),
   which keeps the F-Droid-only donation gesture and the single catalog.

### 2. Dead Android dependencies — scan-only evidence, nothing here is deletable without a build

No reference anywhere in the tree (other than the `app/build.gradle` declarations themselves and
the sandbox stubs/guards named below) exists for:

| Dependency | Declared | Evidence |
| --- | --- | --- |
| `androidx.media:media:1.8.0` | `app/build.gradle:116` | zero hits in any `.kt`/`.java`/`.xml`/`.gradle` outside the declaration |
| `androidx.legacy:legacy-support-v4:1.0.0` | `app/build.gradle:117` | zero hits |
| `androidx.constraintlayout:constraintlayout:2.2.2` | `app/build.gradle:121` | zero hits |
| `com.github.aakira:ExpandableLayout:v1.6.0` | `app/build.gradle:130` | only sandbox stub + `Checks.kt` import |
| `me.zhanghai.android.materialprogressbar:library:1.6.1` | `app/build.gradle:138` | only sandbox stub + `Checks.kt` import |
| `com.leinardi.android:speed-dial:3.3.0` | `app/build.gradle:139` | only sandbox stub (`run.sh:498`), no other reference |
| `androidx.recyclerview:recyclerview:1.4.0` (androidTest) | `app/build.gradle:120` | no androidTest source imports it; `LEGACY_FIXTURES` in `run.sh:477` is empty; the sole consumer is the guard `test_legacy_card_renderer_is_test_only`, which pins the *presence* of the dependency as a marker |

Also `androidx.lifecycle:lifecycle-common-java8` (`app/build.gradle:123`) has no direct reference;
its transitive effect (default `LifecycleObserver` on the default-dispatcher) should be confirmed by
a build before dropping, not assumed. The zxing dependencies are **live** (Android QR scan/import,
desktop zxing core) and are not part of this list.

The recyclerview line is the clearest dead weight: keeping an unused androidTest dependency solely
so a guard can assert a string proves nothing — flipping the guard to assert *absence* preserves its
intent (the legacy renderer stays out of production) with one less artefact in every CI job.

Every row above requires a full Gradle build (`:app:assembleFdroidRelease` + device smoke) plus the
guard updates in the same change; none may be removed on scan evidence alone.

### 3. The `androidResources` colour aliases outlived what they aliased — one removal set with finding 2

`shared/theme/forest.json` emits seven `androidResources` aliases that no live view reads, and two
guards hold them up:

* SpeedDial pair: `sd_label_text_color` → `@color/forest_text_primary`,
  `sd_label_background_color` → `@color/forest_surface_elevated` (generated into
  `res/values/colors.xml`), plus a hand-written duplicate pair in `res/values-night/colors.xml`
  whose comment still says *"SpeedDial supplies its own night-qualified defaults"* — SpeedDial is
  referenced nowhere (finding 2). The night override exists solely to win against the library's
  night defaults; there is no library.
* About-Libraries quintet: `about_libraries_card`, `about_libraries_title_openSource`,
  `about_libraries_text_openSource`, `about_libraries_dividerDark_openSource`,
  `about_libraries_dividerLight_openSource` — leftovers of the AboutLibraries plugin's screen,
  removed when About became the shared Compose page; zero `@color/` consumers in `app/src` or
  `core`. `scripts/tests/test_build_unification.py:18` pins three of them (`sd_label_text_color`,
  `about_libraries_card`, `forest_otp_amber`) as *"existing Android library integrations"* — the pin predates the
  fifth pass's About rework — the screen those aliases styled no longer exists, and
  `forest_otp_amber` is used live by `styles.xml` (`colorOtp`), so that one stays; what dies is the
  claim that it is an "Android library integration". Update the comment and the tuple in the same
  change.

`test_android_dark_forest_theme.py` (`sd_label_text_color`, `values-night` contrast at ~lines
254–256) and `test_build_unification.py:18` are the guards that move in the same change;
`forest.json` narrows and `generate-theme.py --check` re-verifies freshness. One set, one decision.

### 4. The themed-widget style family has no in-repo consumer — keep as framework insurance, or prune by build

`app/src/main/res/values/styles.xml` defines two parallel theme layers:

* Live, resource-reached: `Theme.OfflineOTP.DarkForest` (reached from `AppTheme` →
  `AppBaseTheme` by the manifest's `<application android:theme="@style/AppTheme">` and by
  `Settings.getTheme()` in themed activities), `Theme.Intro`/`Theme.Intro.Solid` (manifest, first-run wizard),
  `Theme.OfflineOTP.DarkForest.Dialog`/`AppBarOverlay`/`PopupOverlay`/`MaterialAlertDialog`
  (reached through `dialogTheme`/`alertDialogTheme`/`actionBarPopupTheme` items in those themes),
  `AppBaseTheme`, `AppTheme[.NoActionBar]`, `AppTheme.Dark[.NoActionBar]`,
  `AppTheme.Black[.NoActionBar]`, `AppBaseTheme.Dark`, `AppBaseTheme.Black`
  (`Settings.getTheme()` reaches `AppTheme_Dark_NoActionBar` / `AppTheme_Black_NoActionBar`; the
  manifest reaches `AppTheme[.NoActionBar]`).
* Referenced only from inside `styles.xml` (or nowhere): `CardViewStyle`/`.Black`,
  `Widget.OfflineOTP.DarkForest.CardView`/`MaterialCardView`/`TabLayout`/`Spinner`/`ListPopupWindow`/
  `PopupMenu`(.`Overflow`), `TextAppearance.OfflineOTP.DarkForest.*` (8),
  `ShapeAppearance.OfflineOTP.DarkForest.*` (3), `AppBarOverlay` hook
  `AppTheme.AppBarOverlay` (styles.xml:319, **zero references anywhere in the tree, guards
  included**), `DialogTheme.Dark` (zero references; only named by `test_android_dark_forest_theme.py`).
  The only real references to the widget layer are `cardStyle`/`cardViewStyle`/`materialCardViewStyle`/
  `tabStyle`/`spinnerStyle`/`popupMenuStyle`/`listPopupWindowStyle`/`textAppearance*`/`shapeAppearance*`
  items inside `styles.xml` itself; nothing in the tree inflates a `CardView`, `TabLayout`,
  `Spinner`, `MaterialCardView` or any of the styled widgets — the UI is Compose, and the
  framework-attr readers (if any) would be AppCompat/Material at popup-menu time, of which the
  source tree shows no literal construction. `Widget.OfflineOTP.DarkForest.CardView` also has
  `contentPadding=@dimen/forest_card_content_padding` (dimens.xml:13 → `@dimen/activity_margin`),
  which therefore has no consumer either (and neither does `card_thumbnail_size` outside the
  `catch` branch of `Settings.getThumbnailSize()` — see finding 6).

Two resolutions, both decision-shaped: (a) accept the framework-attr layer as insurance for the
framework/AppCompat resolution paths the app does not visibly use (costs nothing at runtime;
removing it risks a resource-resolution failure only a full build/aapt + device smoke can rule out),
or (b) delete the unreferenced hooks (`AppTheme.AppBarOverlay` at least) and keep the rest pending
a build. `res/values-v27/styles.xml` is fully redundant at `minSdk = 28` — its three styles only
restate `windowLightNavigationBar=false` and two of them restate parents — and could be folded into
`values/styles.xml`; two guards pin the v27 qualifier today
(`scripts/tests/test_android_dark_forest_theme.py` (`cls.api27`), `test_documentation_accuracy.py`
(`qualified = …values-v27/styles.xml`)), so folding them moves with guard updates.

### 5. The Android letter tiles are not the shared Compose letter tiles — one hash, two palettes, one of them unreachable in production

Both renderers hash the key the same way (UTF-16 `hash*31 + code`, `floorMod`), so the drift is the
palette:

* Live path (Android, desktop, iPhone): `shared/theme/forest.json` `letterTileColors`
  (muted set, `FF2E7D32 … FF01579B`) → `scripts/generate-theme.py` →
  `ui-foundation/…/theme/ForestPalette.kt` (`letterTileTint`) → `VaultLetterTile`
  (`ui-foundation/…/vault/SharedVaultComponents.kt:594`), glyph drawn with
  `ForestPalette.thumbnailBackground` — one source.
* Legacy Android path: `res/values/settings.xml:106-115` (`letter_tile_colors`, the bright
  Instagram-style set `#f16364 … #ad62a7`) → `LetterBitmap.kt` (`obtainTypedArray(R.array.…)`,
  `pickColor`) → reached only from `EntryThumbnail.getThumbnailGraphic()` for
  `EntryThumbnails.Default`. In production, `AndroidIssuerArtwork` short-circuits
  `EntryThumbnails.Default` → returns `null` (`AndroidIssuerArtwork.kt:20`) so the shared Compose UI
  draws the Compose tile; the one other caller is `ThumbnailSelectionAdapter`, which has **zero
  production constructors** (only `scripts/kotlin-sandbox/Checks.kt` constructs it; it renders
  nothing today). Reserved findings for the legacy path being kept: keep the legacy path as a
  test-only render check — it pins its own palette, helpfully diverged from the live one, or delete
  it with its callers.

Two palettes remain visible to humans either way (`forest.json` says one thing, `settings.xml` the
other); they must either be made one table or one of the two colour lists must be recorded as
legacy-only. Either fix keeps every host painting the same initials the same colours.

### 6. The settings surface carries stale numbers and a redundant fallback dimension

* `settings_default_thumbnail_size` is **46dp** (`res/values/settings.xml:92`, consumed by
  `preferences.xml` as the `ListPreference` default and by `Settings.getThumbnailSize()`); the
  exception-path fallback reads `card_thumbnail_size` = **42dp** (`res/values/dimens.xml:6`); and
  the shared preference layer's thumbnail clamp (a fourth-pass item) is a third number in a third
  place. The fallback only fires if `stringToDimensionPixelSize` throws — it should match the
  46dp default for coherence anyway. A tile drawn 42dp wide in a corrupt-preferences session is
  the smallest incoherence in this document; fix it with the rest.
* `settings.xml:106-115`'s `letter_tile_colors` (finding 5) and the deprecated keys
  (`settings_key_tap_to_reveal`, `settings_key_auth_password`, `settings_key_auth_password_hash`,
  `settings_key_backup_password`, `settings_key_label_scroll`, `settings_key_locale` — marked
  `Deprecated` in `settings.xml`) are still consumed as legacy keys by `Settings.kt` getters
  (by design: read old preferences, migrate on write). Recorded, not flagged.
* `settings_default_theme` is `"light"` while `settings_default_theme_mode` is `"auto"` — the
  stored `pref_theme` is ignored under the default mode; the string is dead under defaults but
  live for users who picked "manual". Recorded, not flagged.

### 7. Committed artwork duplicates — two pairs are guard-pinned, two are not

Byte-identical pairs in git today (sha256):

| Duplicate | Identity | Guard status |
| --- | --- | --- |
| `assets/feature_graphic.png` ≡ `fastlane/…/featureGraphic.png` | `d6e9485a…` | **pinned** — `test_documentation_accuracy.py:76-77` asserts byte equality |
| `assets/logo.png` ≡ `desktop/src/main/resources/offlineotp.png` | `f9fc422b…` | **pinned** — `test_desktop_packaging.py:54` asserts byte equality |
| `fastlane/metadata/android/en-US/images/icon.png` ≡ `app/src/main/ic_launcher-web.png` ≡ `app/src/debug/ic_launcher-web.png` | `ead22551…` | **unpinned** — no test names these files; nothing fails if one drifts |
| `assets/feature_graphic.svg` ↔ `feature_graphic.png` | — | **unchecked** — the SVG's embedded bitmap is re-embedded by `generate_icons.py`, never compared to the committed PNG |

`generate_icons.py` writes all of the above from `assets/logo_legacy.svg`; only the Kotlin/XML
artifacts get a freshness gate (`generate-theme.py --check`). The two module-root
`ic_launcher-web.png` files are additionally referenced by **nothing**: not a `res/` path, not
read by `generate_icons.py` again, not picked up by any build file — the legacy "web icon"
convention. Recommendation: (a) drop the `generate_icons.py --check` idea in favour of what the
tree already does — pin the three unpinned pairs in the two existing byte-equality tests
(featureGraphic, logo/desktop/icon/ic_launcher-web×2), and either delete the two unreferenced
`ic_launcher-web.png` files or record them as intentional outputs; (b) leave the SVG ↔ PNG pair to
whatever future icon work re-runs the script (it re-embeds on every run, so drift would be
self-correcting on next regeneration, never failing CI). No behaviour change either way; the
failure mode this closes is silent artwork skew between the store listing and the app icon.

### 8. The debug source set re-ships ~932 KB of release resources

`app/src/debug/` holds 18 files; 15 of them are byte-identical copies of files in `app/src/main/`:
`ic_launcher-web.png` (377,202 B), `res/drawable-nodpi/ic_launcher_foreground.png` (293,317 B),
`res/mipmap-anydpi-v26/ic_launcher{,_round}.xml`, the five mipmap densities × two variants, and
`res/values/ic_launcher_background.xml` (`#101A14`) — **954,691 bytes**. The remaining three are
the real debug-only overrides: `AndroidManifest.xml` (a `<queries>` entry for the independently
signed IPC test caller, never in release), `TestHostActivity.kt` (the window device tests
inflate), and `res/values/strings_main.xml` (`OfflineOTP (dev)`). The duplication is by
construction — `generate_icons.py` writes the same art into `main` and `debug` ("for variant in
('main', 'debug')") — and overrides nothing. Recommendation: shrink `app/src/debug/` to the three
overrides and delete the 15 duplicated resources (954,691 bytes); the debug APK keeps every icon
through `main`. No test references the debug mipmaps by path. Deletion needs your approval.

### 9. CI/tooling nits that the pass before this one recorded versus the ones still open — kept short

* `.java-version` pins `17.0.21.1`; every workflow's `setup-java` installs floating `17`; every
  module targets `jvmTarget 11`. Recorded as a nit in the eighth pass; still accurate, not repeated
  as new.
* Swift package pins in `ios/project.yml:17-23` (YubiKit `03fe66d1…`, SwiftLog `c7413d9…`) are raw
  SHAs with **no version comments**, unlike every workflow action pin, which carries a tag comment.
  A reviewer cannot tell which release a pin names without resolving it online. Add
  `# YubiKit x.y.z` / `# SwiftLog x.y.z` comments, or record the decision not to.
* `TARGETED_DEVICE_FAMILY: "1,2"` (`ios/project.yml:83`) ships iPhone *and* iPad, while the
  Info.plist orientation list is iPhone-scoped (no `~ipad` variant) and no iPad-specific test,
  screenshot or device check exists anywhere in the tree. Either keep `1,2` and add the iPad row to
  release QA, or narrow to `"1"`. Intent decision, not code defect.
* `app/build.gradle:12` `targetSdk = 35` vs `compileSdk = 37` (and the modules' `compileSdk 37`).
  Open question from the previous pass's list — still open; targetSdk 35 is Android 15; the compile API is newer only. Not a defect; recorded so it is not rediscovered as one.
* `gradle/dependency-inventory.gradle` covers `:app`, `:core` and `:desktop` (including their Kotlin
  compiler inputs) but not the six Kotlin Multiplatform modules (`:ui-contract`, `:ui-foundation`,
  `:ui`, `:ui-model`, `:shared-domain`, `:desktop-compose`). The Compose plugin versions ride the
  recorded `root-buildscript` classpath, so the two Gradle-side reproducibility harnesses still
  compare the dominant external inputs (Compose's own coordinates land transitively on `:app`'s
  classpaths). The iOS leg has no equivalent two-run comparison at all — it relies on `ios.yml` and
  `scripts/ios/report-ipa-contents.py` (IPA inventory; fails on missing icon/plist/entitlements),
  not on a byte comparison. Recorded asymmetry, not a new finding.

### 10. Two lint-grade hygiene notes

* `values-v27/styles.xml` is redundant at `minSdk = 28` (see finding 4) — three styles that restate
  bases and add `windowLightNavigationBar=false`; foldable into `values/` with two guard updates.
* `scripts/tests/test_resource_references.py:33` keeps `("style", "Widget.MaterialProgressBar.…NoPadding")`
  in `LIBRARY_PROVIDED`. After finding 2 removes materialprogressbar (or even if it does not), no
  file in the tree references the style — the entry is stale allow-list residue. No behaviour
  change when dropped; drop it in the same change as finding 2.
* Documentation drift: `docs/README.md:28` advertises "376 shared names" for the compose roster
  while `docs/translation-coverage.md:28` and the measured base catalogue say **383** (and
  `scripts/tests/test_locale_coverage.py:105` pins ≥ 383). One-word doc fix; listed, not applied,
  because this document is an audit.

### 11. Security-adjacent strings are English-only by accident, not by decision

`res/values/security.xml` holds the six strings for the import-confirmation and vault-unavailable
dialogs (`security_vault_error_title`, `security_vault_error`, `security_import_title`,
`security_import_details`, `security_import_motp_details`, `security_import_period`) — the exact
sentence class the Compose-roster decision whitelist calls out as "worse when wrong than English"
(`docs/translation-coverage.md`, "They are not machine-translated…" — a misplaced "Reveal" is worse
than an English one). These six are not in any `compose_*` roster, are not marked
`translatable="false"`, and exist in **no** locale: every non-English user's import confirmation
renders in English with no recorded decision saying so. Two legitimate resolutions: record them as
English-by-decision in `translation-coverage.md` (consistent with the roster decision), or translate
them under review, like the seven translated `compose_*` names. Needs a product decision either way.

## What this pass measured as consistent

* **KDF profile, both mirrors.** Main vault profile (`ARGON2_MEMORY_KIB = 65536`,
  `ARGON2_ITERATIONS = 3`, `ARGON2_PARALLELISM = 4`, `Constants.kt:141-145`) = RFC 9106 first
  recommended profile, mirrored by `VaultCrypto.swift:43` (`argon2Parallelism = 4`) and pinned by
  `test_ios_constant_mirrors.py`; `PortableArgon2id` defaults agree (4 lanes). The Android app and
  the iPhone therefore derive identical keys. The LinSCP **export** profile uses `lanes = 1`
  (`LinScpCredentials.kt:45`, memory/iterations match) with no comment stating why — most plausibly
  LinSCP interop, but nothing in the tree states it, and no guard pins either value against the
  other. Recorded for a one-line decision; not a defect.
* **Argon2id bounds single-sourced.** `KdfPolicy` in `shared-domain/…/VaultProtocol.kt`
  (262144 KiB memory ceiling, 64 passes, 16 lanes, `MAX_BLOCK_PASSES = 1_048_576`) is the one
  bound; `test_ios_constant_mirrors.py` maps the Swift mirrors; nothing restates a looser bound.
* **Toolchain uniformity.** Kotlin `2.4.21` everywhere (all modules, compose plugin, tooling);
  Compose `1.12.2` with `material3 1.12.0-alpha03` uniform across `:ui-foundation` and `:ui`;
  coroutines `1.11.0` uniform; `jvmTarget 11` uniform (each KMP module sets it twice — Android and
  `jvm('desktop')` — which is the per-target idiom, not drift); `withJava()` tails set
  `VERSION_11` twice each in all five KMP files; AGP 8.13.x supports Kotlin 2.4.21.
* **The font/icon artwork chain is one source.** Two committed duplicates are guard-pinned byte
  copies by design (featureGraphic pair, `assets/logo.png` ≡ desktop `offlineotp.png`); the
  unpinned third pair and the unreferenced `ic_launcher-web.png` files are finding 7.
  `assets/logo_legacy.svg` (1254px embedded PNG) feeds Android mipmaps (both flavors), the desktop
  icns (macos.yml builds it), the iOS `AppIcon.png` (generated in `ios.yml` +
  `generate-app-icon.py`, gitignored, `--check`-gated by `test_ios_bundle_report.py` and
  `test_shared_app_icons.py`), and the shared thumbnail vectors. The
  `AppIcon.appiconset/Contents.json` reference to a not-yet-generated `AppIcon.png` is the
  intended generated-not-committed state, and `ios.yml` runs the generator before Xcode.
* **The About link gate is honoured everywhere except the F-Droid extras (finding 1).**
  Desktop, iPhone (pre-unlock and in-vault) and Android all call `isKnownLink`;
  `content.json` is web-only; the `http` exception is a recorded decision;
  `test_about_link_trust.py` fails on drift in either generated predicate.
* **Stub geometry is intentional.** `stubs-compose/androidx/…/ImageBitmap.kt` (interface) +
  `stubs-compose/android/…/ImageBitmap.kt` (`Bitmap.asImageBitmap()`) +
  `stubs-compose/desktop/…/ImageBitmap.kt` (`BufferedImage.toComposeImageBitmap()`) are the three
  layers (common/android/desktop) of one sandbox stub, compiled together by `run.sh`; there is no
  `ios/` variant and there does not need to be (the interface is platform-agnostic). Everything
  else under `stubs-compose` is single-source between the android/desktop subtrees.
* **CI and signing are applied evenly now.** All seven workflows run `check_build_inputs.py`;
  actions are SHA-pinned with tag comments; `test_android_sdk_packages.py` pins the exact per-workflow
  setup-android package counts; `test_jvm_bytecode_targets.py` pins `JVM_11`/`VERSION_11`;
  `check_shared_boundaries.py` pins the per-module project edges and commonMain import allowlists.
* **Theme freshness is generator-owned.** `forest.json → generate-theme.py --check` covers the
  Compose palettes and the Android `colors.xml`/`forest_type.xml`/`forest_dimens.xml`/`ic_launcher_background`-adjacent
  artifacts; `test_build_unification.py` and `test_shared_theme_consistency.py` fail on skew.
  Findings 3 and 5 are residue around this mechanism, not a failure of it.
* **Baseline suite: 1895 tests, 3 skipped**, green on this pass with `pyyaml` available; the ten
  YAML-importing modules (workflow/parse guards) fail to load without it, which is the same
  environmental caveat the fifth pass recorded, unchanged.
* All **711** resource XMLs under `app/src/main/res` parse (`ElementTree` over every file, run
  this pass); `test_resource_references.py` remains the guard that references must resolve.

## What this pass does not claim

* No Gradle build, no Xcode, no Kotlin/Native link, no device. Everything flagged as "dead" is
  scan-verified only; deletions listed here need a build and your approval, one finding per PR at
  most, guards moving in the same change.
* Byte-identical artwork means same bytes, not same correctness; the existing byte-equality
  tests are the mechanism that keeps the two guarded pairs honest — this pass only found
  which pairs lack them.
* `styles.xml` theme-attr layer (finding 4) is not provably dead without `aapt`/runtime evidence;
  the conservative read is that it is framework insurance, and the finding's job is to force the
  keep-or-prune decision, not to declare a winner.
* The eighth pass's deletions are not re-verified here beyond the green guard suite; the
  fourth-pass findings (sentence queue, 8 MiB iPhone guard, preference-vocabulary catalogues,
  desktop thumbnail bound, `EntryListPolicy` bridge) remain open in their own order, as do the
  sixth-pass rows the user has not decided.
* This document was originally written as audit-only. The 2026-12-09 second pass applied every
  finding; the sections above the Applied section still describe the findings as found, which is
  intentional. No commit, no push, no PR yet.

## Status

| Finding | State |
| --- | --- |
| 1 (F-Droid donate links fail the link gate) | applied — flavor's own declared extras admitted in the host gate; guard added |
| 2 (dead deps incl. androidTest recyclerview) | applied — deps, stubs, `Checks.kt`/`run.sh`/guards moved together; not compiler-verified |
| 3 (stale `androidResources` aliases + night SpeedDial override) | applied — `values-night/` deleted, catalog 31→24 keys, generator + guards moved |
| 4 (theme-attr widget family; `AppTheme.AppBarOverlay` dead) | applied — three zero-consumer styles + `values-v27/` deleted, folds in base catalogue, guards moved |
| 5 (two letter-tile palettes; legacy path unreachable in prod) | applied — hand-written array deleted; `forest_letter_tile_colors.xml` generated; `--check` enforces |
| 6 (thumbnail-size 46dp default vs 42dp fallback; stale strings noted) | applied — fallback dimen now 46dp with matching comment |
| 7 (unpinned artwork pair `icon.png`/`ic_launcher-web.png` ×2; unreferenced) | applied — byte-identity pinned in `test_shared_app_icons.py`; debug twin deleted (finding 8) |
| 8 (954,691 B byte-duplicated debug resources) | applied — debug source set slimmed to 3 files; generator writes `main` only |
| 9 (Swift raw-SHA pins unlabeled; iPad/device-family intent; targetSdk/compileSdk) | applied — tag comments added (SHAs resolved with `git ls-remote`); `TARGETED_DEVICE_FAMILY` → `"1"` per user; inventory records the six KMP modules via discovery |
| 10 (stale allow-list entry; docs/README 376→383; v27 redundancy) | applied — all three |
| 11 (six security-adjacent English-only strings, by accident) | applied — translation-coverage.md records the decision; no string changes |

## What remains

1. On an equipped host: `./gradlew writeDependencyInventory` must exercise the new discovery rule
   (the six KMP modules resolve there, not here — no JDK in the audit sandbox), and the build
   (`:app` both flavors) must compile the removed-dependency tree. The audit sandbox had no JDK or
   kotlinc, so findings 2, 3, 4, 5 and 8 are applied-but-uncompiled.
2. The `ios.yml` dispatch covering the sixth-, seventh- and eighth-pass deletions (still the first
   stop on a red Swift build).
3. The fourth-pass queue, unchanged: near-miss sentences (3), iPhone 8 MiB guard (2), the
   preference-vocabulary catalogues (1), the desktop thumbnail bound (4), the `EntryListPolicy`
   bridge (5). The `theme` row decision, and the fifth pass's appearance-resolution row.
4. Whether the LinSCP lane-1 choice (`LinScpCredentials.kt:45`) deserves a one-line comment saying
   why — or whether 4 should be used there too (only if LinSCP does not care; this is a file format
   written for LinSCP interop, so changing it is not free).
5. Committing and pushing the branch with this document, and opening the PR — only on your say-so.
