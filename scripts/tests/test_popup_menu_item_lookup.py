"""Guards for the retired native per-entry popup menu.

The popup menu (``res/menu/menu_popup.xml`` inflated by ``AndroidVaultController.showPopupMenu``)
was unreachable: nothing outside the retired card layout called ``onMenuButtonClicked`` once the
Compose cards took over, and the retired ``EntryCardEvents.onMenuButtonClicked(parentView, position)``
was the menu's only entry point. The whole path — the menu resource, the mOTP-PIN-visibility row,
and their wiring — was removed rather than left dangling.

The defect that started this file stays guarded by construction now: the mOTP "Establish PIN"
action reaches ``establishPIN`` through ``AndroidCardCommand.ENTER_PIN``, which resolves the live
row from the frame's generation-checked target instead of any open-time position. These tests
fail if a positional menu lookup, a ``*_MENU_INDEX`` constant, a dangling ``R.id.menu_*``
reference, or the retired path itself reappears.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
APP_KOTLIN = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"
RES_MENU = ROOT / "app/src/main/res/menu"


def app_sources():
    return sorted((APP_KOTLIN).rglob("*.kt"))


class PopupMenuItemLookupTest(unittest.TestCase):
    def test_the_native_popup_path_is_gone(self):
        """No inflated popup menu, no ``PopupMenu``, no menu-button callback remains."""
        self.assertFalse(RES_MENU.exists(), "res/menu/ should not exist while the popup is retired")
        offenders = []
        for source in app_sources():
            text = source.read_text(encoding="utf-8")
            for needle in ("showPopupMenu", "PopupMenu", "onMenuButtonClicked", "AndroidCardCommand.MENU",
                           "R.menu.menu_popup", "R.id.menu_popup_", "R.id.menu_send_keystrokes"):
                if needle in text:
                    offenders.append(f"{source.name}: {needle}")
        self.assertEqual([], offenders, "the retired native popup path reappeared")

    def test_no_positional_menu_item_lookup(self):
        """No ``getMenu().getItem(<position>)`` call and no ``*_MENU_INDEX`` constant may exist."""
        offenders = []
        for source in app_sources():
            text = source.read_text(encoding="utf-8")
            if re.search(r"getMenu\(\)\s*\.\s*getItem\(", text):
                offenders.append(f"{source.name}: positional getMenu().getItem() lookup")
            for match in re.finditer(r"\b([A-Z][A-Z0-9_]*_MENU_INDEX)\b", text):
                offenders.append(f"{source.name}: menu index constant {match.group(1)}")
        self.assertEqual([], offenders,
                         "Menu items must be looked up by id, never by their position in the XML")

    def test_enter_pin_resolves_the_live_row(self):
        """The mOTP PIN action dispatches on the frame's generation-checked target."""
        controller = APP_KOTLIN / "View/AndroidVaultController.kt"
        text = controller.read_text(encoding="utf-8")
        arm = text.split("AndroidCardCommand.ENTER_PIN -> {", 1)[1].split("AndroidCardCommand.DELETE", 1)[0]
        self.assertIn("establishPIN(position)", arm, "the ENTER_PIN arm must reach establishPIN")
        self.assertIn("entry.getType() != Entry.OTPType.MOTP", arm,
                      "the ENTER_PIN arm stayed unguarded for mOTP entries")
        # dispatchFrameCommand resolves the target and takes the row from the live presentation.
        dispatch = text.split("private fun dispatchFrameCommand(", 1)[1].split("fun getEntries()", 1)[0]
        self.assertIn("target.resolve(entries, generation)", dispatch)
        self.assertIn("presentation.indexOf(entry)", dispatch)
        frame = APP_KOTLIN / "View/AndroidVaultFrame.kt"
        self.assertNotIn("anchor", frame.read_text(encoding="utf-8"),
                         "the frame carries no view anchor — the popup needed one")


if __name__ == "__main__":
    unittest.main()
