"""Native effects supply capabilities; common code owns archive/note action presentation."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class EntryEditorActionPolicyTest(unittest.TestCase):
    def test_common_request_and_direct_leaves_use_the_same_policy(self):
        owner = (COMMON / 'EntryEditorSurface.kt').read_text()
        manual = (COMMON / 'SharedManualEntryDialog.kt').read_text()
        password = (COMMON / 'SharedPasswordEntryDialog.kt').read_text()
        self.assertIn('EntryEditorActionPolicy.manualDetails(surface.editing, surface.initial.kind, surface.busy)', owner)
        self.assertEqual(2, manual.count('EntryEditorActionPolicy.manualDetails(editing, input.kind, busy)'))
        for method in ('passwordDetails', 'archiveExport'):
            self.assertIn('EntryEditorActionPolicy.' + method + '(surface.editing, surface.initial.archiveMode, surface.busy)', owner)
            self.assertEqual(2, password.count('EntryEditorActionPolicy.' + method + '(editing, input.archiveMode, busy)'))
        # Clearing remains before native effects, not before the capability check.
        for callback in ('onViewDetails', 'onExportArchive'):
            self.assertIn('input = PortablePasswordEditDraft()\n                                    revealPassword = false\n                                    ' + callback + '()', password)

    def test_adapters_no_longer_choose_archive_or_note_visibility(self):
        android = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt').read_text()
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        portable = (COMMON / 'SharedPortableSurface.kt').read_text()
        for source in (android, desktop, portable):
            for old in ('onViewDetails = if (!entry.isPasswordArchive())', 'onExportArchive = if (entry.isPasswordArchive())',
                        'onViewDetails = if (!initial.archiveMode)', 'onExportArchive = if (initial.archiveMode)',
                        'onViewDetails = if (initial.type !=', 'onViewDetails = if (com.fairuniversal.offlineotp.Utilities.EntryMetadataDetails.supports(entry))',
                        'onViewDetails = if (editingEntry && rowValue("type") != "NOTE")',
                        'onViewDetails = if (rowValue("archiveMode")', 'onExportArchive = if (rowValue("archiveMode")'):
                self.assertNotIn(old, source)
        self.assertIn('if (actual.isPassword()) openPasswordDetailsDialog(actual)', android)
        self.assertIn('if (actual.isPasswordArchive()) (context as? MainActivity)?.requestPasswordArchiveExport(actual)', android)
        self.assertIn('actual.areDetailsVisible()) show(actual)', android)
        self.assertIn('target.resolve(entries, VaultSession.generation())?.areDetailsVisible() == true', android)
        self.assertIn('EntryMetadataDetails.format(entry) ?: return false', android)
        self.assertIn('presenter.isRevealed(editRequest.entryId), lifetime::checkActive', desktop)
        self.assertIn('if (lifetime.checkActive() && archiveExporter.pending === request)', desktop)
        for action in ('details', 'exportArchive'):
            self.assertIn('onAction("' + action + '")', portable)

    def test_policy_is_portable_and_secret_free(self):
        policy = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EntryEditorActionPolicy.kt').read_text()
        for forbidden in ('import android.', 'Database.Entry', 'VaultSession', 'remember(', 'password: String', '@Composable'):
            self.assertNotIn(forbidden, policy)
        self.assertIn('EntryKindPolicy.isManualDetail(kind)', policy)
        kind_policy = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryKindPolicy.kt').read_text()
        self.assertIn('val manualDetailKinds', kind_policy)
        self.assertIn('it != EntryRecordKind.NOTE', kind_policy)
        for kind in ('TOTP', 'HOTP', 'MOTP', 'STEAM', 'SSH_KEY'):
            self.assertIn('EntryRecordKind.' + kind, kind_policy)
