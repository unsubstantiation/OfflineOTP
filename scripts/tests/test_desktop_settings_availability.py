"""The desktop's unavailable settings rows say so, in one place, and the page agrees with the plan.

A settings row that draws enabled, accepts a save and is applied by nothing is worse than a
missing feature: the switch reads as protection. The desktop had three of those (`panicActions`,
`screenPrivacy`, `inputProtection` — chunk C20 / DV-23): `DesktopSettingsFlows` built the forms from
`VaultController`'s `saved*` getters and wrote them back, and no desktop code ever read the values,
while the phone applies all six preferences those forms edit.

The fix uses the mechanism the contract already had — `VaultSettingsSnapshot.unavailable`, honoured
by `SettingsOverviewProjection.item` and by the shared renderer's disabled-row handling — rather than
deleting the rows, so the stored values and the export catalog keep working. This guard keeps that
one list honest from both sides:

- the plan's appendix and `desktopUnavailableSettingsRows` must be the same set, so a row cannot
  become unavailable (or become available again) without the reason being written down;
- every key must be a settings-page row in the catalogue, so a typo cannot silently disable nothing;
- every key must be a `BooleanSettingsKind` route, which is the *only* honest kind of unavailable
  here: the form exists and stores; what the host lacks is the enforcement;
- the source's reason block must name every key, so the list stays explained next to the code;
- the snapshot must be built from the constant, and the rows that *are* applied on the desktop
  (`vaultBehavior`, and the auto-lock row's relock facet) must stay out of it.

Source guard, not rendering proof: it does not show the row disabled on screen (no Compose
rendering runs in the sandbox) — `SharedSurfaceRows`' `enabled && row.enabled` is the renderer side
of that, and `scripts/tests/test_ui_feature_reachability.py` covers dispatch on the hosts.
"""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
AVAILABILITY = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/"
                "desktop/compose/DesktopSettingsAvailability.kt")
COMPOSE_MAIN = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/"
                "desktop/compose/ComposeMain.kt")
PLAN = ROOT / "docs/ui-convergence-plan.md"
CATALOGUE = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/"
             "portable/VaultSurfaceCatalogue.kt")
BOOLEAN_FLOW = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/"
                "portable/BooleanSettingsFlow.kt")

APPENDIX = "## Appendix: desktop unavailable settings rows (C20)"


def source_rows():
    """The rows the desktop states it cannot act on, from the one constant."""
    text = AVAILABILITY.read_text()
    match = re.search(r"desktopUnavailableSettingsRows: Set<String> = setOf\((.*?)\)", text, re.S)
    if not match:
        raise AssertionError("desktopUnavailableSettingsRows not found in DesktopSettingsAvailability.kt")
    return set(re.findall(r'"(\w+)"', match.group(1)))


def plan_rows():
    text = PLAN.read_text()
    if APPENDIX not in text:
        raise AssertionError(f"{APPENDIX!r} missing from docs/ui-convergence-plan.md")
    # The iOS appendix that follows documents a different host; stop before it.
    appendix = text.split(APPENDIX, 1)[1].split("## Appendix: iOS unavailable settings rows", 1)[0]
    return set(re.findall(r"- `([a-zA-Z]+)`", appendix))


def boolean_form_routes():
    """The route each boolean settings kind answers (`SCREEN_PRIVACY("screenPrivacy", …)`)."""
    return set(re.findall(r'\w+\("(\w+)",\s*BooleanSettingsText', BOOLEAN_FLOW.read_text()))


class DesktopUnavailableSettingsRowsTest(unittest.TestCase):
    def test_the_plan_appendix_and_the_desktop_constant_are_the_same_list(self):
        self.assertEqual(
            source_rows(), plan_rows(),
            "docs/ui-convergence-plan.md's desktop appendix and DesktopSettingsAvailability."
            "desktopUnavailableSettingsRows disagree; update both in the same change (chunk C20)")

    def test_the_list_is_the_three_inert_security_rows(self):
        # A floor, not a spelling: the set is small and every entry costs a documented reason.
        self.assertEqual({"panicActions", "screenPrivacy", "inputProtection"}, source_rows())

    def test_every_listed_row_is_a_settings_page_row(self):
        settings_rows = set(re.findall(r'row\("(\w+)", SurfacePage\.SETTINGS', CATALOGUE.read_text()))
        self.assertGreaterEqual(len(settings_rows), 30)
        self.assertEqual(set(), source_rows() - settings_rows,
                         "a key marked unavailable on the desktop is not a settings-page row")

    def test_every_listed_row_still_has_a_form_that_stores(self):
        # Unavailable means "the host cannot enforce it", never "the form is gone": the rows keep
        # reading and writing through the shared flow, so a later build can enforce what an import
        # wrote. A key with no form would be a different bug (a dead row), recorded elsewhere.
        routes = boolean_form_routes()
        self.assertGreaterEqual(len(routes), 4)
        self.assertEqual(set(), source_rows() - routes,
                         "an unavailable row is not a BooleanSettingsKind route; it is not a form "
                         "whose enforcement is missing, so it does not belong in this list")

    def test_the_source_explains_every_row_and_only_those_rows(self):
        # The KDoc's bullet list is the reason block; it and the constant are one set in both
        # directions, so a wired row cannot leave a stale reason behind either.
        text = AVAILABILITY.read_text()
        documented = set(re.findall(r"\n \* - `(\w+)` — ", text))
        self.assertEqual(source_rows(), documented,
                         "the reason block in DesktopSettingsAvailability.kt and the "
                         "desktopUnavailableSettingsRows set disagree")

    def test_the_snapshot_is_built_from_the_constant(self):
        desktop = COMPOSE_MAIN.read_text()
        self.assertIn("unavailable = desktopUnavailableSettingsRows,", desktop)
        # The rows the desktop does apply stay available: the auto-lock row carries the relock
        # facet this window honours, and every vaultBehavior facet is wired in DesktopLayoutSettings.
        rows = source_rows()
        for wired in ("vaultBehavior", "autoLock"):
            self.assertNotIn(wired, rows,
                             f"{wired} is applied on the desktop and must stay available")
        # The relock facet lives in the auto-lock row and this window reads it when it deactivates;
        # that is why screenPrivacy's form could go unavailable without losing a working control.
        self.assertIn("if (controller.savedRelockOnBackground() && !vault.isLocked)", desktop)


if __name__ == "__main__":
    unittest.main()
