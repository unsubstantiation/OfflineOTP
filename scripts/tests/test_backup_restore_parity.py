"""Chunk 4a audit guard: every host runs the *same* restore and automatic-backup workflows.

The audit on base `833907c` found that the plan's 4a premise ("Android import/restore and the Apple
coordination path have not been reconciled") no longer holds: all three hosts already delegate the
decisions to shared owners. Those delegations are easy to undo by accident, because each host still
owns its own screen, storage and scheduling, so this guard pins the four seams that must stay shared:

1. restore admission — `RestoreWorkflow`'s ticket/generation/consent sequence,
2. merge — `VaultRestoreMerge`'s "new entries first, existing kept unless replaced" rule,
3. automatic-backup write — the shared worker/executor/session, including provider readback,
4. durable retry — `PendingBackupOwner` behind Android's WorkManager task.

None of this runs a platform: the Android, desktop and Apple halves need a device, a desktop session
and a simulator respectively, so these are source-level assertions only.
"""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"
DESKTOP = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop"
IOS_APP = ROOT / "ios/App/Sources"
DOMAIN = ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain"
IOS_DOMAIN = ROOT / "shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain"


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


class RestoreWorkflowParityTest(unittest.TestCase):
    def test_every_host_runs_the_shared_restore_admission_sequence(self):
        hosts = {
            "android": read(APP / "Utilities/VaultRestoreOperation.kt"),
            "desktop": read(DESKTOP / "control/BackupCoordinator.kt"),
            "ios": read(IOS_APP / "VaultStore.swift"),
        }
        for host, source in hosts.items():
            if host == "ios":
                self.assertIn("RestorePreviewFlow(generation:", source)
                self.assertIn("FirstRunRestoreExecution().execute(port: port)", source)
                self.assertIn("SharedFirstRunRestorePort(generation:", source)
                self.assertIn("pending.flow.beginInstall(", source)
                self.assertIn("pending.flow.complete(", source)
            else:
                self.assertIn("RestoreWorkflow()", source, host)
                for step in ("workflow.start(", "workflow.decoded(", "workflow.confirm(",
                             "workflow.beginInstall(", "workflow.installed("):
                    self.assertIn(step, source, f"{host} must run {step}")
            self.assertNotIn("RestorePhase.", source, f"{host} must not own restore phases")
        executor = read(ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/FirstRunRestoreExecution.kt")
        for step in ("workflow.start(", "workflow.decoded(", "workflow.confirm(", "workflow.beginInstall(", "workflow.installed("):
            self.assertIn(step, executor)

    def test_every_host_merges_with_the_shared_rule(self):
        for host, path in (("android", APP / "Utilities/VaultRestoreOperation.kt"),
                           ("desktop", DESKTOP / "control/BackupCoordinator.kt")):
            self.assertIn("VaultRestoreMerge.plan(", read(path), host)
        # Apple asks the same rule through the shared adapter, not a Swift copy of the merge.
        self.assertIn("SharedRestoreMergeAdapter.plan(", read(IOS_APP / "VaultStore.swift"))
        self.assertIn("RestoreMergePolicy().plan(", read(IOS_APP / "SharedRestoreMergeAdapter.swift"))
        self.assertFalse((IOS_APP / "VaultRestoreMerge.swift").exists())


class AutomaticBackupParityTest(unittest.TestCase):
    def test_the_android_worker_is_the_shared_worker_with_provider_readback(self):
        task = read(APP / "Tasks/GenericBackupTask.kt")
        self.assertIn("AutomaticBackupWorker().execute(", task)
        self.assertIn("VerifiedAutomaticBackupDestination(", task)
        # Materialization/admission/cleanup belong to the shared worker: the task hands it a payload
        # and a destination and gets one boolean back.
        self.assertIn("protected fun writePayload(", task)
        self.assertIn("object : BackupWorkAdmission { override fun active() = canWrite() }", task)
        # Retention is not decided by the task; it only asks the shared pruner after a success.
        self.assertIn("AutomaticBackupPruner.prune(", task)
        self.assertNotIn("isPrunableName(", task)

    def test_the_desktop_and_apple_sessions_stay_adapters_over_shared_owners(self):
        desktop = read(DESKTOP / "control/DesktopAutomaticBackup.kt")
        self.assertIn("AutomaticBackupSession(", desktop)
        # The desktop supplies a timer and a directory; it must not decide when a run is admitted.
        self.assertNotIn("BackupAutomationPolicy(", desktop)
        session = read(DOMAIN / "AutomaticBackupSession.kt")
        self.assertIn("BackupAutomationPolicy()", session)
        apple = read(IOS_APP / "ComposeVaultHost.swift")
        self.assertIn("IosSessionAutomaticBackup()", apple)
        self.assertIn("EncryptedBackupWriter(", read(IOS_DOMAIN / "IosSessionAutomaticBackup.kt"))

    def test_android_retry_state_is_the_shared_marker_owner(self):
        marker = read(APP / "Utilities/PendingAutomaticBackup.kt")
        self.assertIn("PendingBackupOwner(", marker)
        self.assertIn("object : PendingBackupStore", marker)
        # Retry policy (claims, revert detection, digest clearing) is the owner's, not the adapter's.
        owner = read(DOMAIN / "PendingAutomaticBackup.kt")
        for decision in ("fun canDropReverted(", "fun complete(token: String)", "fun clear(): Boolean",
                         "BackupAutomationPolicy()"):
            self.assertIn(decision, owner)
        # The adapter stores and forwards; revert detection and claim lifetime are the owner's.
        self.assertIn("owner.canDropReverted(marker, digest)", marker)
        self.assertNotIn("inFlight", marker)
        self.assertNotIn("BackupAutomationPolicy(", marker)


if __name__ == "__main__":
    unittest.main()
