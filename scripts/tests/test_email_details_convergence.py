"""Read-only email details share an owner and explicit visibility metadata, never word comparisons."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class EmailDetailsConvergenceTest(unittest.TestCase):
    def test_the_common_email_family_is_the_only_leaf_caller(self):
        callers = []
        for module in ('ui', 'ui-foundation', 'desktop-compose'):
            for path in (ROOT / module / 'src').rglob('*.kt'):
                if 'Test' not in path.name and 'SharedEmailDetailsDialog(' in path.read_text():
                    callers.append(path.name)
        self.assertEqual(['EmailEditorSurface.kt', 'SharedEmailDetailsDialog.kt'], sorted(callers))
        adapter = (ROOT / 'ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EmailDetailsDialog.kt').read_text()
        self.assertIn('EmailEditorSurfaceContent(EmailEditorSurface.Details(', adapter)
        self.assertIn('PortableDetailRow(label = it.label, value = it.value)', adapter)
        portable = (UI / 'SharedPortableSurface.kt').read_text()
        self.assertIn('EmailEditorSurfaceContent(EmailEditorSurface.Details(', portable)
        self.assertIn('secretsVisible = toggleRow?.checked == true', portable)
        self.assertNotIn('toggleRow?.title ==', portable)
        self.assertIn('it.key.startsWith("toggleEmailSecrets:")', portable)
        self.assertNotIn('"toggleEmailSecrets:$entryIdx"', portable)

    def test_metadata_is_explicit_and_translations_cannot_change_it(self):
        contract = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
        source = (contract / 'VaultOperationSurfaces.kt').read_text()
        self.assertIn('checked = secretsVisible, kind = "action"', source)
        tests = (ROOT / 'ui-contract/src/commonTest/kotlin/com/fairuniversal/offlineotp/ui/portable/EmailDetailsPresentationTest.kt').read_text()
        self.assertIn('fun visibilityIsMetadataEvenWhenTranslationsAreIdenticalOrReversed', tests)
        request = (UI / 'EmailEditorSurface.kt').read_text()
        for guard in ('rows?.toList()', 'active && !busy && rows != null', 'if (active) { active = false; onDismiss() }',
                      'EmailDetailsSurface(redacted)'):
            self.assertIn(guard, request)
        leaf = (UI / 'SharedEmailDetailsDialog.kt').read_text()
        for retained in ('if (rows == null)', 'if (onToggleSecrets != null)', 'strings.warning', 'strings.unavailable'):
            self.assertIn(retained, leaf)
        for forbidden in ('rememberSaveable', 'SelectionContainer', 'mutableStateOf', 'remember('):
            self.assertNotIn(forbidden, leaf)

    def test_native_reveal_and_session_authority_remain_at_effect_time(self):
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        for retained in ('emailDetails.rows(detailsRequest, presenter.isRevealed(detailsRequest.entryId))',
                         'emailDetails.pending === detailsRequest',
                         'if (lifetime.checkActive()) emailDetails.toggleSecrets'):
            self.assertIn(retained, desktop)
        native = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('case "toggleEmailSecrets":', native)
        self.assertIn('SharedEmailEntryAdapter.details(entry, revealSecrets: emailSecretsVisible)', native)
        self.assertIn('store.isUnlocked', native)
        common = (UI / 'EmailEditorSurface.kt').read_text()
        self.assertNotIn('EmailMaterial', common)
        self.assertNotIn('VaultStore', common)
