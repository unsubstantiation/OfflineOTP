"""SSH key entries also carry the connection details a user needs to log in.

Host name, port, user name and password are stored beside the key material, inside the encrypted
vault and its encrypted backups. The password is a secret: it is never logged, never on a concealed
card face, and only copied or revealed on an explicit request. These guards pin the three surfaces
(core persistence, the Android editor, the shared desktop UI) that must agree on that.
"""
import re
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "app/src/main"
UI_FOUNDATION = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
ADAPTERS = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault"
DESKTOP = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop"
DOMAIN = ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain"
CORE = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp"
ANDROID = "{http://schemas.android.com/apk/res/android}"


def read(path):
    return Path(path).read_text(encoding="utf-8")


class CoreSshConnectionTest(unittest.TestCase):
    def test_every_build_reads_one_destination_type(self):
        self.assertFalse((CORE / "Utilities/SshConnection.kt").exists())
        source = read(DOMAIN / "SshEntryCodec.kt")
        for bound in ("MAX_HOST_CHARS = 255", "MAX_USERNAME_CHARS = 128", "MAX_PASSWORD_CHARS = 256", "in 1..65535"):
            self.assertIn(bound, source)
        # The password must never leak through a generated toString().
        self.assertIn('override fun toString() = "SshDestination(redacted)"', source)
        self.assertNotIn("data class", source)

    def test_the_json_keys_are_ssh_only_and_unset_ones_are_not_written(self):
        writer = read(DOMAIN / "EntryRecordWriter.kt")
        block = writer.split("if (parameters.kind == EntryRecordKind.SSH_KEY && ssh != null) {", 1)[1]
        for guard, key in (("ssh.host.isNotEmpty()", "ssh_host"), ("ssh.port != 0", "ssh_port"),
                           ("ssh.username.isNotEmpty()", "ssh_username"), ("ssh.password.isNotEmpty()", "ssh_password")):
            self.assertRegex(block, re.escape("if (" + guard + ") ") + r'\w+\("' + key + '"')

    def test_entries_keep_the_connection_beside_the_keys(self):
        entry = read(CORE / "Database/Entry.kt")
        self.assertIn("fun getSshConnection()", entry)
        # Equality ignores the password but notices a different target.
        self.assertIn("sshIdentity()", entry)

    def test_the_password_is_never_logged(self):
        # A static message may name the concept; a log call may never interpolate the value.
        leak = re.compile(r"\$\{[^}]*(?:[Pp]assword|getSshConnection\()[^}]*\}|\.password\b")
        for path in list((ROOT / "jvm-adapters/src/main").rglob("*.kt")) + \
                list((ROOT / "app/src/main").rglob("*.kt")) + \
                list((ROOT / "desktop/src/main").rglob("*.kt")):
            for line in read(path).splitlines():
                if re.search(r"\b(?:Log|println|printStackTrace)", line) and leak.search(line):
                    with self.subTest(file=str(path.relative_to(ROOT)), line=line.strip()):
                        self.fail("a log call may interpolate the SSH password")


class SharedSshConnectionEditorTest(unittest.TestCase):
    """The SSH fields live in the shared editor now; the native dialog that held them is dead."""

    def setUp(self):
        self.dialog = read(UI_FOUNDATION / "SharedManualEntryDialog.kt")
        self.input = read(ADAPTERS / "ManualEntryInput.kt")
        self.strings = read(APP / "res/values/strings_main.xml")

    def test_the_editor_has_a_row_for_each_field(self):
        for field in ("sshHost", "sshPort", "sshUsername", "sshPassword"):
            with self.subTest(field=field):
                self.assertIn(f"input.{field}", self.dialog, f"the shared editor lost the {field} field")

    def test_the_rows_follow_the_ssh_type(self):
        # One condition decides whether the four rows are drawn at all.
        self.assertIn('val ssh = input.kind == "SSH_KEY"', self.dialog)
        ssh_block = self.dialog.split("if (ssh) {", 1)[1].split("if (EntryEditorActionPolicy.editActions", 1)[0]
        for field in ("sshHostField", "sshPortField", "sshUsernameField", "sshPasswordField"):
            with self.subTest(field=field):
                self.assertIn(f"strings.{field}", ssh_block, f"{field} must only be offered for an SSH key")

    def test_the_password_is_wiped_on_dismiss(self):
        self.assertIn('sshPassword = ""', self.input, "dismissal must clear the SSH password")
        self.assertIn("fun withoutSecrets()", self.input)

    def test_the_copy_menu_offers_the_password_only_when_it_is_stored(self):
        adapter = read(APP / "kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt")
        # Presence and order are the shared chooser policy's non-empty rule over the stored
        # material; the adapter passes the material itself and labels the policy's choices.
        self.assertIn("SshCopyPolicy.fields(keys.publicKey, keys.privateKey,", adapter)
        self.assertIn("connection?.password.orEmpty())", adapter)
        self.assertIn("SshCopyField.PASSWORD -> context.getString(R.string.ssh_password)", adapter)
        self.assertIn("actual.getSshConnection()?.password.orEmpty())", adapter)
        self.assertIn("SshCopyPolicy.value(choices[index], current.publicKey, current.privateKey,", adapter)
        shared = read(ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/SshCopyPolicy.kt")
        self.assertIn("fun fields(publicKey: String, privateKey: String, password: String)", shared)
        self.assertIn("fields(publicKey.isNotEmpty(), privateKey.isNotEmpty(), password.isNotEmpty())", shared)




if __name__ == "__main__":
    unittest.main()
