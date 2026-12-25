"""One settings-page snapshot derivation: a portable vault's facts are stated once, in the contract.

Both hosts draw the same page (`SettingsCapability.settingsPage()` plus
`SettingsOverviewProjection.groups`) and pass only the state they actually have; `PortableAppearance`
is the stored-value vocabulary, the same one `forestAppearanceFrom` reads.

These checks are the source-level half of `PortableAppearanceTest` and
`ForestAppearanceMappingTest`; the desktop host keeps no literal of its own, and a second
snapshot construction in a host fails here before it can drift.
"""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
VOCABULARY = CONTRACT / 'PortableAppearance.kt'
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
    def test_the_desktop_hosts_no_snapshot_of_its_own(self):
        source = read(DESKTOP_HOST)
        self.assertNotIn('themeMode = if', source,
                         'the desktop decided the page mode itself instead of reading the vocabulary')

    def test_the_desktop_passes_the_state_it_actually_has(self):
        source = read(DESKTOP_HOST)
        # C4: the facts ride the one settings snapshot the tools menu and the settings page
        # share, assembled just above the page that reads them.
        call = source[source.index('val settingsSnapshot = '):]
        call = call[:call.index('VaultSecondaryPage.BACKUPS ->')]
        for fact in ('controller.savedTheme()', 'controller.savedInactivityLockSeconds()', 'controller.savedTapToRevealTimeoutSeconds()',
                     'controller.savedCardLayout()', 'controller.savedSearchIncludes()'):
            self.assertIn(fact, call, f'the snapshot stopped carrying {fact}')

    def test_each_jvm_host_builds_its_settings_snapshot_once(self):
        # One fact assembly per host: the pages and the tools menu read the same facts.
        # The JVM tools bar additionally restates a supplied snapshot with its unavailable rows
        # (`withUnavailable`) and assembles an empty-facts fallback for previews and tests —
        # two constructions that read no host facts of their own.
        constructions = {}
        for path in ROOT.glob('*/src/**/*.kt'):
            if path.is_relative_to(CONTRACT) or 'commonTest' in path.parts or 'Test.kt' in path.name:
                continue
            count = read(path).count('VaultSettingsSnapshot(')
            if count:
                constructions[path.relative_to(ROOT).as_posix()] = count
        self.assertEqual({
            'app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidVaultSettingsSnapshot.kt': 1,
            DESKTOP_HOST.relative_to(ROOT).as_posix(): 1,
            'ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultToolsBar.kt': 2,
        }, constructions)

    def test_the_page_and_its_rows_are_still_the_shared_ones(self):
        projection = read(PROJECTION)
        self.assertIn('object SettingsOverviewProjection', projection)
        self.assertIn('fun groups(state: VaultSettingsSnapshot', projection)


class PortableAppearanceVocabularyTest(unittest.TestCase):
    def test_the_stored_value_is_read_in_one_place(self):
        source = read(VOCABULARY)
        self.assertIn('object PortableAppearance', source)
        for name in ('SYSTEM', 'LIGHT', 'DARK', 'BLACK'):
            self.assertIn(f'const val {name}', source)
        self.assertIn('fun value(stored: String?)', source)

    def test_the_renderer_reads_the_vocabulary_rather_than_its_own_list(self):
        theme = read(THEME)
        self.assertIn('PortableAppearance.value(mode)', theme)
        self.assertNotIn('"light" -> ForestAppearance.Light', theme,
                         'the theme mapping swallowed its own copy of the stored values again')

    def test_the_switch_accepts_only_the_stored_vocabulary(self):
        surfaces = read(CONTRACT / 'VaultPreferenceSurfaces.kt')
        # The one vocabulary statement; the shared switch's acceptance check reads it, never restates it.
        self.assertIn('if (theme !in PortableAppearance.values) return null', surfaces)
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
