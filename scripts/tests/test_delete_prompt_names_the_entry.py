"""The question a removal asks is written once, and every client names what it will delete.

The phone has always asked *"Are you sure you want to remove the account "alice"?"* through
`Entry.privacyTitle()`. The desktop's dialog asked about *"this account"* — no name at all — even
though it already held the id of the entry it was about to delete, so a request left open while the
selection moved could not be told from the one the user meant. The iPhone gets its text from the
shared surface and was already named.

The sentence now lives in `VaultDeletePrompt.question`, the shared surface renders
it, and the desktop's dialog builds its question from it and appends only what is different there —
confirming dismisses the other forms and saves in the background, so the vault must be unlocked
again. `deleteConfirmationMessage` is that composition; the host passes the name of the entry the
request names, and the confirm handler deletes by the same id.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PROMPT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultDeletePrompt.kt"
WORDS = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultOperationStrings.kt"
SURFACES = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultOperationSurfaces.kt"
DIALOGS = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultDialogs.kt"
DESKTOP_HOST = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
IOS_HOST = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPortableSurface.kt"


class TheQuestionIsWrittenOnceTest(unittest.TestCase):
    def test_one_file_owns_the_sentence(self):
        # The sentence lives in the operation catalogue, which is where a translation can reach it;
        # `VaultDeletePrompt` asks that value rather than spelling the question a second time.
        words = WORDS.read_text(encoding="utf-8")
        self.assertIn("val deleteQuestion: (String) -> String =", words)
        self.assertIn('? This cannot be undone."', words)
        prompt = PROMPT.read_text(encoding="utf-8")
        self.assertIn("object VaultDeletePrompt {", prompt)
        self.assertIn("fun question(name: String): String = VaultOperationStrings().deleteQuestion(name)", prompt)
        self.assertNotIn('? This cannot be undone.', prompt, "the prompt spells the question a second time")

    def test_the_shared_surface_asks_it(self):
        self.assertIn('info("info", text.deleteQuestion(name))', SURFACES.read_text(encoding="utf-8"))

    def test_the_sandbox_compiles_the_file(self):
        # `run.sh` compiles the whole contract directory; a file outside that pattern is not compiled.
        glob = '"$ROOT"/ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/*/*.kt'
        self.assertIn(glob, (ROOT / "scripts/kotlin-sandbox/run.sh").read_text(encoding="utf-8"))
        self.assertTrue((ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/"
                                 "offlineotp/ui/portable/VaultDeletePrompt.kt").is_file())

    def test_no_other_production_file_spells_it(self):
        # Every spelling outside a test is a second copy that can drift out of step with the surface.
        pattern = re.compile(r"Are you sure you want to remove the account")
        for path in sorted(ROOT.rglob("*.kt")):
            text = path.read_text(encoding="utf-8", errors="replace")
            if not pattern.search(text):
                continue
            rel = path.relative_to(ROOT).as_posix()
            # Test sources spell the sentence out on purpose; only production files must share it.
            if (path.name.endswith("Test.kt") or "/src/test/" in rel or "/desktopTest/" in rel
                    or "/androidTest/" in rel or rel.startswith("scripts/") or rel.startswith("reports/")):
                continue
            self.assertEqual(WORDS.relative_to(ROOT).as_posix(), rel, rel)

    def test_the_shared_surface_names_by_the_label_first(self):
        surfaces = SURFACES.read_text(encoding="utf-8")
        self.assertIn("val name = label.ifBlank { issuer }", surfaces)
        self.assertNotIn("issuer.ifBlank { label }", surfaces)


class TheDesktopDialogNamesTheEntryTest(unittest.TestCase):
    def test_the_desktop_message_starts_from_the_shared_question(self):
        dialogs = DIALOGS.read_text(encoding="utf-8")
        self.assertIn("fun deleteConfirmationMessage(name: String): String =", dialogs)
        self.assertIn("VaultDeletePrompt.question(name)", dialogs)
        self.assertIn("import com.fairuniversal.offlineotp.ui.portable.VaultDeletePrompt", dialogs)

    def test_the_desktop_keeps_only_its_own_consequences(self):
        dialogs = DIALOGS.read_text(encoding="utf-8")
        self.assertIn("dismisses other forms and saves in", dialogs)
        self.assertIn("Make sure you have another way to sign in.", dialogs)

    def test_the_host_asks_with_the_entry_the_request_names(self):
        host = DESKTOP_HOST.read_text(encoding="utf-8")
        self.assertIn(
            "deleteMessage = deleteConfirmationMessage(vault.entryById(request.entryId)?.privacyTitle().orEmpty())",
            host)
        self.assertIn("import com.fairuniversal.offlineotp.ui.vault.deleteConfirmationMessage", host)

    def test_the_unnamed_question_is_gone_from_the_desktop(self):
        host = DESKTOP_HOST.read_text(encoding="utf-8")
        self.assertNotIn('"Remove this account from the vault?', host)

    def test_the_same_id_is_what_gets_deleted(self):
        host = DESKTOP_HOST.read_text(encoding="utf-8")
        request = host.index("val request = dialogs.pending")
        asking = host.index("vault.entryById(request.entryId)?.privacyTitle()", request)
        deleting = host.index("val target = vault.entryById(request.entryId)", request)
        self.assertLess(asking, deleting)


class TheAppleDialogIsTheSharedOneTest(unittest.TestCase):
    def test_the_iphone_renders_the_surface_text(self):
        host = IOS_HOST.read_text(encoding="utf-8")
        self.assertIn('"delete" -> SharedVaultEntryDialog(', host)
        self.assertIn('deleteMessage = row("info")?.title ?: dialog.message,', host)

    def test_the_apple_store_carries_no_copy(self):
        for path in sorted((ROOT / "ios").rglob("*.swift")):
            text = path.read_text(encoding="utf-8")
            self.assertNotIn("Are you sure you want to remove the account", text, path)
            self.assertNotIn("VaultStore.displayName", text, path)


class ThePhoneStillNamesTheEntryTest(unittest.TestCase):
    def test_the_android_prompt_uses_the_shared_identity(self):
        adapter = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt").read_text(encoding="utf-8")
        self.assertIn("dialogs.delete(entry.privacyTitle(),", adapter)
        self.assertIn("fun privacyTitle(): String = label.ifBlank { issuer }",
                      (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Database/Entry.kt").read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
