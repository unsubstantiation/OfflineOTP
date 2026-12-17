"""Imported-email forms have one shared dispatcher; hosts only convert effects/values."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'
JVM = ROOT / 'ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault'
FORMS = (('EmailEditDialog', 'Account'), ('EmailSettingsDialog', 'Connections'),
         ('EmailPasswordDialog', 'Credentials'))


class ImportedEmailEditorOwnershipTest(unittest.TestCase):
    def test_portable_and_jvm_use_same_typed_dispatcher(self):
        portable = (COMMON / 'SharedPortableSurface.kt').read_text()
        owner = (COMMON / 'EmailEditorSurface.kt').read_text()
        for form, kind in FORMS:
            call = 'EmailEditorSurfaceContent(EmailEditorSurface.' + kind + '('
            adapter = (JVM / (form + '.kt')).read_text()
            factory = {'Account': 'emailEditPresentation', 'Credentials': 'emailPasswordPresentation',
                       'Connections': 'emailSettingsPresentation'}[kind]
            if form == 'EmailEditDialog':
                host = (JVM / 'VaultView.kt').read_text()
                self.assertIn('EntryEditPresentationContent(EntryEditPresentation(', host)
                self.assertIn(factory + '(', host)
                self.assertNotIn('@Composable', adapter)
            else:
                self.assertIn('EmailEditorSurfaceContent(' + factory + '(', adapter)
            self.assertIn('return EmailEditorSurface.' + kind + '(', adapter)
            self.assertIn(call, portable)
            self.assertIn('Shared' + form + '(', owner)
            for forbidden in ('mutableStateOf', 'remember(', 'PasswordVisualTransformation',
                              'Shared' + form + '(', 'ThumbnailPicker('):
                self.assertNotIn(forbidden, adapter)

    def test_only_common_dispatcher_calls_leaf_forms(self):
        allowed = {'EmailEditorSurface.kt', *('Shared' + form + '.kt' for form, _ in FORMS)}
        for directory in (ROOT / 'ui/src', ROOT / 'ui-foundation/src'):
            for source in directory.rglob('*.kt'):
                if source.name in allowed or any(part.endswith('Test') for part in source.parts):
                    continue
                for form, _ in FORMS:
                    self.assertNotIn('Shared' + form + '(', source.read_text(), str(source))

    def test_common_request_owns_secret_sanitization_and_artwork_capability(self):
        owner = (COMMON / 'EmailEditorSurface.kt').read_text()
        self.assertEqual(2, owner.count('val initial = initial.withoutSecrets()'))
        self.assertNotIn('data class ', owner)
        self.assertNotIn('rememberSaveable', owner)
        self.assertIn('val artworkAvailable: Boolean get() = thumbnailNames.isNotEmpty()', owner)
        self.assertIn('artworkPicker = if (!surface.artworkAvailable) null', owner)
        self.assertIn('unchangedLabel = surface.strings.keepCurrentArtwork', owner)
        self.assertIn('strings = surface.pickerStrings', owner)
        for forbidden in ('import android.', 'import java.', 'import com.fairuniversal.offlineotp.Utilities.'):
            self.assertNotIn(forbidden, owner)
