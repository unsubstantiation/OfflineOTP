"""The vault header is one line: title, lock, add, overflow — and add is a form, not an import.

Two redesigns are pinned here. First the header: the "Add entry" line and the "Tools" text button
are gone, replaced by two drawn glyph buttons on the title's own row (`+` then `⋮`), with the tools
catalogue opening as the shared dialog behind the overflow. Second the catalogue's contents: the
global Add action used to route OTP categories to the QR/otpauth:// importer, so the add menu and the
tools menu offered the same row under two names. Add opens the category's creation form on every
host; imports live in the tools menu and nowhere else.

These checks read text; they do not run Compose or any OS.
"""
from pathlib import Path
import unittest

from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
FOUNDATION = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
PORTABLE = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"
JVM = ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
COMPOSE = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"


class VaultHeaderActionsTest(unittest.TestCase):
    def test_the_header_row_carries_lock_add_and_overflow_after_the_title(self):
        screen = (FOUNDATION / "SharedVaultScreenContent.kt").read_text(encoding="utf-8")
        header = screen.split("topBar = {", 1)[1].split("progress = {", 1)[0]
        # The title is the bar's first text; the three actions follow it in this order.
        top_bar = (FOUNDATION / "SharedVaultComponents.kt").read_text(encoding="utf-8")
        bar = top_bar.split("fun SharedVaultTopBar(", 1)[1].split("/**", 1)[0]
        self.assertLess(bar.index("Text(text = title"), bar.index("trailingActions?.invoke"))
        order = [header.index("ForestTextAction(lock.label"),
                 header.index("SharedVaultHeaderGlyph.ADD"),
                 header.index("SharedVaultHeaderGlyph.OVERFLOW")]
        self.assertEqual(sorted(order), order, "lock, then add, then the tools overflow")
        # The overflow opens the shared tools dialog from the same file.
        self.assertIn("SharedVaultToolsDialog(", screen)
        self.assertIn("onClick = { toolsOpen = true }", header)
        self.assertIn("onSelectTool = { pageKey -> toolsOpen = false; onTool(pageKey) }", screen)

    def test_the_glyphs_are_drawn_rather_than_typed(self):
        components = (FOUNDATION / "SharedVaultComponents.kt").read_text(encoding="utf-8")
        action = components.split("fun SharedVaultHeaderIconAction(", 1)[1].split("enum class SharedVaultHeaderGlyph", 1)[0]
        self.assertIn("Canvas(", action)
        self.assertIn("drawLine(", action)
        self.assertIn("drawCircle(", action)
        # Inter carries neither glyph, so a typed character would fall back to another font and the
        # same button would look different on each build.
        self.assertNotIn("Text(", action)
        for typed in ("\u22ee", "\u22ef", "\u2026"):
            self.assertNotIn(typed, components.replace("// ", ""), typed)
        self.assertIn("enum class SharedVaultHeaderGlyph { ADD, OVERFLOW }", components)
        # Each glyph button is described for a screen reader and washes on hover like any target.
        self.assertIn(".forestHover(hover)", action)
        self.assertIn(".semantics { contentDescription = description }", action)

    def test_no_add_entry_text_line_or_tools_text_button_survives(self):
        for path in (FOUNDATION / "SharedVaultScreenContent.kt", FOUNDATION / "PortableVaultScreen.kt",
                     JVM / "VaultView.kt"):
            text = path.read_text(encoding="utf-8")
            self.assertNotIn("SharedVaultToolsBar", text, path.name)
            # Add is a glyph button now, not a labelled text action in a band under the title.
            self.assertNotIn("onAdd = add?.invoke", text, path.name)
        main = read_main_activity()
        self.assertNotIn("openVaultToolsDialog", main)
        self.assertNotIn("R.id.action_tools", main)
        # The catalogue has exactly one presentation, the dialog.
        dialog = (FOUNDATION / "SharedVaultToolsDialog.kt").read_text(encoding="utf-8")
        self.assertIn("fun SharedVaultToolsDialog(", dialog)
        self.assertNotIn("SharedVaultToolsBar", dialog)

    def test_add_is_the_creation_form_on_every_host(self):
        android = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt").read_text(encoding="utf-8")
        add = android.split("fun openAddEntry(", 1)[1].split("fun openCreationForCategory(", 1)[0]
        self.assertIn("): Boolean = openCreationForCategory(category)", add)
        # The shared router no longer answers "which category is QR-first?" at all.
        routing = (PORTABLE / "EntryEditorRouting.kt").read_text(encoding="utf-8")
        self.assertNotIn("qrImportForAdd", routing)
        self.assertNotIn("qrImportForAdd", android)
        desktop = COMPOSE.read_text(encoding="utf-8")
        self.assertNotIn("qrImportForAdd", desktop)
        self.assertIn("creation.open(presenterHolder[0]?.filter?.category)", desktop)
        swift = (ROOT / "ios/App/Sources/ComposeVaultHost.swift").read_text(encoding="utf-8")
        self.assertNotIn("qrImportForAdd", swift)
        add_case = swift.split('case "add":', 1)[1].split('case "dismissToast":', 1)[0]
        # OTP categories open the QR-tool menu; every other category still opens its creation form.
        self.assertIn("EntryEditorRouting.shared.isOtpCategory(category: category)", add_case)
        self.assertIn('openSurface("addOtpMenu")', add_case)
        self.assertIn("openCreator(EntryEditorRouting.shared.creation(category: category))", add_case)
        self.assertNotIn("surfaceAction(", add_case)

    def test_imports_live_in_the_tools_catalogue_only(self):
        surfaces = (PORTABLE / "VaultSettingsSurfaces.kt").read_text(encoding="utf-8")
        imports = surfaces.split("private val imports = listOf(", 1)[1].split(")", 1)[0]
        self.assertIn('"uriImport"', imports)
        self.assertIn('"qrCamera"', imports)
        self.assertIn('"qrImageFromTools"', imports)
        # No editor offers an import switch: that was the second place the same row appeared.
        for directory in (FOUNDATION, JVM):
            for path in directory.glob("*Dialog*.kt"):
                text = path.read_text(encoding="utf-8")
                self.assertNotIn("onSwitchToUriImport", text, path.name)
                self.assertNotIn("switchUriImport", text, path.name)
        navigation = (PORTABLE / "PortableActionNavigation.kt").read_text(encoding="utf-8")
        self.assertNotIn('"switchToUriImport"', navigation)
        # The otpauth:// link left the tools bar: it is a backups-page surface row only, and the
        # phone dispatches it through the backups page's own action, not through a tools-bar tool.
        self.assertNotIn("VaultTool.IMPORT_URI.name", read_main_activity())
        self.assertIn('"uriImport"', (PORTABLE / "VaultSurfaceCatalogue.kt").read_text(encoding="utf-8"))

    def test_the_overflow_is_hidden_when_there_is_nothing_to_open(self):
        screen = (FOUNDATION / "SharedVaultScreenContent.kt").read_text(encoding="utf-8")
        self.assertIn("val menuGroups = remember(toolGroups) { toolGroups.filter { it.items.isNotEmpty() } }", screen)
        overflow = screen.split("if (menuGroups.isNotEmpty()) {", 1)[1].split("}\n", 1)[0]
        self.assertIn("SharedVaultHeaderGlyph.OVERFLOW", overflow)
        # Where a host supplies no catalogue at all, its fallback rows take the overflow's place.
        fallback = screen.split("if (menuGroups.isEmpty()) fallbackActions.forEach", 1)[1].split("}\n", 1)[0]
        self.assertIn("ForestTextAction(action.label", fallback)


if __name__ == "__main__":
    unittest.main()
