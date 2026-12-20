"""Portable appearance persistence/completion belongs to common code on desktop and iOS."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SharedPortableAppearanceFlowTest(unittest.TestCase):
    def test_desktop_only_attaches_storage_authority_and_theme_publication(self):
        source = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        self.assertIn('AppearanceFlow(', source)
        self.assertIn('appearanceFlow === opened', source)
        self.assertIn('vault.generation == epoch', source)
        self.assertIn('AppearanceFlowContent(activeAppearance,', source)
        block = source.split('val activeAppearance = appearanceFlow', 1)[1].split('val layoutRequest', 1)[0]
        self.assertIn('onDispose { activeAppearance.close() }', block)
        self.assertNotIn('trySaveAppearance', block)
        self.assertNotIn('SettingsSurface.Appearance(', block)
        self.assertIn('activeAppearance.theme', block)
        self.assertIn('activeAppearance.blackInAuto', block)

    def test_desktop_appearance_pair_uses_one_atomic_batch(self):
        source = (ROOT / 'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/VaultController.kt').read_text()
        block = source.split('fun trySaveAppearance(', 1)[1].split('fun savedHideIssuer', 1)[0]
        self.assertIn('appearanceChanges(', block)
        self.assertEqual(1, block.count('settings.putAll('))
        self.assertNotIn('preferences.putString', block)

    def test_swift_only_publishes_after_common_acceptance(self):
        source = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        block = source.split('if surfaceKey == "appearance"', 1)[1].split('if surfaceKey == "cardLayout"', 1)[0]
        self.assertIn('AppearanceSubmission.shared.submit(controller: controller, port: port)', block)
        self.assertLess(block.index('guard completion.accepted'), block.index('store.publishAppearance()'))
        self.assertIn('if completion.closeSurface', block)
        self.assertNotIn('controller.completePreferences', block)
        store = (ROOT / 'ios/App/Sources/VaultStore.swift').read_text()
        persist = store.split('public func persistAppearance(', 1)[1].split('public func publishAppearance()', 1)[0]
        self.assertIn('VaultPreferenceSurfaces().appearancePreferenceBatch(values: values)', persist)
        self.assertIn('try persistPreferenceBatch(batch)', persist)
        self.assertIn('writeBatch(changes)', persist)
        self.assertNotIn('applySharedAppearance(', persist)
        publication = store.split('public func publishAppearance()', 1)[1].split('/// Persists the Compose vault card density', 1)[0]
        self.assertNotIn('reloadInactivityLock()', publication)
        self.assertNotIn('armInactivity()', publication)

    def test_common_submission_rechecks_authority_and_renderer_retains_errors(self):
        common = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/AppearanceFlow.kt').read_text()
        for marker in ('controller.beginPreferences(', 'controller.completePreferences(',
                       'controller.ownsSubmission(request)', 'catch (_: Exception)', 'controller.close()'):
            self.assertIn(marker, common)
        self.assertLess(common.index('port.persist(request.values)'), common.index('val live ='))
        renderer = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedAppearanceFlow.kt').read_text()
        self.assertIn('error = flow.error.ifEmpty { null }', renderer)
        self.assertIn('if (saved) onSaved()', renderer)
