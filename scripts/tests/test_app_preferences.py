"""Ensure the view-free defaults and the store identity stay in one place."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp'


class AppPreferencesTest(unittest.TestCase):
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
            self.assertNotIn('Preferences/' + name + '.kt', (ROOT / 'scripts/kotlin-sandbox/run.sh').read_text())
        for tree in (APP, ROOT / 'app/src/androidTest/kotlin'):
            for path in tree.rglob('*.kt'):
                self.assertNotIn('android.preference.', path.read_text(), str(path))
