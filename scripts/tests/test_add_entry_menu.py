"""Guards for the add surface after the native menu was retired.

The Android speed dial, its `menu_fab.xml`, the hidden toolbar menu and the native
`Dialogs.ManualEntryDialog` are gone. The vault screen's header carries the add action and the tools
overflow, the tools catalogue opens in `SharedVaultToolsDialog`, and the add action opens the shared
entry form (`SharedManualEntryDialog`). Every action is a `VaultActions` callback the Activity builds
once per published frame. These checks read text; they do not run Android or Compose.
"""
from pathlib import Path
import re
import unittest
import xml.etree.ElementTree as ET
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "app/src/main/res"
APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"
MAIN = read_main_activity()
ADAPTERS = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault"
UI_FOUNDATION = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
ANDROID = "{http://schemas.android.com/apk/res/android}"


class AddEntrySurfaceTest(unittest.TestCase):
    def test_the_vault_frame_holds_only_the_shared_screen(self):
        # The frame that held the vault was a layout with one empty FrameLayout in it; it is built
        # in the activity now, so a layout file cannot grow a second view tree back into it.
        self.assertFalse((RES / "layout/activity_main.xml").exists(),
                         "the vault frame is built in code; a layout would be a second tree")
        main = MAIN
        frame = main.split("val content = android.widget.FrameLayout(this)", 1)[1].split(
            "setContentView(content)", 1)[0]
        self.assertIn("content.id = R.id.cardList", frame)
        self.assertNotIn("addView(", frame, "the frame must not gain a second view")
        for removed in ("menu/menu_fab.xml", "menu/menu_main.xml", "layout/component_tags.xml"):
            self.assertFalse((RES / removed).exists(), removed)
        main = MAIN
        for native in ("SpeedDialView", "TabLayout", "DrawerLayout", "setSupportActionBar",
                       "R.menu.menu_fab", "R.menu.menu_main"):
            self.assertNotIn(native, main, native)

    def test_the_shared_tool_bar_owns_the_add_and_import_actions(self):
        tools = (ADAPTERS / "VaultTools.kt").read_text(encoding="utf-8")
        # One ordered catalogue feeds the bar on Android and desktop; the add menu duplicated it.
        # The otpauth:// link left the tools bar (it is a backups-page surface now); the QR tools stay.
        for tool in ("SCAN_QR", "IMPORT_QR_IMAGE", "IMPORT_PASSWORDS", "IMPORT_EMAIL", "IMPORT_THUNDERBIRD",
                     "IMPORT_SSHBOSS", "EXPORT_PASSWORDS", "EXPORT_EMAIL", "EXPORT_THUNDERBIRD",
                     "EXPORT_SSHBOSS", "EXPORT_ENCRYPTED", "RESTORE_ENCRYPTED"):
            self.assertIn(tool, tools, tool)
        dialogs = (UI_FOUNDATION / "SharedVaultToolsDialog.kt").read_text(encoding="utf-8")
        # The catalogue has one presentation: the dialog the header's overflow opens.
        self.assertIn("fun SharedVaultToolsDialog(", dialogs)
        self.assertNotIn("SharedVaultToolsBar", dialogs)
        adapter = (ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultToolsBar.kt").read_text()
        self.assertIn("VaultTool.unavailablePageKeys(actions)", adapter)
        self.assertIn("toolGroups(resolvedSnapshot, backupAppendDateTime", adapter)
        screen = (UI_FOUNDATION / "SharedVaultScreenContent.kt").read_text()
        # The header, on the title's line: the add glyph and the overflow that opens the tools.
        self.assertIn("SharedVaultHeaderIconAction(", screen)
        self.assertIn("SharedVaultHeaderGlyph.ADD", screen)
        self.assertIn("SharedVaultHeaderGlyph.OVERFLOW", screen)
        self.assertIn("SharedVaultToolsDialog(", screen)
        self.assertNotIn("SharedVaultToolsBar(", screen)
        self.assertIn("toolGroups = vaultToolGroups(actions, appearance, state, settingsSnapshot, settingsSurfaces, backupAppendDateTime)", (ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultView.kt").read_text())

    def test_every_action_is_wired_once_and_stays_behind_the_session_guard(self):
        main = MAIN
        frame = main.split("val actions = VaultActions(", 1)[1].split("fun showEntryCategory", 1)[0]
        for callback in ("onAddEntry", "onImportUri", "onImportPasswords", "onImportEmail",
                         "onImportThunderbird", "onImportSshBoss", "onExportEncrypted",
                         "onRestoreEncrypted", "onExportArchives", "onExportPasswords",
                         "onExportEmail", "onExportThunderbird", "onExportSshBoss", "onLock"):
            self.assertIn(callback + " =", frame, callback)
        self.assertIn(".guarded { VaultSession.isCurrent(generation)", frame)
        # The QR paths survived: both the intent actions and the URI dialog still reach them.
        for path in ("INTENT_SCAN_QR -> scanQRCode()",
                     "INTENT_IMPORT_QR -> showOpenFileSelector(Constants.INTENT_MAIN_QR_OPEN_IMAGE)"):
            self.assertIn(path, main, path)
        dialog = main.split("fun MainActivity.openUriImportDialog()", 1)[1].split("private fun ", 1)[0]
        self.assertIn("onChooseImage", dialog)
        self.assertIn("scanQRCode()", dialog)

    def test_the_entry_form_is_the_shared_one(self):
        self.assertTrue((UI_FOUNDATION / "SharedManualEntryDialog.kt").exists())
        form = (UI_FOUNDATION / "SharedManualEntryDialog.kt").read_text(encoding="utf-8")
        self.assertIn("fun SharedManualEntryDialog(", form)
        # The size limits the native editor spelled itself are the shared bounds now.
        bounds = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/"
                  "PortableInputBounds.kt").read_text(encoding="utf-8")
        self.assertIn("MAX_NOTE_CHARACTERS: Int = com.fairuniversal.offlineotp.domain.PortableInputLimits.MAX_NOTE_CHARACTERS", bounds)
        portable_limits = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/PortableInputLimits.kt").read_text()
        self.assertIn("MAX_NOTE_CHARACTERS = 200", portable_limits)
        self.assertIn("PortableInputBounds.MAX_NOTE_CHARACTERS", form)
        host = (ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                "VaultView.kt").read_text(encoding="utf-8")
        self.assertIn("fun showEntryEditor(", host)
        self.assertIn("clearEntryEditor()", host)

    def test_no_device_test_drives_a_retired_add_menu(self):
        tests = ROOT / "app/src/androidTest/kotlin/com/fairuniversal/offlineotp"
        self.assertFalse((tests / "AddEntryMenuDeviceTest.kt").exists())
        for path in tests.glob("*.kt"):
            text = path.read_text(encoding="utf-8")
            self.assertNotIn("SpeedDialView", text, path.name)
            self.assertNotIn("R.id.speedDial", text, path.name)


if __name__ == "__main__":
    unittest.main()
