"""Appearance routes share choice schemas/eligibility; Android owns recreation capability only."""
from pathlib import Path
import re
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
APP = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp'


class SharedAppearanceSettingsFlowTest(unittest.TestCase):
    def test_native_catalog_matches_the_common_semantic_vocabulary(self):
        source = (COMMON / 'ChoiceSettingsFlow.kt').read_text()
        resources = ET.parse(ROOT / 'app/src/main/res/values/settings.xml').getroot()
        for schema, catalog in (('LANGUAGE', 'lang'), ('THEME_MODE', 'theme_mode'), ('THEME', 'theme'), ('BLACK_AUTO', 'black_auto')):
            match = re.search(r'\b' + schema + r'\((?:ChoiceSettingsDefaults\.\w+|"[^"]+"), listOf\((.*?)\)\)', source, re.S)
            self.assertIsNotNone(match, schema)
            values = re.findall(r'"([^"]+)"', match.group(1))
            array = resources.find(f"string-array[@name='settings_values_{catalog}']")
            self.assertIsNotNone(array, catalog)
            self.assertEqual([item.text for item in array], values)

    def test_route_dispatch_and_overview_use_the_same_common_eligibility(self):
        source = (APP / 'Activities/SettingsActivity.kt').read_text()
        dispatch = source.split('private fun dispatchSettingsOverviewAction', 1)[1].split('private fun showSharedCardDisplay', 1)[0]
        self.assertIn('ChoiceSettingsKind.fromRoute(key)', dispatch)
        self.assertNotIn('Build.VERSION.SDK_INT', dispatch)
        self.assertNotIn('private fun showSharedAppearance', source)
        adapter = (APP / 'ui/AndroidChoiceSettings.kt').read_text()
        self.assertIn('kind.enabled(android.os.Build.VERSION.SDK_INT', adapter)
        self.assertIn('enabled(context, settings, kind)', adapter)
        overview = (COMMON / 'SettingsOverviewProjection.kt').read_text()
        for kind in ('THEME_MODE', 'THEME', 'BLACK_AUTO'):
            self.assertIn('ChoiceSettingsKind.' + kind + '.enabled(state.automaticThemeSupported, state.themeMode)', overview)

    def test_native_listener_cannot_recreate_during_common_completion(self):
        source = (APP / 'Activities/SettingsActivity.kt').read_text()
        form = source.split('private fun showSharedChoiceSettings(', 1)[1].split('private fun showSharedBooleanSettings(', 1)[0]
        self.assertIn('appearanceWriteInProgress = true', form)
        self.assertIn('try { write() } finally { appearanceWriteInProgress = false }', form)
        saved = form.split('onSaved =', 1)[1]
        self.assertLess(saved.index('closeHost()'), saved.index('recreate()'))
        self.assertIn('if (recreateWindow)', saved)
        listener = source.split('override fun onSharedPreferenceChanged(', 1)[1].split('override fun requiresVaultSession', 1)[0]
        self.assertIn('if (appearanceWriteInProgress &&', listener)
        self.assertIn('AndroidChoiceSettings.isAppearanceKey(this, key)) return', listener)
        # External native changes retain the existing listener behavior.
        self.assertIn('recreate()', listener)
        self.assertIn('publishSettingsOverview()', listener)
