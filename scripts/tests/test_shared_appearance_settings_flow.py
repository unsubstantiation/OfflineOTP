"""Appearance vocabulary is stated once (PortableAppearance / the shared switch); Android owns storage and recreation only."""
from pathlib import Path
import re
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
APP = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp'


def declared_values(text: str, name: str, constants: dict):
    """A Kotlin `val <name> ... = listOf(a, b, c)` as values: literals as written, constants by lookup."""
    match = re.search(r'\b' + name + r'[^=]*=\s*listOf\(([^)]*)\)', text, re.S)
    if match is None:
        return None
    body = match.group(1)
    literals = re.findall(r'"([^"]*)"', body)
    if literals:
        return literals
    return [constants.get(token, token) for token in re.findall(r'\b([A-Z][A-Z_]*)\b', body)]


class SharedAppearanceSettingsFlowTest(unittest.TestCase):
    def test_native_catalog_matches_the_common_semantic_vocabulary(self):
        source = (COMMON / 'ChoiceSettingsFlow.kt').read_text()
        vocabulary = (COMMON / 'PortableAppearance.kt').read_text()
        constants = dict(re.findall(r'const val ([A-Z_]+) = "([^"]*)"', vocabulary))
        resources = ET.parse(ROOT / 'app/src/main/res/values/settings.xml').getroot()
        for schema, catalog in (('LANGUAGE', 'lang'),):
            match = re.search(r'\b' + schema +
                              r'\((?:ChoiceSettingsDefaults\.\w+|"[^"]+"),\s*'
                              r'(listOf\([^)]*\)|PortableAppearance\.\w+)\)', source, re.S)
            self.assertIsNotNone(match, schema)
            rows = match.group(1)
            if rows.startswith('PortableAppearance.'):
                # The appearance vocabulary is the one statement of the stored values; a row list may
                # reuse it but never keep a second copy the phone's arrays could drift from.
                values = declared_values(vocabulary, rows.split('.', 1)[1], constants)
            else:
                values = re.findall(r'"([^"]+)"', rows)
            self.assertTrue(values, schema)
            array = resources.find(f"string-array[@name='settings_values_{catalog}']")
            self.assertIsNotNone(array, catalog)
            self.assertEqual([item.text for item in array], values)
        # The phone's own pair (pref_theme_mode/pref_theme/pref_theme_black_auto, still stored by the
        # legacy preferences screen) must speak the same words the shared vocabulary states once.
        for catalog, statement in (('theme_mode', 'modes'), ('theme', 'themes')):
            values = declared_values(vocabulary, statement, constants)
            array = resources.find(f"string-array[@name='settings_values_{catalog}']")
            self.assertIsNotNone(array, catalog)
            self.assertEqual([item.text for item in array], values)
        black_auto = resources.find("string-array[@name='settings_values_black_auto']")
        self.assertEqual([item.text for item in black_auto], ['false', 'true'])

    def test_route_dispatch_and_the_appearance_switch_use_the_portable_vocabulary(self):
        source = (APP / 'Activities/SettingsActivity.kt').read_text()
        dispatch = source.split('private fun dispatchSettingsOverviewAction', 1)[1].split('private fun showSharedCardDisplay', 1)[0]
        self.assertIn('ChoiceSettingsKind.fromRoute(key)', dispatch)
        self.assertNotIn('Build.VERSION.SDK_INT', dispatch)
        self.assertNotIn('private fun showSharedAppearance', source)
        adapter = (APP / 'ui/AndroidChoiceSettings.kt').read_text()
        self.assertIn('enabled(context, settings, kind)', adapter)
        self.assertIn('isAppearanceKey(context', adapter)
        # Appearance is not a choice kind any more: the shared switch owns the row, over the
        # portable pair this build writes like the desktop and the iPhone.
        flow = (COMMON / 'ChoiceSettingsFlow.kt').read_text()
        for kind in ('THEME_MODE', 'THEME', 'BLACK_AUTO'):
            self.assertNotIn(kind, flow)
        appearance = (APP / 'ui/AndroidAppearanceSettings.kt').read_text()
        self.assertIn('AppearanceFlow(', appearance)
        self.assertIn('applyPortableAppearance', appearance)
        overview = (COMMON / 'SettingsOverviewProjection.kt').read_text()
        self.assertIn('value = state.appearanceValue', overview)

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


if __name__ == '__main__':
    unittest.main()
