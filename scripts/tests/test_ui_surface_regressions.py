"""Regression guards for the 2026-10-18 UI-surface pass.

Three defects fixed in one pass, each pinned here:

1. **Editing an existing entry could never save.** ``ManualEntryDialog`` validates the typed
   secret with ``Entry.validateSecret(secret, type)`` for every entry type, but when editing,
   the secret field is display-only (GONE, empty) and the edit branches never consume the
   typed value. The strict validator rejects the empty string (``decodeBase32Secret("")``
   returns null), so ``Save`` silently no-opped for TOTP/HOTP/STEAM entries. The fix gates
   typed-secret validation (and the throwaway ``Entry`` construction) on ``isNewEntry``.

2. **The custom-period card row was never wired.** Every card layout ships a
   ``customPeriodLayout``/``customPeriod`` row (alarm icon + bold label) and every translation
   ships ``format_custom_period`` (``"%d s"``), but no code bound them: the andOTP v0.4/v0.5
   wiring (``showCustomPeriod`` for ``hasNonDefaultPeriod()``) was lost upstream in v0.6.
   ``EntryViewHolder.updateValues`` binds the row again using each entry's actual token step.

3. **PIN setup showed the password confirmation warning.** Fixed by that pass; the PIN login was
   removed afterwards, and ``PinLoginRemovalTest`` now guards that nothing of it comes back.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
APP_KOTLIN = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"
CORE_KOTLIN = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp"
RES_VALUES = ROOT / "app/src/main/res/values"


def read(rel):
    return (ROOT / rel).read_text(encoding="utf-8")


class ManualEntryEditSaveTest(unittest.TestCase):
    """The edit rules the native dialog carried now belong to `ManualEntryInput`, which is live.

    The dialog assembled its own branches per type; the shared model does it once, so these assert
    the rules there rather than in a file nothing opens.
    """

    INPUT = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/"
             "ManualEntryInput.kt")

    def test_an_empty_secret_on_edit_keeps_the_stored_one(self):
        text = self.INPUT.read_text(encoding="utf-8")
        self.assertIn("val entered = EntryDraft.sanitizeSecret(type, secret)", text)
        self.assertIn("EntryDraftEditPolicy.materialPlan", text)
        self.assertIn("material.secret.resolve(entered)", text,
                      "the common plan decides whether to fetch the stored secret")
        self.assertIn("Entry.OTPType.NOTE -> existing?.getNote()", text)
        self.assertIn("Entry.OTPType.SSH_KEY -> priorKeys?.privateKey.orEmpty()", text)
        policy = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryDraftEditPolicy.kt").read_text(encoding="utf-8")
        self.assertIn("empty && mayRetain -> EntryDraftFieldSource.PREVIOUS", policy)

    def test_new_entries_are_built_through_the_shared_draft(self):
        text = self.INPUT.read_text(encoding="utf-8")
        self.assertIn("return EntryDraft.create(", text,
                      "the model must build through EntryDraft, never by hand")
        self.assertIn("newEntry = existing == null", text,
                      "a new entry is stamped; an edit keeps the stamp it carries")
        self.assertNotRegex(text, r"\bEntry\.sshKey\(", "the SSH assembly belongs to EntryDraft")

    def test_edits_replace_through_the_adapter(self):
        text = (APP_KOTLIN / "View/AndroidVaultController.kt").read_text(encoding="utf-8")
        self.assertIn("private fun replaceEntry(existing: Entry, replacement: Entry, preserveMissingPin: Boolean): Boolean", text)
        entry = (CORE_KOTLIN / "Database/Entry.kt").read_text(encoding="utf-8")
        self.assertTrue("fun applyEdit(mutate: (Entry) -> Unit)" in entry,
                        "the rollback wrapper stays the only in-place mutation")
        self.assertNotIn("oldEntry!!.applyEdit", text)


class CustomPeriodCardLabelTest(unittest.TestCase):
    """The custom-period row exists on the card every host draws, not just the retired one.

    The row used to be asserted on the device suite's card layouts and `EntryViewHolder`; P6 deleted both.
    The label itself moved to the shared card long before that — `ui-foundation` draws whatever
    `customPeriodLabel` a presentation carries — so the guards follow it there.
    """

    def test_format_string_declares_a_percent_d_slot(self):
        text = (RES_VALUES / "strings_main.xml").read_text(encoding="utf-8")
        match = re.search(
            r'<string name="format_custom_period">([^<]+)</string>', text)
        self.assertIsNotNone(match, "format_custom_period must stay declared in values/")
        self.assertIn("%d", match.group(1),
                      "format_custom_period must interpolate the period")

    def test_the_shared_card_draws_the_custom_period_label(self):
        card = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                "SharedVaultComponents.kt").read_text(encoding="utf-8")
        self.assertIn("customPeriodLabel: String? = null", card)
        self.assertIn("Text(text = customPeriodLabel", card)
        self.assertIn("customPeriodLabel = content.customPeriodLabel",
                      (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                       "SharedVaultRenderer.kt").read_text(encoding="utf-8"))

    def test_the_portable_card_uses_shared_period_eligibility_and_wording(self):
        presentation = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/"
                        "PortablePresentation.kt").read_text(encoding="utf-8")
        self.assertIn('val hasCustomPeriod: Boolean', presentation)
        self.assertIn('get() = hasCode && periodSeconds > 0 &&', presentation)
        self.assertIn('periodSeconds != OtpTiming.PERIOD_SECONDS && !metadata.startsWith("MOTP")', presentation,
                      "the label is for a code whose actual step differs from the shared default, including unrevealed cards")
        portable = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/"
                    "PortableCardPresentation.kt").read_text(encoding="utf-8")
        self.assertIn("customPeriodLabel = card.periodSeconds.takeIf { card.hasCustomPeriod }", portable)
        self.assertIn(".let(strings.customPeriod)", portable)
        words = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/"
                 "PortableCardStrings.kt").read_text(encoding="utf-8")
        self.assertIn('val customPeriod: (Int) -> String = { seconds -> "$seconds s" }', words)
        resolver = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/"
                    "VaultLocalizedWording.kt").read_text(encoding="utf-8")
        self.assertIn('t("format_custom_period", "%d s")', resolver)


class PinLoginRemovalTest(unittest.TestCase):
    """The PIN login is gone: no method, no keyboard, no strings, and no crash for old vaults."""

    INTRO = APP_KOTLIN / "Activities/IntroScreenActivity.kt"
    CONSTANTS = CORE_KOTLIN / "Utilities/Constants.kt"

    def test_the_intro_offers_one_credential_form(self):
        # The wizard's credentials step is the shared password form; the PIN form never comes back.
        text = self.INTRO.read_text(encoding="utf-8")
        for retired in ("setupForPinInput", "AuthMethod.PIN", "setupForPasswordInput"):
            self.assertNotIn(retired, text)
        # The form is the shared wizard's, mounted from ui-foundation; the host only translates it.
        self.assertIn("SharedSetupCredentialsScreen(", (ROOT / "ui-foundation/src/commonMain/kotlin/com/"
            "fairuniversal/offlineotp/ui/unlock/SharedSetupWizard.kt").read_text(encoding="utf-8"))
        # The wizard offers no credential choice at all: password is the only method it can
        # provision, so there is no "None" row to disable and no array to read.
        mapper = (APP_KOTLIN / "ui/AndroidSetupWizardStrings.kt").read_text(encoding="utf-8")
        self.assertNotIn("settings_entries_auth", mapper)
        self.assertIn("passwordTitle = res.getString(R.string.intro_password_title)", mapper)

    def test_the_auth_enum_has_no_pin_member(self):
        text = self.CONSTANTS.read_text(encoding="utf-8")
        self.assertIn("NONE, PASSWORD, DEVICE", text)
        self.assertNotIn("AUTH_MIN_PIN_LENGTH", text)

    def test_a_stored_method_from_an_older_release_reads_as_a_password(self):
        # The fallback has to exist: a vault set up with the removed PIN login is still encrypted
        # with that PIN, and throwing or returning NONE would leave it unopenable.
        text = self.CONSTANTS.read_text(encoding="utf-8")
        self.assertIn("fun fromStored(token: String): AuthMethod", text)
        self.assertIn("it.name.equals(token.trim(), ignoreCase = true)", text)
        self.assertIn("?: PASSWORD", text)
        settings = (APP_KOTLIN / "Utilities/Settings.kt").read_text(encoding="utf-8")
        self.assertIn("return Constants.AuthMethod.fromStored(authString)", settings)

    def test_no_login_pin_strings_survive_in_any_translation(self):
        removed = (
            "auth_hint_pin", "auth_toast_pin_missing", "settings_hint_pin",
            "settings_hint_pin_confirm", "settings_label_short_pin",
            "intro_slide3_warn_no_pin", "intro_slide3_warn_confirm_pin",
            "intro_slide3_warn_pin_mismatch", "settings_key_auth_pin",
            "settings_key_auth_pin_hash",
        )
        resources = ROOT / "app/src/main/res"
        for name in removed:
            for path in sorted(resources.glob("values*/strings_*.xml")) + [
                    resources / "values/settings.xml"]:
                self.assertNotIn(f'name="{name}"', path.read_text(encoding="utf-8"),
                                 f"{name} is still declared in {path}")

    def test_every_translation_offers_the_same_three_auth_methods(self):
        resources = ROOT / "app/src/main/res"
        for path in sorted(resources.glob("values*/strings_settings.xml")):
            text = path.read_text(encoding="utf-8")
            match = re.search(r'<string-array name="settings_entries_auth">(.*?)</string-array>',
                              text, re.DOTALL)
            self.assertIsNotNone(match, path)
            self.assertEqual(match.group(1).count("<item>"), 3, path)

    def test_the_backup_password_dialog_has_no_pin_mode(self):
        # The dialog both preferences use is one prompt now, so this reads that prompt.
        text = (APP_KOTLIN / "Activities/SettingsActivity.kt").read_text(encoding="utf-8").split("private fun showSharedAuthenticationPassword()", 1)[1].split("private fun showSharedBackupPasswordSource", 1)[0]
        self.assertNotIn("Mode.PIN", text)
        self.assertNotIn("enum class Mode", text)
        self.assertIn("ConfirmedSecretPreferenceComposeView(", text)


if __name__ == "__main__":
    unittest.main()
