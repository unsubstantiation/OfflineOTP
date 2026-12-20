"""The shared entry-action router takes its words from a value, not fifteen defaults.

`SharedVaultEntryDialog` routes three dialogs — PIN entry, HOTP counter confirmation, delete confirmation —
and every one of its fifteen messages was a parameter with an English default. Android never saw English
because the `:ui` adapter passes translated text from `VaultDialogStrings`; the Kotlin/Native unlock screen
passes nothing, and had fifteen parameters to fill before it could translate a single word.

The fix keeps every parameter, all nullable, where `null` means "use the value". The guard pins three
things that could silently regress: the adapter still passes each field (so Android rendering is unchanged),
the router references every member of the value, and `Cancel` is resolved once rather than three times —
all three branches show the same button, and three copies is three chances to translate it differently.

What this does not prove: no iOS build, no Android build, no device. The iOS host still passes nothing, so
it now *can* take a value but still renders English until someone gives it one — this slice built the
seam, not the translation.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "SharedVaultEntryStrings.kt"
DIALOG = VAULT / "SharedVaultEntryDialog.kt"
ADAPTER = ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultEntryDialog.kt"
IOS_HOST = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPortableSurface.kt"


def field_names():
    names = set()
    for line in STRINGS.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line.startswith("val ") and ": String =" in line:
            names.add(line[4:line.index(":")])
    return names


StringsExpected = (
    "pinTitle", "pinLabel", "pinConfirm", "pinFailure",
    "counterTitle", "counterMessage", "counterConfirm", "counterFailure",
    "deleteTitle", "deleteMessage", "deleteConfirm", "deleteFailure",
    "cancel",
)


class SharedVaultEntryStringsTest(unittest.TestCase):
    def test_the_value_covers_all_three_dialogs(self):
        self.assertEqual(
            sorted(StringsExpected), sorted(field_names()))

    def test_no_signature_default_is_english_any_more(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], re.findall(r'\w+: String = "[A-Z]', text))

    def test_every_message_falls_back_to_the_value(self):
        text = DIALOG.read_text(encoding="utf-8")
        for field in field_names():
            self.assertIn("strings." + field, text)

    def test_cancel_is_resolved_once(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertIn("val cancel = cancelLabel ?: strings.cancel", text)
        self.assertEqual(3, text.count("dismissLabel = cancel"))

    def test_the_android_adapter_still_passes_every_field(self):
        adapter = ADAPTER.read_text(encoding="utf-8")
        for label in ("pinTitle", "pinLabel", "pinConfirmLabel", "pinFailure", "counterTitle",
                      "counterMessage", "counterConfirmLabel", "counterFailure", "deleteTitle",
                      "deleteMessage", "deleteConfirmLabel", "deleteFailure", "cancelLabel"):
            self.assertIn("%s = " % label, adapter)

    def test_the_ios_host_takes_the_defaults_for_now(self):
        host = IOS_HOST.read_text(encoding="utf-8")
        self.assertIn("SharedVaultEntryDialog(", host)
        self.assertNotIn("SharedVaultEntryStrings(", host)


if __name__ == "__main__":
    unittest.main()
