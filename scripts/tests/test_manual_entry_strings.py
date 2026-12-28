"""The shared OTP / note / SSH-key form takes its words from the host.

`SharedManualEntryDialog` is the third of the three entry forms and the one with the most conditional
copy: the type line, the edit-mode note, the three "remove stored secret" actions with their undo
labels, twelve field labels, and the edit-mode action row. All of it was English in `:ui-foundation`.

`:ui-foundation` cannot import `:jvm-adapters`, so the messages sit beside the dialog as
`SharedManualEntryStrings` with the English text as the default. Android renders its own entry screens,
so the desktop (no resource bundle) and the Kotlin/Native host render these defaults.

These guards keep the mapping whole and the literals out:

* the dialog contains no visible literal — including the label form
  `EntryInputField("Issuer", …)`, which is a third way of writing visible text and which the first
  version of the module-wide count missed;
* every field of the value is referenced, so a message cannot be added and quietly stay English;
* protocol vocabulary stays data: `TOTP`, `HOTP`, `STEAM`, `MOTP`, `NOTE`, `SSH_KEY`, `SHA1`/`SHA256`/
  `SHA512` may remain literals, and only `SSH_KEY` is renamed (to `Keys`);
* the three removal actions are separate fields, because they name different secrets and a translation
  may need a different object for each.

What this does not prove: no Android build, no device, no desktop window. Nothing here shows the form's
conditional sections fit on a small screen, or that a translated field label is not clipped.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
IOS_CONTROLLER = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
                  / "SharedPortableSurface.kt")
# Fields no form body can read: the QR overlay the edit form opens says these two words, and the host
# that mounts the overlay reads them.
HOST_FACING = {"qrTitle", "close"}
STRINGS = VAULT / "SharedManualEntryStrings.kt"
DIALOG = VAULT / "SharedManualEntryDialog.kt"

LITERAL = re.compile(r'(?:Text|ForestTextAction|EntryInputField)\(\s*(?:text\s*=\s*|label\s*=\s*)?"', re.S)
PROTOCOL = {"TOTP", "HOTP", "STEAM", "MOTP", "NOTE", "SSH_KEY", "SHA1", "SHA256", "SHA512"}


def fields():
    return set(re.findall(r'val (\w+): (?:String|\(\w+\) -> String)', STRINGS.read_text(encoding="utf-8")))


class ManualEntryStringsTest(unittest.TestCase):
    def test_the_value_covers_the_form(self):
        self.assertGreaterEqual(len(fields()), 35)

    def test_the_value_still_defaults_to_the_english_text(self):
        source = STRINGS.read_text(encoding="utf-8")
        self.assertIn("data class SharedManualEntryStrings(", source)
        self.assertIn('val addTitle: String = "Add entry"', source)
        self.assertIn('val hiddenNoteField: String = "Hidden Note"', source)

    def test_the_dialog_has_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], LITERAL.findall(text))
        prose = [found for found in re.findall(r'"([A-Za-z][^"]{2,})"', text) if found not in PROTOCOL]
        self.assertEqual([], prose, "visible prose left: %s" % prose)
        self.assertIn("strings.typeLine(", text)
        self.assertIn("strings.algorithmLine(input.algorithm)", text)
        # The note form names the same two stored fields by what a note holds.
        self.assertIn("EntryInputField(if (note) strings.nameField else strings.issuerField,", text)
        self.assertIn("EntryInputField(if (note) strings.subtitleField else strings.accountField,", text)

    def test_the_note_form_names_its_two_fields_for_a_note(self):
        """
        A note is not an OTP account. Its form still writes the issuer and label fields, because
        that is where a note's name and subtitle are stored on every client, so the two labels a
        note's form draws are Name and Subtitle while no stored key, search field, export column or
        card moves: only the wording of those two rows differs.
        """
        source = STRINGS.read_text(encoding="utf-8")
        self.assertIn('val nameField: String = "Name"', source)
        self.assertIn('val subtitleField: String = "Subtitle"', source)
        dialog = DIALOG.read_text(encoding="utf-8")
        self.assertEqual(1, dialog.count('val note = input.kind == "NOTE"'))
        self.assertIn("strings.nameField else strings.issuerField", dialog)
        self.assertIn("strings.subtitleField else strings.accountField", dialog)
        # The stored field names stay the shared ones: a note's name still lands in `issuer` and
        # its subtitle in `label`, so search, copy, export and the other clients read one entry.
        self.assertIn("input = input.copy(issuer = it)", dialog)
        self.assertIn("input = input.copy(label = it)", dialog)

    def test_every_field_is_referenced(self):
        text = DIALOG.read_text(encoding="utf-8")
        missing = sorted(field for field in fields()
                         if field not in HOST_FACING and "strings." + field not in text)
        self.assertEqual([], missing, "unused style fields: %s" % missing)

    def test_the_host_facing_fields_are_the_overlay_the_form_opens(self):
        """
        The QR overlay is not part of the form body, so its two words are read where the overlay is
        opened. Pinning that here keeps them from becoming unused spelling nothing renders.
        """
        self.assertEqual({"qrTitle", "close"}, HOST_FACING)
        controller = IOS_CONTROLLER.read_text(encoding="utf-8")
        for field in HOST_FACING:
            self.assertNotIn("strings." + field, DIALOG.read_text(encoding="utf-8"), field)
            self.assertIn("manualEntryStrings." + field, controller, field)

    def test_the_entry_surface_is_the_contract_s_and_carries_its_mode(self):
        """
        The editor surface used to be built in Swift, which decided the mode by *naming* it: the title
        "Edit entry" was the only signal, and both hosts compared against it. The contract builds the
        surface now and says the mode in a row, so no host reads display text.
        """
        surfaces = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portal")
        del surfaces
        operation_surfaces = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui"
                              / "portable/VaultOperationSurfaces.kt").read_text(encoding="utf-8")
        self.assertIn('PortableSurfaceState("editor", if (editing) text.editEntry else text.addEntry', operation_surfaces)
        self.assertIn('rows += info(editingKey, text.editEntry, editing.toString())', operation_surfaces)
        controller = IOS_CONTROLLER.read_text(encoding="utf-8")
        self.assertIn("val editingEntry = rowValue(VaultOperationSurfaces.editingKey) == \"true\"", controller)
        self.assertIn("editing = rowValue(VaultOperationSurfaces.editingKey) == \"true\"", controller)
        # Neither form reads its mode from a title any more, in any build.
        self.assertNotIn("dialog.title ==", controller)
        self.assertNotIn('rowValue("editing")', controller)
        host = (ROOT / "ios/App/Sources/ComposeVaultHost.swift").read_text(encoding="utf-8")
        self.assertIn("controller.manualEntrySurface(editing:", host)
        self.assertNotIn('"Add entry"', host)
        self.assertNotIn('title: editorIndex == nil ?', host)

    def test_the_three_removal_actions_stay_separate(self):
        source = STRINGS.read_text(encoding="utf-8")
        for field in ("removePassword", "removePin", "removeSshPassword",
                      "undoRemovePassword", "undoRemovePin", "undoRemoveSshPassword"):
            self.assertIn("val %s: String" % field, source)

    def test_the_form_takes_the_value_with_a_default(self):
        self.assertIn("strings: SharedManualEntryStrings = SharedManualEntryStrings()",
                      DIALOG.read_text(encoding="utf-8"))

    def test_no_android_source_constructs_the_value_by_hand(self):
        for path in (ROOT / "app/src/main/kotlin").rglob("*.kt"):
            self.assertNotIn("SharedManualEntryStrings(", path.read_text(encoding="utf-8"),
                             "%s builds the wording instead of resolving it" % path)


if __name__ == "__main__":
    unittest.main()
