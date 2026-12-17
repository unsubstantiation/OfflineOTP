"""Common overlay geometry and selection, with native epoch/session effects kept at the seam."""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BASE = ROOT / 'ui-foundation/src'
PACKAGE = 'kotlin/com/fairuniversal/offlineotp/ui/vault'


class PortableSurfaceLayersTest(unittest.TestCase):
    def test_common_owner_controls_empty_page_dialog_and_stacking_geometry(self):
        common = (BASE / 'commonMain' / PACKAGE / 'SharedPortableSurface.kt').read_text()
        layers = common.split('fun PortableSurfaceLayersContent(', 1)[1].split('private val emailDetailsStrings', 1)[0]
        self.assertIn('if (page == null && dialog == null) return', layers)
        self.assertIn('Box(Modifier.fillMaxSize())', layers)
        self.assertLess(layers.index('VaultWorkspacePage('), layers.index('RenderSharedSurface('))
        self.assertIn('if (page != null)', layers)
        self.assertIn('if (dialog != null)', layers)
        for field, value in (('locale', 'page.locale'), ('warning', 'openPage.message'),
                             ('busy', 'openPage.busy'), ('groups', 'openPage.asToolGroups()'),
                             ('words', 'PortablePageChrome.of(page.locale)'), ('onSelectTool', 'page.onAction')):
            self.assertIn(f'{field} = {value}', layers)
        self.assertIn('onBack = { page.onAction("dismiss") }', layers)
        for field in ('platformName', 'libraries', 'strings', 'dialogKey', 'artwork', 'surfaceActions', 'onAction', 'onDismiss'):
            self.assertIn(f'{field} = dialog.{field}', layers)
        self.assertIn('dialog = dialog.state', layers)
        for forbidden in ('import platform.', 'VaultController', 'rememberSaveable', 'UIViewController'):
            self.assertNotIn(forbidden, common)

    def test_native_projects_guarded_requests_not_page_dialog_leaf_layout(self):
        bridge = (BASE / 'iosMain' / PACKAGE / 'PortableVaultViewController.kt').read_text()
        for forbidden in ('import androidx.compose.foundation.layout.', 'SharedVaultToolsScreen(',
                          'RenderSharedSurface(', 'Box(', 'groups =', 'onBack ='):
            self.assertNotIn(forbidden, bridge)
        self.assertIn('PortablePageRequest(openPage,', bridge)
        self.assertIn('PortableDialogRequest(', bridge)
        self.assertIn('PortableSurfaceLayersContent(pageRequest, null)', bridge)
        self.assertIn("overlays = { PortableSurfaceLayersContent(null, dialogRequest) }", bridge)
        self.assertIn("showPage = pageRequest != null", bridge)
        for policy in ('epoch == pageEpoch && page?.key == openPage.key',
                       'epoch == dialogEpoch && dialog?.key == openDialog.key',
                       'if (pageCurrent()) invokeSurfaceAction(guarded, key, PortableSurfaceSlot.PAGE)',
                       'if (dialogCurrent()) invokeSurfaceAction(guarded, key)',
                       'if (dialogCurrent()) invokeSurfaceAction(guarded, "dismiss")',
                       'val origin = surfaces.ticket(slot)',
                       'if (active && failure != null) surfaces.reportFailure(origin, failure)',
                       'dialogKey = "${openDialog.key}:$dialogEpoch"'):
            self.assertIn(policy, bridge)

    def test_request_diagnostics_cannot_dump_surface_rows_or_callbacks(self):
        common = (BASE / 'commonMain' / PACKAGE / 'SharedPortableSurface.kt').read_text()
        for name in ('PortablePageRequest', 'PortableDialogRequest'):
            self.assertIn(f'class {name}(', common)
            self.assertNotIn(f'data class {name}(', common)
            self.assertIn(f'override fun toString(): String = "{name}(redacted)"', common)
