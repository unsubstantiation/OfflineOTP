"""Locked-startup form selection is common without discarding native credential protections."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock'


class StartupSurfaceTest(unittest.TestCase):
    def test_setup_and_unlock_leaves_have_one_common_selector(self):
        owner = COMMON / 'StartupSurface.kt'
        for leaf in ('SharedSetupWizardScreen', 'SharedUnlockScreen'):
            callers = []
            for module in ('ui', 'ui-foundation', 'desktop-compose'):
                for path in (ROOT / module / 'src').rglob('*.kt'):
                    if 'Test' in path.name or path.name in ('SharedSetupWizard.kt', 'SharedUnlockScreen.kt'):
                        continue
                    if leaf + '(' in path.read_text():
                        callers.append(path)
            self.assertEqual([owner], callers, leaf)
        source = owner.read_text()
        self.assertIn('if (creating) setup() else unlock()', source)
        self.assertIn('presentation.request()?.let { StartupSurfaceContent(it) }', source)
        for forbidden in ('import android.', 'import java.', 'VaultController', 'Database.Entry', 'rememberSaveable'):
            self.assertNotIn(forbidden, source)
        self.assertIn('StartupSurface(redacted)', source)
        self.assertIn('StartupPresentation(redacted)', source)

    def test_desktop_and_apple_project_both_requests_without_own_render_branch(self):
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        apple = (ROOT / 'ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/UnlockViewController.kt').read_text()
        for host in (desktop, apple):
            self.assertIn('StartupPresentationContent(StartupPresentation(', host)
            self.assertIn('setup = {', host)
            self.assertIn('unlock = {', host)
            self.assertNotIn('if (creating) SharedSetupWizardScreen(', host)
            self.assertNotIn('if (!controller.isInitialized()) SharedSetupWizardScreen(', host)
        self.assertIn('creating = !controller.isInitialized()', desktop)
        self.assertIn('if (!busy && !hardwareDialog && storageAvailable())', desktop)
        self.assertIn('operation.submit(password)', desktop)
        self.assertIn('if (active && !busy && creating) actions.create(password, confirmation, enrollBiometrics)', apple)
        self.assertIn('if (active && !busy) actions.unlock(password, enrollBiometrics)', apple)
        self.assertIn('setup.close()', apple)
        adapter = (ROOT / 'ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/UnlockScreen.kt').read_text()
        self.assertIn('fun unlockPresentation(', adapter)
        self.assertNotIn('@Composable', adapter)
        self.assertNotIn('mutableStateOf', adapter)

    def test_android_policy_container_and_setup_contract_pass_through_unchanged(self):
        native = (ROOT / 'ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        body = native.split('class AuthenticationComposeView(', 1)[1].split('class ConfirmedSecretPreferenceComposeView(', 1)[0]
        for policy in ('StartupSurfaceContent(', 'StartupSurface.Unlock(', 'SharedCredentialInput(credential,',
                       'credentialInput = { androidx.compose.ui.viewinterop.AndroidView(factory = { protectedContent }) }',
                       'IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS', 'IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS',
                       'if (closed || !hostForeground || busy', 'credential.take()', 'credential.clear()'):
            self.assertIn(policy, body)
        setup = native.split('class SetupWizardComposeView(', 1)[1].split('class HardwareOathDeleteComposeView(', 1)[0]
        self.assertIn('StartupSurface.Setup(state, strings, chrome,', setup)
        self.assertIn('state.pressCreate()?.let', setup)
        self.assertIn('state.pressRestore()', setup)
        owner = (COMMON / 'StartupSurface.kt').read_text()
        for field in ('credentialInput', 'hostCanSubmit', 'onBiometric', 'biometricLabel', 'onSecurityKeyUnlock', 'onSubmit'):
            self.assertIn(field + ' = surface.' + field, owner)
