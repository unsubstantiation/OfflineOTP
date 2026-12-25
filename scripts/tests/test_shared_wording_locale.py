"""Desktop wording resolves through the same catalogue as every other build.

Three placeholders survived the wording migration because nothing asked a host to prove it had
resolved a value:

* the secondary-page frame was built without `locale`, so page chrome and section titles fell back
  to English while the vault around them was translated;
* the backup-timestamp row called `VaultSettingsStrings()` with no locale, so that one label stayed
  English in every language;
* the PIN and counter dialogs were constructed in the desktop host with their own English literals,
  duplicating sentences the shared `VaultDialogStrings` already owns.

Each is now resolved through `PortablePageChrome.of(locale)` or deleted in favour of the shared
default. This guard fails if a host reintroduces a bare default or an English dialog literal.

What this does not prove: no locale is switched and no window is drawn. It reads the host source.
"""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
COMPOSE_MAIN = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
DIALOGS = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultDialogs.kt"


def read(path):
    return path.read_text(encoding="utf-8")


class SharedWordingLocaleTest(unittest.TestCase):
    def test_secondary_pages_receive_the_host_locale(self):
        text = read(COMPOSE_MAIN)
        # The page's words are resolved once, from the catalogue, and the page is handed that
        # resolution plus the same locale its chrome reads — never a bare `VaultSettingsStrings()`.
        self.assertIn(
            "val pageWords = com.fairuniversal.offlineotp.ui.portable.PortablePageChrome.of(DesktopStrings.locale)",
            text)
        self.assertIn("words = pageWords,", text)
        self.assertIn("locale = DesktopStrings.locale", text)
        self.assertNotIn("VaultSettingsStrings()", text)

    def test_backup_timestamp_row_resolves_the_catalogue(self):
        text = read(COMPOSE_MAIN)
        # The row's label comes from the shared backups projection over a snapshot carrying the
        # timestamp state, with the catalogue's words — not a bare default.
        self.assertIn("appendDateTime = controller.savedBackupAppendDateTime()", text)
        self.assertIn("BackupOverviewProjection.groups(", text)
        self.assertIn("VaultWordingResolver.of(DesktopStrings.locale)", text)
        self.assertNotIn("VaultSettingsStrings().timestampLabel(", text)
        self.assertNotIn("VaultTool.label", text)

    def test_pin_and_counter_dialogs_have_one_home(self):
        host = read(COMPOSE_MAIN)
        self.assertNotIn('pinTitle = "', host)
        self.assertNotIn('counterMessage = "', host)
        # Still one per-entry sentence, because the prompt names the entry it deletes.
        self.assertIn("deleteMessage = deleteConfirmationMessage(", host)
        shared = read(DIALOGS)
        self.assertIn('val pinTitle: String = "Enter PIN (unlock again after saving)"', shared)
        self.assertIn("val counterMessage: String =", shared)


if __name__ == "__main__":
    unittest.main()
