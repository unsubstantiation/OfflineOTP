"""Guards for the desktop operations that cross a worker boundary (chunks 4a and 5b).

Every desktop operation that hands something to a worker had grown its own private `Work`/`Attempt`
class with the same four rules: the input is taken once, the result is offered once, a cancellation
wipes what the host still holds, and the result is taken once. Chunk 5b moved the hardware ones onto
`domain/OperationHandoff`; the byte/preferences exporters share one write spine,
`ExportWriteSession`, which carries the same handoff for them. The four selection exporters go one
step further and share a control base in `PlaintextExport.kt` (shared lifecycle enum, pending request,
open/close rules, currency re-check and the outcome→status mapping). The guard covers the rest of the
control package — file import, encrypted restore, the exporters, the detached save and the rekey.

Two of those also carry a *different* rule that stays where it is: `InterchangeWorkflow` is the
session-generation authority for an export (may this generation still write at all?), which is not a
handoff question. The guard pins that the two stay separate, so a later cleanup does not fold
authority into the handoff or the reverse.
"""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CONTROL = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control"
SHARED = ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/OperationHandoff.kt"

HANDOFF_OWNERS = (
    "DesktopFileImport.kt",
    "DesktopQrImageRead.kt",
    "DesktopEncryptedRestore.kt",
    "DesktopEncryptedExport.kt",
    "DesktopDetachedSave.kt",
    "DesktopPasswordChange.kt",
    "DesktopHardwareCopy.kt",
    "DesktopHardwareEnrollment.kt",
    "DesktopHardwareOath.kt",
    "DesktopHardwareUnlock.kt",
    "DesktopUnlockOperation.kt",
)

# The five plaintext exporters all delegate to the shared control base in PlaintextExport.kt,
# which carries the write spine; the four selection exporters reach it through the Single/Multi
# SelectExportControl layers and the preferences exporter straight onto PlaintextExportControl.
SESSION_BACKED = (
    "DesktopArchiveExport.kt",
    "DesktopPasswordExport.kt",
    "DesktopEmailExport.kt",
    "DesktopThunderbirdExport.kt",
    "DesktopPreferencesExport.kt",
)
SESSION_BACKED_MARKERS = {
    "DesktopArchiveExport.kt": "SingleSelectExportControl",
    "DesktopPasswordExport.kt": "SingleSelectExportControl",
    "DesktopEmailExport.kt": "MultiSelectExportControl",
    "DesktopThunderbirdExport.kt": "MultiSelectExportControl",
    "DesktopPreferencesExport.kt": "PlaintextExportControl",
}

# `@Synchronized` methods here would be a private copy of the shared rules again.
PRIVATE_HANDOFF = (
    "@Synchronized fun take(",
    "@Synchronized fun takeInput(",
    "@Synchronized fun takePassword(",
    "@Synchronized fun takeResult(",
    "@Synchronized fun offer(",
)


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


class DesktopOperationHandoffTest(unittest.TestCase):
    def test_every_worker_operation_uses_the_shared_handoff(self):
        for name in HANDOFF_OWNERS:
            source = read(CONTROL / name)
            self.assertIn("OperationHandoff", source, name)
            self.assertIn("JvmOperationLock", source, name)
            for legacy in PRIVATE_HANDOFF:
                self.assertNotIn(legacy, source, f"{name} still keeps a private handoff ({legacy})")
        for name in SESSION_BACKED:
            source = read(CONTROL / name)
            self.assertIn(SESSION_BACKED_MARKERS[name], source, name)
            self.assertNotIn("OperationHandoff", source, name)
            self.assertNotIn("JvmOperationLock", source, name)
            for legacy in PRIVATE_HANDOFF:
                self.assertNotIn(legacy, source, f"{name} still keeps a private handoff ({legacy})")
        # The shared control base carries the spine for the four byte exporters.
        base = read(CONTROL / "PlaintextExport.kt")
        self.assertIn("ExportWriteSession<ByteArray>", base)
        self.assertIn("typealias PlaintextExportStatus = com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase", base)
        self.assertIn("request.flow.complete(outcome,", base)
        self.assertNotIn("OperationHandoff", base)
        self.assertNotIn("JvmOperationLock", base)

    def test_the_shared_owner_keeps_the_four_rules(self):
        shared = read(SHARED)
        for rule in ("fun take(): I?", "fun offer(value: R): Boolean", "fun takeResult(): R?",
                     "fun cancel()", "fun isCanceled(): Boolean"):
            self.assertIn(rule, shared)
        # A refused offer is released by the owner, and cleanup never runs under its lock: a discard
        # may close a vault, so releasing it inside the lock would invert lock order with the host.
        self.assertGreater(shared.index("if (!accepted) discard(value)"),
                           shared.index("val accepted = locked {"))
        self.assertGreater(shared.index("input?.let(wipe)"), shared.index("lock.unlock()"))

    def test_generation_authority_stays_separate_from_the_handoff(self):
        for name in ("ExportWriteSession.kt", "DesktopEncryptedExport.kt"):
            source = read(CONTROL / name)
            # The workflow decides whether this session may still write; the handoff owns the bytes.
            self.assertIn("InterchangeWorkflow(generation)", source, name)
            self.assertIn("delivery.consume(generation, ready)", source, name)
            self.assertIn("if (!delivery.consume(generation, ready)) { cancel(); return null }", source, name)

    def test_restore_still_runs_the_shared_workflow(self):
        source = read(CONTROL / "DesktopEncryptedRestore.kt")
        self.assertIn("RestorePreviewFlow(generation)", source)
        self.assertIn("OperationHandoff<String, ArrayList<Entry>>", source)
        flow = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/RestorePreviewFlow.kt").read_text()
        self.assertIn("private val workflow = RestoreWorkflow()", flow)


if __name__ == "__main__":
    unittest.main()
