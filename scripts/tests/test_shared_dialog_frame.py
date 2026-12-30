"""Structural contracts for the one shared dialog frame.

The Kotlin gates type-check the shared sources separately; these checks read the sources and hold
the shape of the dialog layer, so a new dialog cannot reintroduce the drift the frame removed.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui"
VAULT = COMMON / "vault"
COMPONENTS = VAULT / "DialogComponents.kt"


def kotlin_sources():
    return sorted(
        path
        for path in ROOT.glob("ui-foundation/src/*/kotlin/**/*.kt")
        if path.is_file()
    )


class SharedDialogFrameTest(unittest.TestCase):
    def test_only_the_frame_opens_a_material_dialog(self):
        offenders = []
        for path in kotlin_sources():
            if path == COMPONENTS:
                continue
            for line in path.read_text().splitlines():
                stripped = line.strip()
                if stripped.startswith("//") or stripped.startswith("*"):
                    continue
                if re.search(r"\bAlertDialog\s*\(", line):
                    offenders.append(f"{path.relative_to(ROOT)}: {stripped}")
        self.assertEqual([], offenders, "dialogs must go through SharedDialogFrame")

    def test_the_frame_draws_its_own_scrim_and_card(self):
        """Material's `AlertDialog` is a window on Android and in-window on the desktop."""
        frame = COMPONENTS.read_text()
        self.assertNotIn("import androidx.compose.material3.AlertDialog", frame)
        self.assertNotIn("AlertDialog(", frame)
        body = frame.split("fun SharedDialogFrame(", 1)[1]
        for marker in ("background(ForestPalette.scrim)", "clip(ForestShape.dialog)",
                       "background(ForestPalette.surfaceElevated)",
                       "widthIn(max = SurfaceRowMetrics.DIALOG_MAX_WIDTH_DP.dp)",
                       "combinedClickable(onClick = onDismiss)"):
            self.assertIn(marker, body, f"the frame stopped drawing {marker}")
        # The card swallows the scrim's tap, or every tap inside a dialog would close it.
        card = body.split("Column(", 1)[1]
        self.assertLess(card.index("combinedClickable(onClick = {})"), card.index("ForestText(text = title"))
        metrics = (VAULT / "SharedSurfaceRows.kt").read_text()
        for constant in ("DIALOG_MAX_WIDTH_DP", "DIALOG_CARD_PADDING_DP", "DIALOG_INSET_DP",
                         "DIALOG_ACTION_SPACING_DP"):
            self.assertIn(f"const val {constant}", metrics)

    def test_escape_closes_the_top_dialog_and_nothing_behind_it(self):
        """Chunk C13: the frame itself answers Escape on hosts with the key (the desktop's
        in-window dialogs had no window to answer back, so Escape used to fall through to the
        page behind the dialog). The root takes focus like `SharedPageNavigation` does for
        pages, and the preview handler consumes the key on the way up."""
        frame = COMPONENTS.read_text()
        body = frame.split("fun SharedDialogFrame(", 1)[1]
        for marker in ("LaunchedEffect(Unit) { focusRequester.requestFocus() }",
                       ".focusRequester(focusRequester).focusable()",
                       ".onPreviewKeyEvent { event ->",
                       "if (event.key == Key.Escape)",
                       "if (event.type == KeyEventType.KeyUp) onDismiss()"):
            self.assertIn(marker, body, f"the frame stopped handling Escape via {marker}")
        # The KDoc must not promise a desktop Escape gap that no longer exists.
        self.assertNotIn("Escape-to-dismiss awaits", frame)

    def test_the_android_host_puts_the_back_button_back(self):
        """No platform dialog window means nothing answers back unless the host and its Activity do.

        The composable layer must not grow an `androidx.activity` dependency for this: `:ui`'s
        androidMain does not declare one, so a callback there fails the real Gradle build even though
        the sandbox stubs answer it. Back is routed from the Activities, which already own it.
        """
        host = (ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text()
        self.assertNotIn("import androidx.activity", host)
        self.assertIn("object ComposeDialogHostStack", host)
        show = host.split("fun show() {", 1)[1].split("protected open fun onHostDismissed", 1)[0]
        dismiss = host.split("fun dismiss() {", 1)[1].split("abstract class", 1)[0]
        self.assertIn("ComposeDialogHostStack.register(this)", show)
        self.assertIn("ComposeDialogHostStack.unregister(this)", dismiss)
        stack = host.split("object ComposeDialogHostStack", 1)[1]
        self.assertIn("val host = shown.lastOrNull() ?: return false", stack)
        self.assertIn("host.dismiss()", stack)
        routing = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/DialogBackRouting.kt").read_text()
        self.assertIn("internal fun dismissComposeDialogOnBack(): Boolean", routing)
        self.assertIn("ComposeDialogHostStack.dismissTop()", routing)
        # Every Activity that shows a shared dialog asks the stack first, either in its own override
        # or through BaseActivity, which every Activity extending it inherits.
        activities = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities"
        base = (activities / "BaseActivity.kt").read_text()
        self.assertIn("override fun onBackPressed()", base)
        self.assertIn("if (dismissComposeDialogOnBack()) return", base)
        for activity in ("MainActivity", "SettingsActivity", "BackupActivity", "IntroScreenActivity",
                         "AuthenticateActivity", "SecureCaptureActivity"):
            text = (activities / f"{activity}.kt").read_text()
            self.assertIn("if (dismissComposeDialogOnBack()) return", text, f"{activity} drops the back press")
        # These extend BaseActivity and do not override back, so the base's rule is the one that runs.
        for activity in ("HardwareKeyActivity", "HardwareUnlockActivity"):
            text = (activities / f"{activity}.kt").read_text()
            self.assertNotIn("override fun onBackPressed", text,
                             f"{activity} must not override back without asking the stack first")

    def test_no_shared_dialog_uses_the_material_button(self):
        offenders = []
        for path in kotlin_sources():
            text = path.read_text()
            if "material3.TextButton" in text or re.search(r"\bTextButton\s*\(", text):
                offenders.append(str(path.relative_to(ROOT)))
        self.assertEqual([], offenders, "every dialog action is a ForestTextAction")

    def test_every_dialog_file_draws_the_frame(self):
        # A dialog file either draws the frame or hands off to another shared dialog (a router);
        # what it may not do is spell out Material's chrome or its own action row.
        checked, routers = [], []
        for path in sorted(VAULT.glob("*.kt")) + sorted(COMMON.glob("unlock/*.kt")):
            text = path.read_text()
            if "onDismiss: () -> Unit" not in text or not path.name.endswith("Dialog.kt"):
                continue
            checked.append(path)
            if "SharedDialogFrame(" in text:
                continue
            called = set(re.findall(r"\b(\w*Dialog)\(", text))
            if called - {path.stem} or (path.name == "SharedEntryEditorDialog.kt" and "EntryEditorSurfaceContent(" in text) or (
                path.name == "SharedVaultEntryDialog.kt" and "EntryActionSurfaceContent(" in text
                and "ConfirmationSurfaceContent(" in text
            ):
                routers.append(path.name)
                continue
            self.fail(f"{path.relative_to(ROOT)} draws its own dialog chrome")
        entry_owner = (VAULT / "EntryActionSurface.kt").read_text()
        self.assertIn("is EntryActionSurface.Pin -> SharedEntryPinDialog(", entry_owner)
        self.assertIn("SharedDialogFrame(", (VAULT / "SharedEntryPinDialog.kt").read_text())
        self.assertGreater(len(checked), 30)
        self.assertEqual(["SharedEntryEditorDialog.kt", "SharedVaultEntryDialog.kt"], routers)

    def test_frame_bounds_its_body_and_owns_the_status_line(self):
        text = COMPONENTS.read_text()
        body = text.split("fun SharedDialogFrame(", 1)[1]
        self.assertIn("SurfaceRowMetrics.DIALOG_MAX_HEIGHT_DP", body)
        self.assertIn("verticalScroll(rememberScrollState())", body)
        # The body has a rhythm like every page: its children used to be laid flush, so a paragraph
        # sat against the field under it here and 12 dp away from the same field on a page.
        self.assertIn("Arrangement.spacedBy(SurfaceRowMetrics.DIALOG_CONTENT_SPACING_DP.dp)", body)
        rows = (COMPONENTS.parent / "SharedSurfaceRows.kt").read_text()
        self.assertIn("const val DIALOG_CONTENT_SPACING_DP = 4", rows)
        self.assertIn("SharedStatusMessage(message)", body)
        # Confirm and dismiss are separate gates: a busy dialog keeps its cancel action.
        self.assertIn("confirmEnabled: Boolean = true", body)
        self.assertIn("dismissEnabled: Boolean = true", body)
        self.assertIn("enabled = confirmEnabled", body)
        self.assertIn("enabled = dismissEnabled", body)

    def test_a_busy_dialog_keeps_cancel_and_drops_confirm(self):
        # The frame's header (everything before `content`) is where the two gates live. Nothing may
        # pass the old single `enabled` flag, which disabled the cancel action with the confirm one.
        for path in kotlin_sources():
            text = path.read_text()
            if "SharedDialogFrame(" not in text:
                continue
            for frame in text.split("SharedDialogFrame(", 1)[1:]:
                header = frame.split("content = {", 1)[0]
                with self.subTest(file=path.name):
                    self.assertIsNone(
                        re.search(r"^\s*enabled = ", header, re.MULTILINE),
                        "gate confirm and dismiss separately",
                    )

    def test_scrolling_is_central_too(self):
        # Twenty-two dialogs used to wrap their own body; a new one would scroll twice.
        callers = [
            str(path.relative_to(ROOT))
            for path in kotlin_sources()
            if "ScrollableDialogBody(" in path.read_text() and path != COMPONENTS
        ]
        self.assertEqual([], callers)


if __name__ == "__main__":
    unittest.main()
