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
    "compose_sshboss_confirm_field",
}

# The floor each language directory already clears. A translation may gain names; losing one is a
# regression this test refuses. The floors dropped by six in the fifth-pass fix: `menu_sort_issuer`,
# `menu_sort_label`, `hint_label`, `hint_secret`, `dialog_title_manual_entry` and
# `button_enter_details` were the same word as an existing key in every locale, so the duplicates were
# merged into `label_issuer`, `label_label` and `shortcut_name_enter_details` and the copies deleted.
# The eighth pass deleted the backup-type string-array pair (base + 30 locales); every floor dropped by exactly one.
# The floors rose by one on 2026-12-10 (measured against the working tree): `button_ok` joined base and
# every locale in the thirteenth pass, so every language now names one more base key.
FLOORS = {
    "values-ar": 242, "values-ast": 242, "values-bg": 250, "values-ca": 242, "values-cs": 242,
    "values-de": 242, "values-el": 242, "values-es": 242, "values-eu": 242, "values-fa": 250,
    "values-fr": 242, "values-gl": 242, "values-hi": 250, "values-hu": 239, "values-in": 242,
    "values-it": 242, "values-iw": 242, "values-ja": 242, "values-nl": 242, "values-pl": 242,
    "values-pt-rBR": 242, "values-ru": 242, "values-sk": 242, "values-sl": 242, "values-sr": 250,
    "values-sv": 242, "values-tr": 242, "values-uk": 242, "values-zh-rCN": 242, "values-zh-rTW": 242,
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
