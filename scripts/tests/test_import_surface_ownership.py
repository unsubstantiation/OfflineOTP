"""Import presentation selection has one common owner; native code retains effects only."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'
FORMS = (('Email', 'EmailImportDialog'), ('SshBoss', 'SshBossImportDialog'),
         ('Uri', 'UriImportDialog'), ('Password', 'SharedPasswordImportDialog'),
         ('Preferences', 'PreferencesImportDialog'))


class ImportSurfaceOwnershipTest(unittest.TestCase):
    def test_portable_and_native_requests_enter_common_owner(self):
        portable = (COMMON / 'SharedPortableSurface.kt').read_text()
        native = '\n'.join(p.read_text() for directory in ('ui-foundation/src/jvmHostMain', 'ui-foundation/src/androidMain', 'ui-foundation/src/iosMain', 'desktop-compose/src')
                           for p in (ROOT / directory).rglob('*.kt') if 'Test' not in p.parts)
        owner = (COMMON / 'ImportSurface.kt').read_text()
        self.assertIn('ImportSurfaceContent(if (camera == null) surface else surface.withCameraAction', (COMMON / 'UriImportFlow.kt').read_text())
        for kind, leaf in FORMS:
            request = ('UriImportFlowContent(' if kind == 'Uri' else 'ImportSurfaceContent(') + 'ImportSurface.' + kind + '('
            self.assertIn(request, portable)
            self.assertIn(request, native)
            self.assertEqual(1, owner.count(leaf + '('))
            self.assertNotIn(leaf + '(', native)

    def test_no_other_common_renderer_selects_import_leaves(self):
        allowed = {'ImportSurface.kt', *(leaf + '.kt' for _, leaf in FORMS)}
        for p in COMMON.rglob('*.kt'):
            if p.name not in allowed:
                for _, leaf in FORMS:
                    self.assertNotIn(leaf + '(', p.read_text(), str(p))

    def test_requests_do_not_own_secret_drafts_or_native_services(self):
        owner = (COMMON / 'ImportSurface.kt').read_text()
        for forbidden in ('data class ', 'remember(', 'rememberSaveable', 'import android.',
                          'import java.', 'import com.fairuniversal.offlineotp.Utilities.',
                          'val password:', 'val uri:', 'ByteArray'):
            self.assertNotIn(forbidden, owner)
        for field in ('inputKey', 'busy', 'count', 'failed', 'strings', 'onDismiss'):
            self.assertIn(field + ' = surface.' + field, owner)
        for field in ('allowKeyFileSelection', 'onChooseKey', 'onClearKey', 'onScanCamera',
                      'onChooseImage', 'onDiscardImage', 'onImportImage', 'cameraInput',
                      'platformName', 'applyDetail', 'failureText'):
            self.assertIn(field + ' = surface.' + field, owner)
