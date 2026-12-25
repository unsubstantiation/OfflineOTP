"""Page-stack transitions and secondary-page presentation cannot drift back into native hosts."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
BASE = ROOT / 'ui-foundation/src'
PACKAGE = 'kotlin/com/fairuniversal/offlineotp/ui/vault'


class CommonPagePolicyTest(unittest.TestCase):
    def test_native_stack_adapter_retains_authority_but_no_transition_policy(self):
        bridge = (BASE / 'iosMain' / PACKAGE / 'PortableVaultViewController.kt').read_text()
        update = bridge.split('fun updateSurface(state: PortableSurfaceState?)', 1)[1].split('/** Hide/revoke', 1)[0]
        self.assertIn('if (!active) return', update)
        self.assertIn('surfaces.update(state)', update)
        for forbidden in ('when', 'state.key', 'page =', 'dialog =', 'keepingMessage'):
            self.assertNotIn(forbidden, update)
        self.assertNotIn('PAGE_SURFACE_KEYS', bridge)
        self.assertEqual(2, bridge.count('surfaces.clear()'))
        effect = bridge.split('private fun invokeSurfaceAction(', 1)[1].split('fun viewController(', 1)[0]
        self.assertLess(effect.index('val origin = surfaces.ticket(slot)'), effect.index('surfaceActions.action(key)'))
        self.assertIn('if (active && failure != null) surfaces.reportFailure(origin, failure)', effect)
        self.assertIn('catch (_: Exception)', effect)
        self.assertIn('active && epoch == pageEpoch && page?.key == openPage.key', bridge)
        self.assertIn('active && epoch == dialogEpoch && dialog?.key == openDialog.key', bridge)

    def test_stack_has_common_identity_bound_refusal_and_no_native_effects(self):
        stack = (BASE / 'commonMain' / PACKAGE / 'PortableSurfaceStack.kt').read_text()
        self.assertIn('ticket.owner === this', stack)
        self.assertIn('if (ticket == null || !current(ticket)) return', stack)
        self.assertIn('pageEpoch == ticket.epoch', stack)
        self.assertIn('dialogEpoch == ticket.epoch', stack)
        for forbidden in ('import platform.', 'import android.', 'import java.', 'VaultController', 'UIViewController'):
            self.assertNotIn(forbidden, stack)
        for name in ('PortableSurfaceStack', 'PortableSurfaceTicket'):
            self.assertIn(f'{name}(redacted)', stack)
        self.assertIn('private set', stack)

    def test_secondary_page_leaf_projection_is_common_for_all_hosts(self):
        common = (BASE / 'commonMain' / PACKAGE / 'SharedVaultToolsScreen.kt').read_text()
        for declaration in ('fun vaultSecondaryTitle(', 'fun vaultSecondaryDescription(', 'fun VaultSecondaryPageContent('):
            self.assertIn(declaration, common)
        # The projections that fill a page are common too, and a host keeps none of its own.
        portable = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
        self.assertIn('sharedPageGroups(VaultPageBody.SETTINGS, items) { PortablePageChrome.sectionTitle(it, locale) }', (portable / 'SettingsOverviewProjection.kt').read_text())
        self.assertIn('sharedPageGroups(VaultPageBody.BACKUPS, items) { PortablePageChrome.sectionTitle(it, locale) }', (portable / 'BackupOverviewProjection.kt').read_text())
        self.assertFalse((ROOT / 'ui-foundation/src/jvmHostMain' / PACKAGE / 'VaultSecondaryScreen.kt').exists(),
                         'a jvm page projection came back')
        content = common.split('fun VaultSecondaryPageContent(', 1)[1]
        for forwarding in ('title = vaultSecondaryTitle(body, words)', 'description = vaultSecondaryDescription(body, words)',
                           'groups = groups', 'busy = busy', 'onSelectTool = onSelectTool', 'onBack = onBack',
                           'back = PortablePageChrome.navigationBack(locale)'):
            self.assertIn(forwarding, content)

