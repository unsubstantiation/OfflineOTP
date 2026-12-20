"""Transfer/hardware leaf assembly is common; effects retain native authority."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui'
FAMILIES = {
    'TransferSurface': {'BackupExport': 'EncryptedExportDialog', 'Restore': 'EncryptedRestoreDialog',
                        'Archive': 'ArchiveExportDialog', 'Password': 'PasswordExportDialog',
                        'Preferences': 'PreferencesExportDialog', 'SshBoss': 'SshBossExportDialog', 'NewVault': 'NewVaultRestoreDialog'},
    'HardwareSurface': {'Enrollment': 'HardwareEnrollmentDialog', 'Unlock': 'HardwareUnlockDialog',
                        'Copy': 'HardwareCopyDialog', 'Oath': 'HardwareOathDialog', 'Transport': 'HardwareTransportDialog'},
}


class TransferHardwareOwnershipTest(unittest.TestCase):
    def test_hosts_construct_requests_not_leaf_forms(self):
        native = '\n'.join(p.read_text() for directory in ('ui-foundation/src/jvmHostMain', 'ui-foundation/src/androidMain',
                           'ui-foundation/src/iosMain', 'desktop-compose/src')
                           for p in (ROOT / directory).rglob('*.kt') if 'Test' not in p.parts)
        portable = (COMMON / 'vault/SharedPortableSurface.kt').read_text()
        for family, cases in FAMILIES.items():
            owner = (COMMON / ('vault/' + family + '.kt')).read_text()
            for kind, leaf in cases.items():
                if family == 'TransferSurface' and kind == 'Preferences':
                    # The preferences export consent is capability-backed on the native hosts:
                    # they attach `PreferencesExportDisclosureContent`, while the portable route and
                    # the desktop disclosure seam reach the same typed `TransferSurface.Preferences`
                    # request. One of the two constructors must exist, and none may name the leaf.
                    self.assertTrue('TransferSurface.Preferences(' in native or
                                    'PreferencesExportDisclosureContent(' in native)
                    self.assertIn('PreferencesExportDisclosureContent(', native)
                elif family == 'HardwareSurface' and kind == 'Enrollment':
                    # Desktop enrollment is driven by the common enrollment phase model; the host
                    # attaches `EnrollmentWorkflow` and the family dispatch builds the leaf form.
                    self.assertIn('HardwareSurface.EnrollmentWorkflow(', native)
                else:
                    self.assertIn(family + '.' + kind + '(', native)
                self.assertIn('is ' + family + '.' + kind + ' -> ' + leaf + '(', owner)
                if family == 'HardwareSurface' and kind == 'Enrollment':
                    self.assertIn('is HardwareSurface.EnrollmentWorkflow -> '
                                  'HardwareSurfaceContent(HardwareSurface.Enrollment(', owner)
                self.assertNotIn(leaf + '(', native)
                if family == 'TransferSurface' and kind != 'NewVault':
                    self.assertIn(family + 'Content(' + family + '.' + kind + '(', portable)

    def test_leaf_forms_have_no_alternate_common_selector(self):
        leaves = {leaf for cases in FAMILIES.values() for leaf in cases.values()}
        allowed = {family + '.kt' for family in FAMILIES} | {leaf + '.kt' for leaf in leaves} | {
            # The capability-backed preferences disclosure renderer is the one wrapper that owns
            # the consent lifecycle on the native hosts and delegates the dialog itself.
            'SharedPreferencesExportDisclosure.kt'}
        for p in COMMON.rglob('*.kt'):
            if p.name not in allowed:
                for leaf in leaves:
                    self.assertNotIn(leaf + '(', p.read_text(), str(p))

    def test_request_values_and_effects_are_forwarded_without_native_state(self):
        for family in FAMILIES:
            owner = (COMMON / ('vault/' + family + '.kt')).read_text()
            fields = set(re.findall(r'val (\w+):', owner))
            for field in fields - {'phase', 'progress', 'onRemove'}:
                if family == 'HardwareSurface' and field == 'actions':
                    self.assertIn('transportActions = surface.actions', owner)
                elif family == 'HardwareSurface' and field in {'onCopyCode', 'onDelete', 'onRename'}:
                    method = {'onCopyCode': 'copy', 'onDelete': 'delete', 'onRename': 'rename'}[field]
                    self.assertIn(field + ' = if (surface.' + field + ' != null) surface::' + method + ' else null', owner)
                else:
                    self.assertIn(field + ' = surface.' + field, owner)
            if family == 'HardwareSurface':
                self.assertIn('surface.phase == HardwareCopyPhase.SELECT', owner)
                self.assertIn('surface.phase == HardwareEnrollmentPhase.WORKING', owner)
                self.assertIn('onRemove() else onDismiss()', owner)
                self.assertIn('progress.copyUncertain', owner)
            for forbidden in ('data class ', 'remember(', 'rememberSaveable', 'import android.',
                              'import java.', 'import com.fairuniversal.offlineotp.Utilities.',
                              'val password:', 'val pin:', 'ByteArray'):
                self.assertNotIn(forbidden, owner)

    def test_hardware_safety_defaults_and_optional_effects_remain_explicit(self):
        owner = (COMMON / 'vault/HardwareSurface.kt').read_text()
        for declaration in ('val onCancel: () -> Unit = onDismiss',
                            'val initialRequireTouch: Boolean = DEFAULT_HARDWARE_COPY_REQUIRE_TOUCH',
                            'val hideSecondaryWarning: Boolean = false',
                            'val onSubmitWithTouch: ((CharArray, Boolean) -> Unit)? = null',
                            'val onDelete: ((CharArray, Int) -> Unit)? = null',
                            'val onCopyCode: ((Int) -> Unit)? = null'):
            self.assertIn(declaration, owner)
        transfer = (COMMON / 'vault/TransferSurface.kt').read_text()
        self.assertIn('val allowBackupPassword: Boolean = false', transfer)
        self.assertIn('val onSnapshot: (() -> Unit)? = null', transfer)
        self.assertIn('val onDecodeSelected: ((String, String) -> Unit)? = null', transfer)
