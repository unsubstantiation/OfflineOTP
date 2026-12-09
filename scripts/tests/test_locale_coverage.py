"""Locale coverage: the report exists, it runs, and the numbers it prints can only improve.

R1's exit gate asks for "a locale-coverage report naming missing keys per language, and a check that
fails when a `*Strings` value is rendered by a host that passes no value". The second half is
`test_shared_strings_android_face.py`; this is the first.

The audit's earlier figure — "no `values-*` directory names any `compose_*` name" — was measured against
`strings_compose.xml` alone and is out of date: every one of the thirty language directories names the
same seven `compose_*` names, translated. The rest of the roster (376 names) is English everywhere, and
that is the decision `docs/translation-coverage.md` records rather than a bug this file hides.

Pinned so it can only improve:

* the seven translated `compose_*` names, by name — a translation that disappears fails here;
* each language directory's count of base names it names, as a floor;
* the report script itself: the summary and `--missing <locale>` both have to run.
"""

import importlib.util
import re
import subprocess
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SCRIPT = ROOT / "scripts/string-coverage-report.py"
RES = ROOT / "app/src/main/res"

# Every language locale names these, translated. They are the shared roster's oldest names: the
# counter label, the confirm-password fields, the backup-mode heading and three buttons.
TRANSLATED_COMPOSE = {
    "compose_auto_lock_save",
    "compose_backup_confirm_password_field",
    "compose_backup_mode_title",
    "compose_cancel",
    "compose_counter_label",
    "compose_email_password_field",
    "compose_linscp_confirm_field",
}

# The floor each language directory already clears. A translation may gain names; losing one is a
# regression this test refuses. The floors dropped by six in the fifth-pass fix: `menu_sort_issuer`,
# `menu_sort_label`, `hint_label`, `hint_secret`, `dialog_title_manual_entry` and
# `button_enter_details` were the same word as an existing key in every locale, so the duplicates were
# merged into `label_issuer`, `label_label` and `shortcut_name_enter_details` and the copies deleted.
# The eighth pass deleted the backup-type string-array pair (base + 30 locales); every floor dropped by exactly one.
FLOORS = {
    "values-ar": 241, "values-ast": 241, "values-bg": 249, "values-ca": 241, "values-cs": 241,
    "values-de": 241, "values-el": 241, "values-es": 241, "values-eu": 241, "values-fa": 249,
    "values-fr": 241, "values-gl": 241, "values-hi": 249, "values-hu": 238, "values-in": 241,
    "values-it": 241, "values-iw": 241, "values-ja": 241, "values-nl": 241, "values-pl": 241,
    "values-pt-rBR": 241, "values-ru": 241, "values-sk": 241, "values-sl": 241, "values-sr": 249,
    "values-sv": 241, "values-tr": 241, "values-uk": 241, "values-zh-rCN": 241, "values-zh-rTW": 241,
}


def report_module():
    spec = importlib.util.spec_from_file_location("string_coverage", SCRIPT)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


class LocaleCoverageTest(unittest.TestCase):
    def test_the_report_runs_and_names_the_roster(self):
        output = subprocess.run([sys.executable, str(SCRIPT)], capture_output=True, text=True)
        self.assertEqual(0, output.returncode, output.stderr)
        self.assertIn("base catalogue:", output.stdout)
        self.assertIn("`compose_*` names named per language locale:", output.stdout)
        # Qualifier directories are overrides, not translations, and are reported apart.
        self.assertIn("qualifier directories", output.stdout)

    def test_a_missing_key_listing_works(self):
        output = subprocess.run([sys.executable, str(SCRIPT), "--missing", "values-de"],
                                capture_output=True, text=True)
        self.assertEqual(0, output.returncode, output.stderr)
        self.assertIn("values-de is missing", output.stdout)

    def test_the_language_directories_are_the_ones_this_test_pins(self):
        module = report_module()
        found = {path.name for path in module.locales()}
        self.assertEqual(set(FLOORS), found, "a language directory was added or removed")

    def test_no_language_lost_names(self):
        module = report_module()
        base = module.base_names()
        for directory in module.locales():
            named = module.locale_names(directory) & base
            self.assertGreaterEqual(len(named), FLOORS[directory.name],
                                    "%s names fewer base keys than it did" % directory.name)

    def test_the_seven_translated_shared_names_are_still_named(self):
        module = report_module()
        for directory in module.locales():
            shared = module.shared_roster(module.locale_names(directory))
            self.assertLessEqual(TRANSLATED_COMPOSE, shared,
                                 "%s lost a translated `compose_*` name" % directory.name)

    def test_the_roster_only_grows(self):
        # Every name the Android face of a shared value needs is part of this roster, so it grows with
        # each shared surface. Shrinking means a surface lost its Android words.
        module = report_module()
        roster = module.shared_roster(module.base_names())
        self.assertGreaterEqual(len(roster), 383, "the shared Compose roster shrank")

    def test_the_decision_document_is_indexed(self):
        decision = ROOT / "docs/translation-coverage.md"
        self.assertTrue(decision.is_file(), "the translation decision is not written down")
        self.assertIn("translation-coverage.md",
                      (ROOT / "docs/README.md").read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
