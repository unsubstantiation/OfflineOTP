"""The unlocked vault is one view file for every JVM host.

The split this pins down used to be two screens: `ui-foundation/src/jvmHostMain`'s `VaultScreen` and an
Android-only `VaultComposeView` that subclassed `AbstractComposeView` to mount it and own the entry
editors. The rendering was already shared, so the second file was lifecycle plumbing mislabelled as
a platform screen — and it grew its own dialog state, its own `clear()` and its own copy of every
`owns*` check.

There is now one `VaultView.kt` in the shared source set: `VaultView` is the screen, and
`VaultViewHost` is the same state holder the Android View used to be, without being a View. Android
mounts it in a plain `ComposeView`; the desktop composes `VaultView` directly. This guard fails if a
second vault screen file reappears, if either host grows its own copy, or if the host starts holding
session material.

What this does not prove: no composable is executed, no dialog is opened, and no device or desktop
window was measured. It is a source-shape check beside the sandbox compile.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / "ui-foundation/src"
VIEW = UI / "jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultView.kt"
ANDROID_VAULT = UI / "androidMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
COMPOSE_MAIN = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivityVaultView.kt"


def read(path):
    return path.read_text(encoding="utf-8")


class SharedVaultViewTest(unittest.TestCase):
    def test_one_vault_view_file_and_no_second_screen(self):
        self.assertTrue(VIEW.is_file(), "missing the shared vault view")
        self.assertFalse((UI / "jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultScreen.kt").exists(),
                         "VaultScreen must not exist beside VaultView")
        self.assertFalse((ANDROID_VAULT / "VaultComposeView.kt").exists(),
                         "the vault screen must not live in androidMain")
        hosts = [path for path in UI.rglob("*.kt")
                 if re.search(r'\b(fun|class)\s+VaultScreen\b', read(path))]
        self.assertEqual([], hosts, "a second vault screen reappeared")

    def test_the_view_and_its_host_live_in_the_shared_source_set(self):
        text = read(VIEW)
        self.assertIn("fun VaultView(", text)
        self.assertIn("class VaultViewHost(", text)
        self.assertIn(") : NoticePage {", text)
        self.assertIn("    fun Content() {", text)
        self.assertIn("SharedVaultScreenContent(", text)
        # The editor stack is still the shared one; moving it here did not reimplement a form.
        for dialog in ("ManualEntryDialog(", "PasswordEntryDialog(", "EmailEntryDialog(",
                       "ImportSurfaceContent(", "TransferSurfaceContent("):
            self.assertIn(dialog, text, dialog)

    def test_both_jvm_hosts_use_the_same_view(self):
        desktop = read(COMPOSE_MAIN)
        self.assertIn("VaultView(\n", desktop)
        self.assertNotIn("VaultScreen(", desktop)
        activity = read(ACTIVITY)
        self.assertIn("VaultViewHost(", activity)
        # Android mounts through the :ui factory (the app module has no Compose plugin).
        self.assertIn("vaultComposeView(this, view)", activity)
        self.assertNotIn("setContent {", activity)
        # The View subclass is gone, not renamed: Android mounts ordinary Compose content.
        self.assertNotIn("AbstractComposeView", activity)
        self.assertNotIn("VaultComposeView", activity)

    def test_the_host_holds_no_session_or_platform_type(self):
        text = read(VIEW)
        for forbidden in ("SecretKey", "VaultSession", "DatabaseHelper", "SharedPreferences",
                          "android.", "java.awt", "javax.swing"):
            self.assertNotIn(forbidden, text, forbidden)
        # Identity checks survived the move: an old dialog's callback cannot submit into a new one.
        for guard in ("ownsEmailCreation", "ownsPasswordCreation", "ownsEmailEditor",
                      "ownsPasswordEditor", "ownsSshBossRead", "ownsSshBossImport",
                      "ownsSshBossExport", "ownsEntryEditor"):
            self.assertIn(guard, text, guard)
        self.assertIn("if (host.render(next))", text)
        self.assertIn("host.close()", text)


if __name__ == "__main__":
    unittest.main()
