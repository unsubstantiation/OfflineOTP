"""Keep Android's frame-owned page stack and shared host contract aligned."""

import unittest
from pathlib import Path

from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities"
CONTRACT = APP / "VaultPageHost.kt"
MAIN = read_main_activity()
ABOUT = APP / "AboutPageHost.kt"
HARDWARE = APP / "HardwarePageHost.kt"
RUN_SH = ROOT / "scripts/kotlin-sandbox/run.sh"

STACK = "private fun openPages(): List<VaultPageHost> = listOfNotNull(aboutPageHost, hardwarePageHost)"


def text(path):
    return path if isinstance(path, str) else path.read_text(encoding="utf-8")


class PageOverlayHostsTest(unittest.TestCase):
    def test_the_contract_is_the_two_members_the_frame_uses(self):
        contract = text(CONTRACT)
        self.assertIn("interface VaultPageHost {", contract)
        self.assertIn("val isOpen: Boolean", contract)
        self.assertIn("fun close()", contract)
        # It says where the pixels are, not who may do what.
        body = contract.split("interface VaultPageHost {", 1)[1]
        for forbidden in ("VaultSession", "startActivity", "setResult"):
            self.assertNotIn(forbidden, body, "the host contract took on authority")

    def test_both_moved_pages_implement_it(self):
        for path in (ABOUT, HARDWARE):
            source = text(path)
            self.assertIn(") : VaultPageHost {", source, "%s is not on the frame's stack" % path.name)
            self.assertIn("override val isOpen: Boolean", source)
            self.assertIn("override fun close() {", source)

    def test_back_and_destruction_walk_one_list(self):
        main = text(MAIN)
        self.assertIn(STACK, main)
        back = main.split("override fun onBackPressed() {", 1)[1].split("override fun onStop()", 1)[0]
        self.assertIn("val top = openPages().firstOrNull { it.isOpen }", back)
        self.assertIn("top.close()", back)
        self.assertIn("super.onBackPressed()", back)
        # No per-page chain left behind: a third page joins the list, not this method.
        self.assertNotIn("aboutPageHost", back)
        self.assertNotIn("hardwarePageHost", back)
        destroyed = main.split("override fun onDestroy() {", 1)[1].split("override fun shouldDestroyOnScreenOff()", 1)[0]
        self.assertIn("for (page in openPages()) page.close()", destroyed)

    def test_the_contract_is_compiled_by_the_sandbox(self):
        self.assertIn('"$KOTLIN_APP/Activities/VaultPageHost.kt"', text(RUN_SH))


if __name__ == "__main__":
    unittest.main()
