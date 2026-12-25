"""Email (FairEmail) accounts must exist on both clients, not just on Android.

`:jvm-adapters` has stored FairEmail accounts as `EMAIL` entries since the Android feature landed, but the
desktop client kept a hard-coded four-tab strip, so an email entry in a shared vault was filtered
into a category no tab could select. These guards keep the desktop tab strip, the action wiring,
the shared details rows and the documentation in step with the projection.
"""
import re
import unittest
from pathlib import Path
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
DESKTOP = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop"
DESKTOP_TEST = ROOT / "desktop/src/test/kotlin/com/fairuniversal/offlineotp/desktop"
APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"
CORE = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp"
MODEL_STRINGS = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultStrings.kt"


def text(path):
    return (ROOT / path).read_text(encoding="utf-8")


class DesktopEmailSupportTest(unittest.TestCase):
    def test_tab_strip_is_derived_from_the_projection(self):
        # The old hard-coded four-label strip must not come back: it silently dropped a category.
        # The labels are :jvm-adapters's shared table now (the same one the Compose screen and the
        # Android resources use), so the desktop no longer keeps a second copy to fall behind.
        titles = re.search(
            r"fun categoryTitle\([^)]*\): String = when \(.*?\n    \}",
            MODEL_STRINGS.read_text(encoding="utf-8"), re.S)
        self.assertIsNotNone(titles, "VaultStrings.categoryTitle must map every Category")
        # Every category needs a title, so a new core category cannot render a blank tab.
        for category in ("OTP", "NOTES", "SSH_KEYS", "PASSWORDS", "EMAILS"):
            self.assertIn(f"Category.{category} ->", titles.group(0))
        # The label itself is a catalogue field now, so a host can translate the tab strip.
        self.assertIn("Category.EMAILS -> categoryEmail", titles.group(0))
        self.assertIn('val categoryEmail: String = "Email"',
                      MODEL_STRINGS.read_text(encoding="utf-8"))

    def test_android_and_desktop_agree_on_the_tab_order(self):
        """`MainWindow` maps a tab index onto `Category.entries[index]`, so both lists must match."""
        core = (CORE / "View/EntryListPresentation.kt").read_text(encoding="utf-8")
        enum = re.search(r"enum class Category \{(.*?)\}", core, re.S).group(1)
        order = [name.strip() for name in enum.split(",") if name.strip()]
        self.assertEqual(["OTP", "NOTES", "SSH_KEYS", "PASSWORDS", "EMAILS"], order)

        # The native tab strip is gone; the shared category bar shows one label per Category, in
        # enum order, so the Android mapper is where the two lists have to agree.
        activity = read_main_activity()
        self.assertNotIn("R.string.tab_otp", activity)
        mapper = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultStrings.kt").read_text(encoding="utf-8")
        mapped = re.findall(r"category\w+ = t\(locale, \"(tab_\w+)\"\)", mapper)
        self.assertEqual(["tab_otp", "tab_notes", "tab_ssh_keys", "tab_passwords", "tab_email"], mapped)



    def test_desktop_email_control_is_headless_and_bounded(self):
        control = (DESKTOP / "control/EmailAccounts.kt").read_text(encoding="utf-8")
        for forbidden in ("javax.swing", "java.awt"):
            self.assertNotIn(forbidden, control, "the email control layer must stay headless")
        # org.json is reached through :jvm-adapters only (see test_desktop_module_boundary); the JSON
        # objects never appear as desktop types.
        self.assertNotIn("import org.json", control)
        self.assertIn("const val MAX_IMPORT_BYTES = com.fairuniversal.offlineotp.domain.FairEmailImport.MAX_BYTES", control)
        # Both clients show the same rows, built once in :jvm-adapters.
        self.assertIn("EmailMaterial.details(", control)

    def test_connection_details_are_shared_and_mask_passwords(self):
        material = (CORE / "Utilities/EmailMaterial.kt").read_text(encoding="utf-8")
        self.assertIn("data class Detail(", material)
        self.assertIn("const val SECRET_MASK", material)
        self.assertIn("fun details(account: Account, revealSecrets: Boolean)", material)
        # Android's card dialog uses the shared builder instead of its own row code.
        adapter = (APP / "View/AndroidVaultController.kt").read_text(encoding="utf-8")
        self.assertIn("EmailMaterial.details(actual.getEmailAccount(), revealSecrets = true)", adapter)
        self.assertNotIn('append("Auth type: ")', adapter)
        # The desktop dialog starts masked and only reveals on request.
        owner = (DESKTOP / "control/DesktopEmailDetails.kt").read_text()
        self.assertIn("var secretsVisible = false", owner)
        self.assertIn("request.secretsVisible = !request.secretsVisible", owner)

    def test_email_entries_stay_out_of_the_otp_editors(self):
        android_model = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/ManualEntryInput.kt").read_text(encoding="utf-8")
        # The one shared list keeps both forms from offering an imported kind again: the JVM form
        # takes its offerable kinds from the shared draft codec's allowlist, which holds only the
        # kinds a manual entry may be.
        self.assertIn("EntryDraftCodec().offerableKinds()", android_model,
                      "the form's offerable kinds come from the shared draft codec")
        codec = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryDraftCodec.kt").read_text(encoding="utf-8")
        self.assertIn("fun offerableKinds(): List<String> = EntryKindPolicy.manualCreationKindNames", codec,
                      "the codec delegates to the shared manual-kind policy")
        policy = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryKindPolicy.kt").read_text(encoding="utf-8")
        for kind in ("TOTP", "HOTP", "MOTP", "STEAM", "NOTE", "SSH_KEY"):
            self.assertIn("EntryRecordKind." + kind, policy)
        for kind in ("PASSWORD", "PASSWORD_ARCHIVE", "EMAIL"):
            self.assertNotIn("EntryRecordKind." + kind, policy,
                             "imported kinds (passwords, archives, email) never enter the shared allowlist")

    def test_the_feature_is_documented_for_both_clients(self):
        readme = text("README.md")
        self.assertIn("### Email accounts (FairEmail)", readme)
        self.assertIn("Passwords and Email tabs", readme)
        self.assertIn("**+ → Add email account**", readme)
        self.assertIn("**Add entry → Add email account…**", readme)
        self.assertIn("**Tools → Import FairEmail backup…**", readme)
        self.assertIn("View connection details", readme)
        changelog = text("CHANGELOG.md")
        unreleased = changelog.split("#### Unreleased", 1)[1]
        self.assertIn("Email accounts", unreleased)

    def test_email_coverage_exists_at_every_layer(self):
        # Core: the material round trip. Desktop: the control layer and the form.
        self.assertIn("fun connectionDetailsMaskPasswordsAndNameTheProtocols",
                      text("jvm-adapters/src/test/kotlin/com/fairuniversal/offlineotp/Utilities/EmailMaterialTest.kt"))
        self.assertIn("class EmailAccountsTest",
                      (DESKTOP_TEST / "control/EmailAccountsTest.kt").read_text(encoding="utf-8"))




if __name__ == "__main__":
    unittest.main()
