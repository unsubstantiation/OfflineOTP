"""Guards for one "require touch" default when a seed is copied to a key.

A copied account either requires a touch on the key for every future code, or it does not — and if it
does not, anyone holding the key can read a code from it. The three hosts answered differently: the
desktop always required a touch and hid the choice, the Apple seed picker defaulted its toggle to on,
and the phone's checkbox started unchecked, so the ordinary path there produced a key-held account
with no touch requirement. The default is now one shared value: a host that offers the choice starts
from it, and a host that hides the checkbox copies with it.

A guard failure means a host reintroduced its own default.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
COPY_DIALOG = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwareCopyDialog.kt"
ANDROID_VIEWS = ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
ANDROID_PAGE = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareKeyActivity.kt"
DESKTOP_COMPOSE = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
SWIFT_HOST = ROOT / "ios/App/Sources/ComposeVaultHost.swift"


class HardwareCopyTouchDefaultGuardTest(unittest.TestCase):
    def setUp(self):
        self.dialog = COPY_DIALOG.read_text()
        self.views = ANDROID_VIEWS.read_text()
        self.page = ANDROID_PAGE.read_text()
        self.compose = DESKTOP_COMPOSE.read_text()

    def test_the_default_is_one_shared_value_and_it_requires_a_touch(self):
        self.assertIn("const val DEFAULT_HARDWARE_COPY_REQUIRE_TOUCH = true", self.dialog)
        self.assertIn("initialRequireTouch: Boolean = DEFAULT_HARDWARE_COPY_REQUIRE_TOUCH", self.dialog)
        self.assertNotIn("initialRequireTouch: Boolean = false", self.dialog)

    def test_the_phone_starts_from_it_and_does_not_override_it(self):
        # The page shows the checkbox label, so its initial state is the shared default.
        self.assertIn("requireTouchLabel = activity.getString(R.string.hardware_require_touch)", self.page)
        self.assertNotIn("initialRequireTouch", self.page)
        # The ComposeView's non-checkbox fallback used to hardcode `false`.
        self.assertIn("requireTouch: Boolean = com.fairuniversal.offlineotp.ui.vault.DEFAULT_HARDWARE_COPY_REQUIRE_TOUCH",
                      self.views)
        self.assertNotIn("confirmSelected(pin, requireTouch = false)", self.views)

    def test_the_desktop_copies_with_the_shared_default_not_a_literal(self):
        self.assertIn("import com.fairuniversal.offlineotp.ui.vault.DEFAULT_HARDWARE_COPY_REQUIRE_TOUCH",
                      self.compose)
        self.assertIn("requireTouch = DEFAULT_HARDWARE_COPY_REQUIRE_TOUCH, token = token)", self.compose)
        self.assertNotIn("requireTouch = true", self.compose)
        # This host hides the choice, so it must not offer a checkbox it ignores.
        self.assertNotIn("requireTouchLabel =", self.compose)

    def test_the_apple_picker_keeps_the_same_default(self):
        swift = SWIFT_HOST.read_text()
        # The row itself is the contract's now, and its default is the summary's; the host resets the
        # draft to true when it opens the picker and reads "false" as the only way to opt out.
        self.assertIn('draft["hardwareSeedTouch"] = "true"', swift)
        self.assertIn('draft["hardwareSeedTouch"] != "false"', swift)
        self.assertIn("summary.copyTouch = draft[\"hardwareSeedTouch\"] != \"false\"", swift)
        surfaces = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/"
                           "VaultHardwareSurfaces.kt").read_text()
        self.assertIn("var copyTouch: Boolean = true", (ROOT / "ui-contract/src/commonMain/kotlin/"
            "com/fairuniversal/offlineotp/ui/portable/PortableHardwareSummary.kt").read_text())
        self.assertIn("value = summary.copyTouch.toString(), kind = PortableRow.KIND_TOGGLE", surfaces)


if __name__ == "__main__":
    unittest.main()
