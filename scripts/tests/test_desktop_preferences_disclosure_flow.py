"""Desktop shares the consent owner, not only the preferences checkbox renderer."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class DesktopPreferencesDisclosureFlowTest(unittest.TestCase):
    def test_opening_captures_common_consent_and_native_capabilities_only(self):
        source = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        opening = source.split('}, exportPreferences = {', 1)[1].split('}, importPreferences = {', 1)[0]
        for marker in ('PreferencesExportDisclosure(', 'PreferencesExportDisclosurePort', 'override fun generation() = vault.generation',
                       'preferencesDisclosure === opened', 'override fun canExportSavedPassword() = false', 'preferencesDisclosure?.close()'):
            self.assertIn(marker, opening)
        body = source.split('val activePreferencesDisclosure = preferencesDisclosure', 1)[1].split('preferencesExporter.status?.let', 1)[0]
        self.assertIn('PreferencesExportDisclosureContent(', body)
        self.assertNotIn('TransferSurface.Preferences(', body)
        for marker in ('val epoch = vault.generation', 'vault.generation == epoch',
                       'preferencesDisclosure === activePreferencesDisclosure', 'preferencesExporter.submit(target, current)'):
            self.assertIn(marker, body)
        self.assertIn('onDispose { opened?.close() }', source)
