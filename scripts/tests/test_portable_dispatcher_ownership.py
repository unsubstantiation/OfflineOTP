"""The portable renderer belongs to common code; the native bridge retains authority."""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / 'ui-foundation/src'
PACKAGE = 'kotlin/com/fairuniversal/offlineotp/ui/vault'


class PortableDispatcherOwnershipTest(unittest.TestCase):
    def test_renderer_and_action_contract_have_one_common_owner(self):
        common = (UI / 'commonMain' / PACKAGE / 'SharedPortableSurface.kt').read_text()
        bridge = (UI / 'iosMain' / PACKAGE / 'PortableVaultViewController.kt').read_text()
        self.assertIn('fun RenderSharedSurface(', common)
        self.assertIn('interface PortableSurfaceActions', common)
        self.assertNotIn('fun RenderSharedSurface(', bridge)
        self.assertNotIn('interface PortableSurfaceActions', bridge)
        self.assertNotIn('import platform.', common)
        self.assertNotIn('import UIKit', common)
        self.assertIn('PortableSurfaceLayersContent(pageRequest, dialogRequest)', bridge)
        self.assertIn('RenderSharedSurface(', common)

    def test_host_metadata_and_wording_are_explicit_inputs(self):
        common = (UI / 'commonMain' / PACKAGE / 'SharedPortableSurface.kt').read_text()
        bridge = (UI / 'iosMain' / PACKAGE / 'PortableVaultViewController.kt').read_text()
        for argument in ('platformName: String', 'libraries: List<PortableLibraryNotice>',
                         'strings: PortableSurfaceRendererStrings'):
            self.assertIn(argument, common)
        self.assertNotIn('AboutLibraries.ios', common)
        self.assertIn('libraries = AboutLibraries.ios', bridge)
        self.assertIn('strings = PortableSurfaceRendererStrings.Ios', bridge)
        self.assertIn('platformName = "iOS"', bridge)

    def test_bridge_keeps_surface_action_guard_and_epoch_identity(self):
        bridge = (UI / 'iosMain' / PACKAGE / 'PortableVaultViewController.kt').read_text()
        self.assertIn('invokeSurfaceAction', bridge)
        self.assertIn('epoch == dialogEpoch && dialog?.key == openDialog.key', bridge)
        self.assertIn('epoch == pageEpoch && page?.key == openPage.key', bridge)
        self.assertIn('if (dialogCurrent()) surfaceActions.action(key)', bridge)
        self.assertIn('if (pageCurrent()) surfaceActions.action(key)', bridge)
        # The common renderer receives actions, never the native vault controller.
        common = (UI / 'commonMain' / PACKAGE / 'SharedPortableSurface.kt').read_text()
        self.assertIn('surfaceActions: PortableSurfaceActions', common)
        self.assertNotIn('PortableVaultController', common)
