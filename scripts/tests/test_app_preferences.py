"""Ensure the view-free defaults retain the legacy schema and store identity."""
from pathlib import Path
import re
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp'
ANDROID = '{http://schemas.android.com/apk/res/android}'


class AppPreferencesTest(unittest.TestCase):
    def test_typed_defaults_match_the_complete_xml_schema(self):
        expected = []
        for node in ET.parse(ROOT / 'app/src/main/res/xml/preferences.xml').iter():
            value = node.get(ANDROID + 'defaultValue')
            if value is None:
                continue
            key = 'R.string.' + node.get(ANDROID + 'key').split('/')[1]
            if value.startswith('@integer/'):
                kind, expression = 'Int', 'context.resources.getInteger(R.integer.' + value.split('/')[1] + ')'
            elif value.startswith('@array/'):
                kind, expression = 'StringSet', 'context.resources.getStringArray(R.array.' + value.split('/')[1] + ').toSet()'
            elif value.startswith('@string/'):
                kind, expression = 'String', 'context.getString(R.string.' + value.split('/')[1] + ')'
            elif value in ('true', 'false'):
                kind, expression = 'Boolean', value
            else:
                kind, expression = 'String', '"' + value + '"'
            expected.append(f'put{kind}({key}, {expression})')
        text = (APP / 'Utilities/AppPreferences.kt').read_text()
        actual = [line.strip() for line in text.splitlines() if re.match(r'\s+put\w+\(R.string\.', line)]
        self.assertGreater(len(expected), 30)
        self.assertEqual(expected, actual)

    def test_storage_preserves_file_marker_and_missing_only_writes(self):
        text = (APP / 'Utilities/AppPreferences.kt').read_text()
        self.assertIn('context.getPackageName() + "_preferences", Context.MODE_PRIVATE', text)
        self.assertIn('context.getSharedPreferences("_has_set_default_values", Context.MODE_PRIVATE)', text)
        self.assertIn('if (!readAgain && marker.getBoolean("_has_set_default_values", false)) return', text)
        self.assertEqual(4, text.count('if (!store.contains(key))'))
        for forbidden in ('android.preference', 'KeyStoreHelper', 'DialogPreference'):
            self.assertNotIn(forbidden, text)
        self.assertIn('if (applyDefaults(context, getDefaultSharedPreferences(context)))', text)

    def test_production_no_longer_uses_framework_preference_manager(self):
        for path in APP.rglob('*.kt'):
            with self.subTest(path=str(path.relative_to(APP))):
                self.assertNotIn('android.preference.PreferenceManager', path.read_text())
        self.assertIn('"$KOTLIN_APP/Utilities/AppPreferences.kt"',
                      (ROOT / 'scripts/kotlin-sandbox/run.sh').read_text())

    def test_retired_dialog_preferences_are_not_compiled_or_inflated(self):
        for name in ('CredentialsPreference', 'NumberPickerPreference', 'PasswordEncryptedPreference'):
            self.assertFalse((APP / 'Preferences' / (name + '.kt')).exists())
            self.assertNotIn(name, (ROOT / 'app/src/main/res/xml/preferences.xml').read_text())
            self.assertNotIn('Preferences/' + name + '.kt', (ROOT / 'scripts/kotlin-sandbox/run.sh').read_text())
        for tree in (APP, ROOT / 'app/src/androidTest/kotlin'):
            for path in tree.rglob('*.kt'):
                self.assertNotIn('android.preference.', path.read_text(), str(path))
