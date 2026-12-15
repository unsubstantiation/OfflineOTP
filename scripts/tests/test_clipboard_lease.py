"""One clipboard lease for both JVM hosts.

The desktop has always expired a copied secret after thirty seconds and refused to erase a value it
did not write. The phone wrote a clip and forgot it: a copied password, code or key stayed readable
by other apps until the user copied something else or rebooted the device, which
`docs/language-security-assessment.md` recorded as an open recommendation.

`ExpiringClipboard` now lives in `:core` and both hosts bind to it — the desktop through its AWT
port, the phone through `ClipboardLease`. These guards pin the single implementation and the two
bindings; the behaviour itself is exercised by `:core` tests (which run) and by the sandbox check
that fires the phone's armed expiry through the stub clipboard.
"""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities"
DESKTOP = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop"
APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"
COMPOSE = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose"


def read(path: Path) -> str:
    return path.read_text()


class ClipboardLeaseTest(unittest.TestCase):
    def test_the_lease_is_declared_once_in_core(self):
        self.assertTrue((CORE / "ExpiringClipboard.kt").exists())
        for root in (DESKTOP, APP, COMPOSE):
            for path in root.rglob("*.kt"):
                self.assertNotIn("class ExpiringClipboard(", read(path),
                                 f"{path.name} declares a second clipboard lease")

    def test_the_thirty_second_rule_is_stated_once(self):
        # The bound is stated once, in :shared-domain; the JVM lease and the native pasteboard
        # policy are aliases of it, so no host can hold a private lifetime.
        shared = read(ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/ClipboardPolicy.kt")
        self.assertIn("const val EXPIRY_MILLIS: Long = 30_000L", shared)
        self.assertIn("const val EXPIRY_SECONDS: Double = 30.0", shared)
        lease = read(CORE / "ExpiringClipboard.kt")
        self.assertIn("const val DEFAULT_TIMEOUT_MILLIS = com.fairuniversal.offlineotp.domain.ClipboardPolicy.EXPIRY_MILLIS", lease)
        self.assertIn("timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS", lease)
        contract = read(ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCodeFormat.kt")
        self.assertIn("const val expirySeconds: Double = com.fairuniversal.offlineotp.domain.ClipboardPolicy.EXPIRY_SECONDS", contract)
        # The desktop no longer states a duration of its own: its copy notice is the phone's sentence
        # from the shared catalogue ("Copied to clipboard") and the security-key notice is the shared
        # hardware sentence, and the shared lease enforces the thirty seconds underneath both. Pin
        # that the desktop borrows the shared words rather than restating a lifetime (or a new
        # number) of its own.
        compose = read(COMPOSE / "ComposeMain.kt")
        self.assertNotRegex(compose, r"clears in \d+s",
                            "the desktop restated a clipboard lifetime it does not own")
        self.assertIn("EntryCopyPresentation.complete(result,", compose)
        self.assertIn("DesktopStrings.controller)", compose)
        self.assertIn("HardwareOperationPresentation.copied(", compose)
        self.assertIn("VaultSentences.hardware)", compose)
        copied = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/HardwareOperationPresentation.kt").read_text()
        self.assertIn("-> words.codeCopied", copied)
        copy = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/EntryCopyPresentation.kt").read_text()
        self.assertIn("EntryCopyOutcome.COPIED -> controller.copiedToClipboard", copy)
        for path in list(APP.rglob("*.kt")) + list(DESKTOP.rglob("*.kt")):
            text = read(path)
            self.assertNotRegex(text, r"delayMillis\s*=\s*[0-9_]+L?\b",
                                f"{path.name} should not time a clipboard scrub itself")

    def test_the_desktop_binds_its_platform_to_the_shared_lease(self):
        host = read(COMPOSE / "AwtClipboard.kt")
        self.assertIn("import com.fairuniversal.offlineotp.Utilities.ExpiringClipboard", host)
        self.assertIn("object AwtClipboard : ExpiringClipboard.Port", host)
        self.assertIn("ExpiringClipboard(scheduler, AwtClipboard)", read(COMPOSE / "ComposeMain.kt"))

    def test_the_phone_binds_the_shared_lease_instead_of_writing_a_clip_and_forgetting_it(self):
        tools = read(APP / "Utilities/Tools.kt")
        self.assertIn("ClipboardLease.of(context).copy(text)", tools)
        self.assertNotIn("setPrimaryClip", tools,
                         "Tools must not bypass the lease's expiry")
        lease = read(APP / "Utilities/ClipboardLease.kt")
        self.assertIn("ExpiringClipboard(HandlerTimerScheduler(), created)", lease)
        self.assertIn("override fun clear() { clipboard.clearPrimaryClip() }", lease)
        self.assertIn("EXTRA_IS_SENSITIVE, true", lease)

    def test_the_lease_clears_through_the_port_without_erasing_foreign_values(self):
        lease = read(CORE / "ExpiringClipboard.kt")
        self.assertIn("fun clear() { write(\"\") }", lease)
        self.assertIn("if (clipboard.read() == expected) clipboard.clear()", lease)
        self.assertIn("// An unavailable OS clipboard cannot be reliably cleared.", lease)

    def test_the_security_assessment_records_the_best_effort_limit(self):
        doc = read(ROOT / "docs/language-security-assessment.md")
        self.assertIn("app-managed expiration", doc)
        self.assertIn("best-effort expiration only when the clipboard still contains this app's clip",
                      doc)
        lease = read(CORE / "ExpiringClipboard.kt")
        self.assertIn("Android 10+", lease,
                      "the lease must state the platform limit it cannot overcome")


if __name__ == "__main__":
    unittest.main()
