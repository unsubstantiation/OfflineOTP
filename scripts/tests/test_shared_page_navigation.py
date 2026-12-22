"""Settings and backups are one shared page, drawn by all three builds.

The page used to exist three times over. Android mounted two near-identical views on two activities,
the desktop drew `SharedVaultToolsScreen` in its own frame, and the iPhone opened the same sections as
a *sheet* (`SharedVaultToolsDialog`), converting `PortableSection`/`PortableRow` to the page's groups
by hand and spelling the page's description with its own Kotlin literal.

What changed:

* the iPhone renders `SharedVaultToolsScreen` — the composable Android and the desktop draw — with the
  shared Back row, so the surface is a page on every build and the sheet is not used for it at all;
* the two Android views are one `VaultPageComposeView`, so "how a page is built" exists once there too;
* the row-to-group conversion and the page's description sentence moved into the shared layer
  (`PortableSurfaceState.asToolGroups()`, `sharedToolsDescription()`), because they were the parts each
  host was re-spelling.

One thing the page needed that a sheet could not express: a dialog opened *from* settings (About,
auto-lock, a hardware page) closes back onto settings. On Android the activity is still there; on the
iPhone the presentation keeps the page in its own slot, so a null surface with a dialog open closes the
dialog and leaves the page, and a null surface without one closes the page.

Accepted native boundary: Android continues to host Settings and Backups in their own Activities, preserving
system task/back behavior and Android result/picker integration. Desktop and iOS keep those same page bodies
inside their host composition/navigation stack. This is an intentional shell difference, not a separate page
implementation: route IDs, page content and dialog decisions stay shared.

What this does not prove: no iOS or Android build, no device. The Kotlin here is compiled by
`scripts/kotlin-sandbox/run.sh` on the shared subset; the iPhone composition and the two activities are
checked by the read-the-source guards below and by the dispatched `ios.yml` build.
"""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
FOUNDATION = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
IOS_HOST = ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultViewController.kt"
ANDROID_VIEWS = ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
DESKTOP = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
PAGE = FOUNDATION / "SharedVaultToolsScreen.kt"
STACK = FOUNDATION / "PortableSurfaceStack.kt"


def read(path):
    return path.read_text(encoding="utf-8")


class OnePageTest(unittest.TestCase):
    def test_every_build_draws_the_page_and_not_a_sheet_of_its_rows(self):
        ios = read(IOS_HOST)
        self.assertIn("PortableSurfaceLayersContent(pageRequest, null)", ios)
        self.assertIn("VaultWorkspacePage(", read(FOUNDATION / "SharedPortableSurface.kt"))
        # The sheet is still the tools menu's dialog; it is not how settings or backups are shown.
        self.assertNotIn('"settings", "backups" ->', ios)
        self.assertIn("surfaces.update(state)", ios)
        self.assertIn("state.key == VaultSurfaceKeys.SETTINGS || state.key == VaultSurfaceKeys.BACKUPS", read(STACK))

        views = read(ANDROID_VIEWS)
        self.assertIn("class VaultPageComposeView(", views)
        # The one view settings and backups mount draws the shared page content both pages use.
        # One adapter, not one per activity.
        self.assertNotIn("class SettingsOverviewComposeView(", views)
        self.assertNotIn("class BackupOverviewComposeView(", views)
        for activity in ("SettingsActivity", "BackupActivity"):
            body = read(ROOT / f"app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/{activity}.kt")
            self.assertIn("VaultPageComposeView(this", body, activity)
            self.assertIn("setContentView(overview)", body, activity)

        self.assertIn("VaultSecondaryPresentation(", read(DESKTOP))
        self.assertIn("VaultSecondaryPageContent(", read(FOUNDATION / "VaultWorkspace.kt"))
        self.assertIn("SharedVaultToolsScreen(", read(PAGE))

    def test_the_page_and_the_dialog_over_it_are_separate_slots(self):
        stack = read(STACK)
        for marker in ("var page by mutableStateOf<PortableSurfaceState?>(null)",
                       "var dialog by mutableStateOf<PortableSurfaceState?>(null)",
                       "var pageEpoch by mutableStateOf(0L)",
                       "var dialogEpoch by mutableStateOf(0L)"):
            self.assertIn(marker, stack, marker)
        self.assertIn("private val surfaces = PortableSurfaceStack()", read(IOS_HOST))

    def test_a_dialog_closes_back_onto_the_page_it_covered(self):
        # This is the Android/desktop behaviour the sheet could not have: dismissing About from the
        # settings page returns to the settings page, and Back on the page itself returns to the vault.
        ios = read(IOS_HOST)
        rule = read(STACK).split("fun update(state: PortableSurfaceState?)", 1)[1]
        rule = rule.split("private fun PortableSurfaceState.keepingMessage", 1)[0]
        self.assertIn("state == null && dialog != null -> dialog = null", rule)
        self.assertIn("state == null -> { page = null; dialog = null }", rule)
        self.assertIn("state.key == VaultSurfaceKeys.SETTINGS || state.key == VaultSurfaceKeys.BACKUPS -> {", rule)
        self.assertIn("page = state.keepingMessage(from = page)", rule)
        self.assertIn("dialog = state.keepingMessage(from = dialog)", rule)

    def test_each_surface_guards_its_own_epoch_and_keeps_its_own_message(self):
        ios = read(IOS_HOST)
        for marker in ("fun pageCurrent() = active && epoch == pageEpoch && page?.key == openPage.key",
                       "fun dialogCurrent() = active && epoch == dialogEpoch && dialog?.key == openDialog.key",
                       "val origin = surfaces.ticket(slot)",
                       "if (active && failure != null) surfaces.reportFailure(origin, failure)"):
            self.assertIn(marker, ios, marker)
        # The page's Back is the same dismissal every other build sends from the same row.
        self.assertIn('onAction = { key -> if (pageCurrent()) invokeSurfaceAction(guarded, key, PortableSurfaceSlot.PAGE) }', ios)
        self.assertIn('onBack = { page.onAction("dismiss") }', read(FOUNDATION / "SharedPortableSurface.kt"))

    def test_the_host_does_not_respell_the_pages_rows_or_words(self):
        ios = read(IOS_HOST)
        # The conversion and the description sentence are the shared layer's.
        self.assertIn("groups = openPage.asToolGroups()", read(FOUNDATION / "SharedPortableSurface.kt"))
        self.assertIn("words = PortablePageChrome.of(page.locale)", read(FOUNDATION / "SharedPortableSurface.kt"))
        self.assertNotIn("PortableToolItem(", ios)
        self.assertNotIn("PortableToolGroup(", ios)

        page = read(PAGE)
        self.assertIn("fun PortableSurfaceState.asToolGroups(): List<PortableToolGroup>", page)
        self.assertIn("interactive = row.kind != PortableRow.KIND_INFO", page)
        self.assertIn("fun vaultSecondaryDescription(body: VaultPageBody", page)
        self.assertIn("if (body.page == SurfacePage.SETTINGS) words.description else words.backupsDescription", page)


if __name__ == "__main__":
    unittest.main()
