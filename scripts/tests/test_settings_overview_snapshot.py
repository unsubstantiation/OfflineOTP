"""One settings-page snapshot derivation: a portable vault's facts are stated once, in the contract.

Both hosts draw the same page (`SettingsCapability.settingsPage()` plus
`SettingsOverviewProjection.groups`), but the snapshot behind it was assembled in each host. The
phone's is the reference — every fact comes from its own environment — and the desktop wrote its
own with four literal `true`s (authentication, encryption, password authentication, automatic
theme) and its own `if (savedTheme() == "system") "auto" else "manual"`. Those four are genuinely
fixed for a portable vault, and the mode is a property of the stored value rather than of the
desktop, so both now come from the contract: `PortableAppearance` is the stored-value vocabulary
(the same one `forestAppearanceFrom` reads) and `PortableVaultOverview.snapshot(...)` is the
portable vault's page snapshot. The desktop passes its real state — its theme, its special
features, its lock and reveal timeouts, its card layout, its search fields — and nothing else.

These checks are the source-level half of `PortableAppearanceTest` and
`ForestAppearanceMappingTest`; the desktop host keeps no literal of its own, and a second
snapshot construction in a host fails here before it can drift.
"""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
VOCABULARY = CONTRACT / 'PortableAppearance.kt'
PORTABLE_OVERVIEW = CONTRACT / 'PortableVaultOverview.kt'
CHOICE_FLOW = CONTRACT / 'ChoiceSettingsFlow.kt'
PROJECTION = CONTRACT / 'SettingsOverviewProjection.kt'
THEME = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/ForestTheme.kt'
DESKTOP_HOST = ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt'
DESKTOP_FLOWS = ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/DesktopSettingsFlows.kt'
ANDROID_SETTINGS = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt'
IOS_UNLOCK = ROOT / 'ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/UnlockViewController.kt'

HOST_SOURCES = (DESKTOP_HOST, DESKTOP_FLOWS, ANDROID_SETTINGS, IOS_UNLOCK)


def read(path: Path) -> str:
    return path.read_text(encoding='utf-8')


class PortableVaultOverviewTest(unittest.TestCase):
    def test_the_contract_states_the_portable_vaults_facts_once(self):
        source = read(PORTABLE_OVERVIEW)
        self.assertIn('object PortableVaultOverview', source)
        self.assertIn('appearanceValue = appearance', source)
        # The three facts a portable vault cannot vary are answered here, not by a host.
        for fact in ('authenticationRequired = true', 'passwordEncryption = true',
                     'passwordAuthentication = true'):
            self.assertIn(fact, source)

    def test_the_desktop_hosts_no_snapshot_of_its_own(self):
        source = read(DESKTOP_HOST)
        self.assertIn('PortableVaultOverview.snapshot(', source)
        self.assertNotIn('SettingsOverviewSnapshot(\n', source,
                         'the desktop assembled its own settings snapshot again')
        self.assertNotIn('themeMode = if', source,
                         'the desktop decided the page mode itself instead of reading the vocabulary')

    def test_the_desktop_passes_the_state_it_actually_has(self):
        source = read(DESKTOP_HOST)
        # C4: the facts ride the one settings snapshot the tools menu and the settings page
        # share, assembled just above the page that reads them.
        call = source[source.index('val settingsSnapshot = '):]
        call = call[:call.index('VaultSecondaryPage.BACKUPS ->')]
        for fact in ('controller.savedTheme()', 'controller.savedSpecialFeatures()',
                     'controller.savedInactivityLockSeconds()', 'controller.savedTapToRevealTimeoutSeconds()',
                     'controller.savedCardLayout()', 'controller.savedSearchIncludes()'):
            self.assertIn(fact, call, f'the snapshot stopped carrying {fact}')

    def test_no_host_writes_a_second_settings_snapshot(self):
        # The phone's projection answers facts a portable vault cannot have; every other host reads the
        # contract's. One more construction anywhere else is a divergence waiting to happen.
        constructions = []
        for path in ROOT.glob('*/src/**/*.kt'):
            if path.is_relative_to(CONTRACT) or 'commonTest' in path.parts or 'Test.kt' in path.name:
                continue
            source = read(path)
            if 'SettingsOverviewSnapshot(' in source and 'PortableVaultOverview' not in source:
                constructions.append(path.relative_to(ROOT).as_posix())
        self.assertEqual([ANDROID_SETTINGS.relative_to(ROOT).as_posix()], constructions,
                         'a host outside the phone built its own settings snapshot')

    def test_the_page_and_its_rows_are_still_the_shared_ones(self):
        projection = read(PROJECTION)
        self.assertIn('object SettingsOverviewProjection', projection)
        self.assertIn('fun groups(state: SettingsOverviewSnapshot', projection)


class PortableAppearanceVocabularyTest(unittest.TestCase):
    def test_the_stored_value_is_read_in_one_place(self):
        source = read(VOCABULARY)
        self.assertIn('object PortableAppearance', source)
        for name in ('SYSTEM', 'LIGHT', 'DARK', 'BLACK', 'AUTO', 'MANUAL'):
            self.assertIn(f'const val {name}', source)
        self.assertIn('fun value(stored: String?)', source)
        self.assertIn('fun mode(stored: String?)', source)
        self.assertIn('fun theme(stored: String?)', source)

    def test_the_renderer_reads_the_vocabulary_rather_than_its_own_list(self):
        theme = read(THEME)
        self.assertIn('PortableAppearance.value(mode)', theme)
        self.assertNotIn('"light" -> ForestAppearance.Light', theme,
                         'the theme mapping swallowed its own copy of the stored values again')

    def test_the_switch_accepts_only_the_stored_vocabulary(self):
        surfaces = read(CONTRACT / 'VaultPreferenceSurfaces.kt')
        # The one vocabulary statement; the shared switch's acceptance check reads it, never restates it.
        self.assertIn('PortableAppearance.SYSTEM, *PortableAppearance.themes.toTypedArray()', surfaces)
        self.assertNotIn('setOf("system", "light", "dark", "black")', surfaces)
        # Appearance is not a choice kind any more: the shared switch owns the row, and the
        # common enum must not grow a second appearance path back.
        flow = read(CHOICE_FLOW)
        for kind in ('THEME_MODE', 'THEME', 'BLACK_AUTO'):
            self.assertNotIn(kind, flow)

    def test_the_desktop_opens_the_same_shared_switch(self):
        host = read(DESKTOP_HOST)
        # The desktop hands the stored pair to the common appearance flow untouched; no comparison happens here.
        self.assertIn('AppearanceFlow(', host)
        self.assertIn('controller.savedTheme(), controller.savedThemeBlackAuto()', host)
        for literal in ('savedTheme() == "system"', 'savedTheme() == "auto"', '"system") "auto" else "manual"'):
            self.assertNotIn(literal, host, f'the desktop compared the stored value itself: {literal}')

    def test_no_host_compares_the_stored_appearance_itself(self):
        for path in HOST_SOURCES:
            source = read(path)
            for literal in ('savedTheme() == "system"', 'savedTheme() == "auto"'):
                self.assertNotIn(literal, source, f'{path.name} read the stored value by hand')


if __name__ == '__main__':
    unittest.main()
