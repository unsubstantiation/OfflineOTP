"""Native roots project engine values; common code owns page-versus-vault presentation."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
PACKAGE = 'kotlin/com/fairuniversal/offlineotp/ui/vault'
COMMON = ROOT / 'ui-foundation/src/commonMain' / PACKAGE


class VaultWorkspaceTest(unittest.TestCase):
    def test_common_root_selects_lazily_without_engine_or_platform_authority(self):
        common = (COMMON / 'VaultWorkspace.kt').read_text()
        self.assertIn('if (!navigation.active) return', common)
        self.assertIn('if (navigation.page == null)', common)
        self.assertIn('vault()', common)
        self.assertIn('val request = navigation.request(page)', common)
        self.assertIn('if (request != null) VaultSecondaryPageContent(', common)
        for field in ('body', 'groups', 'onSelectTool', 'onBack', 'words', 'busy', 'locale'):
            self.assertIn(f'{field} = request.{field}', common)
        for forbidden in ('import java.', 'import android.', 'import platform.', 'VaultController', 'VaultActions', 'DesktopVaultState'):
            self.assertNotIn(forbidden, common)
        self.assertIn('val selected = page ?: return null', common)
        self.assertIn('active && epoch == ticket && page == selected', common)
        self.assertIn('return request.takeIf { active && epoch == ticket && page == selected }', common)

    def test_desktop_has_only_native_admission_and_common_navigation_projection(self):
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        self.assertIn('val pageNavigation = remember(vault) { VaultPageNavigation() }', desktop)
        self.assertIn('DisposableEffect(pageNavigation) { onDispose { pageNavigation.close() } }', desktop)
        for page in ('SETTINGS', 'BACKUPS'):
            self.assertIn(f'if (lifetime.checkActive() && !vault.isLocked) pageNavigation.open(VaultSecondaryPage.{page})', desktop)
        self.assertIn('VaultWorkspaceContent(', desktop)
        self.assertIn('page = { page, onBack -> vaultSecondaryPresentation(', desktop)
        self.assertIn('body = page.body, actions = vaultActions, strings = effectiveStrings, onBack = onBack', desktop)
        for forbidden in ('var secondaryPage', 'if (page != null)', 'VaultSecondaryScreen('):
            self.assertNotIn(forbidden, desktop)
        adapter = (ROOT / 'ui/src/jvmHostMain' / PACKAGE / 'VaultSecondaryScreen.kt').read_text()
        self.assertIn('fun vaultSecondaryPresentation(', adapter)
        self.assertNotIn('@Composable', adapter)
        self.assertNotIn('enum class VaultSecondaryPage', adapter)
        self.assertNotIn('mutableStateOf', adapter)
        self.assertIn('VaultTool.available(actions)', adapter)
        self.assertIn('sharedPageGroups(body, items)', adapter)

    def test_route_and_payload_diagnostics_are_redacted_and_catalogue_based(self):
        common = (COMMON / 'VaultWorkspace.kt').read_text()
        for name in ('VaultSecondaryPresentation', 'VaultPageNavigation'):
            self.assertIn(f'{name}(redacted)', common)
            self.assertNotIn(f'data class {name}', common)
        for page in ('SETTINGS', 'BACKUPS'):
            self.assertIn(f'{page}(VaultPageBody.{page}_DESKTOP)', common)
        self.assertIn('val sections: List<String> get() = body.sections', common)
        self.assertIn('private set', common)
