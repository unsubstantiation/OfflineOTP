"""Settings-family dispatch has one common owner, not alternative host widget assembly."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class SettingsSurfaceOwnershipTest(unittest.TestCase):
    def test_settings_family_is_typed_and_has_no_platform_dependencies(self):
        source = (UI / 'SettingsSurface.kt').read_text()
        self.assertIn('sealed interface SettingsSurface', source)
        self.assertIn('fun SettingsSurfaceContent(surface: SettingsSurface)', source)
        for case in ('Appearance', 'AutoLock', 'Storage', 'About', 'AboutPage'):
            self.assertIn('is SettingsSurface.' + case + ' ->', source)
        for platform in ('import android.', 'import java.', 'import platform.'):
            self.assertNotIn(platform, source)
        self.assertNotIn('rememberSaveable', source)

    def test_android_and_desktop_no_longer_assemble_family_leaf_widgets(self):
        android = (ROOT / 'ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        for host in (android, desktop):
            self.assertIn('SettingsSurfaceContent(SettingsSurface.Storage(', host)
            # Auto-lock is a capability-backed flow now: hosts attach AutoLockFlowContent and the
            # shared flow's renderer reaches the typed SettingsSurface.AutoLock request.
            self.assertIn('AutoLockFlowContent(', host)
            for leaf in ('StorageLocationDialog(', 'AutoLockDialog(', 'AppearanceDialog(', 'AboutDialog('):
                self.assertNotIn(leaf, host)
        self.assertIn('SettingsSurfaceContent(SettingsSurface.AboutPage(', android)
        self.assertNotIn('SharedAboutScreen(', android)
        # Appearance is another capability-backed flow (`AppearanceFlowContent` names the typed
        # SettingsSurface.Appearance request); About is the same AboutPage request on both hosts.
        self.assertIn('AppearanceFlowContent(', desktop)
        self.assertIn('about = { back -> SettingsSurface.AboutPage(', desktop)
        appearance = (UI / 'SharedAppearanceFlow.kt').read_text()
        self.assertIn('SettingsSurfaceContent(SettingsSurface.Appearance(', appearance)

    def test_portable_route_uses_the_same_typed_family_dispatcher(self):
        portable = (UI / 'SharedPortableSurface.kt').read_text()
        for case in ('Appearance', 'Storage', 'About'):
            self.assertIn('SettingsSurfaceContent(SettingsSurface.' + case + '(', portable)
        self.assertIn('AutoLockSurfaceContent(dialog, dialogKey,', portable)
        auto_lock = (UI / 'SharedAutoLockFlow.kt').read_text()
        self.assertIn('SettingsSurfaceContent(SettingsSurface.AutoLock(', auto_lock)
        for leaf in ('StorageLocationDialog(', 'AutoLockDialog(', 'AppearanceDialog(', 'AboutDialog('):
            self.assertNotIn(leaf, portable)
            self.assertNotIn(leaf, auto_lock)

    def test_auto_lock_options_and_optional_checkbox_assembly_are_common(self):
        owner = (UI / 'SettingsSurface.kt').read_text()
        self.assertIn('options = AutoLockOptions.seconds', owner)
        self.assertIn('onSaveWithBackground = if (surface.relockOnBackground == null) null else surface.onSave', owner)
        self.assertIn('surface.onSave(seconds, surface.relockOnBackground == true)', owner)

    def test_desktop_callbacks_keep_authority_and_external_link_allowlist(self):
        host = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        # The adapter owns admission and the timer; the host keeps the write callback and dismissal.
        self.assertIn('autoLock.flow(it, lifetime)', host)
        self.assertIn('onSaved = { autoLock.dismiss(timeoutRequest); revision++ }', host)
        self.assertIn('controller::trySaveAutoLockSettings', host)
        self.assertIn('AboutLinkTrust.isKnownLink(url)', host)
        self.assertIn('desktop.browse(java.net.URI(url))', host)
