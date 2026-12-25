"""Appearance vocabulary is stated once (PortableAppearance / the shared switch); Android owns storage and recreation only."""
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
        match = re.search(r'\bLANGUAGE\((?:ChoiceSettingsDefaults\.\w+|"[^"]+"),\s*listOf\(([^)]*)\)\)', source, re.S)
        self.assertIsNotNone(match)
        values = re.findall(r'"([^"]+)"', match.group(1))
        self.assertTrue(values)
        array = resources.find("string-array[@name='settings_values_lang']")
        self.assertEqual([item.text for item in array], values)
        # The theme needs no phone catalogue: its writer checks the shared vocabulary itself.
        adapter = (APP / 'Utilities/AndroidPreferencesPort.kt').read_text()
        self.assertIn('if (portable !in com.fairuniversal.offlineotp.ui.portable.PortableAppearance.values)', adapter)

    def test_route_dispatch_and_the_appearance_switch_use_the_portable_vocabulary(self):
        source = (APP / 'Activities/SettingsActivity.kt').read_text()
        dispatch = source.split('private fun dispatchSettingsOverviewAction', 1)[1].split('private fun showSharedCardDisplay', 1)[0]
        self.assertIn('if (showSettingsFlow(key)) return', dispatch)
        self.assertNotIn('Build.VERSION.SDK_INT', dispatch)
        self.assertNotIn('private fun showSharedAppearance', source)
        adapter = (APP / 'ui/AndroidSettingsFlows.kt').read_text()
        self.assertIn('fun recreatesWindow(context: Context, key: String): Boolean', adapter)
        self.assertIn('override fun authorized() = live()', adapter)
        # Appearance is not a choice kind any more: the shared switch owns the row, over the
        # portable pair this build writes like the desktop and the iPhone.
        flow = (COMMON / 'ChoiceSettingsFlow.kt').read_text()
        for kind in ('THEME_MODE', 'THEME', 'BLACK_AUTO'):
            self.assertNotIn(kind, flow)
        appearance = (APP / 'ui/AndroidAppearanceSettings.kt').read_text()
        self.assertIn('AppearanceFlow(', appearance)
        self.assertIn('applyPortableAppearance', appearance)
        overview = (COMMON / 'SettingsOverviewProjection.kt').read_text()
        self.assertIn('words.appearanceDetail(state.themeMode)', overview)

    def test_native_listener_cannot_recreate_during_common_completion(self):
        source = (APP / 'Activities/SettingsActivity.kt').read_text()
        form = source.split('private fun showSettingsFlow(', 1)[1].split('private fun showSharedSearchFields', 1)[0]
        self.assertIn('appearanceWriteInProgress = true', form)
        self.assertIn('try { write() } finally { appearanceWriteInProgress = false }', form)
        saved = form.split('onComplete =', 1)[1]
        self.assertLess(saved.index('closeHost()'), saved.index('recreate()'))
        self.assertIn('result.recreateWindow', saved)
        listener = source.split('override fun onSharedPreferenceChanged(', 1)[1].split('override fun requiresVaultSession', 1)[0]
        self.assertIn('if (appearanceWriteInProgress &&', listener)
        self.assertIn('AndroidSettingsFlows.recreatesWindow(this, key)) return', listener)
        # External native changes retain the existing listener behavior.
        self.assertIn('recreate()', listener)
        self.assertIn('publishSettingsOverview()', listener)


if __name__ == '__main__':
    unittest.main()
