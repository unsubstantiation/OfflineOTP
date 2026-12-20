"""The two clients must share one implementation of the rules they have in common.

Android and the desktop client are thin shells over `:jvm-adapters`, but several small rules used to be
written out in each shell: how a use is counted, how an HOTP counter advances, how a tag selection
is matched, which tab an entry belongs to, and how a restored backup is merged with the open vault.
Those copies are now single core helpers (`EntryUsage`, `VaultRestoreMerge`,
`EntryListPresentation.categoryOf`, `Entry.hasOtpUri`, `EntryDraft`); these guards keep the shells
using them and keep the duplicated forms from creeping back.
"""
import re
import unittest
from pathlib import Path
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"
DESKTOP = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop"
CORE = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp"
# The unlocked-vault owner is shared engine state, so these guards follow it into :ui-model.
SESSION = (ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
           / "VaultSessionState.kt")


def sources(root):
    return sorted(path for path in root.rglob("*.kt"))


def text(path):
    return Path(path).read_text(encoding="utf-8")


def joined(root):
    return "\n".join(text(path) for path in sources(root))


class SharedClientLogicTest(unittest.TestCase):
    def test_the_shared_helpers_live_in_core(self):
        for name in ("Utilities/EntryUsage.kt",
                     "Utilities/VaultRestoreMerge.kt", "Database/EntryDraft.kt"):
            self.assertTrue((CORE / name).is_file(), f"{name} must live in :jvm-adapters")
            self.assertFalse((APP / name).exists(), f"{name} must not be duplicated in the app")
            self.assertFalse((DESKTOP / name).exists(),
                             f"{name} must not be duplicated in the desktop client")

    def test_both_clients_use_the_shared_usage_rules(self):
        # A copy on either client records one use through the shared helper.
        self.assertIn("EntryUsage.recordUse(", text(APP / "View/AndroidVaultController.kt"))
        # Desktop now stamps through the common proposal owner; Android keeps the shared helper.
        self.assertIn("state.recordUse(", text(DESKTOP / "control/EntryEditor.kt"))
        self.assertIn("entryCommits.recordUse(", text(SESSION))
        # New and imported entries are stamped through the shared helper as well.
        self.assertIn("EntryUsage.markImported(", text(APP / "View/AndroidVaultController.kt"))
        # The manual-entry form stamps through EntryDraft.create(..., newEntry = true), from the
        # shared input model rather than from a per-host dialog.
        self.assertIn("EntryDraft.create(", text(ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ManualEntryInput.kt"))
        # Desktop import stamping is staged by the common proposal owner.
        self.assertIn("state.importEntries(", text(DESKTOP / "control/EntryEditor.kt"))
        self.assertIn("entryCommits.importEntries(", text(SESSION))
        # The HOTP advance and its ceiling are shared, not re-derived per client.
        self.assertIn("EntryUsage.advanceHotp(", text(APP / "View/AndroidVaultController.kt"))
        # Desktop stages the advance in the common owner; the ceiling itself is defined once.
        self.assertIn("entryCommits.advanceCounter(", text(SESSION))
        self.assertIn("CounterAdvance.next(", text(CORE / "Utilities/EntryUsage.kt"))
        self.assertIn("state.advanceCounter(", text(DESKTOP / "control/EntryEditor.kt"))
        self.assertIn("state.deleteEntry(", text(DESKTOP / "control/EntryEditor.kt"))
        for root in (APP, DESKTOP):
            # Copying metadata is fine; *counting* a use is what must go through the helper.
            for path in sources(root):
                body = text(path)
                self.assertIsNone(re.search(r"getUsedFrequency\(\)\s*\+\s*1", body),
                                  f"{path} must count uses through EntryUsage.recordUse")
                self.assertNotIn("Long.MAX_VALUE - 1", body,
                                 f"{path}: the HOTP ceiling belongs to EntryUsage")

    def test_delayed_confirmation_keeps_entry_identity(self):
        editor = text(DESKTOP / "control/EntryEditor.kt")
        # A confirmation that arrives late must still refer to the live instance, not a reused row.
        self.assertIn("!state.containsEntry(entry)", editor)
        self.assertNotIn("snapshot()", editor)
        # The owner hands out borrowed reads only: no copy that a host could treat as its own list.
        self.assertNotIn("fun snapshot(", text(SESSION))

    def test_retired_tag_filter_has_no_implementation(self):
        self.assertFalse((CORE / "Database/EntryTagFilter.kt").exists())
        self.assertFalse((APP / "View/TagsAdapter.kt").exists())
        for path in (CORE / "Database/EntryList.kt", SESSION):
            self.assertNotIn("EntryTagFilter", text(path))

    def test_hardware_oath_naming_has_one_implementation(self):
        # The YKOATH rename rule (period prefix, colon rules, 64-byte id) and the explicit-copy
        # admission live in shared-domain; the JVM clients call them instead of keeping a copy.
        client = text(CORE / "Utilities/HardwareOathClient.kt")
        self.assertIn("OathCopyPolicy().names(", client)
        self.assertIn("OathRenamePolicy().names(", client)
        self.assertIn("OathRenamePolicy().names(",
                      text(DESKTOP / "control/DesktopHardwareOath.kt"))
        self.assertIn("HardwareAccountMutationFlow", text(APP / "Activities/HardwareKeyActivity.kt"))
        self.assertIn("OathRenamePolicy().names(",
                      (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/HardwareAccountMutationFlow.kt").read_text())
        self.assertFalse((CORE / "Utilities/HardwareOathRenamePolicy.kt").exists(),
                         "the JVM rename rule belongs to shared-domain OathRenamePolicy")
        for root in (CORE, DESKTOP, APP):
            self.assertNotIn("^[0-9]+/", joined(root),
                             "the period-prefix rule belongs to OathRenamePolicy")

    def test_both_clients_use_the_shared_category_mapping(self):
        self.assertIn("EntryListPresentation.categoryOf(", read_main_activity())
        self.assertIn("categoryOf(entry) == selected", text(CORE / "View/EntryListPresentation.kt"))

    def test_both_clients_use_the_shared_qr_predicate(self):
        self.assertIn("hasOtpUri()", text(APP / "View/AndroidVaultController.kt"))
        self.assertIn("hasOtpUri()", text(DESKTOP / "qr/QrCodeImage.kt"))
        self.assertIn("fun hasOtpUri()", text(CORE / "Database/Entry.kt"))

    def test_both_restores_use_the_shared_merge_rule(self):
        self.assertIn("VaultRestoreMerge.plan(", text(APP / "Utilities/VaultRestoreOperation.kt"))
        self.assertIn("VaultRestoreMerge.plan(", text(DESKTOP / "control/BackupCoordinator.kt"))
        # The desktop used to build the merged list by hand; that copy must not return.
        self.assertNotIn("merged.addAll(current)", text(DESKTOP / "control/BackupCoordinator.kt"))

    def test_both_manual_entry_forms_build_through_the_shared_draft(self):
        compose_input = text(ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ManualEntryInput.kt")
        self.assertIn("EntryDraft", compose_input)
        # A new entry is stamped; an edit keeps the stamp the entry already carries.
        self.assertIn("newEntry = existing == null", compose_input)

    def test_the_sandbox_gate_compiles_the_shared_helpers(self):
        script = text(ROOT / "scripts/kotlin-sandbox/run.sh")
        for name in ("Utilities/EntryUsage.kt",
                     "Utilities/VaultRestoreMerge.kt", "Database/EntryDraft.kt"):
            self.assertIn(f'"$KOTLIN_JVM_ADAPTERS/{name}"', script,
                          f"{name} must be listed in scripts/kotlin-sandbox/run.sh")


if __name__ == "__main__":
    unittest.main()
