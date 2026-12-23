"""The shared email dialogs take their words from a host-supplied value, not from literals.

`:ui-foundation` cannot depend on `:jvm-adapters` (where `VaultStrings` lives) — the module is the
native-exportable presentation layer — so `EmailDialogStrings` declares the messages next to the
dialogs, with the English text as the default, exactly as `UnlockStrings` does. Android resolves it
from the resources (`AndroidEmailDialogStrings.of(context)`); desktop keeps the defaults.

Before this, the two dialogs hard-coded every word: the title, the field labels, the action rows and
the failure line were English in all thirty-two languages the app ships. These guards keep the
mapping whole and keep the literals out:

* every field of `EmailDialogStrings` must be mapped by the Android face, and every mapped resource
  must exist and still read the same in English as the default (a drifted copy is a different
  sentence to a translator);
* the two dialogs must contain no `Text("…")` or `ForestTextAction("…")` literal — a word that is not
  a `strings.*` value is a word no host can translate;
* the hosts that show these dialogs must pass a resolved value: the shared vault view host →
  `emailStrings`, `EmailPasswordComposeView` → `strings`, and the app must build both from
  `AndroidEmailDialogStrings`.

What this does not prove: no Android build ran and nothing rendered; the wording is checked as text
and as resource names, not on a device.
"""
import re
import unittest
from pathlib import Path
from host_sources import read_main_activity

from host_sources import read_portable_surface_chain

ROOT = Path(__file__).resolve().parents[2]
FOUNDATION = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = FOUNDATION / "EmailDialogStrings.kt"
PASSWORD_DIALOG = FOUNDATION / "SharedEmailPasswordDialog.kt"
EDIT_DIALOG = FOUNDATION / "SharedEmailEditDialog.kt"
UI_WRAPPERS = ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
VAULT_VIEW = ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultView.kt"
HOST_VIEWS = ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidEmailDialogStrings.kt"
ACTIVITY = read_main_activity()
CONTROLLER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt"
VALUES = ROOT / "app/src/main/res/values"

# The three messages that carry a variable part. The Kotlin default and the resource must agree on
# the fixed text around the placeholder, so a translator is only asked for the flexible part.
FORMATTERS = {
    "outgoingCredential": ["Outgoing password / token", "Outgoing #", "compose_email_outgoing_credential_first",
                           "compose_email_outgoing_credential"],
    "identityTitle": ["SMTP identity #", "compose_email_identity_title"],
    "artworkLabel": ["Artwork: ", "compose_email_artwork"],
    # The multi-identity settings editor: the section title travels, and the number travels.
    "outgoingTitle": ["Outgoing", "Outgoing #", "compose_email_outgoing_title_first",
                      "compose_email_outgoing_title"],
    "markedForRemoval": ["marked for removal; Save deletes this identity and its credential.",
                         "compose_email_marked_for_removal"],
    "primaryTitle": ["[Primary]", "compose_email_primary_title"],
    "makePrimary": ["Make SMTP #", "primary", "compose_email_make_primary"],
    "removeOnSave": ["Remove SMTP #", "on Save", "compose_email_remove_on_save"],
    "senderDisplayName": ["sender display name", "compose_email_sender_display_name"],
    "senderAddress": ["sender email address", "compose_email_sender_address"],
    "newOutgoing": ["New outgoing #", "compose_email_new_outgoing"],
    "makeNewPrimary": ["Make new SMTP #", "primary", "compose_email_make_new_primary"],
    "discardNew": ["Discard new SMTP #", "compose_email_discard_new"],
    "passwordFor": ["password", "compose_email_password_for"],
    "serverField": ["server", "compose_email_server_field"],
    "portField": ["port", "compose_email_port_field"],
    "usernameField": ["username", "compose_email_username_field"],
    "authTypeField": ["authentication type ID", "compose_email_auth_type_field"],
}


BOUNDS = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableInputBounds.kt"


def constant_text(name):
    """The English a `= PortableInputBounds.NAME` default stands for, read from the contract."""
    block = re.search(r"const val %s: String =(.*?)(?:\n\s*\n|\n\})" % name,
                      BOUNDS.read_text(encoding="utf-8"), re.S)
    assert block, name
    return "".join(re.findall(r'"([^"]*)"', block.group(1)))


def defaults():
    """field -> English text, resolving the defaults that delegate to a shared constant."""
    text = STRINGS.read_text(encoding="utf-8")
    plain = dict(re.findall(r'val (\w+): String = "([^"]*)"', text))
    plain.update({field: constant_text(name) for field, name in
                  re.findall(r'val (\w+): String = PortableInputBounds\.(\w+)', text)})
    return plain


def mapped():
    """field -> resource name, for the plain fields the Android face sets."""
    text = MAPPER.read_text(encoding="utf-8")
    return dict(re.findall(r'(\w+) = res\.getString\(R\.string\.(\w+)\)', text))


def resources():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2)
    return found


class EmailDialogStringsParityTest(unittest.TestCase):
    def test_the_value_has_messages(self):
        self.assertGreater(len(defaults()), 20)

    def test_every_field_is_mapped_on_android(self):
        self.assertEqual(sorted(defaults()), sorted(mapped()),
                         "a field was added to EmailDialogStrings without a resource")

    def test_every_mapped_resource_exists(self):
        res = resources()
        for field, name in sorted(mapped().items()):
            self.assertIn(name, res, "%s maps to R.string.%s, which no values file defines" % (field, name))

    def test_the_english_text_agrees_with_the_default(self):
        res = resources()
        for field, name in mapped().items():
            self.assertEqual(defaults()[field], res[name], field)

    def test_the_variable_part_is_a_format_string(self):
        res = resources()
        for field, parts in FORMATTERS.items():
            source = STRINGS.read_text(encoding="utf-8")
            block = re.search(r"val %s:.*?(?=\n    val |\n\))" % field, source, re.S)
            self.assertIsNotNone(block, field)
            for part in parts:
                if part.startswith("compose_email_"):
                    self.assertIn(part, res, part)
                else:
                    self.assertIn(part, block.group(0), "%s default lost %r" % (field, part))
        # The numbered resources carry a placeholder, so a translation can move the number, and the
        # section ones carry the title, so it does not have to lead the sentence.
        self.assertEqual("Outgoing #%1$d password / token", res["compose_email_outgoing_credential"])
        self.assertEqual("SMTP identity #%1$d", res["compose_email_identity_title"])
        self.assertEqual("Artwork: %1$s", res["compose_email_artwork"])
        self.assertEqual("Outgoing #%1$d", res["compose_email_outgoing_title"])
        self.assertEqual("Make SMTP #%1$d primary", res["compose_email_make_primary"])
        self.assertEqual("Remove SMTP #%1$d on Save", res["compose_email_remove_on_save"])
        self.assertEqual("%1$s marked for removal; Save deletes this identity and its credential.",
                         res["compose_email_marked_for_removal"])
        self.assertEqual("%1$s [Primary]", res["compose_email_primary_title"])
        self.assertEqual("%1$s server", res["compose_email_server_field"])
        self.assertEqual("%1$s authentication type ID", res["compose_email_auth_type_field"])


class NoLiteralSurvivesTest(unittest.TestCase):
    def test_the_password_dialog_has_no_visible_literal(self):
        text = PASSWORD_DIALOG.read_text(encoding="utf-8")
        self.assertNotIn('Text("', text)
        self.assertNotIn('ForestTextAction("', text)
        self.assertIn("title = strings.passwordTitle,", text)
        self.assertIn("strings.outgoingCredential(index + 1)", text)

    def test_the_edit_dialog_has_no_visible_literal(self):
        text = EDIT_DIALOG.read_text(encoding="utf-8")
        self.assertNotIn('Text("', text)
        self.assertNotIn('ForestTextAction("', text)
        self.assertIn("title = strings.editTitle,", text)
        self.assertIn("strings.identityTitle(index + 1)", text)
        self.assertIn("strings.artworkLabel(input.thumbnail.ifEmpty { strings.keepCurrent })", text)

    def test_the_settings_dialog_has_no_visible_literal(self):
        text = (FOUNDATION / "SharedEmailSettingsDialog.kt").read_text(encoding="utf-8")
        self.assertNotIn('Text("', text)
        self.assertNotIn('ForestTextAction("', text)
        self.assertIn("title = strings.settingsTitle,", text)
        self.assertIn("strings.outgoingTitle(index + 1)", text)
        self.assertIn("strings.newOutgoing(combinedIndex + 1)", text)
        self.assertIn("strings.markedForRemoval(title)", text)
        self.assertIn("strings.senderDisplayName(title)", text)
        self.assertIn("strings.serverField(title)", text)

    def test_the_choosers_use_the_strings_value_too(self):
        text = EDIT_DIALOG.read_text(encoding="utf-8")
        self.assertIn("listOf(\"true\" to strings.yes, \"false\" to strings.no)", text)
        self.assertIn("unchangedLabel = strings.keepCurrentArtwork", text)
        wrapper = (UI_WRAPPERS / "EmailEditDialog.kt").read_text(encoding="utf-8")
        self.assertIn("pickerStrings = pickerStrings", wrapper)
        owner = (FOUNDATION / "EmailEditorSurface.kt").read_text()
        self.assertIn("unchangedLabel = surface.strings.keepCurrentArtwork", owner)

    def test_the_defaults_are_still_the_english_text(self):
        # A host without resources (desktop, previews, tests) must render exactly what it did before.
        self.assertIn("strings: EmailDialogStrings = EmailDialogWording.of()",
                      PASSWORD_DIALOG.read_text(encoding="utf-8"))
        self.assertIn("strings: EmailDialogStrings = EmailDialogWording.of()",
                      EDIT_DIALOG.read_text(encoding="utf-8"))


class TheHostsResolveTheStringsTest(unittest.TestCase):
    def test_the_wrappers_forward_a_resolved_value(self):
        edit = (UI_WRAPPERS / "EmailEditDialog.kt").read_text(encoding="utf-8")
        self.assertIn("strings: EmailDialogStrings = EmailDialogWording.of()", edit)
        self.assertIn("strings = strings", edit)
        password = (UI_WRAPPERS / "EmailPasswordDialog.kt").read_text(encoding="utf-8")
        self.assertIn("strings: EmailDialogStrings = EmailDialogWording.of()", password)
        self.assertIn("strings = strings", password)

    def test_the_vault_view_passes_its_email_strings_down(self):
        view = VAULT_VIEW.read_text(encoding="utf-8")
        self.assertIn("private val emailStrings: EmailDialogStrings = EmailDialogWording.of()", view)
        self.assertIn("strings = emailStrings", view)

    def test_the_password_host_view_forwards_them(self):
        # Per class, not per file: the host file grows hosts for other forms and a file-wide count
        # then measures the neighbours instead of these two views.
        hosts = HOST_VIEWS.read_text(encoding="utf-8")
        for view in ("EmailSettingsComposeView", "EmailPasswordComposeView"):
            block = hosts[hosts.index("class %s(" % view):]
            block = block[:block.index("\n}\n")]
            self.assertIn("private val strings: EmailDialogStrings = EmailDialogWording.of()", block, view)
            self.assertIn("strings = strings,", block, view)

    def test_the_settings_wrapper_forwards_it_too(self):
        wrapper = (UI_WRAPPERS / "EmailSettingsDialog.kt").read_text(encoding="utf-8")
        self.assertIn("strings: EmailDialogStrings = EmailDialogWording.of()", wrapper)
        self.assertIn("strings = strings", wrapper)

    def test_the_app_builds_them_from_resources(self):
        self.assertIn("AndroidEmailDialogStrings.of(", ACTIVITY)
        self.assertIn("emailStrings = AndroidEmailDialogStrings.of(this)",
                      ACTIVITY)
        controller = CONTROLLER.read_text(encoding="utf-8")
        self.assertEqual(2, controller.count("strings = AndroidEmailDialogStrings.of(activity)"))

    def test_the_mapper_is_the_only_android_construction(self):
        for path in sorted((ROOT / "app/src/main/kotlin").rglob("*.kt")):
            if path == MAPPER:
                continue
            self.assertNotIn("EmailDialogStrings(", path.read_text(encoding="utf-8"), path)


class TheIphoneStillShowsDefaultsTest(unittest.TestCase):
    """Pinned, not celebrated: the iPhone renders these dialogs with the English defaults.

    `PortableVaultViewController` is Kotlin/Native and has no resource bundle; giving it a face of
    `EmailDialogStrings` is part of the iOS cutover, and this test is here so that change is deliberate
    rather than a silent regression in wording.
    """

    def test_ios_calls_the_three_dialogs_without_a_resolved_value(self):
        ios = (FOUNDATION / "SharedPortableSurface.kt").read_text()
        owner = (FOUNDATION / "EmailEditorSurface.kt").read_text()
        self.assertEqual(3, owner.count("val strings: EmailDialogStrings = EmailDialogWording.of()"))
        self.assertEqual(4, owner.count("strings = surface.strings"))
        self.assertIn("val strings: SharedEmailDetailsStrings = SharedEmailDetailsWording.of()", owner)
        for key, next_key, kind in (("emailEdit", "emailPasswordEdit", "Account"),
                                    ("emailPasswordEdit", "emailSettingsEdit", "Credentials"),
                                    ("emailSettingsEdit", "emailEditor", "Connections")):
            block = ios.split('"' + key + '" ->', 1)[1].split('"' + next_key + '" ->', 1)[0]
            self.assertIn("EmailEditorSurfaceContent(EmailEditorSurface." + kind + "(", block)
            self.assertNotIn("strings =", block, key)


class ReusedResourcesTest(unittest.TestCase):
    def test_six_words_reuse_the_apps_existing_names(self):
        # A second copy of "Save" would be a second translation to keep in step.
        mapping = mapped()
        self.assertEqual("button_save", mapping["save"])
        self.assertEqual("button_cancel", mapping["cancel"])
        self.assertEqual("label_issuer", mapping["issuer"])
        self.assertEqual("label_label", mapping["account"])
        self.assertEqual("yes", mapping["yes"])
        self.assertEqual("no", mapping["no"])


if __name__ == "__main__":
    unittest.main()
