"""Which shared `*Strings` values Android renders, and with what words.

R1's first seam: shared wording values had no Android face, and "no mapper" meant two very different
things — a dialog the phone never opens, and a dialog the phone opens in English. The census could not
tell them apart, so nothing stopped the second kind from shipping. It did: `CardDisplayComposeView`
built the shared card-layout dialog with no `strings`, so a translated build drew its headings, option
words, toggles and buttons in English from two of its own screens.

Every value now states its Android face here, in one of four kinds:

* `MAPPED` — Android builds the value from `R.string` in a mapper, and the mapper resolves every member;
* `CONVERTED` — the phone builds it from another value it has already mapped (the unlock screen's words
  come out of the hardware-unlock value), so the members are resolved one value away;
* `CONCRETE LABELS` — the dialog is drawn on Android, but through an adapter that passes its own labels
  and never reaches the value's defaults (the value's busy words are unreachable, not mistranslated);
* `SHARED RESOLUTION` — every host, Android included, resolves the value through the shared chrome in
  the locale it renders; there is no Android-only mapper (the phone and the desktop read the same
  `ComposeLocales` face), and the note names the chrome entry that resolves it;
* `NOT RENDERED` — no Android screen opens it, with the reason.

Checked against the source in both directions: a value that gains an Android screen has to say so, and a
"not rendered" claim fails the moment a source under `app/src/main` or `ui-foundation/src/androidMain` mentions it.
Values not in the table are covered by the naming convention the earlier slices established,
`Android<Value>.kt`, which this test checks exists and resolves every member.
"""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
FOUNDATION = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui"
APP = ROOT / "app/src/main/kotlin"
APP_UI = APP / "com/fairuniversal/offlineotp/ui"
ANDROID = ROOT / "ui-foundation/src/androidMain"

MAPPED = "mapped"
CONVERTED = "converted"
CONCRETE = "concrete labels"
SHARED = "shared resolution"
NOT_RENDERED = "not rendered"

CHROME = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortablePageChrome.kt"

ANDROID_FACE = {
    "CopyFieldStrings": (
        NOT_RENDERED,
        "Semantic desktop copy-field labels; Android supplies resource-resolved field labels "
        "from its native clipboard capability projection"),
    "PasswordChangeOutcomeStrings": (
        NOT_RENDERED,
        "Lock-first desktop rekey outcomes; Android in-session rekey resolves its existing "
        "resource-backed operation messages rather than this lifecycle-specific result"),
    "VaultOperationNoticeStrings": (
        NOT_RENDERED,
        "Shared transaction and desktop file-operation notices; Android still supplies its "
        "resource-backed operation outcomes through lifecycle adapters"),
    "HardwareOperationStrings": (
        NOT_RENDERED,
        "Desktop operation-phase/result policy; Android hardware effects retain their translated "
        "operation results and construct the dedicated common forms directly"),
    "ImportResultNoticeStrings": (
        NOT_RENDERED,
        "Desktop import completion acknowledgements; Android keeps its translated result "
        "messages in the common general confirmation/feedback adapters"),
    "PlaintextExportNoticeStrings": (
        NOT_RENDERED,
        "Desktop write-result/consent coordinator; Android still supplies translated plaintext "
        "export confirmations through its resource-backed shared confirmation adapter"),
    "PortableSurfaceRendererStrings": (
        NOT_RENDERED,
        "Portable dispatcher capability wording, currently supplied only by the iOS bridge; "
        "Android still uses its existing shared-component adapters"),
    "SharedCardLayoutStrings": (
        MAPPED, "AndroidSharedCardLayoutStrings",
        "the card-layout dialog, opened from the tools row and from the settings page"),
    "UnlockStrings": (
        CONVERTED, "AndroidHardwareUnlockStrings",
        "`UnlockScreen` builds it from the hardware-unlock value the phone already maps"),
    "SharedEmailDetailsStrings": (
        MAPPED, "AndroidEmailDetailsStrings",
        "the FairEmail connection-details dialog, mapped under a shorter name"),
    "SharedAddOtpMenuStrings": (
        MAPPED, "AndroidAddOtpMenuStrings",
        "the add-OTP tool menu, mapped under a shorter name"),
    "SharedSetupWizardStrings": (
        MAPPED, "AndroidSetupWizardStrings",
        "the first-run wizard, mapped under a shorter name"),
    "HardwareEnrollmentStrings": (
        CONCRETE,
        "HardwareConsentFlowContent passes translated title, warning, PIN label and confirm "
        "label, and every host call passes busy = false, result = null, so no defaulted word is drawn"),
    "EntryCopyStrings": (
        CONCRETE,
        "EntryCopyComposeView passes the title, the message and the cancel label; the value's two "
        "members are the dialog's defaults for a host that has none"),
    "SharedManualEntryStrings": (
        CONCRETE,
        "SharedManualEntryDialog is reached through `ManualEntryDialog`, which passes the artwork "
        "value's words and the form's own labels"),
    "SharedPasswordEntryStrings": (
        CONCRETE,
        "the same adapter shape as the manual form: `PasswordEntryDialog` passes the picker value"),
    "SharedVaultEntryStrings": (
        CONCRETE,
        "`VaultEntryDialog` passes the PIN, counter and delete labels from `VaultStrings`"),
    "AutomaticBackupDialogStrings": (
        CONCRETE,
        "the shared automatic-backup form now opens on Android too (tools and backups rows); "
        "`AndroidAutomaticBackupSettings` passes the members Android already translates "
        "(title, policy note, folder, both password fields, the requirements sentence, close) "
        "from its resources and the shared defaults for the rest (interval/retention field "
        "names, the enable/disable/back-up-now actions, the encryption and destination lines), "
        "which have no Android resource face yet"),
    "CameraCaptureStrings": (
        CONCRETE,
        "the live scanner surface passes cancelLabel from Android's translated button_cancel; "
        "the desktop-only one-frame device prompt and all other members remain unreachable"),
    "HardwareTransportStrings": (
        NOT_RENDERED,
        "the hardware unlock dialog on Android draws its own transport rows; the shared transport "
        "dialog is composed only by the iPhone and the desktop"),
    "SharedNavigationStrings": (
        SHARED, "compose_navigation_back",
        "every host resolves the Back word through the shared chrome "
        "(`PortablePageChrome.navigationBack`) in the locale it renders; the per-host mapper is gone"),
    "PortableVaultScreenStrings": (
        NOT_RENDERED,
        "the iPhone's vault page; Android draws the shared vault screen through the shared vault view host "
        "with `VaultStrings`"),
    "AppearanceStrings": (
        CONCRETE,
        "`AndroidAppearanceStrings` maps the title, the theme entries, the black-in-dark line and the "
        "buttons for both places that open the dialog; the follow-system row and the selected line "
        "have no resource and stay at the default on every build"),
}


def value_names():
    """Every `*Strings` value declared in ui-foundation's common Compose sources."""
    names = set()
    for path in FOUNDATION.rglob("*Strings.kt"):
        for match in re.finditer(r"^(?:data )?class (\w+Strings)\(",
                                 path.read_text(encoding="utf-8"), re.M):
            names.add(match.group(1))
    return names


def members(value):
    """The members a `*Strings` value declares, in source order."""
    path = next(FOUNDATION.rglob(value + ".kt"))
    body = path.read_text(encoding="utf-8").split("class %s(" % value, 1)[1]
    return re.findall(r"^    val (\w+):", body, re.M)


def mappers():
    return {path.stem for path in APP_UI.glob("Android*Strings.kt")}


def resolves(mapper, value):
    """Whether [mapper]'s source names every member of [value]."""
    source = (APP_UI / (mapper + ".kt")).read_text(encoding="utf-8")
    return sorted(member for member in members(value) if not re.search(r"\b%s\s*=" % member, source))


def android_mentions(value):
    hits = []
    for root in (APP, ANDROID):
        for path in root.rglob("*.kt"):
            if value in path.read_text(encoding="utf-8"):
                hits.append(path.name)
    return hits


class SharedStringsAndroidFaceTest(unittest.TestCase):
    def test_every_value_is_accounted_for(self):
        values = value_names()
        self.assertGreaterEqual(len(values), 30, "the census found no values; the scan is blind")
        known = mappers()
        for value in sorted(values - set(ANDROID_FACE)):
            self.assertIn("Android" + value, known,
                          "%s has neither a row in this table nor an Android mapper" % value)
        for value in sorted(ANDROID_FACE):
            self.assertIn(value, values, "the table names a value that is gone: %s" % value)

    def test_a_mapped_value_has_a_mapper_that_resolves_every_member(self):
        for value, (kind, *rest) in sorted(ANDROID_FACE.items()):
            if kind not in (MAPPED, CONVERTED):
                continue
            mapper = rest[0]
            self.assertIn(mapper, mappers(), "%s names a mapper that is not there" % value)
            if kind == MAPPED:
                missing = resolves(mapper, value)
                self.assertEqual([], missing, "%s leaves %s in English" % (value, missing))
            else:
                self.assertTrue((APP_UI / (mapper + ".kt")).read_text(encoding="utf-8"))

    def test_an_unmapped_value_gains_a_mapper_before_android_renders_it(self):
        """The convention's half of the rule: a value with no table row must resolve every member."""
        for value in sorted(value_names() - set(ANDROID_FACE)):
            mapper = "Android" + value
            if mapper not in mappers():
                continue
            missing = resolves(mapper, value)
            self.assertEqual([], missing, "%s leaves %s English" % (mapper, missing))

    def test_a_value_with_no_android_face_is_not_mentioned_by_android(self):
        for value, (kind, *rest) in sorted(ANDROID_FACE.items()):
            if kind != NOT_RENDERED:
                continue
            self.assertEqual([], android_mentions(value),
                             "%s is claimed unrendered but Android mentions it" % value)

    def test_a_shared_resolution_names_the_chrome_entry_that_resolves_it(self):
        chrome = CHROME.read_text(encoding="utf-8")
        for value, (kind, *rest) in sorted(ANDROID_FACE.items()):
            if kind != SHARED:
                continue
            self.assertIn(rest[0], chrome, "%s names a chrome entry the chrome does not read" % value)

    def test_every_note_records_something(self):
        for value, (kind, *rest) in sorted(ANDROID_FACE.items()):
            self.assertIn(kind, (MAPPED, CONVERTED, CONCRETE, SHARED, NOT_RENDERED), value)
            self.assertGreater(len(rest[-1].split()), 6, "%s: the note records nothing" % value)


if __name__ == "__main__":
    unittest.main()
