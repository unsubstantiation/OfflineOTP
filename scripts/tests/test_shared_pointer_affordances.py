"""Mouse support is one shared implementation, and every host rearms the auto-lock on it.

The touch path already ran through shared code; what a mouse needs is the affordance touch gives
for free — a cursor that says "clickable" and a tint that answers the pointer resting on a
surface — plus auto-lock parity: a hovering pointer and a scroll wheel reach Android as generic
motion events, never through `dispatchTouchEvent`, so without an override a desktop-style user
scrolls the vault straight into the lock screen. This file pins that the affordance exists once
in `ui-foundation` commonMain, is applied by every shared click target, is declared by the
sandbox stubs that compile it, and that all three hosts hear pointer activity.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
FOUNDATION = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
SANDBOX = ROOT / "scripts/kotlin-sandbox"
DESKTOP = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
BASE_ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/BaseActivity.kt"


class SharedPointerAffordancesTest(unittest.TestCase):
    def test_one_helper_offers_wash_cursor_and_tracking(self):
        """The helper is the only place hover state, tint and cursor are assembled."""
        helper = (FOUNDATION / "SharedPointerAffordances.kt").read_text()
        self.assertIn("fun rememberForestHover(): ForestHover", helper)
        self.assertIn("fun Modifier.forestHover(", helper)
        self.assertIn(".hoverable(hover.interactionSource, enabled)", helper)
        self.assertIn("interactionSource.collectIsHoveredAsState()", helper)
        self.assertIn("Modifier.pointerHoverIcon(PointerIcon.Hand)", helper)
        self.assertIn("tint: Color = ForestPalette.selection", helper)
        # A disabled control must not advertise itself: no wash, no cursor, no hover state.
        self.assertIn(".then(if (enabled && hover.hovered) Modifier.background(tint) else Modifier)", helper)
        self.assertIn(".then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)", helper)

    def test_every_shared_click_target_takes_the_affordance(self):
        """Each click surface applies the helper after its clip/background and before its click
        modifier, so the wash is clipped to the shape, sits under the ripple, and the cursor
        covers the padded hit area."""
        dialog = (FOUNDATION / "DialogComponents.kt").read_text()
        action = dialog.split("fun ForestTextAction(", 1)[1].split("\nfun ", 1)[0]
        self.assertIn(".clip(ForestShape.chip)", action)
        self.assertIn(".forestHover(hover, enabled = enabled)", action)
        self.assertLess(action.index(".clip(ForestShape.chip)"), action.index(".forestHover("))
        self.assertLess(action.index(".forestHover("), action.index(".combinedClickable("))
        self.assertIn("combinedClickable(enabled = enabled, onClick = onClick, onLongClick = onLongClick)", action)

        components = (FOUNDATION / "SharedVaultComponents.kt").read_text()
        # Tab, reorder arrow, entry card and the header's icon buttons each remember their own
        # hover, so the two glyph buttons wash like every other click target.
        self.assertEqual(4, components.count("val hover = rememberForestHover()"),
                         "tab, reorder arrow, entry card and the header icon each remember their own hover")
        self.assertEqual(4, components.count(".forestHover("))
        header_icon = components.split("fun SharedVaultHeaderIconAction(", 1)[1].split("enum class SharedVaultHeaderGlyph", 1)[0]
        self.assertIn(".forestHover(hover)", header_icon)
        self.assertLess(header_icon.index(".clip(ForestShape.chip)"), header_icon.index(".forestHover("))
        self.assertLess(header_icon.index(".forestHover("), header_icon.index(".clickable {"))
        card = components.split("val clickMod = when {", 1)[1]
        self.assertIn(".forestHover(hover, enabled = clickMod !== Modifier)", card)
        # The wash belongs on the surface, under the border, only when the card actually clicks.
        background = card.index("background(if (revealed)")
        hover = card.index(".forestHover(")
        border = card.index(".border(1.dp, ForestPalette.divider, shape)")
        self.assertLess(background, hover)
        self.assertLess(hover, border)

        rows = (FOUNDATION / "SharedSurfaceRows.kt").read_text()
        self.assertEqual(1, rows.count("val hover = rememberForestHover()"),
                         "one hover state serves every kind of row")
        self.assertEqual(2, rows.count(".forestHover("), "TOGGLE and ACTION rows")
        self.assertIn(".clickable(active) { if (active) onAction(row.key) }", rows)
        self.assertIn("SurfaceRowKind.TOGGLE -> Row(", rows)

        picker = (FOUNDATION / "SharedThumbnailPickerDialog.kt").read_text()
        self.assertIn("val hover = rememberForestHover()", picker)
        self.assertIn(".forestHover(hover, enabled = enabled)", picker)
        self.assertIn(".clickable(enabled = enabled) { onSelect(name) }", picker)
        self.assertLess(picker.index(".forestHover("), picker.index(".clickable(enabled = enabled)"))

    def test_the_affordance_is_one_shared_implementation(self):
        """The wash and cursor may only be assembled in shared commonMain: a platform that
        grows its own `pointerHoverIcon` is a fork of the input stack this repo does not allow."""
        needles = ("pointerHoverIcon(", "collectIsHoveredAsState(", "hoverable(")
        shared = ROOT / "ui-foundation/src/commonMain"
        offenders = []
        for path in ROOT.rglob("*.kt"):
            if any(part in (".git", "scripts", "node_modules", "build", ".gradle") for part in path.parts):
                continue
            text = path.read_text(encoding="utf-8", errors="ignore")
            for needle in needles:
                if needle in text and not str(path).startswith(str(shared)):
                    offenders.append(f"{needle} in {path.relative_to(ROOT)}")
        self.assertEqual([], offenders, "mouse affordance code escaped the shared sources")

    def test_the_stubs_satisfy_the_helper_and_are_registered(self):
        """compile-ui.sh finds new stub files by `find`, but run.sh lists stubs explicitly — and
        the helper is a new foundation source, so both arrays need the new entries."""
        foundation = (SANDBOX / "stubs-compose/androidx/compose/foundation/Foundation.kt").read_text()
        self.assertIn("fun Modifier.hoverable(", foundation)
        interaction = SANDBOX / "stubs-compose/androidx/compose/foundation/interaction/Interaction.kt"
        self.assertTrue(interaction.is_file(), "hover observation needs an interaction stub")
        text = interaction.read_text()
        self.assertIn("interface InteractionSource", text)
        self.assertIn("interface MutableInteractionSource : InteractionSource", text)
        self.assertIn("fun MutableInteractionSource()", text)
        self.assertIn("fun InteractionSource.collectIsHoveredAsState()", text)
        pointer = (SANDBOX / "stubs-compose/androidx/compose/ui/input/pointer/Pointer.kt").read_text()
        self.assertIn("val Hand: PointerIcon", pointer)
        self.assertIn("fun Modifier.pointerHoverIcon(", pointer)
        run_sh = (SANDBOX / "run.sh").read_text()
        self.assertIn('stubs-compose/androidx/compose/foundation/interaction/Interaction.kt', run_sh)
        self.assertIn('"$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/'
                      'vault/SharedPointerAffordances.kt"', run_sh)

    def test_android_rearms_the_auto_lock_on_generic_motion(self):
        """Hover and wheel scroll never cross dispatchTouchEvent, so the generic-motion hook
        rearms the timer itself; the stub Activity must declare the member the override needs."""
        base = BASE_ACTIVITY.read_text()
        self.assertIn("public override fun onGenericMotionEvent(event: MotionEvent): Boolean", base)
        override = base.split("public override fun onGenericMotionEvent(", 1)[1].split("\n    }", 1)[0]
        self.assertIn("rearmSessionInactivityTimer()", override)
        self.assertIn("return super.onGenericMotionEvent(event)", override)
        stub = (SANDBOX / "stubs/android/android_app.kt").read_text()
        self.assertIn("open fun onGenericMotionEvent(event: android.view.MotionEvent): Boolean = false", stub)

    def test_every_host_rearms_on_pointer_and_wheel_activity(self):
        """Android generic motion, the desktop AWT listener and the iOS event window are three
        hosts hearing the same fact: the pointer moved, the wheel turned, the user is present."""
        base = BASE_ACTIVITY.read_text()
        self.assertIn("public override fun onGenericMotionEvent(event: MotionEvent): Boolean", base)
        self.assertIn("public override fun onUserInteraction()", base)
        desktop = DESKTOP.read_text()
        self.assertIn("if (source === window) lifetime.activity()", desktop)
        self.assertIn("AWTEvent.MOUSE_MOTION_EVENT_MASK or AWTEvent.MOUSE_WHEEL_EVENT_MASK", desktop)
        ios = (ROOT / "ios/App/Sources/AppDelegate.swift").read_text()
        self.assertIn("event.type == .touches || event.type == .presses || event.type == .scroll", ios)
        root = (ROOT / "ios/App/Sources/AppRootViewController.swift").read_text()
        self.assertIn("func noteWindowActivity()", root)
        self.assertIn("store.noteUserActivity()", root)


if __name__ == "__main__":
    unittest.main()
