"""Architecture gates only: actual Kotlin/Native and Xcode builds are still required."""
from pathlib import Path
import re
import unittest
from host_sources import ios_settings_rows, read_main_activity

from host_sources import read_portable_surface_chain

ROOT = Path(__file__).resolve().parents[2]
MODULE = ROOT / 'ui-foundation'
COMMON = MODULE / 'src/commonMain/kotlin'


# Chunk 9: assertions follow adapters into the sole portable card/list renderer.
def card_render_chain():
    return "\n".join((ROOT / path).read_text() for path in (
        "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultCardPresentation.kt",
        "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCardPresentation.kt",
        "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardCommandProjection.kt",
        "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardRenderProjection.kt",
        "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardCodeProjection.kt",
        "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultRenderContract.kt",
        "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultRenderer.kt",
        "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultScreenContent.kt"))


class NativeComposeFoundationTest(unittest.TestCase):
    def test_foundation_has_native_targets_and_no_engine_dependencies(self):
        build = (MODULE / 'build.gradle').read_text()
        for target in ('iosArm64()', 'iosSimulatorArm64()', 'android {', "jvm('desktop')"):
            self.assertIn(target, build)
        common = build.split('commonMain.dependencies {', 1)[1].split('}', 1)[0]
        jvmhost = build.split('jvmHostMain {', 1)[1].split('}', 1)[0]
        self.assertEqual(2, common.count('api project('))  # the two portable edges
        self.assertNotIn(':jvm-adapters', common)
        self.assertIn("api project(':jvm-adapters')", jvmhost)  # host-only engine edge
        self.assertEqual(2, build.count('export rootProject.dependencies.project('))
        self.assertIn("api project(':shared-domain')", build)
        self.assertIn("export rootProject.dependencies.project(':shared-domain')", build)
        self.assertIn("api project(':ui-contract')", build)
        # The contract names one project edge and no other: the domain that states the code clock.
        contract_build = (ROOT / 'ui-contract/build.gradle').read_text()
        self.assertEqual(["api project(':shared-domain')"],
                         re.findall(r"(?:api|implementation) project\('[^']+'\)", contract_build))
        self.assertIn("baseName = 'OfflineOTPPresentation'", build)
        for path in COMMON.rglob('*.kt'):
            for line in path.read_text().splitlines():
                if line.startswith('import '):
                    # `.ui.vault.` used to mean the Android host's package; ui-foundation carries a
                    # vault package of its own now, so a shared dialog may import its frame from it.
                    for forbidden in ('java.', 'android.', '.Utilities.', '.Database.', '.View.'):
                        self.assertNotIn(forbidden, line, str(path))

    def test_existing_host_delegates_instead_of_copying_unlock(self):
        for module in ('app', 'desktop-compose'):
            build = (ROOT / module / 'build.gradle').read_text()
            self.assertIn("project(':ui-foundation')", build, module)
            self.assertNotIn("project(':ui')", build, module)
        adapter = (ROOT / 'ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/UnlockScreen.kt').read_text()
        self.assertIn('StartupSurface.Unlock(', adapter)
        self.assertNotIn('OutlinedTextField', adapter)
        self.assertNotIn('mutableStateOf', adapter)
        host_theme = ROOT / 'ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/theme'
        self.assertFalse((host_theme / 'ForestTheme.kt').exists())
        self.assertFalse((host_theme / 'ForestPalette.kt').exists())
        gate = (ROOT / 'scripts/kotlin-sandbox/compile-ui.sh').read_text()
        self.assertIn('"${FOUNDATION_SOURCES[@]}" "${COMPOSE_STUB_SOURCES[@]}" -d "$OUT/foundation"', gate)

    def test_ios_bridge_uses_shared_screen_and_revokes_closed_callbacks(self):
        bridge = (MODULE / 'src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/UnlockViewController.kt').read_text()
        self.assertIn('ComposeUIViewController', bridge)
        self.assertIn('StartupPresentationContent(StartupPresentation(', bridge)
        self.assertIn('StartupSurface.Unlock(', bridge)
        self.assertIn('if (active && !busy) actions.unlock(password, enrollBiometrics)', bridge)
        self.assertIn('actions.create(password, confirmation, enrollBiometrics)', bridge)
        self.assertIn('onBiometric = if (quickUnlockLabel == null)', bridge)
        self.assertNotIn('onHardwareUnlock', bridge)
        # First run mounts the shared wizard; the build has no creating mode of its own.
        self.assertIn('creating = creating', bridge)
        self.assertIn('StartupSurface.Setup(setup,', bridge)
        self.assertIn('fun close() { active = false;', bridge)
        self.assertNotIn('SwiftUI', bridge)

    def test_ios_release_uses_compose_unlock_without_swiftui_form_fallback(self):
        swift = (ROOT / 'ios/App/Sources/ComposeUnlockHost.swift').read_text()
        self.assertIn('import OfflineOTPPresentation', swift)
        self.assertIn('UnlockPresentation()', swift)
        self.assertIn('presentation.viewController(', swift)
        self.assertIn('store.unlock(password: password)', swift)
        self.assertIn('store.unlock(password: password, confirmation: confirmation, creating: true)', swift)
        self.assertIn('store.unlockWithBiometrics()', swift)
        self.assertIn('coordinator.close()', swift)
        for widget in ('SecureField(', 'TextField(', 'Button(', 'UIViewControllerRepresentable'):
            self.assertNotIn(widget, swift)
        root = (ROOT / 'ios/App/Sources/AppDelegate.swift').read_text()
        self.assertIn('@main', root)
        self.assertIn('UIApplicationDelegate', root)
        self.assertIn('AppRootViewController()', root)
        self.assertNotIn('import SwiftUI', root)
        project = (ROOT / 'ios/project.yml').read_text()
        self.assertIn('framework: Frameworks/OfflineOTPPresentation.xcframework', project)
        self.assertNotIn('excludes:', project)
        script = (ROOT / 'scripts/ios/build-compose-framework.sh').read_text()
        self.assertIn('set -euo pipefail', script)
        self.assertIn(':ui-foundation:assembleOfflineOTPPresentationReleaseXCFramework', script)

    def test_about_is_shared_production_content_not_a_swift_copy(self):
        self.assertFalse((ROOT / 'ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AboutDialog.kt').exists())
        self.assertTrue((COMMON / 'com/fairuniversal/offlineotp/ui/vault/AboutDialog.kt').is_file())
        self.assertFalse((ROOT / 'ios/App/Sources/AboutInfo.swift').exists())
        generated = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/AboutInfo.kt').read_text()
        self.assertIn('object AboutInfo {', generated)
        self.assertIn('fun url(id: String): String', generated)
        ios = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('case "about":', ios)
        self.assertIn('PortableRow("aboutLink:website"', (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultPreferenceSurfaces.kt').read_text())
        self.assertIn('PortableRow("aboutLink:issues"', (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultPreferenceSurfaces.kt').read_text())
        self.assertIn('AboutInfo.shared.url(id: parts[1])', ios)
        # The iPhone's About-link gate is the catalog-derived predicate, not a typed scheme list.
        self.assertIn('AboutLinkTrust.shared.isKnownLink(url: parts[1])', ios)
        self.assertIn('AboutLinkTrust.shared.isKnownLink(url: url)', (ROOT / 'ios/App/Sources/ComposeUnlockHost.swift').read_text(encoding='utf-8'))
        native = (MODULE / 'src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AboutViewController.kt').read_text()
        self.assertIn('if (active) AboutDialog(', native)
        self.assertIn('active && actions.openLink(url)', native)
        self.assertIn('close(); actions.dismiss()', native)
        unlock_native = (MODULE / 'src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/UnlockViewController.kt').read_text()
        self.assertIn('AboutNavigation(onAbout = { if (active && !busy) actions.about() })', unlock_native)
        unlock_swift = (ROOT / 'ios/App/Sources/ComposeUnlockHost.swift').read_text()
        self.assertIn('AboutPresentation()', unlock_swift)
        self.assertIn('AboutComposeViewController(', unlock_swift)
        # The iPhone's launcher refuses any URL the catalog didn't declare; the dialog's own ids are not re-typed here.
        self.assertIn('AboutLinkTrust.shared.isKnownLink(url: url)', unlock_swift)
        self.assertNotIn('allowedIds', unlock_swift)

    def test_auto_lock_uses_one_dialog_and_contract_with_guarded_native_save(self):
        self.assertFalse((ROOT / 'ios/Sources/OfflineOTPKit/AutoLockOptions.swift').exists())
        self.assertFalse((ROOT / 'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/AutoLockOptions.kt').exists())
        contract = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AutoLockOptions.kt'
        self.assertTrue(contract.is_file())
        self.assertNotIn('import ', contract.read_text())
        self.assertIn("api project(':ui-contract')", (ROOT / 'jvm-adapters/build.gradle').read_text())
        form = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/AutoLockDialog.kt').read_text()
        self.assertIn('(options + currentSeconds).distinct()', form)
        # The never-wired iOS bridge (`AutoLockViewController.kt`) was deleted (twelfth pass): the
        # Swift host drives the shared surface directly. The class must not come back.
        self.assertFalse((MODULE / 'src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AutoLockViewController.kt').exists())
        swift = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        for guard in ('guard active, store.isUnlocked else', 'case "autoLock"',
                      'AutoLockSubmission.shared.submit(controller: controller,',
                      'SharedAutoLockPort(store: store', 'closeSurface()'):
            self.assertIn(guard, swift)
        self.assertIn('autoLock', ios_settings_rows())
        self.assertIn('words.timeout(state.inactivitySeconds)',
                      (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/SettingsOverviewProjection.kt').read_text())

    def test_password_change_has_one_ephemeral_form_and_guarded_native_adapter(self):
        form = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/PasswordChangeDialog.kt').read_text()
        self.assertNotIn('rememberSaveable', form)
        self.assertIn('clear(); onSubmit(a, b, c)', form)
        self.assertIn('if (requiresUnlock)', form)
        self.assertIn('it.length <= maxFieldChars', form)
        owner = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/PasswordChangeSurface.kt').read_text()
        self.assertIn('PasswordChangeAdmission.canSubmit(busy, result, current, next, confirmation, maxFieldChars)', form)
        self.assertIn('PortableRekeyInput.validationError(current, next, confirmation) == null', owner)
        rekey = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableRekeyInput.kt').read_text()
        self.assertIn('next != confirmation -> strings.rekeyPasswordsDiffer', rekey)
        self.assertIn('next == current -> strings.rekeyPasswordReused', rekey)
        swift = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('passwordChange', ios_settings_rows())
        self.assertIn('case "passwordChange":', swift)
        self.assertIn('store.changePassword(currentPassword: credentials.current, newPassword: credentials.next,', swift)
        self.assertIn('controller.beginRekey(', swift)
        self.assertIn('confirmation: credentials.next)', swift)
        self.assertIn('request.takeCredentials()', swift)
        self.assertIn('controller.completeRekey(', swift)
        self.assertIn('controller.preservesExecutingRekey(nextGeneration:', swift)
        submit = swift.split('private func submitRekey()', 1)[1].split('private func submitEntry()', 1)[0]
        self.assertNotIn('draft[', submit)
        self.assertIn('completion.invalidateRememberedBackups', submit)
        store = (ROOT / 'ios/App/Sources/VaultStore.swift').read_text()
        capability = store.split('public func changePassword(', 1)[1].split('// MARK: - The list', 1)[0]
        self.assertIn('PortableRekeyInput.shared.validationError(', capability)
        self.assertNotIn('newPassword.count', capability)
        self.assertIn('PortableRekeyInput.shared.recoveryMessage()', capability)
        # The never-wired iOS bridge (`PasswordChangeViewController.kt`) was deleted (twelfth pass):
        # the Swift host drives rekey through the shared Compose surface. The class must not come back.
        self.assertFalse((MODULE / 'src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PasswordChangeViewController.kt').exists())

    def test_preferences_import_confirmation_is_shared_and_guarded_on_ios(self):
        form = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/PreferencesImportDialog.kt').read_text()
        self.assertIn('platformName: String = "desktop"', form)
        self.assertIn('confirmEnabled = !busy && count != null && !failed', form)
        swift = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('prefsImport', ios_settings_rows())
        routes = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableActionNavigation.kt').read_text()
        self.assertIn('"prefsImport" -> PortableActionRoute(picker = "preferences", closeCurrent = true)', routes)
        self.assertIn('if let picker = route.picker { onImport(picker) }', swift)
        transfer_port = (ROOT / 'ios/App/Sources/SharedPreferencesTransferPort.swift').read_text(encoding='utf-8')
        self.assertIn('let result = try SharedPreferences.apply(input, into: store.preferencesPort)', transfer_port)
        self.assertIn('let port = SharedPreferencesTransferPort(store: store, input: pendingImport, isAuthorized:', swift)
        self.assertIn('store.reloadInactivityLock()', swift)
        # The never-wired iOS bridge (`PreferencesImportViewController.kt`) was deleted (twelfth pass):
        # the Swift host drives the shared surface directly. The class must not come back.
        self.assertFalse((MODULE / 'src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PreferencesImportViewController.kt').exists())

    def test_delete_confirmation_is_shared_and_guarded_on_ios(self):
        form = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/EntryConfirmationDialog.kt').read_text()
        self.assertIn('onDismiss = onDismiss,', form)
        self.assertNotIn('rememberSaveable', form)
        swift = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        # The question itself lives in `VaultOperationStrings.deleteQuestion`, which the shared surface
        # asks and `VaultDeletePrompt` delegates to; the words used to be spelled inside the surface.
        contract = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
        self.assertIn('Are you sure you want to remove the account',
                      (contract / 'VaultOperationStrings.kt').read_text())
        self.assertIn('info("info", text.deleteQuestion(name))',
                      (contract / 'VaultOperationSurfaces.kt').read_text())
        self.assertIn('fun question(name: String): String = VaultOperationStrings().deleteQuestion(name)',
                      (contract / 'VaultDeletePrompt.kt').read_text())
        self.assertIn('controller.deleteSurface(issuer: entry?.issuer, label: entry?.label ?? "")', swift)
        self.assertIn('case "delete":', swift)
        self.assertIn('guard let request = submission.request else', swift)
        self.assertIn('store.remove(at: Int(request.entryIndex))', swift)
        self.assertIn('openedFields != nil && store.entries[selectedIndex].compact() == openedFields', swift)
        modal = (contract / 'EntryModalPresentation.kt').read_text()
        self.assertIn('!revealed || (action == "emailDetails" && kind != "EMAIL") -> null', modal)
        self.assertIn('"edit" -> if (revealed) EntryModalPlan(EntryModalEffect.EDIT) else null', modal)
        self.assertIn('revealed: store.isRevealed(entry), hasQr: store.otpUri(for: index) != nil', swift)
        # The never-wired iOS bridge (`EntryConfirmationViewController.kt`) was deleted (twelfth pass):
        # the shared confirmation surface is opened by the Swift host. The class must not come back.
        self.assertFalse((MODULE / 'src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EntryConfirmationViewController.kt').exists())

    def test_biometric_enrollment_confirmation_is_shared_compose(self):
        form = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/BiometricEnableDialog.kt').read_text()
        self.assertIn('PasswordVisualTransformation()', form)
        self.assertIn('onConfirm(submitted)', form)
        self.assertLess(form.index('password = ""', form.index('val submitted')), form.index('onConfirm(submitted)'))
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('case "biometricUnlock":', host)
        self.assertIn('openSurface("biometricEnable")', host)
        self.assertIn('store.enableBiometricUnlock(password: password)', host)
        self.assertIn('store.biometry.isAvailable', host)
        # The never-wired iOS bridge (`BiometricEnableViewController.kt`) was deleted (twelfth pass):
        # the Swift host drives the shared surface directly. The class must not come back.
        self.assertFalse((MODULE / 'src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/vault/BiometricEnableViewController.kt').exists())

    def test_desktop_otp_image_import_is_discoverable_from_tools(self):
        # C4: the tools words are single-sourced in the portable settings surfaces now, so
        # the import row's English default and its catalogue key live there.
        strings = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSettingsStrings.kt').read_text()
        self.assertIn('val uriImport: String = "Import an otpauth:// link…"', strings)
        chrome = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortablePageChrome.kt').read_text()
        self.assertIn('t(locale, "compose_import_uri")', chrome)
        dialog = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/UriImportDialog.kt').read_text()
        self.assertIn('text = strings.chooseImage', dialog)
        self.assertIn('val chooseImage: String = "Choose QR image…"',
                      (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/UriImportStrings.kt').read_text())
        self.assertIn('onChooseImage?.let', dialog)
        host = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        # The host no longer names `VaultStrings` at all: every word it draws comes through
        # `DesktopStrings`, which reads the same shared catalogue in the OS language.
        self.assertIn('DesktopStrings', host)
        self.assertIn('openQrImage(window)', host)

    def test_first_run_restore_is_full_replace_with_a_new_device_password(self):
        screen = (COMMON / 'com/fairuniversal/offlineotp/ui/unlock/SharedUnlockScreen.kt').read_text()
        # The unlock screen is unlock-only; restoring a backup belongs to the shared first-run wizard.
        self.assertNotIn('onRestore', screen)
        self.assertNotIn('restoreAction', screen)
        wizard = (COMMON / 'com/fairuniversal/offlineotp/ui/unlock/SharedSetupWizard.kt').read_text()
        self.assertIn('strings.restoreLabel', wizard)
        wording = (COMMON / 'com/fairuniversal/offlineotp/ui/unlock/SharedSetupWizardStrings.kt').read_text()
        self.assertIn('val restoreLabel: String', wording)
        dialog = (COMMON / 'com/fairuniversal/offlineotp/ui/unlock/NewVaultRestoreDialog.kt').read_text()
        wording = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/BackupDialogStrings.kt').read_text()
        self.assertIn('val newVaultPasswordField: String = "New vault password"', wording)
        self.assertIn('val backupPasswordField: String = "Backup password"', wording)
        self.assertIn('no merge choice is needed', wording)
        self.assertIn('Text(strings.newVaultPasswordField)', dialog)
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        self.assertIn('creating = !controller.isInitialized()', desktop)
        self.assertIn('StartupSurface.Setup(', desktop)
        self.assertIn('EncryptedBackupCodec.openSelected(backupPassword, bytes, format)', desktop)
        self.assertNotIn('variant', desktop)
        self.assertIn('controller.createVault(newPassword, imported!!)', desktop)

    def test_ios_unlocked_vault_is_rendered_by_shared_compose(self):
        """SwiftUI production sources were removed; Compose owns the release UI."""
        root = (ROOT / 'ios/App/Sources/AppRootViewController.swift').read_text()
        self.assertIn('VaultComposeViewController(', root)
        self.assertIn('UnlockComposeViewController(', root)
        self.assertNotIn('EntryListView(', root)
        self.assertNotIn('import SwiftUI', root)

        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('import OfflineOTPPresentation', host)
        self.assertIn('final class VaultComposeViewController: UIViewController', host)
        self.assertIn('PortableVaultPresentation()', host)
        self.assertIn('PortableVaultActions, PortableSurfaceActions', host)
        self.assertIn('presentation.viewController(', host)
        self.assertNotIn('struct EntryRowView: View', host)
        self.assertNotIn('SecureField(', host)

        bridge = read_portable_surface_chain()
        self.assertIn('ComposeUIViewController', bridge)
        self.assertIn('PortableVaultScreen(', bridge)
        self.assertIn('PortableSurfaceDialog(', bridge)
        self.assertIn('fun updateVault(', bridge)
        self.assertIn('fun updateSurface(', bridge)

        screen = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/PortableVaultScreen.kt').read_text() + card_render_chain()
        self.assertIn('fun PortableVaultScreen(', screen)
        self.assertIn('fun PortableSurfaceDialog(', screen)
        for forbidden in ('com.fairuniversal.offlineotp.core', 'Database.', 'java.', 'android.'):
            self.assertNotIn(forbidden, screen)

        contract = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortablePresentation.kt'
        self.assertTrue(contract.is_file())
        self.assertIn('data class PortableCard(', contract.read_text())
        self.assertIn('data class PortableSurfaceState(', contract.read_text())

        project = (ROOT / 'ios/project.yml').read_text()
        self.assertNotIn('excludes:', project)
        for path in (ROOT / 'ios/App/Sources').glob('*.swift'):
            self.assertNotIn('import SwiftUI', path.read_text(), path.name)

    def test_ios_first_run_restore_uses_shared_compose_form_and_native_file_adapter(self):
        unlock = (ROOT / 'ios/App/Sources/ComposeUnlockHost.swift').read_text()
        self.assertIn('guard active, !store.hasVault, !store.isUnlocked', unlock)
        self.assertIn('store.restoreNewVault(encrypted: data', unlock)
        picker = (ROOT / 'ios/App/Sources/NativeFilePicker.swift').read_text()
        self.assertIn('asCopy: Bool = true', picker)
        self.assertIn('UIDocumentPickerViewController(forOpeningContentTypes: types, asCopy: asCopy)', picker)
        self.assertIn('UIDocumentPickerViewController(forExporting: [url], asCopy: true)', picker)
        root = (ROOT / 'ios/App/Sources/AppRootViewController.swift').read_text()
        self.assertIn('filePicker.open(types: [.data], from: self)', root)
        self.assertIn('PortableInputLimits.shared.maxDocumentBytes', root)
        bridge = (MODULE / 'src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/NewVaultRestoreViewController.kt').read_text()
        self.assertIn('TransferSurface.NewVault(', bridge)
        self.assertIn('allowChooseBackup = false', bridge)
        store = (ROOT / 'ios/App/Sources/VaultStore.swift').read_text()
        self.assertIn('public func restoreNewVault(encrypted data: Data', store)
        self.assertIn('let execution = FirstRunRestoreExecution().execute(port: port)', store)
        self.assertIn('if execution.installed {', store)

    def test_foundation_forms_and_ios_vault_host_contracts(self):
        build = (MODULE / 'build.gradle').read_text()
        self.assertIn("export rootProject.dependencies.project(':ui-contract')", build)

        for rel in (
            'com/fairuniversal/offlineotp/ui/vault/SharedEntryPinDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/SharedVaultEntryDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/EntryCounterDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/EntryDetailsDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/HideableDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/MultiChoiceSelectionDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/QrCodeDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/EntryCopyDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/EncryptedExportDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/EncryptedRestoreDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/EmailImportDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/SshBossExportDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/SshBossImportDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/UriImportDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/ArchiveExportDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/PasswordExportDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/StorageLocationDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/EmailChoiceField.kt',
            'com/fairuniversal/offlineotp/ui/vault/SharedPasswordEntryDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/SharedEmailDetailsDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/SharedEmailAccountDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/SharedManualEntryDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/SharedPasswordImportDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/SharedCardLayoutDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/SharedThumbnailPickerDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/SharedVaultComponents.kt',
            'com/fairuniversal/offlineotp/ui/vault/SharedVaultScreen.kt',
            'com/fairuniversal/offlineotp/ui/vault/SharedVaultToolsDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/HardwareCopyDialog.kt',
            'com/fairuniversal/offlineotp/ui/vault/HardwareOathDialog.kt',
            'com/fairuniversal/offlineotp/ui/unlock/HardwareEnrollmentDialog.kt',
            'com/fairuniversal/offlineotp/ui/unlock/HardwareUnlockDialog.kt',
        ):
            form = (COMMON / rel).read_text()
            self.assertNotIn('rememberSaveable', form, rel)

        bounds = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableInputBounds.kt').read_text()
        for name in ('MAX_TEXT_CHARS', 'MAX_URI_CHARS', 'MAX_SHORT_TEXT_CHARS'):
            self.assertIn(
                f'const val {name}: Int = com.fairuniversal.offlineotp.domain.PortableInputLimits.{name}',
                bounds,
            )
        limits = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/PortableInputLimits.kt').read_text()
        for expected in ('const val MAX_TEXT_CHARS = 1_024',
                         'const val MAX_URI_CHARS = 16_384',
                         'const val MAX_SHORT_TEXT_CHARS = 128'):
            self.assertIn(expected, limits)
        self.assertIn('const val MAX_PASSWORD_FIELD_CHARS: Int = 64 * 1024', bounds)
        self.assertIn('const val MAX_EMAIL_CREDENTIAL_CHARS: Int = 16 * 1024', bounds)

        vc = read_portable_surface_chain()
        for shared_call in (
            'AboutDialog(',
            'AutoLockDialog(',
            'PasswordChangeDialog(',
            'BiometricEnableDialog(',
            'PreferencesImportDialog(',
            'EntryConfirmationDialog(',
            'SharedEntryPinDialog(',
            'SharedVaultEntryDialog(',
            'HideableDialog(',
            'EntryCounterDialog(',
            'EntryCopyDialog(',
            'EntryDetailsDialog(',
            'MultiChoiceSelectionDialog(',
            'EncryptedExportDialog(',
            'EncryptedRestoreDialog(',
            'EmailImportDialog(',
            'SshBossExportDialog(',
            'SshBossImportDialog(',
            'UriImportDialog(',
            'QrCodeDialog(',
            'ArchiveExportDialog(',
            'StorageLocationDialog(',
            'SharedEmailAccountDialog(',
            'SharedManualEntryDialog(',
            'SharedPasswordEntryDialog(',
            'SharedPasswordImportDialog(',
            'SharedCardLayoutDialog(',
            'SharedEmailDetailsDialog(',
            'SharedThumbnailPickerDialog(',
            'VaultWorkspacePage(',
            'PasswordExportDialog(',
        ):
            self.assertIn(shared_call, vc)

        root = (ROOT / 'ios/App/Sources/AppRootViewController.swift').read_text()
        self.assertIn('IosQrImageReader.shared.payload(image:', root)
        self.assertIn('importedQrImagePayload(', root)

        screen = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/PortableVaultScreen.kt').read_text() + card_render_chain()
        # The single tap rule lives in the shared projection (DV-05/C3): REVEAL always maps,
        # COPY only on a revealed copyable card, NOTHING never emits a tap key (no PIN prompt via a tap).
        tap_projection = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardTapProjection.kt").read_text()
        self.assertIn("PortableTapMode.REVEAL -> PortableCardCommands.REVEAL", tap_projection)
        self.assertIn("PortableTapMode.COPY -> if (canCopy && revealed)", tap_projection)
        self.assertIn("PortableTapMode.NOTHING -> null", tap_projection)
        self.assertIn("VaultCardTapProjection.command(state.tapSingle, card.canCopy, card.revealed)", screen)
        self.assertIn("VaultCardTapProjection.command(state.tapDouble, card.canCopy, card.revealed)", screen)
        projection = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardCommandProjection.kt").read_text()
        self.assertIn('if (facts.pin) addCommand(PortableCardCommands.PIN, VaultCardCommandWord.PIN)', projection)
        self.assertIn('if (facts.revealed)', projection)
        self.assertIn('if (facts.editable) addCommand(PortableCardCommands.EDIT', projection)

        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('func selectTab(position: Int32)', host)
        self.assertIn('func card(index: Int32, action: String)', host)
        self.assertIn('index: Int32(index)', host)
        self.assertIn('secondsLeft: Int32(seconds)', host)
        self.assertIn('pinRequired: pinRequired,', host)
        modal = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/EntryModalPresentation.kt').read_text()
        self.assertIn('"pin" -> if (kind == "MOTP") EntryModalPlan(EntryModalEffect.PIN, VaultSurfaceKeys.PIN_EDIT) else null', modal)
        self.assertIn('"counter" -> if (kind == "HOTP" && revealed) EntryModalPlan(EntryModalEffect.COUNTER, VaultSurfaceKeys.COUNTER_EDIT) else null', modal)
        self.assertIn('openSurface(plan.surface, keepDraft: true)', host)
        self.assertIn('private func openSurface(_ key: String, keepDraft: Bool = false)', host)
        self.assertIn('SharedEmailEntryAdapter.details(entry, revealSecrets: emailSecretsVisible)', host)
        self.assertIn('SharedEmailEntryAdapter.manualAccount(', host)
        self.assertNotIn('EmailMaterial.create(', host)
        self.assertIn('store.importBrowserPasswords(', host)
        self.assertNotIn(r'action("edit:\(index)")', host)

    def test_kotlin_compose_imports_and_ios_objc_interop_signatures(self):
        """Guard against Compose top-level import errors and Kotlin/Native ObjC label/default-arg mismatches."""
        for module in ('ui-contract', 'ui-foundation', 'ui', 'app', 'desktop', 'desktop-compose'):
            for path in (ROOT / module / 'src').rglob('*.kt'):
                text = path.read_text(encoding='utf-8')
                self.assertNotIn('import androidx.compose.ui.then', text, str(path))

        compile_ui = (ROOT / 'scripts/kotlin-sandbox/compile-ui.sh').read_text(encoding='utf-8')
        self.assertIn('ui-foundation/src/iosMain/kotlin', compile_ui)
        self.assertIn('phase 0b: ios host seam', compile_ui)

        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text(encoding='utf-8')
        self.assertIn('presentation.updateVault(state: vaultState())', host)
        self.assertIn('presentation.updateSurface(state: surfaceState(surfaceKey))', host)
        self.assertIn('presentation.updateSurface(state: surfaceState(key))', host)
        self.assertIn('presentation.updateSurface(state: nil)', host)
        self.assertNotIn('presentation.updateVault(vaultState())', host)
        self.assertNotIn('presentation.updateSurface(nil)', host)
        # No surface is constructed in the host any more: the dispatch answers with what the
        # controller built, including its two empty fallbacks.
        self.assertEqual(0, host.count('PortableSurfaceState('))
        self.assertIn('return controller.unsupportedSurface(key: key)', host)

    def test_portable_manual_entry_and_ios_settings_parity(self):
        contract = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortablePresentation.kt').read_text(encoding='utf-8')
        for field in ('val algorithm: String', 'val clearHiddenLabel: Boolean', 'val clearPin: Boolean', 'val clearSshPassword: Boolean'):
            self.assertIn(field, contract)

        dialog = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/SharedManualEntryDialog.kt').read_text(encoding='utf-8')
        for sym in ('PORTABLE_HASH_ALGORITHMS', 'clearHiddenLabel', 'clearPin', 'clearSshPassword', '"SHA1"', '"SHA256"', '"SHA512"'):
            self.assertIn(sym, dialog)

        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text(encoding='utf-8')
        codec = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryDraftCodec.kt').read_text()
        for flag in ('clearHiddenLabel', 'clearPin', 'clearSshPassword'):
            self.assertIn(flag, codec)
        self.assertIn('controller.beginEntry(', host)
        self.assertNotIn('private func saveEditor()', host)
        self.assertIn('SharedPreferences.inspect(', host)
        self.assertIn('store.hideIssuer', host)
        self.assertIn('store.cardLayout', host)

        prefs = (ROOT / 'ios/Sources/OfflineOTPKit/PreferencesSettings.swift').read_text(encoding='utf-8')
        self.assertNotIn('"ui_card_layout"', prefs)
        self.assertNotIn('"ui_hide_issuer"', prefs)
        self.assertNotIn('public static func inspect(', prefs)
        self.assertIn('static func inspect(', (ROOT / 'ios/App/Sources/SharedPreferences.swift').read_text())

    def test_ios_thumbnail_preservation_password_export_dialog_and_card_copy_parity(self):
        draft = (ROOT / 'ios/App/Sources/SharedEntryDraftAdapter.swift').read_text(encoding='utf-8')
        self.assertIn('thumbnailName: String? = nil', draft)
        self.assertIn('overrideThumbnail: String? = nil', draft)

        store = (ROOT / 'ios/App/Sources/VaultStore.swift').read_text(encoding='utf-8')
        self.assertIn('public func setThumbnail(at index: Int, name: String) -> Bool', store)
        self.assertIn('public func passwordExportPlan() -> PasswordExportPlan', store)
        self.assertNotIn('entries.filter { $0.detailsVisible }', store)

        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text(encoding='utf-8')
        for sym in ('copySelect:', 'passwordExport', 'thumbnailEdit', 'thunderbirdConfirm', 'canCopy: canCopy'):
            self.assertIn(sym, host)

        screen = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/PortableVaultScreen.kt').read_text(encoding='utf-8') + card_render_chain()
        self.assertIn('copyable = card.canCopy', screen)
        self.assertIn('account = card.canCopyAccount', screen)
        self.assertIn('password = card.canCopyPassword', screen)
        self.assertNotIn('onCard(card.index, "delete")', screen)
        self.assertIn('detectDragGesturesAfterLongPress(', screen)

        ios_vc = read_portable_surface_chain()
        for shared_dialog in ('SharedEmailEditDialog(', 'SharedEmailPasswordDialog(', 'SharedEmailSettingsDialog('):
            self.assertIn(shared_dialog, ios_vc)
        for email_key in ('"emailEdit"', '"emailPasswordEdit"', '"emailSettingsEdit"'):
            self.assertIn(email_key, host)

        self.assertIn('private var emailSecretsVisible = false', host)
        self.assertIn('fileArrival.cancel()', host)
        self.assertIn('onViewDetails = { onAction("details") }', ios_vc)
        self.assertIn('onExportArchive = { onAction("exportArchive") }', ios_vc)
        self.assertIn("EntryEditorActionPolicy.archiveExport(surface.editing, surface.initial.archiveMode, surface.busy)", ios_vc)
        self.assertIn('command == "archiveExportSelect" || command == "exportArchive"', host)
        self.assertIn('item("qrImageFromTools", words.qrImage)', (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/BackupOverviewProjection.kt').read_text())
        self.assertIn('count = rowValue("count").toIntOrNull(),', ios_vc)

        unlock = (ROOT / 'ios/App/Sources/ComposeUnlockHost.swift').read_text(encoding='utf-8')
        self.assertIn('store.objectWillChange', unlock)
        self.assertIn('onDismiss?()', unlock)
        self.assertIn('self?.dismiss(animated: false)', unlock)

        scanner = (ROOT / 'ios/App/Sources/QrCameraScanner.swift').read_text(encoding='utf-8')
        self.assertIn('controls.viewController(actions: self)', scanner)
        self.assertNotIn('UIButton', scanner)
        self.assertIn('self.dismiss(animated: false)', scanner)

        picker = (ROOT / 'ios/App/Sources/NativeFilePicker.swift').read_text(encoding='utf-8')
        self.assertIn('cleanupPendingExport()', picker)

        self.assertIn('EntryMutationCodec().setCounter(document: document, counter: request.counter)', host)
        self.assertIn('VaultStore.vaultFilename', host)
        self.assertIn('VaultStore.settingsFilename', host)
        self.assertNotIn('"vault.enc"', host)

        main_kt = read_main_activity()
        self.assertIn('.filter { current.isEntryRevealed(it) }', main_kt)

        ios_clip = (ROOT / 'ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/platform/IosClipboard.kt').read_text(encoding='utf-8')
        self.assertIn('UIPasteboardOptionLocalOnly to true', ios_clip)

        prefs_swift = (ROOT / 'ios/Sources/OfflineOTPKit/PreferencesSettings.swift').read_text(encoding='utf-8')
        self.assertNotIn('parseDocument', prefs_swift)
        self.assertNotIn('jsonValue(', prefs_swift)

    def test_shared_vault_bars_ios_backups_tools_dialog_and_cross_platform_uri_import(self):
        shared_components = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/SharedVaultComponents.kt').read_text(encoding='utf-8') + card_render_chain()
        self.assertIn('fun SharedVaultCategoryBar(', shared_components)
        self.assertNotIn('fun SharedVaultTagBar(', shared_components)

        ui_components = (ROOT / 'ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultView.kt').read_text(encoding='utf-8') + card_render_chain()
        self.assertIn('SharedVaultCategoryBar(', ui_components)
        self.assertNotIn('SharedVaultTagBar(', ui_components)
        self.assertNotIn('onCycleTagRule', ui_components)

        portable_screen = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/PortableVaultScreen.kt').read_text(encoding='utf-8') + card_render_chain()
        self.assertIn('SharedVaultCategoryBar(', portable_screen)
        self.assertNotIn('SharedVaultTagBar(', portable_screen)

        ios_vc = read_portable_surface_chain()
        # Settings and backups are the shared page here too, not a sheet that redrew their rows.
        self.assertNotIn('SharedVaultToolsDialog(', ios_vc)
        self.assertIn('PortableSurfaceStack()', ios_vc)
        self.assertIn('VaultWorkspacePage(', ios_vc)
        # The editor has no URI-import switch on any host: the tools menu's Imports group is the one
        # path to the otpauth:// importer, and no surface re-offers it.
        self.assertNotIn('switchToUriImport', ios_vc)
        self.assertNotIn('onSwitchToUriImport', ios_vc)
        self.assertIn("strings.storageDetail", ios_vc)
        wording = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableSurfaceRendererStrings.kt").read_text()
        self.assertIn("private iOS sandbox container", wording)

        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text(encoding='utf-8')
        backup_section = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSettingsSurfaces.kt').read_text()
        self.assertNotIn('PortableRow("backupPassword"', backup_section)
        self.assertNotIn('passwordPromptSurface', host)
        navigation = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableActionNavigation.kt').read_text()
        # The route an editor switch would have used is gone; the importer itself is still a
        # tools row, which opens the URI import surface from the catalogue.
        self.assertNotIn('switchToUriImport', navigation)
        self.assertIn('"qrImageFromTools" -> PortableActionRoute(surface = VaultSurfaceKeys.URI_IMPORT, picker = "qrImage", cancelPayload = true)', navigation)
        self.assertIn('PortableActionNavigation.shared.route(action: command,', host)
        self.assertIn('if route.cancelPayload { payloadImport.cancel() }', host)

        shared_manual = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/SharedManualEntryDialog.kt').read_text(encoding='utf-8')
        self.assertNotIn('onSwitchToUriImport', shared_manual)
        self.assertNotIn('switchToUriImport', shared_manual)
        shared_manual_wording = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/SharedManualEntryStrings.kt').read_text(encoding='utf-8')
        self.assertNotIn('switchToUriImport', shared_manual_wording)

        ui_manual = (ROOT / 'ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ManualEntryDialog.kt').read_text(encoding='utf-8')
        self.assertNotIn('onSwitchToUriImport', ui_manual)

        android_vault = (ROOT / 'ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultView.kt').read_text(encoding='utf-8')
        self.assertNotIn('onOpenUriImport', android_vault)
        self.assertIn("if (!ended && editor === request)", android_vault)

        desktop_main = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text(encoding='utf-8')
        self.assertNotIn('onSwitchToUriImport', desktop_main)
        # Its tools catalogue still carries the row, so the importer is reachable on the desktop.
        self.assertIn('"uriImport"', (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSettingsSurfaces.kt').read_text())

    def test_portable_vault_and_busy_progress_share_geometry_countdown_counter_and_email_details(self):
        busy = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/BusyProgressDialog.kt').read_text(encoding='utf-8')
        self.assertIn('fun BusyProgressDialog(', busy)
        self.assertNotIn('rememberSaveable', busy)
        self.assertNotIn('Clipboard', busy)

        portable = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortablePresentation.kt').read_text(encoding='utf-8')
        for prop in ('val cardVerticalPaddingDp: Int', 'val codeBelowIdentity: Boolean',
                     'val truncatedLabelMaxLines: Int', 'val thumbnailSizeDp: Float',
                     'enum class PortableLabelDisplay', 'val labelDisplayName: String = PortableCardDisplayDefaults.labelDisplay.name',
                     'val showThumbnails: Boolean = PortableCardDisplayDefaults.showThumbnails',
                     'val periodSeconds: Int = OtpTiming.PERIOD_SECONDS', 'val showCountdown: Boolean = true',
                     'val counterLabel: String = ""', 'val isEmail: Boolean = false'):
            self.assertIn(prop, portable)

        appearance = (ROOT / 'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultUiState.kt').read_text(encoding='utf-8')
        self.assertIn('portableLabelDisplay.labelMaxLines(portableLayout)', appearance)
        self.assertIn('portableLabelDisplay.scrollLabels', appearance)
        self.assertIn('portableLayout.codeBelowIdentity', appearance)
        self.assertIn('portableLayout.cardVerticalPaddingDp', appearance)

        screen = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/PortableVaultScreen.kt').read_text(encoding='utf-8') + card_render_chain()
        page = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/SharedVaultPage.kt').read_text(encoding='utf-8')
        self.assertNotIn('SharedVaultFilterHeader(', screen)
        self.assertEqual(1, page.count('SharedVaultFilterHeader('))
        projection_text = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardRenderProjection.kt').read_text()
        self.assertIn('showThumbnail = identity.showThumbnails,', projection_text)
        self.assertIn('showThumbnails = appearance.showThumbnails,', card_render_chain())
        self.assertIn('scrollLabels = state.labelDisplay.scrollLabels', screen)
        self.assertIn('layout.effectiveThumbnailSizeDp(state.customThumbnailSizeDp)', screen)
        self.assertIn('tileSeed = if (identity.fallbackBlankMark && visibleMark.isBlank()) identity.fallbackMark else visibleMark', screen)
        self.assertIn('focusSearchOnStart = state.focusSearchOnStart', screen)
        self.assertIn('countdownEligible = card.hasCode && card.showCountdown && card.secondsLeft > 0', screen)
        self.assertIn('showSecondsText = content.showSecondsText', screen)
        self.assertIn('counterText = card.counterLabel.takeIf { card.revealed && it.isNotEmpty() }', screen)
        self.assertIn('?.let { PortableCardText.counter(strings.counter, it) }', screen)
        projection = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardCommandProjection.kt").read_text()
        self.assertIn('if (facts.email) addCommand(PortableCardCommands.EMAIL_DETAILS', projection)

        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text(encoding='utf-8')
        self.assertIn('showCountdown: showCountdown', host)
        self.assertIn('counterLabel: counterLabel', host)
        self.assertIn('isEmail: entry.kind == .email', host)
        self.assertIn('case "pin", "counter", "details", "emailDetails", "edit", "delete":', host)
        self.assertIn('EntryModalPresentation.shared.handles(action: command)', host)
        self.assertIn('labelDisplayName: store.labelDisplay', host)
        self.assertIn('showThumbnails: store.showThumbnails', host)

        # The tap keys are named once, in the stored-settings vocabulary the batch reads through.
        rules = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultPreferenceSurfaces.kt').read_text(encoding='utf-8') \
            + (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/StoredSettings.kt').read_text(encoding='utf-8')
        for key in ('ui_label_display', 'ui_show_thumbnails', 'ui_label_size_sp',
                    'ui_highlight_token', 'ui_tap_single', 'ui_tap_double'):
            self.assertIn(f'"{key}"', rules)

        self.assertIn('periodSeconds: entry.kind == .motp ? Int32(OtpTiming.shared.motpStepSeconds()) : Int32(max(entry.period, 1)),', host)
        self.assertIn('labelSizeSp: Int32(store.labelSizeSp)', host)
        self.assertIn('highlightExpiringTokens: store.highlightToken', host)
        self.assertIn('tapSingleName: store.tapSingle', host)
        self.assertIn('tapDoubleName: store.tapDouble', host)
        self.assertIn('cameraSupported: true, migrationNotice: store.openMigrationImport?.message,', host)
        self.assertIn('allowAdditional: draft["allowAdditional"] == "true"', host)
        # The row id is schema and stays in the surface; its word is a value a host can translate.
        contract = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
        self.assertIn('info("cameraSupported", text.camera, cameraSupported.toString())',
                      (contract / 'VaultOperationSurfaces.kt').read_text())
        self.assertIn('val camera: String = "Camera"', (contract / 'VaultOperationStrings.kt').read_text())

        ios_vc = read_portable_surface_chain()
        self.assertIn('onScanCamera = if (cameraSupported) { { allowAdditional ->', ios_vc)
        self.assertIn('surfaceActions.change("allowAdditional", if (allowAdditional) "true" else "false")', ios_vc)
        self.assertIn('onAction("qrCamera")', ios_vc)
        self.assertIn('SettingsSurfaceContent(SettingsSurface.CardDisplay(', ios_vc)
        owner = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SettingsSurface.kt').read_text()
        self.assertIn('onSaveSelection = surface::save', owner)
        for field in ('labelSizeSp = PortableTapMode.normalizeLabelSizeSp(',
                      'highlightExpiringTokens = rowValue("highlightToken") != "false"',
                      'tapSingle = PortableTapMode.fromName(rowValue("tapSingle"))',
                      'tapDouble = PortableTapMode.fromName(rowValue("tapDouble"))'):
            self.assertIn(field, ios_vc)
        self.assertIn('onViewDetails = { onAction("details") }', ios_vc)
        self.assertIn("EntryEditorActionPolicy.manualDetails(surface.editing, surface.initial.kind, surface.busy)", ios_vc)
        self.assertIn('customPeriodLabel = card.periodSeconds.takeIf { card.hasCustomPeriod }', screen)
        self.assertIn('.let(strings.customPeriod)', screen)
        self.assertNotIn('customPeriodLabel = card.customPeriodLabel.ifEmpty { null }', screen)
        self.assertIn('labelSizeSp = state.labelSizeSp.takeIf { it > 0 }', screen)
        self.assertIn('SharedVaultGlobalProgressBar(', screen)
        self.assertIn('"ui_hide_global_timeout"', rules)
        self.assertIn('"ui_tap_to_reveal_timeout"', rules)
        self.assertIn('hideGlobalTimeout: store.hideGlobalTimeout', host)
        self.assertIn('store.expireRevealedEntries(now: now, held: openEntryIndex)', host)
        # No token-usage notice is reachable: the sort menu that raised it was deleted.
        self.assertNotIn("usedTokensNotice", host)

    def test_shared_vector_brand_artwork_and_portable_preferences_parity(self):
        project_yml = (ROOT / 'ios/project.yml').read_text(encoding='utf-8')
        self.assertIn('path: ../app/src/main/res/drawable', project_yml)
        self.assertIn('"thumb_*.xml"', project_yml)

        vector_doc = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableVectorDocument.kt').read_text(encoding='utf-8')
        self.assertIn('class PortableVectorDocument(', vector_doc)
        self.assertIn('fun parse(xml: String): PortableVectorDocument?', vector_doc)

        shared_vec = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/SharedVectorArtwork.kt').read_text(encoding='utf-8')
        self.assertIn('class BundledVectorVaultArtwork', shared_vec)
        self.assertIn('fun SharedVectorBadge(', shared_vec)

        ios_vc = read_portable_surface_chain()
        self.assertIn('fun registerArtworkXmlLoader(', ios_vc)
        self.assertIn('BundledVectorVaultArtwork(loader)', ios_vc)
        self.assertIn('artwork = artwork', ios_vc)

        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text(encoding='utf-8')
        self.assertIn('presentation.registerArtworkXmlLoader', host)
        self.assertIn('customThumbnailSizeDp: Int32(store.thumbnailSizeDp)', host)
        self.assertIn('focusSearchOnStart: store.focusSearchOnStart', host)
        self.assertIn('relockOnBackground', host)
        self.assertIn('case "hideIssuer", "backupTimestamp":', host)
        self.assertIn('PreferenceTogglePresentation.shared.plan(action: command, currentValue: current)', host)

        app_root = (ROOT / 'ios/App/Sources/AppRootViewController.swift').read_text(encoding='utf-8')
        self.assertIn('UIScene.didEnterBackgroundNotification', app_root)
        self.assertIn('store.relockOnBackground', app_root)

        compose_main = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text(encoding='utf-8')
        self.assertIn('pageNavigation.openAbout()', compose_main)
        self.assertIn('about = { back -> SettingsSurface.AboutPage(', compose_main)
        self.assertIn('windowIconified', compose_main)
        self.assertIn('toggleBackupTimestamp', compose_main)

        core_prefs = (ROOT / 'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PreferencesExport.kt').read_text(encoding='utf-8')
        ios_prefs = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/IosPreferencesCodec.kt').read_text(encoding='utf-8')
        for key in ('"ui_thumbnail_size_dp"', '"ui_focus_search_on_start"',
                    '"ui_relock_background"'):
            self.assertIn(key, core_prefs)
            self.assertIn(key, ios_prefs)
        # `ui_backup_append_date_time` is no longer restated in the iPhone kit (nothing in `ios/`
        # read it); the shared catalog still knows it for the desktop's export.
        self.assertIn('"ui_backup_append_date_time"', core_prefs)

    def test_unified_vault_tools_bar_hideable_notice_and_tabbed_about_libraries_parity(self):
        portable_screen = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/PortableVaultScreen.kt').read_text(encoding='utf-8') + card_render_chain()
        # The band is gone: the catalogue is the header's overflow dialog, opened from the title
        # row and gated on there being any non-empty group.
        self.assertNotIn('SharedVaultToolsBar(', portable_screen)
        self.assertIn('toolGroups = state.toolGroups', portable_screen)
        self.assertIn('toolsLabel = strings.tools', portable_screen)
        screen_file = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/SharedVaultScreenContent.kt').read_text()
        self.assertIn('val menuGroups = remember(toolGroups) { toolGroups.filter { it.items.isNotEmpty() } }', screen_file)
        self.assertIn('if (menuGroups.isNotEmpty()) {', screen_file)

        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text(encoding='utf-8')
        self.assertIn('toolGroups: settingsSurfaces.toolGroups(state: settingsSnapshot()', host)
        self.assertIn('_ = surfaceAction(action)', host)
        controller = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableVaultController.kt').read_text()
        # The hideable notice and its "don't show again" decision are gone with the sort menu; the
        # controller no longer offers a notice or a remembered answer for one.
        self.assertNotIn('usedTokensNotice', controller)

        desktop_main = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text(encoding='utf-8')
        self.assertNotIn('usedTokensHideForever', desktop_main)
        self.assertNotIn('showUsedTokensNotice', desktop_main)

        about_dialog = (COMMON / 'com/fairuniversal/offlineotp/ui/vault/AboutDialog.kt').read_text(encoding='utf-8')
        self.assertIn('SharedVaultTab(label = strings.aboutTab', about_dialog)
        self.assertIn('SharedVaultTab(label = strings.librariesTab', about_dialog)
        # No default catalog exists any more: every host must pass its own build's list.
        self.assertNotIn('PortableLibraryCatalog', about_dialog)
        self.assertIn('libraries: List<PortableLibraryNotice>,', about_dialog)

    def test_ios_and_portable_foundation_support_website_password_creation_and_mode_switching(self):
        bridge = read_portable_surface_chain()
        self.assertIn('"passwordCreate" -> EntryEditorSurfaceContent(EntryEditorSurface.Password(', bridge)
        self.assertIn('onAction("switchToPasswordEditor")', bridge)
        self.assertIn('onAction("switchToManualEditor")', bridge)

        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text(encoding='utf-8')
        self.assertIn('let category = store.category.rawValue', host)
        self.assertIn('EntryEditorRouting.shared.creation(category: category)', host)
        self.assertIn('case .password: openPasswordCreator()', host)
        self.assertIn('private func submitPasswordEntry() -> String?', host)
        self.assertIn('store.addPasswordEntry(', host)

        csv = (ROOT / 'ios/Sources/OfflineOTPKit/PasswordCsvExport.swift').read_text(encoding='utf-8')
        self.assertNotIn('public static func create(', csv)
        codec = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/PasswordEntryCodec.kt').read_text()
        self.assertIn('fun create(', codec)
        self.assertIn('MISSING_IDENTITY', codec)
