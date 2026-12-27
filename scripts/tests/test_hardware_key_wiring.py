"""Source-level guards for the experimental hardware-key integration.

These checks do not emulate CTAP/OATH or Android lifecycle and do not establish interoperability.
"""
import unittest
from pathlib import Path
from xml.etree import ElementTree as ET
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "app/src/main"
KOTLIN = APP / "kotlin/com/fairuniversal/offlineotp"
CORE_KOTLIN = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp"
ANDROID = "{http://schemas.android.com/apk/res/android}"


def source(path):
    return (KOTLIN / path).read_text(encoding="utf-8")


def core_source(path):
    return (CORE_KOTLIN / path).read_text(encoding="utf-8")


class HardwareKeyWiringTest(unittest.TestCase):
    def test_manifest_is_private_and_transports_are_optional(self):
        root = ET.parse(APP / "AndroidManifest.xml").getroot()
        permissions = {p.get(ANDROID + "name") for p in root.findall("uses-permission")}
        self.assertIn("android.permission.NFC", permissions)
        self.assertNotIn("android.permission.INTERNET", permissions)
        features = {f.get(ANDROID + "name"): f.get(ANDROID + "required") for f in root.findall("uses-feature")}
        self.assertEqual("false", features["android.hardware.nfc"])
        self.assertEqual("false", features["android.hardware.usb.host"])
        activities = {a.get(ANDROID + "name"): a for a in root.find("application").findall("activity")}
        for name in (".Activities.HardwareKeyActivity", ".Activities.HardwareUnlockActivity"):
            self.assertEqual("false", activities[name].get(ANDROID + "exported"))
            self.assertFalse(activities[name].findall("intent-filter"))

    def test_pinned_sdk_and_main_unlock_only(self):
        gradle = (ROOT / "app/build.gradle").read_text(encoding="utf-8")
        adapters = (ROOT / "jvm-adapters/build.gradle").read_text(encoding="utf-8")
        # Portable and Android SDK modules stay aligned on the SDK 37 release. The app compiles
        # against the android transport; the OATH and FIDO2 clients are consumed in :jvm-adapters,
        # which exports core/oath/fido as api, so each pin is asserted where it is used — the app
        # imports no oath or fido type of its own and does not restate those artifacts.
        self.assertIn("com.yubico.yubikit:android:3.3.0", gradle)
        for module in ("core", "oath", "fido"):
            self.assertIn(f"com.yubico.yubikit:{module}:3.3.0", adapters)
        for module in ("oath", "fido"):
            self.assertNotIn(f"com.yubico.yubikit:{module}:3.3.0", gradle)
        main = read_main_activity()
        settings = source("Activities/SettingsActivity.kt")
        auth = source("Activities/AuthenticateActivity.kt")
        self.assertIn("challenge.putExtra(Constants.EXTRA_AUTH_ALLOW_HARDWARE, true)", main)
        self.assertNotIn("EXTRA_AUTH_ALLOW_HARDWARE", settings)
        self.assertIn("hardwareAttempt.complete(hardwareTicket, VaultSession.generation(), hardwarePending && !isFinishing(), resultCode == RESULT_OK)", auth)
        self.assertIn("finishWithResult(true, null, hardwareGeneration)", auth)

    def test_unwrap_is_verified_and_secrets_do_not_cross_intents(self):
        unlock = source("Activities/HardwareUnlockActivity.kt")
        self.assertIn("HardwareUnlockEnvelope.open(envelope, prf)", unlock)
        self.assertIn("DatabaseHelper.readVault(this, SecretKeySpec(raw, \"AES\"))", unlock)
        self.assertIn("VaultSession.offerDerivedKey(raw, generation)", unlock)
        self.assertIn("current.contentEquals(envelope)", unlock)
        self.assertIn("raw?.fill(0)", unlock)
        self.assertNotIn("putExtra(", unlock)
        self.assertIn('"userVerification" to "required"', core_source("Utilities/HardwareFidoClient.kt"))
        self.assertIn('"prf" to', core_source("Utilities/HardwareFidoClient.kt"))

    def test_irreversible_commands_check_permission_and_never_overwrite(self):
        oath = core_source("Utilities/HardwareOathClient.kt")
        self.assertIn("session.credentials.any { it.id.contentEquals(data.id) }", oath)
        self.assertIn('if (!permitted()) throw IllegalStateException("Hardware operation was canceled")', oath)
        self.assertLess(oath.index("if (!permitted())", oath.index("fun copyToKey")), oath.index("session.putCredential"))
        calculate = oath[oath.index("fun calculate"):]
        self.assertLess(calculate.index("if (!permitted())"), calculate.index("session.calculateCode"))
        self.assertIn("data.destroy()", oath)
        self.assertIn("seed.fill(0)", oath)
        deletion = oath[oath.index("fun deleteFromKey"):oath.index("fun canCopy")]
        for check in ("require(confirmed)", "session.deviceId == deviceId", "it.id.contentEquals(credential.id)",
                      "it.oathType == credential.oathType", "it.issuer == credential.issuer",
                      "it.accountName == credential.accountName", "require(matches.size == 1)"):
            self.assertIn(check, deletion)
        self.assertLess(deletion.index("if (!permitted())"), deletion.index("session.deleteCredential"))
        self.assertNotIn("calculateCode", deletion)

    def test_android_deletion_uses_shared_confirmation_and_retires_stale_accounts(self):
        screen = source("Activities/HardwareKeyActivity.kt")
        deletion = screen[screen.index("private fun confirmAccountDeletion"):screen.index("private fun confirmHotp")]
        self.assertIn("HardwareOathDeleteComposeView", deletion)
        self.assertNotIn("String(pin)", deletion)
        self.assertIn("revision != listRevision || !sessionReady()", deletion)
        self.assertIn("flow.submit", deletion)
        owner = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/HardwareAccountMutationFlow.kt").read_text()
        self.assertLess(owner.index("port.retireAccounts()"), owner.index("execute()"))
        self.assertIn("override fun retireAccounts() = renderAccounts", screen)
        self.assertIn("interruptedMessage = R.string.hardware_delete_uncertain", deletion)

    def test_rename_collision_identity_and_cancellation_checks_precede_one_command(self):
        oath = core_source("Utilities/HardwareOathClient.kt")
        rename = oath[oath.index("fun renameOnKey"):oath.index("fun canCopy")]
        for check in ("require(confirmed)", "session.deviceId == deviceId", "it.id.contentEquals(credential.id)",
                      "it.period == credential.period", "require(matches.size == 1)",
                      "credentials.none { it.id.contentEquals(newId) }"):
            self.assertIn(check, rename)
            self.assertLess(rename.index(check), rename.index("session.renameCredential"))
        self.assertLess(rename.index("if (!permitted())"), rename.index("session.renameCredential"))
        self.assertEqual(1, rename.count("session.renameCredential"))
        self.assertNotIn("calculateCode", rename)
        screen = source("Activities/HardwareKeyActivity.kt")
        native = screen[screen.index("private fun confirmAccountRename"):screen.index("private fun confirmAccountDeletion")]
        self.assertIn("HardwareOathRenameComposeView", native)
        self.assertIn("ownsPrompt = { composeDialog === view }", native)
        self.assertIn("val admission = flow.submit(issuer, name)", native)
        owner = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/HardwareAccountMutationFlow.kt").read_text()
        self.assertIn("port.accountRevision() == revision", owner)
        self.assertIn("port.generation() == generation", owner)
        self.assertIn("OathRenamePolicy().names", owner)
        self.assertIn("revision != listRevision || !sessionReady()", native)
        self.assertIn("interruptedMessage = R.string.hardware_rename_uncertain", native)
        ui = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwareOathDialog.kt").read_text()
        policy = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableHardwareSummary.kt").read_text()
        self.assertIn('!busy && capable && name.isNotEmpty() && confirmation == "RENAME"', policy)
        self.assertIn('!busy && confirmation == "DELETE"', policy)
        self.assertNotIn("rememberSaveable", ui)
        self.assertIn('if (accepting && HardwareInteractionPolicy.canRename(busy, true, name, confirmation))', ui)
        self.assertIn('if (accepting && HardwareInteractionPolicy.canDelete(busy, confirmation))', ui)

    def test_uncertain_hotp_and_key_writes_are_not_misrepresented(self):
        screen = source("Activities/HardwareKeyActivity.kt")
        self.assertIn("HardwareOathClient.Account(it.credential, null, 0)", screen)
        self.assertIn("interruptedMessage = if (hotp) R.string.hardware_hotp_uncertain", screen)
        self.assertIn("interruptedMessage = R.string.hardware_copy_uncertain", screen)
        self.assertIn("account.usableAt(clock())", screen)
        # The name rule lives in `domain.AccountName` now, so this pins the call rather than a second
        # spelling of the sanitising inside the activity; the character policy is pinned where it lives.
        self.assertIn("AccountName.of(issuer, account, activity.getString(R.string.hardware_unnamed))", screen)
        record = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/AccountName.kt").read_text()
        self.assertIn("CharCategory.FORMAT -> Unit", record)
        self.assertIn("char.isHighSurrogate()", record)
        adapter = core_source("Utilities/HardwareFidoClient.kt")
        self.assertIn("toMap(SerializationType.CBOR)", adapter)
        # The window is an empty frame built in the activity; the form is the shared Compose dialog.
        self.assertFalse((APP / "res/layout/activity_hardware_unlock.xml").exists())
        self.assertIn("setContentView(android.widget.FrameLayout(this))",
                      source("Activities/HardwareUnlockActivity.kt"))

    def test_lifecycle_and_reset_revoke_the_shortcut(self):
        key_screen = source("Activities/HardwareKeyActivity.kt")
        unlock = source("Activities/HardwareUnlockActivity.kt")
        discovery = source("Utilities/HardwareKeyDiscovery.kt")
        self.assertIn("override fun onStop()", key_screen)
        self.assertIn("override fun onStop()", unlock)
        self.assertIn("state.cancel()", key_screen)
        self.assertIn("state.cancel()", unlock)
        self.assertIn("discard(value as T)", discovery)
        self.assertIn("op.releaseOnce()", discovery)
        settings = source("Utilities/Settings.kt")
        self.assertIn("HardwareUnlockStore.clearOnVaultChange(editor)", settings)
        database = source("Utilities/DatabaseHelper.kt")
        reset = database[database.index("fun wipeDatabase("):]
        self.assertLess(reset.index("HardwareUnlockStore.clearAfterReset"), reset.index("FileHelper.delete"))

    def test_every_desktop_hardware_operation_uses_the_shared_handoff(self):
        """One input, one result, one cancellation: five controllers used to implement it privately.

        Each copy had to wipe a PIN, a vault key or a detached entry on every abandonment path and to
        refuse a result the screen can no longer adopt. A miss there leaves a secret alive, so the
        rules now live in `OperationHandoff` and the controllers only say what to wipe.
        """
        shared = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/OperationHandoff.kt").read_text(encoding="utf-8")
        for rule in ("fun take(): I?", "fun offer(value: R): Boolean", "fun takeResult(): R?",
                     "fun cancel()", "interface OperationLock"):
            self.assertIn(rule, shared)
        # A refused offer releases the value here, not in the host, or a late worker leaks it.
        self.assertIn("if (!accepted) discard(value)", shared)
        control = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control"
        controllers = ("DesktopHardwareUnlock.kt", "DesktopHardwareEnrollment.kt", "DesktopHardwareCopy.kt",
                       "DesktopHardwareOath.kt", "DesktopHardwareRemoval.kt", "DesktopUnlockOperation.kt")
        for name in controllers:
            text = (control / name).read_text(encoding="utf-8")
            # The removal prompt stores no secret at all, so it has nothing to hand off.
            if name == "DesktopHardwareRemoval.kt":
                continue
            self.assertIn("OperationHandoff", text, name)
            self.assertNotIn("@Synchronized fun take", text, name)
            self.assertNotIn("@Synchronized fun offer", text, name)
            self.assertNotIn("@Synchronized fun takeResult", text, name)
        # Both JVM clients share one lock adapter; the Apple clients will supply a Mutex adapter.
        lock = core_source("Utilities/JvmOperationLock.kt")
        self.assertIn("class JvmOperationLock : OperationLock", lock)
        self.assertIn("ReentrantLock", lock)
        # Android now hands its PIN and detached entry through the shared owner too, instead of
        # wiping them at each exit by hand.
        android = source("Activities/HardwareKeyActivity.kt")
        self.assertIn("OperationHandoff<CommandInput, Unit>(", android)
        self.assertIn("private class CommandInput(", android)
        self.assertIn("fun release() { pin?.fill('\\u0000'); entry?.destroy() }", android)
        self.assertIn("input.cancel()", android)
        # The old duplicated release path is gone: no call site wipes the PIN and destroys the entry
        # itself, and the untaken-input case no longer repeats that pair on the early return.
        self.assertNotIn("{ explicitPin?.fill('\\u0000'); entry?.destroy() }", android)
        self.assertNotIn("if (!sessionReady()) { explicitPin?.fill('\\u0000'); entry?.destroy(); return }", android)
        unlock = source("Activities/HardwareUnlockActivity.kt")
        self.assertIn("OperationHandoff<CharArray, Unit>(chars", unlock)
        self.assertIn("{ handoff.cancel() }", unlock)
        self.assertNotIn("{ chars.fill('\\u0000') }", unlock)
        # The busy/progress envelope is still host UI on Android and the Swift readers still keep
        # their own callbacks: recorded as open, not claimed.
        self.assertIn("deviceBusy = true", android)

    def test_readme_names_hardware_limits_and_password_fallback(self):
        readme = (ROOT / "README.md").read_text(encoding="utf-8")
        for text in ("alternative", "not a mandatory second factor", "Nitrokey Pro",
                     "FIDO2 PRF", "NFC and USB-C", "protocol/firmware support"):
            self.assertIn(text, readme)


    def test_the_page_state_lives_on_the_controller_the_frame_will_own(self):
        """The window and the work are separate: the activity forwards, the controller owns state."""
        screen = source("Activities/HardwareKeyActivity.kt")
        self.assertEqual(1, screen.count("class HardwarePageController("))
        host, controller = screen.split("class HardwarePageController(", 1)
        self.assertIn("private val activity: Activity,", controller)
        self.assertIn("private val settingsProvider: () -> Settings?,", controller)
        self.assertIn("private val generation: Long", controller)
        self.assertIn("fun attach(page: HardwareKeysComposeView)", controller)
        self.assertIn("fun dispatch(key: String, typedPassword: CharArray)", controller)
        # The window belongs to whatever hosts the page; the controller never opens one.
        self.assertNotIn("setContentView(", controller)
        self.assertNotIn("startActivity(", controller)
        self.assertNotIn("HardwareKeysComposeView(", controller)
        self.assertIn("private var controller: HardwarePageController? = null", host)
        for forwarded in ("controller?.resume()", "controller?.pause()", "controller?.stop()",
                          "controller?.locked()", "controller?.close()"):
            self.assertIn(forwarded, host)
        # One shipping page view, constructed by the host and handed to the controller.
        self.assertEqual(1, screen.count("HardwareKeysComposeView(this, ::dispatchHardwarePageAction)"))

    def test_the_vault_frame_hosts_the_page_instead_of_opening_a_window(self):
        """The page is the frame's overlay now; only the settings page still opens the old window."""
        main = read_main_activity()
        host = source("Activities/HardwarePageHost.kt")
        self.assertNotIn("Intent(this, HardwareKeyActivity::class.java)", main)
        self.assertIn("private var hardwarePageHost: HardwarePageHost? = null", main)
        self.assertIn("HardwarePageHost(this, container, { settings })", main)
        self.assertIn("onHardwareOath = { openHardwarePage(HardwarePageAction.LIST) }", main)
        self.assertIn("hardwarePageHost?.resume()", main)
        self.assertIn("hardwarePageHost?.pause()", main)
        self.assertIn("hardwarePageHost?.stop()", main)
        self.assertIn("hardwarePageHost?.locked()", main)
        # Back closes the top page before the frame, so an overlay cannot be stranded behind it. The
        # order lives in one list now instead of a chain of `if`s per page.
        back = main.split("override fun onBackPressed() {", 1)[1].split("override fun onStop()", 1)[0]
        self.assertIn("val top = openPages().firstOrNull { it.isOpen }", back)
        self.assertIn("top.close()", back)
        self.assertIn("super.onBackPressed()", back)
        self.assertIn(
            "private fun openPages(): List<VaultPageHost> = listOfNotNull(aboutPageHost, hardwarePageHost)",
            main,
        )
        # The overlay lives on the activity's content view: publishComposeVault clears cardList.
        opened = main.split("internal fun openHardwarePage(action: String) {", 1)[1].split("}", 1)[0]
        self.assertIn("findViewById<ViewGroup>(android.R.id.content)", opened)
        self.assertNotIn("cardList", opened)
        # The host draws a page, it does not own one: no window, no second composition.
        self.assertNotIn("startActivity(", host)
        self.assertNotIn("setContentView(", host)
        self.assertIn("HardwareKeysComposeView(activity)", host)
        self.assertIn("container.addView(view", host)
        self.assertIn("container.removeView(view)", host)

if __name__ == "__main__":
    unittest.main()
