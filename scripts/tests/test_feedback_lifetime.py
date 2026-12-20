"""A notice's lifetime is one number, stated once, and every build reads it.

`SharedFeedbackBanner` is one component with no timer; each host owns the notice state, because a
notice belongs to a screen's lifetime — Android publishes a revision from its Compose view, the desktop
holds a string beside its vault, the iPhone stamps a date. The lifetimes used to be three answers to
one question: 5 s in four Android hosts (four copies of the literal), 2.5 s on the iPhone, and no timer
at all on the desktop, where a notice lasted until the next user action.

The number is `SharedFeedback.DURATION_MS` now. These checks fail if a host types a duration again, if
the constant moves away from its derived seconds, or if the desktop stops expiring its transient
notice. A failure that carries its own dismissal (`automaticBackup.message`) is a different channel and
is deliberately not on a timer.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SHARED = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedFeedback.kt"
ANDROID = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities"
SWIFT_HOST = ROOT / "ios/App/Sources/ComposeVaultHost.swift"
DESKTOP = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"

ANDROID_HOSTS = ("MainActivity.kt", "BackupActivity.kt", "SettingsActivity.kt", "AboutPageHost.kt")


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


class FeedbackLifetimeTest(unittest.TestCase):
    def test_the_lifetime_is_declared_once(self):
        shared = read(SHARED)
        self.assertIn("const val DURATION_MS = 5_000L", shared)
        # The seconds a Swift host schedules with are the same number, not a second one.
        self.assertIn("get() = DURATION_MS / 1_000.0", shared)

    def test_every_android_host_reads_the_constant(self):
        helper = read(ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/TimedNotice.kt")
        self.assertIn("handler.postDelayed(expiry, SharedFeedback.DURATION_MS)", helper,
                      "the shared notice timer no longer schedules from the shared lifetime")
        self.assertIsNone(re.search(r"postDelayed\(expiry, \d", helper),
                          "the shared notice timer types a notice lifetime again")
        for host in ANDROID_HOSTS:
            text = read(ANDROID / host)
            self.assertIn("TimedNotice()", text,
                          f"{host} no longer uses the shared notice timer")
            self.assertIsNone(re.search(r"postDelayed\(expiry", text),
                              f"{host} grew its own notice timer again")

    def test_the_iphone_schedules_from_the_constant(self):
        swift = read(SWIFT_HOST)
        self.assertIn("SharedFeedback.shared.durationSeconds", swift)
        self.assertIsNone(re.search(r"addingTimeInterval\(\s*\d", swift),
                          "the iPhone stamps a toast expiry with a literal again")

    def test_the_desktop_expires_its_transient_notice(self):
        desktop = read(DESKTOP)
        self.assertIn("LaunchedEffect(copyNotice)", desktop)
        self.assertIn("delay(com.fairuniversal.offlineotp.ui.vault.SharedFeedback.DURATION_MS)", desktop)
        self.assertIn("copyNotice = null", desktop.split("LaunchedEffect(copyNotice)")[1][:200],
                      "the desktop's timer no longer clears the notice it was started for")

    def test_a_failure_with_its_own_dismissal_is_not_on_the_timer(self):
        # The iPhone and the desktop show `automaticBackup.message` instead of the transient notice
        # while a backup has failed; that message waits for the user. The timer must not reach it.
        swift = read(SWIFT_HOST)
        self.assertIn("if automaticBackup.failed { automaticBackup.dismissNotice() } else { toast = \"\" }", swift)
        desktop = read(DESKTOP)
        timer = desktop.split("LaunchedEffect(copyNotice)")[1].split("val pageNavigation")[0]
        self.assertNotIn("automaticBackup", timer)


if __name__ == "__main__":
    unittest.main()
