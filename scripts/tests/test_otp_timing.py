"""The countdown's clock is stated once — 30 s per step, 10 s per mOTP step, 8 s of warning.

A one-time code that rolls over is three numbers: the step, the mOTP step and the window in which the
code is drawn in the warning colour. Every build typed at least one of them:

* the desktop's and the phone's global ring computed `30_000L - (now % 30_000L)` in its own file;
* the iPhone's host typed `30_000` twice and `8_000` once, and picked `10` for its mOTP cards;
* the warning window was `Entry.EXPIRY_TIME`, `VaultUiState.expiringSeconds`, two controllers'
  `if (highlight) 8 else -1`, and the Swift host's `8_000` — six copies of one product decision;
* and the contract's own `PortableCard.isExpiring` used a *fifth* number, `5`, so an iPhone card
  turned red three seconds after the phone's and the desktop's.

`OtpTiming` is the one statement. These checks fail if a host types a step again, if the contract's
card keeps a window of its own, or if the Swift package's copy of the vocabulary drifts from the
Kotlin one (that package cannot link the framework, so a copy is the honest answer there — an
unchecked copy is not).
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TIMING = ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/OtpTiming.kt"
TIMING_TEST = ROOT / "shared-domain/src/commonTest/kotlin/com/fairuniversal/offlineotp/domain/OtpTimingTest.kt"
CODE_FORMAT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCodeFormat.kt"
CONTRACT_CARD = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortablePresentation.kt"
PROJECTION = ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultProjection.kt"
UI_STATE = ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultUiState.kt"
PRESENTER = ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultPresenter.kt"
ANDROID_CONTROLLER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt"
TOKEN_CALCULATOR = ROOT / "core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/TokenCalculator.kt"
ENTRY = ROOT / "core/src/main/kotlin/com/fairuniversal/offlineotp/Database/Entry.kt"
SWIFT_HOST = ROOT / "ios/App/Sources/ComposeVaultHost.swift"
SWIFT_KIT_CALCULATOR = ROOT / "ios/Sources/OfflineOTPKit/TokenCalculator.swift"

KOTLIN_MAIN_ROOTS = (
    "core/src/main",
    "ui-contract/src/commonMain",
    "ui-foundation/src/commonMain",
    "ui-model/src/jvmHostMain",
    "ui/src",
    "desktop/src",
    "desktop-compose/src/main",
    "app/src/main",
)

# Numbers this scan would otherwise read as a code step. Each is a different quantity that happens to
# share the digits; the reason is the point, not the exemption.
NOT_A_CODE_STEP = {
    "core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/Constants.kt":
        "PBKDF2 iteration floor",
    "core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/ExpiringClipboard.kt":
        "clipboard clear timeout, which is 30 s for its own reason",
    "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/HardwareKeyDiscovery.kt":
        "NFC discovery timeout in milliseconds",
    "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPasswordSettings.kt":
        "PBKDF2 iteration default",
}

STEP_LITERAL = re.compile(r"(?<![\w.])(?:30_000|8_000|30000|8000)(?![\w.])")


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def kotlin_main_sources():
    for root in KOTLIN_MAIN_ROOTS:
        for path in sorted((ROOT / root).rglob("*.kt")):
            if "Test" in path.name or "/build/" in path.as_posix():
                continue
            yield path


class OtpTimingTest(unittest.TestCase):
    def test_the_clock_is_declared_once(self):
        text = read(TIMING)
        self.assertIn("const val PERIOD_SECONDS = 30", text)
        self.assertIn("const val MOTP_STEP_SECONDS = 10", text)
        self.assertIn("const val EXPIRY_WARNING_SECONDS = 8", text)
        # The -1 convention for "highlighting is off" is part of the same rule.
        self.assertIn("fun expiringSeconds(highlight: Boolean): Int = if (highlight) EXPIRY_WARNING_SECONDS else -1", text)

    def test_the_clock_has_an_assertion_of_its_own(self):
        # The values are a product decision, so a change to one fails a test rather than a build.
        text = read(TIMING_TEST)
        for expected in ("assertEquals(30, OtpTiming.PERIOD_SECONDS)",
                         "assertEquals(30_000L, OtpTiming.periodMillis())",
                         "assertEquals(10, OtpTiming.MOTP_STEP_SECONDS)",
                         "assertEquals(8, OtpTiming.EXPIRY_WARNING_SECONDS)",
                         "assertEquals(8_000L, OtpTiming.warningMillis())"):
            self.assertIn(expected, text)

    def test_no_kotlin_host_types_a_step(self):
        offenders = []
        for path in kotlin_main_sources():
            relative = path.relative_to(ROOT).as_posix()
            if relative in NOT_A_CODE_STEP:
                continue
            for number, line in enumerate(read(path).splitlines(), 1):
                if STEP_LITERAL.search(line):
                    offenders.append(f"{relative}:{number}: {line.strip()}")
        self.assertEqual([], offenders,
                         "a code step or warning window is typed again; read OtpTiming instead")

    def test_the_engine_and_the_controllers_read_the_clock(self):
        self.assertIn("const val TOTP_DEFAULT_PERIOD = OtpTiming.PERIOD_SECONDS", read(TOKEN_CALCULATOR))
        self.assertIn("const val MOTP_STEP_SECONDS = OtpTiming.MOTP_STEP_SECONDS", read(TOKEN_CALCULATOR))
        self.assertIn("private const val EXPIRY_TIME = OtpTiming.EXPIRY_WARNING_SECONDS", read(ENTRY))
        self.assertIn("val expiringSeconds: Int = OtpTiming.EXPIRY_WARNING_SECONDS", read(UI_STATE))

    def test_the_highlight_switch_is_one_rule(self):
        # `if (highlight) 8 else -1` was written in two controllers; it is `OtpTiming.expiringSeconds`.
        self.assertIn("expiringSeconds = OtpTiming.expiringSeconds(highlightExpiringTokens)", read(PRESENTER))
        self.assertIn("expiringSeconds = OtpTiming.expiringSeconds(settings.isHighlightTokenOptionEnabled())",
                      read(ANDROID_CONTROLLER))
        for path in (PRESENTER, ANDROID_CONTROLLER):
            self.assertIsNone(re.search(r"expiringSeconds = if \(", read(path)),
                              f"{path.name} decides the warning window itself again")

    def test_the_ring_is_the_totp_step(self):
        projection = read(PROJECTION)
        self.assertIn("val periodMillis = OtpTiming.periodMillis()", projection)
        self.assertIn("val remainingMillis = periodMillis - Math.floorMod(nowMillis, periodMillis)", projection)

    def test_the_contracts_card_shares_the_window(self):
        text = read(CONTRACT_CARD)
        self.assertIn("val periodSeconds: Int = OtpTiming.PERIOD_SECONDS", text)
        self.assertIn("get() = hasCode && secondsLeft in 1..OtpTiming.EXPIRY_WARNING_SECONDS", text)
        # The 5-second window that made the iPhone's card red late, and its stale claim of matching.
        self.assertNotIn("secondsLeft in 1..5", text)
        self.assertNotIn("5-second rollover warning window", text)
        self.assertIn("if (metadata.startsWith(\"MOTP\")) OtpTiming.MOTP_STEP_SECONDS", text)

    def test_the_contracts_kind_steps_read_the_clock(self):
        text = read(CODE_FORMAT)
        self.assertIn('"MOTP" -> OtpTiming.MOTP_STEP_SECONDS', text)
        # The clipboard's 30 s is a retention timeout, not a code step; it stays its own number.
        self.assertIn("const val expirySeconds: Double = 30.0", text)

    def test_the_iphone_reads_the_clock(self):
        swift = read(SWIFT_HOST)
        self.assertIn("OtpTiming.shared.periodMillis()", swift)
        self.assertIn("remainingMillis <= OtpTiming.shared.warningMillis()", swift)
        self.assertIn("Int64(entry.period) != Int64(OtpTiming.shared.periodSeconds())", swift)
        self.assertIn("OtpTiming.shared.motpStepSeconds()", swift)
        self.assertIsNone(STEP_LITERAL.search(swift), "the iPhone host types a step again")

    def test_the_swift_kit_copy_cannot_drift(self):
        # `OfflineOTPKit` is a Swift package that cannot link the Kotlin framework, so it keeps its own
        # copy of the vocabulary. It has to agree with the Kotlin one; this is the check that makes the
        # agreement a fact rather than a hope.
        swift = read(SWIFT_KIT_CALCULATOR)
        kotlin = read(TIMING)
        pairs = (("totpDefaultPeriod", "PERIOD_SECONDS"), ("motpStepSeconds", "MOTP_STEP_SECONDS"))
        for swift_name, kotlin_name in pairs:
            swift_match = re.search(rf"static let {swift_name}:? ?[A-Za-z0-9]* = (\d+)", swift)
            kotlin_match = re.search(rf"const val {kotlin_name} = (\d+)", kotlin)
            self.assertIsNotNone(swift_match, f"OfflineOTPKit no longer states {swift_name}")
            self.assertIsNotNone(kotlin_match, f"OtpTiming no longer states {kotlin_name}")
            self.assertEqual(kotlin_match.group(1), swift_match.group(1),
                             f"OfflineOTPKit.{swift_name} drifted from OtpTiming.{kotlin_name}")


if __name__ == "__main__":
    unittest.main()
