"""Ownership boundaries for hardware consent, independent of native transports."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class HardwareConsentOwnershipTest(unittest.TestCase):
    def test_android_supplies_facts_not_form_or_prerequisite_policy(self):
        host = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareKeyActivity.kt").read_text()
        for operation in ("ADVANCE_COUNTER", "ENROLL_UNLOCK", "REMOVE_UNLOCK"):
            self.assertIn("HardwareConsentKind." + operation, host)
        self.assertNotIn("HardwareEnrollmentComposeView", host)
        enrollment = host.split("private fun confirmEnrollment()", 1)[1].split("private fun enroll(", 1)[0]
        self.assertNotIn("getAuthMethod", enrollment)
        self.assertNotIn("getEncryption", enrollment)
        self.assertIn("if (!flow.available)", enrollment)

    def test_common_renderer_owns_form_selection(self):
        renderer = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedHardwareConsentFlow.kt").read_text()
        self.assertIn("flow.kind == HardwareConsentKind.ENROLL_UNLOCK", renderer)
        self.assertIn("HardwareSurface.Enrollment", renderer)
        self.assertIn("ConfirmationSurface.Message", renderer)
        self.assertIn("if (flow.confirm())", renderer)
        self.assertIn("pin.fill", renderer)
        self.assertIn("flow.close()", renderer)

    def test_mutations_use_common_single_use_sequencing(self):
        host = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareKeyActivity.kt").read_text()
        owner = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/HardwareAccountMutationFlow.kt").read_text()
        self.assertIn("HardwareAccountMutationFlow(operation", host)
        self.assertIn("showComposeDialog(view, flow::close)", host)
        self.assertIn("port.authorized()", owner)
        self.assertIn("port.accountRevision() == revision", owner)
        self.assertIn("OathRenamePolicy().names", owner)
        self.assertLess(owner.index("closed = true", owner.index("fun submit")), owner.index("port.dismissConsent()"))
        self.assertLess(owner.index("port.retireAccounts()"), owner.index("execute()"))
        self.assertIn("if (admission != HardwareMutationAdmission.ACCEPTED) pin.fill", host)


if __name__ == "__main__":
    unittest.main()
