"""Guards for the iOS app shell: project definition, palette, and the promise to stay offline.

The shell is the first place an OfflineOTP client draws a code, so the things worth pinning are the
ones that would silently diverge from the other clients: the colour tokens, the minimum password
length, the fact that nothing in the app talks to a network, and the shape of the build (an unsigned
Release device app).
"""
import json
import re
import plistlib
import subprocess
import sys
import unittest
from pathlib import Path

import yaml
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
IOS = ROOT / "ios"
APP = IOS / "App"
SOURCES = APP / "Sources"
APP_TESTS = APP / "Tests"
PALETTE = (ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/platform/IosHostPalette.kt").read_text(encoding="utf-8")
KIT = IOS / "Sources/OfflineOTPKit"
UTILITIES = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities"
ANDROID_VALUES = ROOT / "app/src/main/res/values"
WORKFLOW = (ROOT / ".github/workflows/ios.yml").read_text(encoding="utf-8")
CONTRACT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"


def app_sources():
    return {path.name: path.read_text(encoding="utf-8") for path in SOURCES.glob("*.swift")}


def contract_wording():
    """The controller and the value it now reads its messages from.

    R10 moved every host-visible sentence out of `PortableVaultController` into
    `VaultControllerStrings`, so a guard about what a person reads has to look at both: the code that
    chooses the message, and the value that holds its words.
    """
    return ((CONTRACT / "PortableVaultController.kt").read_text(encoding="utf-8")
            + (CONTRACT / "VaultControllerStrings.kt").read_text(encoding="utf-8"))


def swift_names(name):
    return re.sub(r"_([a-z])", lambda match: match.group(1).upper(), name)


# Chunk 9: assertions follow adapters into the sole portable card/list renderer.
def card_render_chain():
    return "\n".join((ROOT / path).read_text() for path in (
        "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultCardPresentation.kt",
        "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCardPresentation.kt",
        "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardCommandProjection.kt",
        "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/CardCommandStrings.kt",
        "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardRenderProjection.kt",
        "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardCodeProjection.kt",
        "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultRenderContract.kt",
        "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultRenderer.kt",
        "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultScreenContent.kt"))


class IosAppTest(unittest.TestCase):
    def test_the_project_is_defined_as_yaml_and_generated_not_committed(self):
        project = yaml.safe_load((IOS / "project.yml").read_text(encoding="utf-8"))
        target = project["targets"]["OfflineOTP"]
        self.assertEqual("application", target["type"])
        self.assertEqual("iOS", target["platform"])
        # The app is a client of the shared format layer, not a copy of it.
        self.assertEqual(
            [{"framework": "Frameworks/OfflineOTPPresentation.xcframework", "embed": False},
             {"package": "OfflineOTPKit", "product": "OfflineOTPKit"},
             {"package": "YubiKit", "product": "YubiKit"}, {"package": "SwiftLog", "product": "Logging"}], target["dependencies"])
        self.assertIn("OfflineOTPKit", project["packages"])
        self.assertEqual(".", project["packages"]["OfflineOTPKit"]["path"])
        # One shared scheme drives both the build and the app's unit tests.
        self.assertEqual(["OfflineOTPAppTests"], target["scheme"]["testTargets"])
        self.assertEqual("bundle.unit-test",
                         project["targets"]["OfflineOTPAppTests"]["type"])
        # The generated project is not part of the repository.
        gitignore = (ROOT / ".gitignore").read_text(encoding="utf-8")
        self.assertIn("ios/OfflineOTP.xcodeproj/", gitignore)
        self.assertIn("ios/App/Info.plist", gitignore)
        self.assertFalse((IOS / "OfflineOTP.xcodeproj").exists(),
                         "a generated project was committed")

    def test_every_shared_package_test_reaches_the_app_test_target(self):
        """A test file no target compiles is a test nothing runs.

        `ios/Tests/OfflineOTPKitTests` holds legacy Swift-package tests that the app-test target
        compiles by an explicit file list. Keep that list aligned with the tests on disk; the
        optional simulator workflow still needs a successful native run.
        """
        project = yaml.safe_load((IOS / "project.yml").read_text(encoding="utf-8"))
        listed = {source["path"] for source in project["targets"]["OfflineOTPAppTests"]["sources"]}
        on_disk = {f"Tests/OfflineOTPKitTests/{path.name}"
                   for path in (IOS / "Tests/OfflineOTPKitTests").glob("*.swift")}
        self.assertEqual([], sorted(on_disk - listed), "a test file is in no target")
        self.assertEqual([], sorted(listed - on_disk - {
            "App/Tests",
            "../corpus/golden",
            "Tests/OfflineOTPKitTests/Fixtures",
            "../corpus/golden/portable-entry-metadata.json",
            "../corpus/golden/portable-entry-documents.json",
            "../corpus/golden/portable-vault-protocol.json",
            "../corpus/golden/vault-container.json",
        }), "the target names a file that is not there")
        for path in listed:
            self.assertTrue((IOS / path).exists(), path)

    def test_app_tests_declare_the_modules_they_import(self):
        project = yaml.safe_load((IOS / "project.yml").read_text(encoding="utf-8"))
        dependencies = project["targets"]["OfflineOTPAppTests"]["dependencies"]
        # Test sources import these modules directly; do not rely on the host app's link settings.
        for dependency in (
            {"target": "OfflineOTP"},
            {"framework": "Frameworks/OfflineOTPPresentation.xcframework", "embed": False},
            {"package": "OfflineOTPKit", "product": "OfflineOTPKit"},
            {"package": "YubiKit", "product": "YubiKit"},
        ):
            self.assertIn(dependency, dependencies)

    def test_app_hosted_golden_fixtures_are_folder_resources(self):
        project = yaml.safe_load((IOS / "project.yml").read_text(encoding="utf-8"))
        sources = project["targets"]["OfflineOTPAppTests"]["sources"]
        for path in ("../corpus/golden", "Tests/OfflineOTPKitTests/Fixtures"):
            self.assertIn({"path": path, "type": "folder", "buildPhase": "resources"}, sources)
        corpus = (IOS / "Tests/OfflineOTPKitTests/GoldenCorpus.swift").read_text(encoding="utf-8")
        self.assertIn('Bundle(for: GoldenCorpusBundleAnchor.self).resourceURL', corpus)
        self.assertIn('try bundleDirectory("golden")', corpus)
        self.assertIn('try bundleDirectory("Fixtures")', corpus)
        test = (IOS / "App/Tests/SharedGoldenCorpusTests.swift").read_text(encoding="utf-8")
        self.assertIn('GoldenCorpus.goldenText("MANIFEST.sha256")', test)
        self.assertIn('SHA256.hash(data: bytes)', test)

    def test_hardware_oath_has_explicit_transports_and_guarded_calculation(self):
        project = yaml.safe_load((IOS / "project.yml").read_text(encoding="utf-8"))
        sdk = project["packages"]["YubiKit"]
        self.assertEqual("https://github.com/Yubico/yubikit-swift.git", sdk["url"])
        self.assertEqual("03fe66d15b6e863e87a44c7a263b7bffedda9d79", sdk["revision"])
        target = project["targets"]["OfflineOTP"]
        self.assertEqual(["TAG"], target["entitlements"]["properties"]["com.apple.developer.nfc.readersession.formats"])
        info = plistlib.loads((APP / "Info.base.plist").read_bytes())
        self.assertEqual(["A0000005272101", "A0000006472F0001"], info["com.apple.developer.nfc.readersession.iso7816.select-identifiers"])
        self.assertIn("NFCReaderUsageDescription", info)
        reader = app_sources()["HardwareOathReader.swift"]
        native = app_sources()["HardwareNativeOperation.swift"]
        for marker in ["NFCTagReaderSession.readingAvailable", "TKSmartCardSlotManager.default", "NFCSmartCardConnection.makeConnection()",
                       "USBSmartCardConnection.makeConnection()", "self.epoch == id", "Task.checkCancellation()", "timeoutSeconds: TimeInterval = 30",
                       "SwiftLogNoOpLogHandler"]:
            self.assertIn(marker, native)
        self.assertIn("session.listCredentials()", reader)
        for command in ["calculateAll", "session.put(", "session.delete(", "session.reset(", "session.setPassword("]:
            self.assertNotIn(command, reader)
        host = app_sources()["ComposeVaultHost.swift"]
        self.assertIn('case "hardwareNFC", "hardwareUSB":', host)
        self.assertIn("self.store.generation == generation", host)
        self.assertIn("session.unlock(password: password)", reader)
        self.assertIn("account?.credential.deviceId == deviceID", reader)
        self.assertIn("OathOperationPolicy().uniqueMatch(selected: selected.identity", reader)
        self.assertEqual(1, reader.count("session.calculateCredentialCode("))
        self.assertIn("allowCounterAdvance", reader)
        self.assertIn("code.validTo", reader)
        self.assertIn('draft["hardwareCounterConsent"] = "false"', host)
        self.assertIn('draft.removeValue(forKey: "hardwarePassword")', host)
        self.assertIn("hardwareCodeExpiry", host)

    def test_hardware_transport_capabilities_are_separate_and_native_dependencies_are_noticed(self):
        dialog = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/HardwareTransportDialog.kt").read_text()
        self.assertIn("strings.useNfc, enabled = !busy && nfcAvailable", dialog)
        self.assertIn("strings.useUsb, enabled = !busy && usbAvailable", dialog)
        self.assertIn("if (busy || (if (usb) !usbAvailable else !nfcAvailable)) return", dialog)
        host = app_sources()["ComposeUnlockHost.swift"]
        self.assertIn("nfcAvailable: HardwareNativeOperation.supportsNFC", host)
        self.assertIn("usbAvailable: HardwareNativeOperation.supportsUSBC", host)
        vault = app_sources()["ComposeVaultHost.swift"]
        # Enrollment is the contract's surface now: the two transport rows and their capability gates
        # are built there, and the host supplies only the flags its own reader reports.
        hardware = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/"
                           "VaultHardwareSurfaces.kt").read_text()
        for action, word, capability in [("hardwareEnrollNFC", "enrollNfc", "supportedNfc"),
                                         ("hardwareEnrollUSB", "enrollUsb", "supportedUsb")]:
            self.assertIn(f'PortableRow("{action}", text.{word}, enabled = enabled && summary.{capability})',
                          hardware)
        self.assertIn("summary.supportedNfc = HardwareNativeOperation.supportsNFC", vault)
        self.assertIn("summary.supportedUsb = HardwareNativeOperation.supportsUSBC", vault)
        # Copying a seed is the contract's surface too now; the transport rows live beside these.
        for action, word, capability in [("hardwareSeedNFC", "seedNfc", "supportedNfc"),
                                         ("hardwareSeedUSB", "seedUsb", "supportedUsb")]:
            self.assertIn(f'PortableRow("{action}", text.{word}, enabled = enabled && summary.{capability})', hardware)
        shared_copy = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwareSurface.kt").read_text()
        self.assertIn('HardwareInteractionPolicy.canCopy(busy, true, consent,', shared_copy)
        # The iPhone's About list is generated into AboutLibraries.kt from shared/about/libraries.json,
        # so it records exactly what this build links (YubiKit Swift pinned by commit, SwiftLog 1.17.2).
        catalog = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AboutLibraries.kt").read_text()
        self.assertIn("Yubico YubiKit Swift (revision 03fe66d1)", catalog)
        self.assertIn("Apple SwiftLog 1.17.2 (revision c7413d96)", catalog)
        self.assertIn("ios/project.yml", (ROOT / "scripts/tests/test_about_libraries.py").read_text())

    def test_background_fences_queued_backup_restore_and_authentication_actions(self):
        host = app_sources()["ComposeVaultHost.swift"]
        self.assertIn("foreground = false", host)
        self.assertIn("selector: #selector(backgroundSensitiveOperations)", host)
        self.assertIn("selector: #selector(resumeSensitiveOperations)", host)
        self.assertIn("permitted: active && foreground && store.isUnlocked", host)
        self.assertIn("automaticResume.restore(port: self)", host)
        common = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableAutomaticBackupResumeController.kt").read_text()
        self.assertIn("context.permitted && !context.enabled", common)
        self.assertIn("self.foreground, self.store.isUnlocked", host)
        unlock = app_sources()["ComposeUnlockHost.swift"]
        self.assertIn("foreground = false; store.cancelPendingUnlock(); hardwareCancel()", unlock)
        self.assertGreaterEqual(unlock.count("guard foreground else { return }"), 8)
        native = app_sources()["HardwareNativeOperation.swift"]
        self.assertIn("defer { dispose(&result) }", native)
        self.assertLess(native.index("defer { dispose(&result) }"), native.index("completion(.success(result))"))
        fido = app_sources()["HardwareFidoReader.swift"]
        self.assertIn("pendingKey?.clear(); pendingKey = nil; native.cancel()", fido)
        self.assertIn("guard var key = material.take() else { throw CancellationError() }", fido)
        self.assertIn("vaultKey: key)", fido)
        self.assertNotIn("prf: prf, vaultKey: vaultKey)", fido)

    def test_lock_screen_enrolment_reaches_the_store_after_the_password_opens(self):
        """Chunk C15: the shared lock screen's biometric-enrolment checkbox travels
        `UnlockActions.unlock/create` into this host. Pin both the exported signatures
        (a drift here is a macOS compile error no sandbox gate sees) and the enrolment
        happening only after the store reports the vault unlocked."""
        unlock = app_sources()["ComposeUnlockHost.swift"]
        self.assertIn("func unlock(password: String, enrollBiometric: Bool)", unlock)
        self.assertIn("func create(password: String, confirmation: String, enrollBiometric: Bool)", unlock)
        self.assertEqual(2, unlock.count("if enrollBiometric, store.isUnlocked {"))
        self.assertEqual(2, unlock.count("store.enableBiometricUnlock(password: password)"))
        self.assertIn('biometricEnrollAvailable: store.biometry.isAvailable && !store.biometricUnlockEnabled', unlock)

    def test_hardware_seed_export_is_explicit_bounded_and_never_retries_or_overwrites(self):
        writer = app_sources()["HardwareOathWriter.swift"]
        self.assertEqual(1, writer.count("session.addCredential(template:"))
        self.assertLess(writer.index("session.listCredentials()"), writer.index("session.addCredential(template:"))
        self.assertIn("!credentials.contains(where: { $0.id == id })", writer)
        self.assertIn("template.identifier == names.identifier", writer)
        self.assertIn("Task.checkCancellation() // No retry", writer)
        self.assertNotIn("session.calculateCredentialCode", writer)
        self.assertNotIn("session.deleteCredential", writer)
        self.assertIn("seed[index] = 0", writer)
        host = app_sources()["ComposeVaultHost.swift"]
        for marker in ['case "hardwareSeedNFC", "hardwareSeedUSB":',
                       'draft["hardwareSeedConsent"] == "true"',
                       'draft["hardwareSeedConsent"] = "false"',
                       'draft.removeValue(forKey: "hardwareSeedPassword")',
                       'store.entries[index].compact() == hardwareCopyFields',
                       'hardwareWriter.cancel()', 'self.store.generation == generation']:
            self.assertIn(marker, host)
        self.assertFalse((KIT / "HardwareOathCopyPolicy.swift").exists())
        policy = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/OathCopyPolicy.kt").read_text()
        for marker in ["Int.MAX_VALUE.toLong()", "digits !in 6..8", "OathRenamePolicy().names", 'kind != "TOTP" && kind != "HOTP"']:
            self.assertIn(marker, policy)
        self.assertIn("OathCopyPolicy().names(", writer)
        self.assertEqual(2, host.count("OathCopyPolicy().names("))

    def test_native_file_reader_owns_revocable_scopes_and_dispatches_identity_bound_results(self):
        sources = app_sources()
        self.assertNotIn("NativeFileReader.swift", sources)
        reader = (ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/platform/IosFileReader.kt").read_text()
        for marker in ["dispatch_queue_create", "work !== task", "task.cancel()", "stopAccessingSecurityScopedResource", "storage.fill(0)", "close(fd)", "count > maxBytes"]:
            self.assertIn(marker, reader)
        root = sources["AppRootViewController.swift"]
        self.assertIn("filePicker.cancel(); fileReader.cancel()", root)
        self.assertIn("self.nativeEpoch == epoch, self.store.generation == generation", root)
        self.assertNotIn("startAccessingSecurityScopedResource", root)

    def test_automatic_backup_form_navigation_releases_private_not_public_inputs(self):
        host = app_sources()["ComposeVaultHost.swift"]
        helper = host.split("private func clearAutomaticBackupDraftSecrets()")[1].split("private func openSurface")[0]
        self.assertIn('controller.clearBackupCredentials()', helper)
        controller = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableVaultController.kt').read_text()
        self.assertIn('draft = draft - setOf("automaticPassword", "automaticConfirmation")', controller)
        self.assertNotIn("automaticRecipientKeys = []", helper)
        self.assertIn('if cleanup.clearBackupSecrets { clearAutomaticBackupDraftSecrets() }', host)
        configure = host.split("private func configureAutomaticBackups")[1].split("func selectedAutomaticBackupFolder")[0]
        self.assertNotIn('draft["automaticOpenPgp"]', configure)


    def test_card_display_form_commits_once_before_publishing_on_both_native_hosts(self):
        sources = app_sources()
        action = sources["ComposeVaultHost.swift"].split("private func submitPreferences()", 1)[1].split("private func exportSshBossSelection()", 1)[0]
        self.assertIn("CardDisplaySubmission.shared.submit(controller: controller, port: port)", action)
        self.assertIn("try store.persistCardDisplaySettings(values)", sources["SharedCardDisplayPort.swift"])
        self.assertNotIn("store.setCardLayout", action)
        controller = contract_wording()
        self.assertIn("No changes were applied", controller)
        self.assertIn('guard completion.accepted', action)
        store = sources["VaultStore.swift"]
        batch = store.split("public func persistCardDisplaySettings")[1].split("/// Persists the pair")[0]
        self.assertIn("persistPreferenceBatch(batch)", batch)
        self.assertIn("writeBatch(changes)", store.split("private func persistPreferenceBatch")[1].split("/// Publish only")[0])
        self.assertNotIn("reloadInactivityLock()", batch)
        card_action = action.split('if surfaceKey == "cardLayout"', 1)[1].split('guard let request', 1)[0]
        self.assertLess(card_action.index("guard completion.accepted"), card_action.index("store.reloadInactivityLock()"))
        self.assertIn("VaultPreferenceSurfaces().cardPreferenceBatch(draft: draft)", batch)
        self.assertIn("SharedPreferences.nativeValues(batch)", store)
        rules = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultPreferenceSurfaces.kt").read_text()
        self.assertIn('changes[field] !in setOf("true", "false")', rules)
        desktop = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control"
        self.assertIn("settings.putAll(mapOf(", (desktop / "VaultController.kt").read_text())
        self.assertIn("override fun persist(selection: PortableCardDisplaySelection) = authorized() && writeSelection(selection)", (desktop / "DesktopLayoutSettings.kt").read_text())
        # The host binds the controller once through the shared factory; the factory owns the list.
        self.assertIn("controller::trySaveCardDisplaySelection",
                      (desktop / "DesktopLayoutSettings.kt").read_text())
        host = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
        self.assertIn("DesktopLayoutSettings.from(vault, controller)", host.read_text())

    def test_preferences_import_uses_throwing_atomic_batch_and_publishes_cache_after_disk(self):
        codec = (KIT / "PreferencesSettings.swift").read_text()
        self.assertIn("public protocol AtomicSettingsPort: SettingsPort", codec)
        self.assertIn("try port.writeBatch(nativeValues(ready.values))", (SOURCES / "SharedPreferences.swift").read_text())
        store = (SOURCES / "SharedPropertyListSettings.swift").read_text()
        self.assertIn("try engine.merge(changes: changes)", store)
        self.assertNotIn("PropertyListSerialization", store)
        common = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VerifiedSettingsStore.kt").read_text()
        self.assertLess(common.index("file.writeAtomic(bytes)"), common.index("values = canonical.toMap()"))
        self.assertIn("readback.contentEquals(bytes)", common)
        host = app_sources()["VaultStore.swift"]
        self.assertIn("PreferencesExport.AtomicSettingsPort", host)
        self.assertIn("try settings.mergeAtomic(changes)", host)
        controller = contract_wording()
        self.assertIn("No settings were imported", controller)
        self.assertIn('controller.completePreferences(', app_sources()["ComposeVaultHost.swift"])

    def test_native_file_results_are_picker_session_surface_bound_and_reads_are_stream_bounded(self):
        sources = app_sources()
        picker = sources["NativeFilePicker.swift"]
        self.assertEqual(2, picker.count("guard controller === activePicker else { return }"))
        self.assertIn("prior?.delegate = nil", picker)
        self.assertIn('"OfflineOTP-export-" + UUID().uuidString', picker)
        self.assertIn(".posixPermissions: 0o700", picker)
        self.assertIn(".completeFileProtection", picker)
        self.assertIn("deinit { cleanupPendingExport() }", picker)
        root = sources["AppRootViewController.swift"]
        self.assertIn("foreground = false; nativeEpoch = UUID(); filePicker.cancel()", root)
        self.assertGreaterEqual(root.count("coordinator.acceptsNativeResult(request)"), 6)
        self.assertIn("fileReader.start(url: url, maxBytes: PortableInputLimits.shared.maxDocumentBytes)", root)
        self.assertIn("IosFileReader()", root)
        self.assertNotIn("Data(contentsOf: url)", root)
        host = sources["ComposeVaultHost.swift"]
        self.assertIn("nativeRequestID == request", host)
        self.assertGreaterEqual(host.count("nativeRequestID = UUID()"), 4)

    def test_automatic_backup_forms_display_restored_destination_interval_and_retention_without_passwords(self):
        host = app_sources()["ComposeVaultHost.swift"]
        common = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableAutomaticBackupSettings.kt").read_text()
        self.assertIn('info("automaticActiveFolder", text.destination', common)
        self.assertIn('info("automaticActivePolicy", text.policy, text.intervalValue(state.minutes, state.keep)', common)
        backup_wording = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/'
                                 'PortableAutomaticBackupStrings.kt').read_text()
        self.assertIn('val destination: String = "Destination folder"', backup_wording)
        self.assertIn('val policy: String = "Periodic interval / retention"', backup_wording)
        self.assertIn("automaticFolder = destination; automaticMinutes = minutes; automaticKeep = keep", host)
        self.assertIn('draft["automaticMinutes"] ?: state.minutes.toString()', common)
        self.assertIn('controller.automaticBackupSurface(state:', host)
        compose = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        self.assertIn("automaticBackupFolder = loaded.folder", compose)
        self.assertIn("automaticBackupMinutes = loaded.minutes", compose)
        self.assertIn("automaticBackupRetention = loaded.keep", compose)
        self.assertIn("initialFolder = automaticBackupFolder", compose)
        self.assertIn("initialMinutes = automaticBackupMinutes, initialRetention = automaticBackupRetention", compose)
        dialog = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AutomaticBackupDialog.kt").read_text()
        self.assertIn("Text(strings.destinationLine(initialFolder))", dialog)
        wording = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AutomaticBackupDialogStrings.kt").read_text()
        self.assertIn('"Destination: $folder"', wording)
        self.assertIn('var password by remember(inputKey) { mutableStateOf("") }', dialog)
        self.assertIn('var confirmation by remember(inputKey) { mutableStateOf("") }', dialog)

    def test_automatic_backups_follow_successful_saves_and_revoke_queued_inputs(self):
        host = app_sources()["ComposeVaultHost.swift"]
        self.assertIn("store.$persistedRevision.dropFirst().map", host)
        self.assertIn("generation == self.store.generation", host)
        self.assertIn("self.automaticBackup.vaultChanged()", host)
        self.assertIn("backupChanges?.cancel()", host)
        self.assertNotIn("SessionAutomaticBackup.swift", app_sources())
        backup = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/AutomaticBackupSession.kt').read_text()
        for marker in ['fun vaultChanged()', 'runtime.changed(', 'runtime.complete(', 'payload = null', 'task.take()', 'timerEpoch === epoch']:
            self.assertIn(marker, backup)
        desktop = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopAutomaticBackup.kt").read_text()
        for marker in ["fun vaultChanged() = session.vaultChanged()", "AutomaticBackupSession(", "session.disable()", "scheduler.postDelayed(callback, delayMillis)"]:
            self.assertIn(marker, desktop)
        compose = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        self.assertIn("controller.persistedRevision", compose)
        self.assertIn("automaticBackup.vaultChanged()", compose)

    def test_automatic_backups_use_session_credentials_and_scoped_native_folder_selection(self):
        sources = app_sources()
        backup = (ROOT / 'shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosSessionAutomaticBackup.kt').read_text()
        for marker in ['AutomaticBackupSession(', 'IosBackupLocation().lease(directory)', 'lease.close()', 'IosCoordinatedAutomaticBackup().write(']:
            self.assertIn(marker, backup)
        self.assertNotIn('UserDefaults', backup)
        self.assertNotIn('setString', backup)
        host = sources["ComposeVaultHost.swift"]
        self.assertIn('case "automaticEnable":', host)
        self.assertIn('controller.beginAutomaticBackup(', host)
        self.assertIn('request.takePassword()', host)
        self.assertIn('controller.completeAutomaticBackup(', host)
        self.assertIn("UIScene.didEnterBackgroundNotification", host)
        self.assertIn("toast: automaticBackup.failed ? automaticBackup.message : toast", host)
        self.assertIn("automaticBackup.dismissNotice()", host)
        root = sources["AppRootViewController.swift"]
        self.assertIn("self.store.generation == generation", root)
        self.assertIn("coordinator.selectedAutomaticBackupFolder(folder)", root)
        self.assertIn("forOpeningContentTypes: [.folder], asCopy: false", sources["NativeFilePicker.swift"])

    def test_hardware_unlock_format_is_shared_but_not_exposed_as_fake_prf_transport(self):
        """One implementation of the envelope bytes, in `:shared-domain`, on every build.

        The kit's Swift copy — and the app's explicit Swift-crypto argument to it — are deleted;
        `SharedHardwareUnlockEnvelope` is a byte bridge carrying no magic, no bounds and no
        derivation of its own, so there is nothing left that could disagree with the JVM face.
        """
        self.assertFalse((IOS / "Sources/OfflineOTPKit/HardwareUnlockEnvelope.swift").exists())
        codec = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain"
                        "/HardwareUnlockEnvelopeCodec.kt").read_text()
        self.assertIn('"OfflineOTP hardware unlock key v1"', codec)
        self.assertIn("engine.seal(vaultKey, wrappingKey, nonce, header)", codec)
        self.assertIn("83 bytes minimum, 1122 maximum", codec)
        bridge = app_sources()["SharedHardwareUnlockEnvelope.swift"]
        self.assertNotIn("0x4f", bridge)
        self.assertNotIn('"OfflineOTP hardware unlock key v1"', bridge)
        facade = (ROOT / "shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain"
                         "/IosHardwareUnlockEnvelope.kt").read_text()
        self.assertIn("HardwareUnlockEnvelopeCodec(VaultCryptoEngine(AppleVaultCryptoPrimitives()))", facade)
        self.assertNotIn("HardwareUnlockEnvelope.open", app_sources()["HardwareOathReader.swift"])
        # The independent golden vectors are read by the shared implementation's own test and by
        # the app test that drives the bridge; a fixture nobody reads would prove nothing.
        self.assertTrue((ROOT / "corpus/golden/hardware-unlock-envelope.json").is_file())
        shared = (ROOT / "shared-domain/src/desktopTest/kotlin/com/fairuniversal/offlineotp/domain"
                         "/HardwareUnlockEnvelopeCodecTest.kt").read_text()
        self.assertIn("hardware-unlock-envelope.json", shared)
        tests = (IOS / "Tests/OfflineOTPKitTests").glob("*Tests.swift")
        self.assertTrue(any("hardware-unlock-envelope.json" in path.read_text() for path in tests))
        self.assertTrue((ROOT / "corpus/golden/automatic-backup-options.json").is_file())
        common = (ROOT / "shared-domain/src/commonTest").rglob("*.kt")
        self.assertTrue(any("automatic-backup-options.json" in path.read_text() for path in common))

    def test_the_project_format_is_one_the_runner_can_open(self):
        """The project has to open on the runner's Xcode, and on older ones.

        The image is `macos-26` (arm64, Xcode 26.6). `macos-14` was the first Apple silicon image, but
        its arm64 configuration stopped starting: jobs were cancelled before their first step with
        "The configuration 'macos-14-arm64-us-default' is not supported". The format pin is kept at
        `xcode15_3` on purpose — it is the oldest format XcodeGen can write that still carries
        everything this project needs, so an Xcode 15 machine can open it too.
        """
        project = yaml.safe_load((IOS / "project.yml").read_text(encoding="utf-8"))
        options = project["options"]
        self.assertEqual("xcode15_3", options["projectFormat"])
        self.assertEqual("26.6", options["xcodeVersion"])
        workflow = WORKFLOW
        # An arm64 image: the app target is built for the same architecture the artifacts ship.
        self.assertIn("macos-26", workflow)
        self.assertNotIn("runs-on: macos-14", workflow,
                         "the macos-14 arm64 configuration does not start; see the workflow comment")
        # The move, and the verified architecture, are written down where the pin is.
        self.assertIn("uname -m", workflow)
        self.assertIn("arm64", workflow)
        # A comment has to say why, or the pin looks arbitrary and gets bumped.
        self.assertIn("bump it only together with the runner image", (IOS / "project.yml").read_text(
            encoding="utf-8"))

    def test_the_deployment_target_matches_the_package_and_the_plan(self):
        project = yaml.safe_load((IOS / "project.yml").read_text(encoding="utf-8"))
        self.assertEqual("17.0", project["options"]["deploymentTarget"]["iOS"])
        self.assertEqual("17.0", project["settings"]["base"]["IPHONEOS_DEPLOYMENT_TARGET"])
        package = (IOS / "Package.swift").read_text(encoding="utf-8")
        self.assertIn(".iOS(.v17)", package)

    def test_the_app_is_a_single_uikit_entry_point(self):
        sources = app_sources()
        self.assertIn("@main", sources["AppDelegate.swift"])
        self.assertIn("UIApplicationDelegate", sources["AppDelegate.swift"])
        self.assertIn("AppRootViewController()", sources["AppDelegate.swift"])
        self.assertNotIn("import SwiftUI", sources["AppDelegate.swift"])
        self.assertIn("UIViewController", sources["AppRootViewController.swift"])
        self.assertIn("VaultComposeViewController(", sources["AppRootViewController.swift"])
        self.assertIn("UnlockComposeViewController(", sources["AppRootViewController.swift"])
        for name, text in sources.items():
            self.assertNotIn("import SwiftUI", text, name)
            self.assertNotIn("UIViewControllerRepresentable", text, name)
        # Everything that touches the vault goes through the store that the app tests can drive.
        self.assertIn("import OfflineOTPKit", sources["VaultStore.swift"])
        self.assertIn("class VaultStore: ObservableObject", sources["VaultStore.swift"])
        # Only one file constructs a vault, so the file locations cannot drift between hosts.
        constructors = [name for name, text in sources.items() if "PasswordVault(" in text]
        self.assertEqual(["VaultStore.swift"], constructors)

    def test_the_app_stays_offline(self):
        """The phone and desktop clients declare no networking; the iOS client must not add one."""
        for path in list(SOURCES.glob("*.swift")) + list(APP_TESTS.glob("*.swift")):
            text = path.read_text(encoding="utf-8")
            for forbidden in ("URLSession", "NSURLConnection", "CFNetwork", "NWConnection",
                              "http://", "https://", "Network.framework"):
                # Fixed About URLs are handed to the system browser only after a tap.
                # The generated catalog has no networking code; the fresh-output test pins it.
                if path.name == "AboutInfo.swift" and forbidden in ("http://", "https://"):
                    continue
                if path.name == "HardwareFidoReader.swift" and forbidden == "https://":
                    self.assertEqual(1, text.count("https://"))
                    self.assertIn('WebAuthn.Origin("https://offlineotp.invalid")', text)
                    continue
                self.assertNotIn(forbidden, text, f"{path.name} must not use {forbidden}")

    def test_the_host_chrome_takes_the_shared_active_palette(self):
        """The bars and backdrops around the Compose screens hold no colour of their own."""
        roles = json.loads((ROOT / "shared/theme/forest.json").read_text())["tokens"]
        self.assertIn("import platform.UIKit.UIColor", PALETTE)
        self.assertNotIn("import SwiftUI", PALETTE)
        self.assertNotRegex(PALETTE, r"0x[0-9A-F]")
        for role in roles:
            self.assertIn(f"fun {role}(systemDark: Boolean): UIColor = "
                          f"native(ForestThemeState.colors(systemDark).{role})", PALETTE)
        root = (ROOT / "ios/App/Sources/AppRootViewController.swift").read_text()
        self.assertIn("HostAppearance.statusBarStyle(for: traitCollection)", root)
        self.assertIn("name: HostAppearance.didChange", root)
        for path in (ROOT / "ios/App/Sources").glob("*.swift"):
            if path.name != "HostAppearance.swift":
                self.assertNotIn("IosHostPalette", path.read_text(), path.name)

    def test_shared_pages_stay_inside_the_safe_area_and_dialogs_cover_the_window(self):
        """Android's Activities inset the same screens; without this the iPhone's top bar sat under the clock."""
        vault = (ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultViewController.kt").read_text()
        unlock = (ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/UnlockViewController.kt").read_text()
        self.assertIn("page = { SafeAreaPage {", vault)
        self.assertRegex(vault, r"SafeAreaPage \{\s*PortableVaultScreen\(")
        self.assertIn("overlays = { PortableSurfaceLayersContent(null, dialogRequest) }", vault)
        self.assertRegex(unlock, r"SafeAreaPage \{\s*AboutNavigation\(")

    def test_the_password_rules_match_the_other_clients(self):
        store = (SOURCES / "VaultStore.swift").read_text(encoding="utf-8")
        self.assertIn("SetupCredentialPolicy.shared.validationError(password: password, confirmation: confirmation,", store)
        policy_kt = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/SetupCredentialPolicy.kt").read_text()
        self.assertIn("password.length < PortableInputBounds.MIN_PASSWORD_CHARS -> SetupCredentialProblem.TOO_SHORT", policy_kt)
        bounds = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableInputBounds.kt").read_text()
        self.assertIn("MIN_PASSWORD_CHARS: Int = com.fairuniversal.offlineotp.domain.PortableInputLimits.MIN_VAULT_PASSWORD_CHARS", bounds)
        portable_limits = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/PortableInputLimits.kt").read_text()
        self.assertIn("MIN_VAULT_PASSWORD_CHARS = 8", portable_limits)
        policy = (IOS / "Sources/OfflineOTPKit/InputPolicy.swift").read_text(encoding="utf-8")
        self.assertIn("minVaultPasswordChars = 8", policy)
        # A wrong password must not be explained in terms a reader could act on.
        catalogue = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"
                     / "VaultControllerStrings.kt").read_text(encoding="utf-8")
        self.assertIn('"That password does not open this vault."', catalogue)
        self.assertIn("BiometricWording.wrongPassword", store)

    def test_a_copied_code_expires(self):
        clipboard = (ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/platform/IosClipboard.kt").read_text(encoding="utf-8")
        policy = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCodeFormat.kt").read_text()
        match = re.search(r"expirySeconds: Double = com\.fairuniversal\.offlineotp\.domain\.ClipboardPolicy\.EXPIRY_SECONDS", policy)
        self.assertIsNotNone(match, "the contract's clipboard bound aliases the shared policy")
        shared = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/ClipboardPolicy.kt").read_text()
        seconds = int(re.search(r"EXPIRY_SECONDS: Double = (\d+)", shared).group(1))
        self.assertGreater(seconds, 0)
        self.assertLessEqual(seconds, 60)
        self.assertIn("UIPasteboardOptionExpirationDate", clipboard)
        self.assertIn("public.utf8-plain-text", clipboard)

    def test_the_tabs_are_the_other_clients_tabs(self):
        """Five tabs, the same order, the same titles, and no entry kind without a home."""
        projection = (IOS / "Sources/OfflineOTPKit/EntryListVocabulary.swift").read_text(
            encoding="utf-8")
        presentation = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/View/"
                        "EntryListPresentation.kt").read_text(encoding="utf-8")
        # The category set and its order come from the shared enum.
        kotlin_categories = [match.strip() for match in re.findall(
            r"enum class Category \{ ([A-Z_, ]+)\}",
            presentation)]
        self.assertEqual(["OTP, NOTES, SSH_KEYS, PASSWORDS, EMAILS"], kotlin_categories)
        # The category enum is bounded by the next declaration, not by a sort enum: `SortMode` is
        # gone (the user's own order is the only order), so the old split ran to the end of the file
        # and collected other enums' cases.
        category_block = projection.split("public enum EntryCategory", 1)[1].split(
            "public enum ", 1)[0]
        swift_categories = re.findall(r"case (\w+) = \"([A-Z_]+)\"", category_block)
        self.assertEqual(
            [("otp", "OTP"), ("notes", "NOTES"), ("sshKeys", "SSH_KEYS"),
             ("passwords", "PASSWORDS"), ("emails", "EMAILS")], swift_categories)
        # The titles match Android's tab strings and the desktop's categoryTitle.
        strings = (ROOT / "app/src/main/res/values/strings_main.xml").read_text(encoding="utf-8")
        for resource in ("tab_otp", "tab_notes", "tab_ssh_keys", "tab_passwords", "tab_email"):
            self.assertIn(f'<string name="{resource}">', strings)
        for title in ('"OTP"', '"Notes"', '"Keys"', '"Passwords"', '"Email"'):
            self.assertIn(f"return {title}", projection)
        # Every kind the format defines is mapped explicitly, so a new kind cannot fall into a tab
        # by accident and cannot be dropped from the strip either.
        kinds = re.findall(r"^\s+case (\w+) = \"([A-Z_]+)\"",
                           (IOS / "Sources/OfflineOTPKit/Entry.swift").read_text(encoding="utf-8"),
                           re.MULTILINE)
        kind_names = {name for name, _ in kinds} if kinds else set()
        self.assertTrue(kind_names, "no EntryKind cases found")
        mapping = projection.split("static func of", 1)[1].split("public var title", 1)[0]
        for name in kind_names:
            self.assertIn(name, mapping, f"{name} has no tab")

    def test_the_tag_rules_match_the_shared_enums_and_no_order_is_stored(self):
        """The five orders and their stored key are gone; the tag rule and search scope stay.

        This test used to pin `SortMode` in `Constants.kt`, five stored names in the iOS projection,
        `SORT_MODE_KEY = "ui_sort_mode"` on the desktop and `SortMode.settingsKey` in `VaultStore`.
        The list's order is the user's own now (the other guards pin the removal), so the order
        half of this guard pins the absence instead of the five names.
        """
        projection = KIT / "EntryListVocabulary.swift"
        projection = projection.read_text(encoding="utf-8")
        constants = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/"
                     "Constants.kt").read_text(encoding="utf-8")
        store = (SOURCES / "VaultStore.swift").read_text(encoding="utf-8")
        controller = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/"
                      "VaultController.kt").read_text(encoding="utf-8")
        for gone in ("SortMode", "UNSORTED", "LAST_USED", "MOST_USED", "ui_sort_mode"):
            self.assertNotIn(gone, constants, f"{gone} came back to the shared constants")
            self.assertNotIn(gone, projection, f"{gone} came back to the iOS projection")
            self.assertNotIn(gone, controller, f"{gone} came back to the desktop catalogue")
        self.assertNotIn("SortMode.settingsKey", store)
        self.assertNotIn("ui_sort_mode", store)
        # What is still true: the tag rule and the search scope are the shared enums.
        self.assertNotIn("TagFunctionality", constants)
        self.assertIn("enum class SearchIncludes {", constants)
        self.assertIn("LABEL, ISSUER", constants)
        for include in ("LABEL", "ISSUER"):
            self.assertIn(f'= "{include}"', projection)
        # The tag rule itself: AND means every tag, otherwise any tag, plus the tagless switch.
        self.assertNotIn("entryTags", projection)
        self.assertNotIn("includeUntagged", projection)

    def test_the_usage_rules_match_the_shared_entry_usage(self):
        usage = (IOS / "Sources/OfflineOTPKit/EntryUsage.swift").read_text(encoding="utf-8")
        shared = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/"
                  "EntryUsage.kt").read_text(encoding="utf-8")
        rule = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/"
                "CounterAdvance.kt").read_text(encoding="utf-8")
        self.assertIn("const val MAX_COUNTER: Long = Long.MAX_VALUE - 1", rule)
        self.assertIn("CounterAdvance.next(", shared)
        self.assertIn("CounterAdvance.MAX_COUNTER", shared)
        self.assertNotIn("func recordUse(", usage)
        self.assertNotIn("func advanceHotp(", usage)
        self.assertNotIn("func markImported(", usage)
        # The store records the use of the entry that was copied, not of the row that was tapped.
        store = (SOURCES / "VaultStore.swift").read_text(encoding="utf-8")
        self.assertIn("SharedEntryMutationAdapter.recordUse(proposed[index]", store)
        self.assertIn("advanceHotp: true", store)

    def test_a_concealed_entry_shows_a_mask_and_refuses_every_value_command(self):
        """The other clients do the same: a concealed card can be moved and revealed."""
        store = (SOURCES / "VaultStore.swift").read_text(encoding="utf-8")
        self.assertIn("guard isRevealed(entry) else { return nil }", store)
        host = (SOURCES / "ComposeVaultHost.swift").read_text(encoding="utf-8")
        self.assertIn("let revealed = store.isRevealed(entry)", host)
        self.assertIn('let hasCode = VaultCardPolicy.shared.hasCode(kind: kind, codeAvailable: code != nil && code != Entry.motpNoPinCode, requiresPin: pinRequired)', host)
        card = host.split("func card(index: Int32, action: String) {", 1)[1].split("func showQrUnavailable", 1)[0]
        gate = 'guard ["reveal", "moveUp", "moveDown"].contains(action) || store.isRevealed(store.entries[position]) else { return }'
        self.assertLess(card.index(gate), card.index("switch action {"))
        policy = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardPolicy.kt").read_text()
        self.assertIn("fun hasCode(kind: String, codeAvailable: Boolean, requiresPin: Boolean): Boolean = isOtp(kind) && codeAvailable && !requiresPin", policy)
        renderer = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultScreen.kt").read_text(encoding="utf-8") + card_render_chain()
        # Concealment is the render contract's: the adapter passes the code and the visibility flag.
        self.assertIn("token = card.code.takeIf { card.hasCode }", renderer)
        self.assertIn("val tokenVisible: Boolean = facts.token != null && facts.revealed", renderer)

    def test_the_manual_form_offers_only_what_it_can_build(self):
        draft = (IOS / "Sources/OfflineOTPKit/EntryDraft.swift").read_text(encoding="utf-8")
        shared = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                  "ManualEntryInput.kt").read_text(encoding="utf-8")
        self.assertIn("EntryDraftCodec().offerableKinds().map { Entry.OTPType.valueOf(it) }", shared)
        self.assertNotIn("public enum EntryDraft {", draft)
        portable_draft = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryDraftCodec.kt").read_text()
        self.assertIn('fun offerableKinds()', portable_draft)
        self.assertIn("fun offerableKinds(): List<String> = EntryKindPolicy.manualCreationKindNames", portable_draft)
        kind_policy = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryKindPolicy.kt").read_text(encoding="utf-8")
        for kind in ("TOTP", "HOTP", "MOTP", "STEAM", "NOTE", "SSH_KEY"):
            self.assertIn("EntryRecordKind." + kind, kind_policy)
        host = (SOURCES / "ComposeVaultHost.swift").read_text(encoding="utf-8")
        adapter = (SOURCES / "SharedEntryDraftAdapter.swift").read_text(encoding="utf-8")
        self.assertIn("static var offerableKinds: [EntryKind] { EntryDraftCodec().offerableKinds().compactMap(EntryKind.init(rawValue:)) }", adapter)
        self.assertIn("controller.cycleEditorOption(action: command, fallbackKind: editorKind.rawValue,", host)
        self.assertIn("SharedEntryDraftAdapter.submit(", host)
        self.assertIn("SharedEntryDraftAdapter.preservingMetadata(of: entry, in: built)", host)
        for wording in ('"Digits must be a number"', '"Period must be a number"',
                        '"HOTP counter must be a number"'):
            self.assertIn(wording, draft)

    def test_the_views_do_not_compute_codes_or_touch_files(self):
        """A view asks the store or the format layer; it never reimplements either."""
        for name in ("AppRootViewController.swift", "AppDelegate.swift", "ComposeVaultHost.swift",
                     "ComposeUnlockHost.swift", "NativeFilePicker.swift", "QrCameraScanner.swift"):
            text = (SOURCES / name).read_text(encoding="utf-8")
            self.assertNotIn("PBKDF2", text, name)
            self.assertNotIn("SymmetricKey", text, name)
            self.assertNotIn("TokenCalculator", text, name)
        # The only app source that touches the file system is the native document adapter.
        for name in ("AppRootViewController.swift", "ComposeVaultHost.swift",
                     "ComposeUnlockHost.swift", "QrCameraScanner.swift"):
            self.assertNotIn("FileManager", (SOURCES / name).read_text(encoding="utf-8"), name)

    def test_the_app_tests_use_xctest_and_no_desktop_resource_paths(self):
        tests = list(APP_TESTS.glob("*.swift"))
        self.assertGreaterEqual(len(tests), 2)
        for path in tests:
            text = path.read_text(encoding="utf-8")
            self.assertIn("import XCTest", text, path.name)
            self.assertIn("@testable import OfflineOTP", text, path.name)
            # App tests run on a simulator; corpus fixtures are bundled rather than read from
            # desktop test resources or a repository checkout.
            self.assertNotIn("desktop/src/test/resources", text, path.name)
            self.assertIn("NSTemporaryDirectory()", (APP_TESTS / "VaultStoreTests.swift").read_text(
                encoding="utf-8"))

    def test_the_workflow_builds_the_shell_and_still_signs_nothing(self):
        self.assertIn("brew install xcodegen", WORKFLOW)
        self.assertIn("xcodegen generate", WORKFLOW)
        self.assertIn("-project OfflineOTP.xcodeproj -scheme OfflineOTP", WORKFLOW)
        self.assertIn("-destination 'generic/platform=iOS'", WORKFLOW)
        self.assertIn("-configuration Release", WORKFLOW)
        self.assertIn("CODE_SIGNING_ALLOWED=NO", WORKFLOW)
        self.assertIn("CODE_SIGNING_REQUIRED=NO", WORKFLOW)
        self.assertIn("Payload/OfflineOTP.app", WORKFLOW)
        # The unsigned .ipa remains the product; native validation evidence is separate.
        self.assertIn("archive: false", WORKFLOW)
        self.assertIn("path: artifacts/offlineotp-ios-unsigned-${{ env.BUILD_VERSION }}.ipa", WORKFLOW)
        build_steps = yaml.safe_load(WORKFLOW)["jobs"]["build"]["steps"]
        uploads = [step for step in build_steps if step.get("uses", "").startswith("actions/upload-artifact@")]
        self.assertEqual(2, len(uploads))
        # Unsigned builds need no certificate; device signing and TestFlight stay manual.
        for forbidden in ("codesign", "xcodebuild archive", "exportArchive", "notarytool",
                          "secrets.", "contents: write", "gh release", "development-team",
                          "DEVELOPMENT_TEAM: ABC"):
            self.assertNotIn(forbidden, WORKFLOW, f"ios.yml must not use {forbidden}")

    # MARK: - Backups, restores and links

    def test_the_link_parser_reports_the_shared_error_names(self):
        """A refused link has to fail for the same reason on every client, with the same name."""
        kotlin = (UTILITIES / "OtpParseResult.kt").read_text(encoding="utf-8")
        block = re.search(r"enum class OtpParseError \{(.*?)\}", kotlin, re.S)
        self.assertIsNotNone(block, "the shared error enum moved")
        kotlin_names = re.findall(r"\b[A-Z][A-Z_]+\b", block.group(1))
        swift = (KIT / "InterchangeAdapter.swift").read_text(encoding="utf-8")
        swift_names = re.findall(r'case \w+ = "([A-Z_]+)"', swift)
        self.assertEqual(kotlin_names, swift_names,
                         "the Swift error cases drifted from OtpParseError")

    def test_the_link_parser_uses_the_shared_bounds_and_decodes_itself(self):
        policy = (UTILITIES / "InputPolicy.kt").read_text(encoding="utf-8")
        self.assertIn("MAX_URI_CHARS = com.fairuniversal.offlineotp.domain.PortableInputLimits.MAX_URI_CHARS", policy)
        portable_limits = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/PortableInputLimits.kt").read_text()
        self.assertIn("MAX_URI_CHARS = 16_384", portable_limits)
        self.assertFalse((KIT / "OtpUri.swift").exists())
        shared = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/ProvisioningCodec.kt").read_text()
        for bound in ("MAX_SECRET_BYTES", "MAX_TEXT_CHARS"):
            self.assertIn(bound, shared)
        self.assertIn('input.replace(" ", "%20")', shared)
        self.assertIn("plusAsSpace", shared)
        adapter = (SOURCES / "SharedInterchangeAdapter.swift").read_text()
        self.assertIn("codec.otp(input: input)", adapter)
        self.assertNotIn("URLComponents(", adapter)

    def test_ios_uses_the_shared_thumbnail_catalog(self):
        self.assertFalse((KIT / "ThumbnailCatalog.swift").exists())
        for adapter in ("SharedEntryDraftAdapter.swift", "SharedInterchangeAdapter.swift"):
            self.assertIn("ThumbnailCatalog.shared.resolveName(issuer: issuer)",
                          (SOURCES / adapter).read_text(encoding="utf-8"))
        self.assertIn("catalog: ThumbnailCatalog.shared.names",
                      (SOURCES / "ComposeVaultHost.swift").read_text(encoding="utf-8"))

    def test_a_link_round_trips_through_the_shared_field_order(self):
        """`Entry.toUriString`'s order is what `Show QR code` shows, so it is pinned here too."""
        kotlin = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Database/Entry.kt"
                  ).read_text(encoding="utf-8")
        self.assertIn("ProvisioningCodec.encode(", kotlin)
        kotlin = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/ProvisioningCodec.kt").read_text()
        for piece in ('linkedMapOf("secret" to secret, "issuer" to issuer)', 'query["counter"]',
                      'query["period"]', 'query["digits"]', 'query["algorithm"]'):
            self.assertIn(piece, kotlin)
        self.assertFalse((KIT / "OtpUri.swift").exists())
        adapter = (SOURCES / "SharedInterchangeAdapter.swift").read_text()
        self.assertIn("ProvisioningCodec.shared.encode(", adapter)
        self.assertIn("kind.isOtp", adapter)

    def test_a_backup_is_dated_and_plain_text_is_import_only(self):
        naming = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/BackupExportNaming.kt").read_text(encoding="utf-8")
        self.assertIn('TIMESTAMP_PATTERN = "yyyy-MM-dd_HH-mm-ss"', naming)
        self.assertIn('ENCRYPTED_FORMAT = "otp_accounts_%s.json.aes"', naming)
        swift = (SOURCES / "BackupTimestamp.swift").read_text(encoding="utf-8")
        self.assertIn('BackupExportNaming.shared.timestampPattern', swift)
        self.assertIn('Locale(identifier: "en_US_POSIX")', swift)
        store = (SOURCES / "VaultStore.swift").read_text(encoding="utf-8")
        self.assertIn('BackupExportNaming.shared.encrypted(timestamp:', store)
        self.assertIn('BackupExportNaming.shared.vaultSnapshot(timestamp:', store)
        # Plain-text backups are removed: neither import nor export may exist.
        for banned in ("PlainTextBackupDecoder", "plainTextBackup", "encodePlainText", "PlainTextBackupEncoder"):
            self.assertNotIn(banned, store)

    def test_a_restore_merges_the_way_the_shared_rule_does(self):
        adapter = (SOURCES / "SharedRestoreMergeAdapter.swift").read_text(encoding="utf-8")
        self.assertIn("RestoreMergePolicy().plan(", adapter)
        self.assertIn("decision.importedIndices", adapter)
        self.assertIn("decision.retainCurrent", adapter)
        legacy = (KIT / "BackupRestore.swift").read_text(encoding="utf-8")
        self.assertNotIn("enum VaultRestoreMerge {", legacy)
        self.assertNotIn("func restoreSummary(", legacy)

    def test_the_plain_text_warning_is_the_android_sentence(self):
        strings = (ANDROID_VALUES / "strings_backup.xml").read_text(encoding="utf-8")
        for banned in ("backup_plaintext_warning", "backup_button_restore_plaintext", "backup_toast_plaintext_invalid", "Plain-text backups contain"):
            self.assertNotIn(banned, strings)
        wording = (KIT / "BackupRestore.swift").read_text(encoding="utf-8")
        for banned in ("Plain-text backups contain", "plain-text backups", "warningPlainText"):
            self.assertNotIn(banned, wording)
        host = (SOURCES / "ComposeVaultHost.swift").read_text(encoding="utf-8")
        for banned in ("warningPlainText", "Plain-text"):
            self.assertNotIn(banned, host)

    def test_a_second_account_from_an_issuer_is_a_question(self):
        strings = (ANDROID_VALUES / "strings_main.xml").read_text(encoding="utf-8")
        self.assertIn('<string name="dialog_title_duplicate_issuer">Issuer already exists</string>',
                      strings)
        self.assertIn('An account for %1$s is already in your vault. Add another account from this '
                      'issuer anyway?', strings)
        self.assertIn('<string name="button_add_anyway">Add anyway</string>', strings)
        store = (SOURCES / "VaultStore.swift").read_text(encoding="utf-8")
        # The words live in the shared controller catalogue, reused from the phone's resources
        # above (DV-12, chunk C6): the store reads them there and spells none of them itself.
        self.assertIn("VaultSentences.shared.controllerStrings().duplicateIssuerTitle", store)
        self.assertIn("VaultSentences.shared.controllerStrings().duplicateIssuerMessage(issuer: issuer)",
                      store)
        self.assertIn("VaultSentences.shared.controllerStrings().duplicateIssuerAddAnyway", store)
        for literal in ('"Issuer already exists"', '"Add anyway"', '"issuer anyway?"'):
            self.assertNotIn(literal, store)
        # Only an import asks; adding or editing an entry never does — the rule on the phone too.
        self.assertIn("allowDuplicateIssuer", store)
        self.assertNotIn("duplicateIssuer", (SOURCES / "ComposeVaultHost.swift").read_text(
            encoding="utf-8").split("private func editorSurface", 1)[1].split("private func qrSurface", 1)[0])

    def test_qr_camera_scan_and_image_import_are_available_on_ios(self):
        host = (SOURCES / "ComposeVaultHost.swift").read_text(encoding="utf-8")
        self.assertIn('item("qrCamera", words.qrCamera)', (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/BackupOverviewProjection.kt').read_text())
        self.assertIn('func importUriPayload(_ text: String)', host)
        self.assertIn("store.importPayload(text, allowDuplicateIssuer: request.allowAdditional)", host)
        root = (SOURCES / "AppRootViewController.swift").read_text(encoding="utf-8")
        self.assertIn('if kind == "qrCamera" { self.scanQr() }', root)
        self.assertIn("QrCaptureViewController(", root)
        reader = (ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/platform/IosQrImageReader.kt").read_text(encoding="utf-8")
        self.assertIn("import platform.Vision", reader)
        self.assertIn("VNDetectBarcodesRequest", reader)
        device_test = (APP / "Tests/QrImageReaderTests.swift").read_text(encoding="utf-8")
        self.assertIn("CIQRCodeGenerator", device_test)
        self.assertIn("IosQrImageReader.shared.payload(image:", device_test)
        self.assertIn("otpauth-migration://offline?data=", device_test)
        # Image import remains permission-free; live scan is a separate QR-only VisionKit adapter.
        self.assertNotIn("AVCaptureDevice", reader)
        scanner = (SOURCES / "QrCameraScanner.swift").read_text(encoding="utf-8")
        self.assertIn("DataScannerViewController", scanner)
        self.assertIn("symbologies: [.qr]", scanner)
        self.assertNotIn("import SwiftUI", scanner)
        project = yaml.safe_load((IOS / "project.yml").read_text(encoding="utf-8"))
        camera = plistlib.loads((APP / "Info.base.plist").read_bytes())["NSCameraUsageDescription"]
        self.assertIn("on this device", camera)
        uri = (KIT / "InterchangeAdapter.swift").read_text(encoding="utf-8")
        self.assertIn("case otp(OtpUri)", uri)
        self.assertIn("case migration", uri)
        strings = (SOURCES / "VaultStore.swift").read_text(encoding="utf-8")
        self.assertIn("case .migration:", strings)
        self.assertNotIn("not supported yet", strings,
                         "the export is imported now, not refused")

    def test_the_google_authenticator_import_matches_the_shared_rules(self):
        """An export is Google's wire format, so its reader has to agree with `:jvm-adapters` byte for byte."""
        kotlin = (UTILITIES / "GoogleAuthenticatorMigration.kt").read_text(encoding="utf-8")
        self.assertIn("MigrationInterchangeCodec.parse(input)", kotlin)
        kotlin += (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/MigrationInterchangeCodec.kt").read_text()
        self.assertFalse((KIT / "MigrationImport.swift").exists())
        self.assertIn('SCHEME = "otpauth-migration"', kotlin)
        self.assertIn('uri.rawAuthority != "offline"', kotlin)
        self.assertIn("SCHEME.equals(uri.scheme, ignoreCase = true)", kotlin)
        for bound in ("MAX_URI_CHARS", "MAX_ENTRIES", "MAX_SECRET_BYTES", "MAX_TEXT_CHARS"):
            self.assertIn(bound, kotlin)
        wording = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/MigrationPresentation.kt").read_text()
        for sentence in ("Google Authenticator import", "This export QR code was already scanned.",
                         "Invalid Google Authenticator export. No accounts from this code were imported."):
            self.assertIn(sentence, wording)
        store = (SOURCES / "VaultStore.swift").read_text()
        self.assertIn("MigrationImportWorkflow(generation:", store)
        self.assertIn("MigrationPresentation.shared.progress(", store)

    def test_an_identical_account_is_decided_the_way_entry_equals_decides_it(self):
        """Android compares the *account*, not the field bag, so the port has to compare the same."""
        kotlin = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Database/Entry.kt"
                  ).read_text(encoding="utf-8")
        equals = kotlin.split("override fun equals(other: Any?)", 1)[1].split("override fun hashCode",
                                                                            1)[0]
        swift = (KIT / "Entry.swift").read_text(encoding="utf-8")
        compare = swift.split("public static func == (lhs: Entry, rhs: Entry)", 1)[1].split(
            "public func hash(into hasher", 1)[0]
        self.assertIn("lhs.model.sameAccount(rhs.model)", compare)
        self.assertIn("hasher.combine(model.accountHash)", swift)
        model = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryModelCodec.kt").read_text()
        self.assertIn("fun sameAccount(other: EntryModelSnapshot)", model)
        self.assertIn("EntryText(hiddenLabel), target", model)
        # The metadata a stamp or a reveal changes is deliberately *not* identity.
        for metadata in ("last_used", "used_frequency", "tags", "details_visible", "thumbnail"):
            self.assertNotIn(metadata, equals, f"Entry.equals must not compare {metadata}")
        for metadata in ("lastUsed", "usedFrequency", "tags", "detailsVisible"):
            self.assertNotIn(f"lhs.{metadata}", compare,
                             f"the Swift equality must not compare {metadata}")
        # The hash covers the same fields, so a Set collapses the same entries as Android's HashSet.
        hashed = swift.split("public func hash(into hasher", 1)[1].split("}", 1)[0]
        self.assertIn("hasher.combine(model.accountHash)", hashed)

    def test_the_quick_unlock_is_opt_in_and_keeps_the_password_as_the_key(self):
        """Face ID is a shortcut to the vault key, never a second way to derive it."""
        # iOS refuses the prompt outright without the usage sentence, so it has to be declared.
        project = yaml.safe_load((IOS / "project.yml").read_text(encoding="utf-8"))
        description = plistlib.loads((APP / "Info.base.plist").read_bytes())[
            "NSFaceIDUsageDescription"]
        self.assertIn("Face ID", description)
        self.assertGreater(len(description), 40, "the reason must be a real sentence")
        # Camera is separately explained for optional QR scanning; no unrelated sensor permissions.
        self.assertIn("NSCameraUsageDescription", plistlib.loads((APP / "Info.base.plist").read_bytes()))
        for absent in ("NSMicrophoneUsageDescription", "NSLocationWhenInUseUsageDescription"):
            self.assertNotIn(absent, plistlib.loads((APP / "Info.base.plist").read_bytes()))

        sources = app_sources()
        biometric = sources["BiometricUnlock.swift"]
        # Production Swift is only a DTO bridge; Kotlin/Native owns sensor and Keychain APIs.
        self.assertIn("IosBiometricKeyStore()", biometric)
        self.assertIn("result.destroy()", biometric)
        native = (ROOT / "shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosBiometricKeyStore.kt").read_text()
        for required in ["import platform.LocalAuthentication.*", "import platform.Security.*",
                         "kSecAccessControlBiometryCurrentSet", "kSecAttrAccessibleWhenUnlockedThisDeviceOnly",
                         "kSecAttrSynchronizable, kCFBooleanFalse", "kSecClassGenericPassword",
                         "kSecUseAuthenticationContext", "LAPolicyDeviceOwnerAuthenticationWithBiometrics"]:
            self.assertIn(required, native)
        for forbidden in ["LAPolicyDeviceOwnerAuthentication,", "kSecAttrAccessibleAlways", "kSecAttrAccessibleAfterFirstUnlock"]:
            self.assertNotIn(forbidden, native)
        for name, text in sources.items():
            for forbidden in ("import LocalAuthentication", "import Security", "SecItemAdd",
                              "SecItemCopyMatching", "LAContext"):
                self.assertNotIn(forbidden, text, f"{name} must not use {forbidden}")

        # The vault password is the only thing that produces the key: turning the shortcut on asks
        # for it, and what is filed is the derived key.
        store = sources["VaultStore.swift"]
        self.assertIn("public func enableBiometricUnlock(password: String) -> Bool", store)
        self.assertIn("try vault.open(password: password)", store)
        self.assertIn("guard verified.key == key", store)
        self.assertIn("try biometrics.save(key: verified.key", store)
        self.assertIn("try self.vault.openWithKey(sessionKey)", store)
        # The key store only ever handles bytes: there is no shape of it that could carry the
        # password, and no setting in the vault document that would duplicate one.
        store_protocol = biometric.split("public protocol BiometricKeyStore {", 1)[1].split(
            "\n}\n", 1)[0]
        self.assertIn("func save(key: [UInt8], account: String) throws", store_protocol)
        self.assertIn("func load(account: String, reason: String,", store_protocol)
        # The surface between the store and the device has no shape that could carry the password.
        self.assertNotIn("password", store_protocol)
        self.assertNotIn("biometric_unlock", (KIT / "PasswordVault.swift").read_text(
            encoding="utf-8"))
        # Off until the person turns it on, and remembered beside the vault, not inside it.
        self.assertIn('biometricSettingKey = "biometric_unlock"', store)
        self.assertIn("biometricUnlockEnabled && biometry.isAvailable", store)
        self.assertIn("settings.setString(VaultStore.biometricSettingKey", store)

        # The shared Compose lock screen offers the button; the portable settings surface asks
        # for the password before the native adapter touches the Keychain.
        unlock = sources["ComposeUnlockHost.swift"]
        self.assertIn("store.canUnlockWithBiometrics", unlock)
        # The label's sentence comes from the shared unlock wording (DV-13, chunk C6); the host
        # supplies only the biometry's name and the locale, and spells no sentence itself.
        self.assertIn("UnlockWordingResolver.shared.biometricUnlockLabel(", unlock)
        self.assertIn("title: store.biometryTitle, locale: Locale.preferredLanguages.first", unlock)
        self.assertNotIn("Unlock with \\(store.biometryTitle)", unlock)
        host = sources["ComposeVaultHost.swift"]
        settings_surface = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/SettingsOverviewProjection.kt').read_text()
        self.assertIn('if (state.biometricEnabled) words.disableQuickUnlock else words.enableQuickUnlock', settings_surface)
        settings_wording = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSettingsStrings.kt').read_text()
        self.assertIn('val disableQuickUnlock: String = "Disable quick unlock"', settings_wording)
        self.assertIn("store.enableBiometricUnlock(password: password)", host)
        self.assertIn("store.disableBiometricUnlock()", host)

        # The refusals are the shared catalogue's, read rather than typed: the desktop had no words
        # for them at all and said a hardware key failed. Android's translated faces are pinned by
        # scripts/tests/test_biometric_wording_parity.py, which reads the same catalogue values.
        wording = (SOURCES / "BiometricUnlock.swift").read_text(encoding="utf-8")
        for member in ("quickUnlockLockedOut", "quickUnlockNotEnrolled"):
            self.assertIn(f"VaultSentences.shared.failureStrings().{member}", wording)
        for sentence in ("Too many attempts. Enter your password to unlock.",
                         "Set up biometric unlock on this device first."):
            self.assertNotIn(sentence, wording, "the host retyped a sentence the catalogue states")
        # The shared sentences are read from the catalogue, not typed again: the unlock-failure
        # sentence (finding 2) and the enable-detail sentence (finding 1).
        self.assertNotIn("Enter the vault password to turn this on.", wording)
        self.assertIn("UnlockRetryPolicy.companion.shared.wrongPasswordMessage()", wording)

    def test_a_code_is_announced_one_character_at_a_time_and_fits_a_thumb(self):
        """TalkBack and VoiceOver read the same Compose semantics, not a SwiftUI copy."""
        # The words themselves are the card catalogue's now, singular and plural in one function.
        card = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCardStrings.kt").read_text()
        self.assertIn('val secondsLeft: (Int) -> String', card)
        self.assertIn('"1 second left"', card)
        self.assertFalse((SOURCES / "CodeFormat.swift").exists())

        renderer = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultScreen.kt").read_text(encoding="utf-8") + card_render_chain()
        self.assertIn('strings.codeDescription(token.toCharArray().joinToString(" "))', renderer)
        self.assertIn('val codeDescription: (String) -> String = { spaced -> "Code $spaced" }',
                      (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                               "SharedCodeAreaStrings.kt").read_text(encoding="utf-8"))
        self.assertIn('if (facts.hasCode) VaultCardCommandWord.COPY_TOKEN else VaultCardCommandWord.COPY_CONTENT, facts.copyable)', renderer)
        self.assertIn('if (facts.editable) addCommand(PortableCardCommands.EDIT, VaultCardCommandWord.EDIT)', renderer)
        self.assertIn('COPY_TOKEN("Copy Token"), COPY_CONTENT("Copy")', renderer)
        self.assertIn('EDIT("Edit")', renderer)
        self.assertNotIn('onCard(card.index, "details")', renderer)
        self.assertNotIn('onCard(card.index, "more")', renderer)
        wording = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultScreenStrings.kt").read_text()
        for expected, field in (("Add an entry", "addEntryDescription"), ("Backups and links", "backupsDescription"),
                                ("Settings", "settings"), ("Lock the vault", "lockDescription"),
                                ("Clear the search", "clearDescription")):
            self.assertIn(f'"{expected}"', wording, f"{expected} lost its label")
            self.assertIn("strings." + field, renderer, f"{field} lost its use")
            self.assertIn("contentDescription = action.description", renderer)
        # No icon-only native button survives: the shared renderer labels every control in text.
        host = (SOURCES / "ComposeVaultHost.swift").read_text(encoding="utf-8")
        self.assertNotIn("Image(systemName", host)
        unlock = (SOURCES / "ComposeUnlockHost.swift").read_text(encoding="utf-8")
        self.assertIn('quickUnlockLabel: store.canUnlockWithBiometrics', unlock)

    def test_the_entry_list_body_is_split_for_the_type_checker(self):
        """The old SwiftUI type-checker workaround is gone with the SwiftUI view tree."""
        for legacy in ("EntryListView.swift", "EntryEditorView.swift", "CredentialDetailViews.swift"):
            self.assertFalse((SOURCES / legacy).exists(), legacy)
        host = (SOURCES / "ComposeVaultHost.swift").read_text(encoding="utf-8")
        self.assertIn("let composed = coordinator.presentation.viewController(", host)
        self.assertEqual(1, host.count("presentation.viewController("))
        self.assertNotIn(".sheet(", host)
        self.assertNotIn("some View", host)

    def test_the_ios_job_builds_an_unsigned_device_app(self):
        self.assertIn("timeout-minutes: 20", WORKFLOW)
        self.assertIn('bash scripts/ios/build-ci-framework.sh 2>&1', WORKFLOW)
        self.assertIn("-destination 'generic/platform=iOS'", WORKFLOW)
        self.assertIn("test -d build/DerivedData/Build/Products/Release-iphoneos/OfflineOTP.app", WORKFLOW)
        self.assertIn('ARCHS=arm64', WORKFLOW)
        build_job = str(yaml.safe_load(WORKFLOW)['jobs']['build'])
        self.assertNotIn('simctl', build_job)
        self.assertNotIn('ENABLE_TESTABILITY=YES', build_job)
        self.assertNotIn('swift test', build_job)
        self.assertNotIn('xcodebuild archive', WORKFLOW)
        self.assertNotIn('CODE_SIGNING_ALLOWED=YES', WORKFLOW)
        self.assertNotIn('gh release', WORKFLOW)

    def test_the_password_edit_sheet_matches_its_initializer(self):
        """Credential editing is one shared portable form with one guarded native save."""
        host = (SOURCES / "ComposeVaultHost.swift").read_text(encoding="utf-8")
        self.assertIn('EntryModalPresentation.shared.plan(action: action,', host)
        # The plan's effect is switched on its word: `EntryModalEffect.DELETE` exports as `delete`, a
        # C++ keyword the Objective-C++ framework header cannot offer Swift (see
        # test_swift_bridge_compile_contracts.py), so no entry name is named here.
        self.assertIn('case "edit":', host)
        self.assertNotIn('case .edit:', host)
        self.assertIn('openEditor(index: index, kind: entry.kind ?? .totp)', host)
        self.assertIn("private func submitEntry() -> String?", host)
        self.assertIn("saved = store.update(at: Int(request.entryIndex), with: built)", host)
        renderer = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedSurfaceRows.kt").read_text(encoding="utf-8") + card_render_chain()
        self.assertIn("SurfaceRowKind.FIELD -> OutlinedTextField(", renderer)
        self.assertIn("onChange(row.key, text)", renderer)
        self.assertIn("PasswordVisualTransformation()", renderer)


    def test_android_camera_scanner_targets_qr_and_forwards_scan_result(self):
        main = read_main_activity()
        scanner = main.split("internal fun scanQRCode()", 1)[1].split("\n    }", 1)[0]
        self.assertIn("setDesiredBarcodeFormats(IntentIntegrator.QR_CODE)", scanner)
        self.assertIn("SecureCaptureActivity::class.java", scanner)
        self.assertIn("IntentIntegrator.parseActivityResult", main)
        self.assertIn("addQRCode(result.getContents(), allowAdditional)", main)


class HardwareOathDeletionTests(unittest.TestCase):
    def test_oath_operation_policy_is_kotlin_owned(self):
        self.assertFalse((KIT / "HardwareOathPolicy.swift").exists())
        policy = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/OathOperationPolicy.kt").read_text()
        for marker in ("fun uniqueMatch(", "fun permitsCalculation(", "fun codeValidity(", "candidate == selected", "!end.isFinite()"):
            self.assertIn(marker, policy)
        reader = (SOURCES / "HardwareOathReader.swift").read_text()
        for marker in ("OathCredentialIdentity", "rawID: credential.id.base64EncodedString()", "OathOperationPolicy().codeValidity", "guard match >= 0", "let index = Int(match)"):
            self.assertIn(marker, reader)

    def test_rename_policy_is_kotlin_owned_and_swift_component_is_deleted(self):
        self.assertFalse((KIT / "HardwareOathRenamePolicy.swift").exists())
        policy = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/OathRenamePolicy.kt").read_text()
        for marker in ("fun names(", "fun sdkIdentifier(", "CharCategory.FORMAT", "id.encodeToByteArray().size > 64", "char.isHighSurrogate()"):
            self.assertIn(marker, policy)
        reader = (SOURCES / "HardwareOathReader.swift").read_text()
        self.assertEqual(2, reader.count("OathRenamePolicy().names("))
        self.assertIn("import OfflineOTPPresentation", reader)

    def test_rename_refuses_sdk_old_id_reconstruction_and_new_id_collisions(self):
        reader = (Path(__file__).resolve().parents[2] / "ios/App/Sources/HardwareOathReader.swift").read_text()
        host = (Path(__file__).resolve().parents[2] / "ios/App/Sources/ComposeVaultHost.swift").read_text()
        self.assertIn("OathRenamePolicy().sdkIdentifier", reader)
        self.assertIn("issuer: credential.issuer, account: credential.name).utf8) == credential.id", reader)
        branch = reader[reader.index("            if let rename {"):reader.index("            if deleteConfirmed {")]
        for check in ("selected.canRename", "newID != selected.credential.id", "!credentials.contains(where: { $0.id == newID })", "Task.checkCancellation()"):
            self.assertLess(branch.index(check), branch.index("session.renameCredential"))
        self.assertEqual(1, reader.count("session.renameCredential"))
        self.assertIn("return Result(accounts: [], code: nil, expires: nil)", branch)
        self.assertIn('HardwareInteractionPolicy.shared.canRename(busy: hardwareBusy,', host)
        selection = host[host.index('case "hardwareRenameSelect":'):host.index('case "hardwareRenameConfirm":')]
        self.assertIn('draft.removeValue(forKey: "hardwarePassword")', selection)
        self.assertIn("clearHardwareRenameDraft()", selection)
        self.assertIn("if flow.retireAccounts { hardwareAccounts = [] }\n        hardwareReader.start(", host)
        self.assertIn("val retireAccounts: Boolean get() = busy && operation != HardwareOathOperation.READ", reader if False else (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/HardwareOathCommandFlow.kt").read_text())

    def test_deletion_revalidates_identity_and_cancels_before_single_command(self):
        reader = (Path(__file__).resolve().parents[2] / "ios/App/Sources/HardwareOathReader.swift").read_text()
        host = (Path(__file__).resolve().parents[2] / "ios/App/Sources/ComposeVaultHost.swift").read_text()
        self.assertIn("account?.credential.deviceId == deviceID", reader)
        self.assertLess(reader.index("OathOperationPolicy().uniqueMatch"), reader.index("session.deleteCredential"))
        branch = reader[reader.index("if deleteConfirmed {"):reader.index("// One calculation only")]
        self.assertLess(branch.index("Task.checkCancellation()"), branch.index("session.deleteCredential"))
        self.assertEqual(1, reader.count("session.deleteCredential"))
        self.assertIn("return Result(accounts: [], code: nil, expires: nil)", branch)
        self.assertIn('HardwareInteractionPolicy.shared.canDelete(busy: hardwareBusy,', host)
        selection = host[host.index('case "hardwareDeleteSelect":'):host.index('case "hardwareDeleteConfirm":')]
        self.assertIn('draft.removeValue(forKey: "hardwarePassword")', selection)
        flow = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/HardwareOathCommandFlow.kt").read_text()
        self.assertIn("val retireAccounts: Boolean get() = busy && operation != HardwareOathOperation.READ", flow)
        self.assertIn("if flow.retireAccounts { hardwareAccounts = [] }\n        hardwareReader.start(", host)
        self.assertIn("hardwareStrings().renameUncertain", reader)
        self.assertIn("hardwareStrings().deleteUncertain", reader)


if __name__ == "__main__":
    unittest.main()
