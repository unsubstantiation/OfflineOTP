"""Import previews/results are common presentation, with engine-owned acknowledgement identities."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'
DESKTOP = ROOT / 'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control'


class ImportResultOwnershipTest(unittest.TestCase):
    def test_six_result_routes_share_acknowledgement_only_content(self):
        host = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        self.assertEqual(6, host.count('ImportResultNoticeContent(ImportResultNotice('))
        for kind in ('SSHBOSS', 'EMAIL', 'THUNDERBIRD', 'PASSWORDS', 'RESTORE', 'PREFERENCES'):
            self.assertIn('ImportResultKind.' + kind, host)
        self.assertEqual(6, host.count('.dismissNotice(noticeIdentity)'))
        self.assertEqual(6, host.count('onDismiss = { if (lifetime.checkActive())'))
        owner = (COMMON / 'ImportResultNotice.kt').read_text()
        self.assertIn('onConfirm = notice.onDismiss', owner)
        self.assertIn('onDismiss = notice.onDismiss', owner)
        self.assertNotIn('onImport', owner)
        self.assertNotIn('data class ', owner)

    def test_desktop_and_portable_thunderbird_enter_shared_readiness_policy(self):
        owner = (COMMON / 'ImportSurface.kt').read_text()
        portable = (COMMON / 'SharedPortableSurface.kt').read_text()
        host = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        for source in (portable, host):
            self.assertIn('ImportSurfaceContent(ImportSurface.Thunderbird(', source)
        self.assertIn('count != null && !busy && (!failed || retryAllowed)', owner)
        self.assertIn('if (busy) return', owner)
        self.assertIn('onConfirm = surface::confirm', owner)
        self.assertIn('retryAllowed = true', portable)
        self.assertIn('count = rowValue("previewCount").toIntOrNull()', portable)
        self.assertNotIn('Reading Thunderbird CSV', host)
        self.assertNotIn('thunderbirdRequest.count != null &&', host)
        self.assertIn('thunderbirdImporter.confirm(thunderbirdRequest, lifetime::checkActive)', host)

    def test_android_thunderbird_uses_common_preview_and_resource_count_formatter(self):
        host = (ROOT / 'ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        seam = host.split('class ThunderbirdImportComposeView(', 1)[1].split('/** Shared mOTP', 1)[0]
        self.assertIn('ImportSurfaceContent(ImportSurface.Thunderbird(', seam)
        self.assertIn('strings = strings', seam)
        activity = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivityImportExport.kt').read_text()
        call = activity.split('internal fun MainActivity.importThunderbirdDocument(', 1)[1].split('pending.host = view', 1)[0]
        self.assertIn('ThunderbirdImportComposeView(', call)
        self.assertIn('count = incoming.size', call)
        self.assertIn('AndroidThunderbirdImportStrings.of(this)', call)
        self.assertIn('thunderbirdImportPrompt !== pending.host || thunderbirdImportPreview !== incoming', call)
        self.assertIn('incoming.forEach { it.destroy() }', call)
        self.assertNotIn('email credentials ready', call)
        mapper = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidThunderbirdImportStrings.kt').read_text()
        self.assertIn('question = { count -> res.getString(R.string.compose_thunderbird_import_question, count) }', mapper)
        self.assertIn('name="compose_thunderbird_import_question">%1$d',
                      (ROOT / 'app/src/main/res/values/strings_compose.xml').read_text())

    def test_native_notice_identities_reject_equal_count_replacements_and_expiry(self):
        for name, count in (('DesktopFileImport', 'importedCount'),
                            ('DesktopEncryptedRestore', 'restoredCount'), ('DesktopPreferencesImport', 'appliedCount')):
            source = (DESKTOP / (name + '.kt')).read_text()
            self.assertIn('val noticeIdentity: Any? get() = if (' + count + ' == null) null else resultIdentity', source)
            self.assertIn('expectedIdentity !== noticeIdentity', source)
            self.assertIn('closed || state.isLocked || expectedIdentity == null', source)
            self.assertIn('resultIdentity = Any()', source)
            self.assertIn(count + ' = null; changed(); return true', source)
