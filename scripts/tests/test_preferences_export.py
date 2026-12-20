"""Guards for portable preferences export/import (#648).

The feature is one format read by three clients, so most of what can go wrong is a *policy* mistake
rather than a typo: exporting a Keystore-wrapped password that cannot be unwrapped anywhere else,
naming a security feature in a file the user may share, half-applying a document addressed to
another client, or writing a default for a setting the user never set. Those are pinned in `:jvm-adapters`
(`PreferencesExportTest`, 12 tests), the Swift package (`PreferencesExportTests`), the desktop
round-trip (`PreferencesExportDesktopTest`) and two executed sandbox checks.

This suite pins the parts that only exist as wiring: the settings rows on Android, the picker and
buffer handling, the desktop menu and dialogs, and the iOS section.
"""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities"
APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"
RES = ROOT / "app/src/main/res"
DESKTOP = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop"
IOS_KIT = ROOT / "ios/Sources/OfflineOTPKit"
IOS_APP = ROOT / "ios/App/Sources"
SANDBOX = ROOT / "scripts/kotlin-sandbox"


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


class PreferencesFormatTest(unittest.TestCase):
    def test_the_codec_exists_on_every_client(self):
        self.assertTrue((CORE / "PreferencesExport.kt").is_file())
        self.assertFalse((IOS_KIT / "PreferencesExport.swift").exists())
        self.assertTrue((ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/IosPreferencesCodec.kt").is_file())
        self.assertTrue((APP / "Utilities/AndroidPreferencesPort.kt").is_file())
        self.assertTrue((DESKTOP / "storage/DesktopPreferencesPort.kt").is_file())
        self.assertTrue((ROOT / "jvm-adapters/src/test/kotlin/com/fairuniversal/offlineotp/Utilities/"
                         "PreferencesExportTest.kt").is_file())
        self.assertFalse((ROOT / "ios/Tests/OfflineOTPKitTests/PreferencesExportTests.swift").exists())

    def test_device_bound_material_is_documented_and_never_catalogued(self):
        kotlin = read(CORE / "PreferencesExport.kt")
        # The wrapped backup password, the vault KDF, the SAF grants and the hardware envelope.
        for key in ("pref_backup_password_enc", "pref_auth_salt", "pref_auth_iterations",
                    "pref_backup_location", "pref_hardware_unlock",
                    "pref_openpgp_secret_file", "pref_openpgp_recipient_files",
                    "auth_salt", "auth_credentials"):
            self.assertIn(f'"{key}" to', kotlin)
        # The one movable secret is the backup password, read back through the platform.
        self.assertIn("fun readBackupPassword()", kotlin)
        self.assertIn("SECRET_BACKUP_PASSWORD", kotlin)
        for key in ("secret_openpgp_recipient_files", "secret_openpgp_secret_key"):
            self.assertNotIn(f'"{key}"', kotlin)

    def test_a_document_is_addressed_to_one_client(self):
        kotlin = read(CORE / "PreferencesExport.kt")
        self.assertIn("PLATFORM_ANDROID", kotlin)
        self.assertIn("PLATFORM_DESKTOP", kotlin)
        self.assertIn("class WrongPlatformException", kotlin)
        self.assertIn(".put(\"platform\", platform)", kotlin)
        self.assertIn('plan.error == "PLATFORM"', kotlin)
        self.assertIn("if (source != platform)", read(ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/PreferencesInterchangeCodec.kt"))
        swift = read(IOS_KIT / "PreferencesSettings.swift")
        self.assertIn("case wrongPlatform(source: String, target: String)", swift)
        self.assertNotIn("parseDocument", swift)
        self.assertIn("func apply(_ bytes: Data", read(IOS_APP / "SharedPreferences.swift"))

    def test_the_desktop_catalog_is_its_two_real_settings(self):
        kotlin = read(CORE / "PreferencesExport.kt")
        self.assertIn("val desktopCatalog", kotlin)
        self.assertIn('Setting(UI_CARD_LAYOUT, Kind.STRING)', kotlin)
        self.assertIn('Setting(UI_INACTIVITY_LOCK_SECONDS, Kind.INTEGER)', kotlin)
        # The list order is not a transferable preference any more: it lives in the vault itself,
        # so neither the key nor its catalog row may come back.
        self.assertNotIn("UI_SORT_MODE", kotlin)
        controller = read(DESKTOP / "control/VaultController.kt")
        self.assertNotIn("SORT_MODE_KEY", controller)
        self.assertIn("PreferencesExport.UI_CARD_LAYOUT", controller)
        # ...and the catalog is the only route into an import: nothing else is applied.
        port = read(DESKTOP / "storage/DesktopPreferencesPort.kt")
        self.assertIn("PreferencesExport.setting(key, PreferencesExport.PLATFORM_DESKTOP)", port)

        codec = read(ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/IosPreferencesCodec.kt")
        for key in ("ui_show_prev_token", "ui_show_individual_timeouts", "ui_split_group_size"):
            self.assertIn(f'PreferenceRule("{key}",', codec)


class PreferencesWiringTest(unittest.TestCase):
    def test_android_settings_screen_offers_export_and_import(self):
        prefs = read(RES / "xml/preferences.xml")
        self.assertIn('android:key="@string/settings_key_preferences_export"', prefs)
        self.assertIn('android:key="@string/settings_key_preferences_import"', prefs)
        settings_xml = read(RES / "values/settings.xml")
        self.assertIn("pref_preferences_export", settings_xml)
        self.assertIn("pref_preferences_import", settings_xml)
        activity = read(APP / "Activities/SettingsActivity.kt")
        # The password question is asked before the picker, and the answer travels with the export.
        self.assertIn("fun confirmPreferencesExport()", activity)
        self.assertIn("AndroidPreferencesExportStrings.of(this)", activity)
        self.assertIn("preferences_export_with_secrets",
                      (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/"
                       "AndroidPreferencesExportStrings.kt").read_text())
        self.assertIn("PreferencesExportComposeView(", activity)
        self.assertIn("startPreferencesExport(includeSecrets = includeSecrets)", activity)
        self.assertIn("VaultSession.isCurrent(generation)", activity)
        shared = read(ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PreferencesExportDialog.kt")
        self.assertIn("mutableStateOf(false)", shared)
        self.assertIn("allowBackupPassword && includeBackupPassword", shared)
        # The serialised bytes are wiped on cancel, after the write, and on failure.
        common = read(ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PreferencesExportFlow.kt")
        self.assertIn("payload?.clear()", common)
        self.assertIn("finally { pending.clear(); busy = false }", common)
        self.assertIn("preferencesExportFlow.clear()", activity)
        self.assertIn("preferencesExportFlow.save(uri.toString())", activity)
        self.assertIn("Constants.INTENT_SETTINGS_PREFERENCES_EXPORT", activity)
        self.assertIn("Constants.INTENT_SETTINGS_PREFERENCES_IMPORT", activity)

    def test_android_validates_before_asking_and_reports_a_foreign_file(self):
        activity = read(APP / "Activities/SettingsActivity.kt")
        self.assertIn("if (!flow.readPreview())", activity)
        self.assertNotIn("isReadablePreferences(bytes)", activity)
        # A wrong-platform file says so; it is not reported as corrupt.
        adapter = read(APP / "ui/AndroidPreferencesImportFlow.kt")
        self.assertIn("WrongPlatformException", adapter)
        self.assertIn("preferences_import_wrong_platform", activity)
        self.assertIn("preferences_import_skipped", activity)
        # Dismissing the confirm dialog (Back, or a tap outside) must still wipe the read bytes.
        common = read(ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PreferencesImportFlow.kt")
        self.assertIn("fun close() { admission.close(); bytes.fill(0) }", common)
        # The biometric password prompt now uses the shared Compose form. Its ephemeral state dies
        # with the composition, and the form clears the field before handing a password to the host.
        self.assertIn("BiometricDisableComposeView(", activity)
        self.assertNotIn("BiometricEnableComposeView(", activity)
        self.assertNotIn("passwordInput.setText", activity)

    def test_the_android_port_keeps_the_backup_password_wrapped(self):
        port = read(APP / "Utilities/AndroidPreferencesPort.kt")
        # The secret is written through Settings, never into the preference store as plaintext.
        self.assertIn("settings.setBackupPassword(typed.value)", port)
        self.assertIn("settings.getBackupPasswordEnc()", port)
        self.assertIn("IllegalStateException", port)
        settings = read(APP / "Utilities/Settings.kt")
        self.assertIn("open fun setBackupPassword(value: String): Boolean", settings)


    def test_ios_section_and_port(self):
        view = read(IOS_APP / "ComposeVaultHost.swift")
        self.assertIn('PortableRow("prefsExport", text.prefsExport)', (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSettingsSurfaces.kt').read_text())
        self.assertIn('PortableRow("prefsImport", text.prefsImport)', (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSettingsSurfaces.kt').read_text())
        adapter = read(IOS_APP / "SharedPreferencesTransferPort.swift")
        self.assertIn("SharedPreferences.export(store.preferencesPort)", adapter)
        self.assertIn("PreferencesTransferSubmission.shared.submit(controller: controller, port: port)", view)
        # The picked file is confirmed in a shared Compose surface; the shared action route owns
        # the picker key and this file arrival destination.
        self.assertIn('"prefsImport" -> PortableActionRoute(picker = "preferences", closeCurrent = true)',
                      (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableActionNavigation.kt').read_text())
        arrival = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableFileArrivalController.kt').read_text()
        self.assertIn('"preferences" -> "prefsConfirm"', arrival)
        # `apply`, not `import`: the latter is a declaration keyword in Swift.
        self.assertIn("SharedPreferences.apply(input, into: store.preferencesPort)", adapter)
        self.assertIn("store.reloadInactivityLock()", view)
        picker = read(IOS_APP / "NativeFilePicker.swift")
        self.assertIn("UIDocumentPickerViewController(forExporting:", picker)
        self.assertNotIn("public static func apply(_ bytes: Data", read(IOS_KIT / "PreferencesSettings.swift"))
        store = read(IOS_APP / "VaultStore.swift")
        self.assertIn("public var preferencesPort: PreferencesExport.AtomicSettingsPort", store)
        # An imported file re-reads the display settings, not an order: there is none stored.
        self.assertIn("cardLayout = VaultStore.storedCardLayout(", store)
        self.assertNotIn("SortMode", store)
        # The vault's own material is not readable through the port.
        self.assertIn("case .secret, .deviceBound:", store)
        # The port's write is non-throwing, so a port must not `throw` inside it.
        port_body = store.split("func write(_ key: String, _ value: PreferencesExport.Value) {")[1]
        self.assertNotIn("throw", port_body.split("\n    }\n")[0])

    def test_the_ios_settings_store_can_delete(self):
        # `PasswordVault.changePassword` rolls back by *removing* a setting that was absent before,
        # and `VaultStore.setInactivityLockSeconds(0)` relies on the same call. Without a declared
        # `remove` the kit does not compile, so it is pinned here as well as in the protocol.
        kit = read(IOS_KIT / "PasswordVault.swift")
        self.assertIn("func remove(_ key: String)", kit)
        self.assertIn("public func remove(_ key: String) { }", kit)
        bridge = read(ROOT / "ios/App/Sources/SharedPropertyListSettings.swift")
        self.assertIn("attempt { try engine.remove(key: key) }", bridge)

    def test_the_sandbox_executes_the_ports(self):
        run = read(SANDBOX / "run.sh")
        self.assertIn("Utilities/PreferencesExport.kt", run)
        self.assertIn("Utilities/AndroidPreferencesPort.kt", run)
        checks = read(SANDBOX / "Checks.kt")
        self.assertIn("portable preferences export", checks)

    def test_ios_interchange_is_shared_and_application_requires_atomic_port(self):
        self.assertFalse((IOS_KIT / "PreferencesExport.swift").exists())
        vocabulary = read(IOS_KIT / "PreferencesSettings.swift")
        for retired in ("parseDocument", "JSONSerialization", "static let catalog", "static let neverExported", "public static func apply", "public static func export"):
            self.assertNotIn(retired, vocabulary)
        service = read(IOS_APP / "SharedPreferences.swift")
        for required in ("IosPreferencesCodec().plan(", "IosPreferencesCodec().catalog", "IosPreferencesCodec().export(", "into port: PreferencesExport.AtomicSettingsPort", "try port.writeBatch(nativeValues(ready.values))"):
            self.assertIn(required, service)
        self.assertLess(service.index("let ready = try plan(bytes)"), service.index("try port.writeBatch(nativeValues(ready.values))"))
        self.assertNotIn("port.write(", service)
        boundary = read(IOS_KIT / "InterchangeAdapter.swift")
        self.assertNotIn("func preferences(", boundary)


if __name__ == "__main__":
    unittest.main()
