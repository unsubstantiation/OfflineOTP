"""Guards for "a hardware unlock in flight can always be abandoned".

The busy envelope of a hardware operation is host UI, but one rule inside it is shared: the user is
never trapped behind a prompt that waits for a key. Android's busy dialog has always had a Cancel
action that stops the discovery and returns to the form, and the iOS transport dialog's cancel stays
enabled while busy. The desktop's unlock dialog ignored every dismissal while busy and the adapter had
no cancel at all, so a stale touch prompt could only be escaped by force-quitting the application.

A guard failure means the desktop lost its cancel path, the shared dialog started ignoring dismissal
again while busy, or one of the other hosts lost the same escape hatch.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DESKTOP_CONTROL = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control"
DESKTOP_COMPOSE = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
UNLOCK_DIALOG = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/HardwareUnlockDialog.kt"
TRANSPORT_DIALOG = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/HardwareTransportDialog.kt"
IOS_UNLOCK = ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/UnlockViewController.kt"
ANDROID_UNLOCK = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareUnlockActivity.kt"


class HardwareBusyCancelGuardTest(unittest.TestCase):
    def setUp(self):
        self.unlock = (DESKTOP_CONTROL / "DesktopHardwareUnlock.kt").read_text()
        self.compose = DESKTOP_COMPOSE.read_text()
        self.dialog = UNLOCK_DIALOG.read_text()

    def test_the_desktop_adapter_can_abandon_an_attempt_in_flight(self):
        cancel = self.unlock.split("fun cancel(): Boolean", 1)[1].split("override fun close()", 1)[0]
        self.assertIn("if (closed) return false", cancel)
        self.assertIn("val task = input ?: return false", cancel)
        self.assertIn("abandoned = task", cancel)
        # The shared handoff owns the wipe: an untaken PIN never outlives the cancel.
        self.assertIn("task.close()", cancel)

    def test_a_canceled_attempt_delivers_nothing(self):
        self.assertIn("private var abandoned: Input? = null", self.unlock)
        self.assertIn("val dropped = abandoned", self.unlock)
        self.assertIn("if (dropped != null) DesktopUnlockOperation.discard(result) else onResult(result)",
                      self.unlock)
        # A closed owner must not carry a stale abandonment into a later attempt.
        self.assertIn("closed = true; input?.close(); input = null; abandoned = null; operation.close()",
                      self.unlock)

    def test_the_shared_dialog_offers_cancel_while_busy(self):
        self.assertIn("onCancel: () -> Unit = onDismiss", self.dialog)
        self.assertIn('AlertDialog(onDismissRequest = { pin = ""; if (busy) onCancel() else onDismiss() }',
                      self.dialog)
        self.assertIn("if (busy) cancelBusyLabel ?: strings.cancelBusy else dismissLabel ?: strings.dismiss",
                      self.dialog)
        # The two former ways of swallowing a dismissal while busy.
        self.assertNotIn('if (!busy) { pin = ""; onDismiss() }', self.dialog)
        self.assertNotIn("dismissButton = { TextButton(enabled = !busy", self.dialog)
        # The busy line says what canceling does, so the affordance is not a silent escape. The words live in
        # the value; the dialog renders `strings.busyNotice`.
        wording = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/"
                          "HardwareUnlockStrings.kt").read_text()
        self.assertIn('val cancelBusy: String = "Cancel attempt"', wording)
        self.assertIn("Cancel abandons this attempt", wording)
        self.assertIn("nothing is unlocked", wording)
        self.assertIn("strings.cancelBusy", self.dialog)
        self.assertIn("busyNotice ?: strings.busyNotice", self.dialog)

    def test_the_desktop_host_wires_the_cancel_to_the_adapter(self):
        self.assertIn("if (hardwareUnlock.cancel()) { hardwareDialog = false; failure = null }", self.compose)

    def test_the_other_hosts_still_let_a_busy_wait_be_abandoned(self):
        # Android: the busy progress dialog's Cancel action stops the discovery and returns to the form.
        self.assertIn("onCancel = { cancelUnlockAttempt(prompt) }", ANDROID_UNLOCK.read_text())
        self.assertIn("private fun cancelUnlockAttempt(expected: ComposeDialogHost)", ANDROID_UNLOCK.read_text())
        # iOS: the transport dialog's cancel is not gated on busy.
        transport = TRANSPORT_DIALOG.read_text()
        q = chr(34)
        self.assertIn("ForestTextAction(strings.cancel, onClick = { pin = " + q + q + "; onCancel() })",
                      transport)
        self.assertIn("val cancel: String",
                      (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/HardwareTransportStrings.kt").read_text())
        self.assertIn("onCancel = { if (active) actions.hardwareCancel() }", IOS_UNLOCK.read_text())


if __name__ == "__main__":
    unittest.main()
