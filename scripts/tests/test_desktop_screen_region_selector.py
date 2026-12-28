"""Guards for the desktop screen-region selector, not proof of native AWT behaviour.

The selector is the one place the desktop paints a captured screen itself, and its failure was
reported twice as "the drag does nothing". The pixel rules are pinned by the headless
``ScreenRegionOverlayTest`` in the desktop JVM suite; what cannot be noticed there is the ordering
(window first, layers later) and the repaint rule (a drag costs its rectangle, not the screen),
so those are pinned here.
"""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
HOST = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose'
        / 'ScreenRegionSelector.kt')
ENGINE = (ROOT / 'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/qr'
          / 'ScreenRegionOverlay.kt')
COMPOSE = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose'
           / 'ComposeMain.kt')


class DesktopScreenRegionSelectorTest(unittest.TestCase):
    def test_the_window_opens_before_the_snapshot_layers_are_built(self):
        text = HOST.read_text(encoding='utf-8')
        # Instructions and pointer first: the fitted layers arrive on their own thread, so the
        # window is never a rolling grey band with no rectangle following the pointer.
        self.assertLess(text.index('frame.isVisible = true'), text.index('buildOverlay('))
        builder = text.split('private fun buildOverlay(', 1)[1]
        self.assertIn('Thread({', builder)
        self.assertIn('EventQueue.invokeLater', builder)
        self.assertNotIn('EventQueue.invokeAndWait', builder)
        self.assertIn('thread.isDaemon = true', builder)

    def test_the_instructions_paint_before_anything_is_blitted(self):
        text = HOST.read_text(encoding='utf-8')
        # The first paint carries the words alone; the snapshot follows in its own paint, so a slow
        # whole-screen blit cannot hide the instructions the report was missing.
        self.assertIn('showSnapshot = true', text)
        paint = text.split('private fun draw(graphics: Graphics) {', 1)[1].split(
            'private companion object', 1)[0]
        self.assertIn('if (showSnapshot) layered.drawImage(snapshot, 0, 0, null)', paint)
        self.assertIn('ScreenRegionOverlay.paintChrome(', paint)

    def test_a_drag_repaints_its_rectangles_not_the_screen(self):
        text = HOST.read_text(encoding='utf-8')
        self.assertIn('ScreenRegionOverlay.dirtyArea(previous, next, displayBounds())', text)
        self.assertIn('canvas.repaint(dirty.x, dirty.y, dirty.width, dirty.height)', text)
        mouse = text.split('val mouse = object : MouseAdapter() {', 1)[1].split(
            'canvas.addMouseListener', 1)[0]
        self.assertNotIn('canvas.repaint()', mouse)
        change = text.split('private fun changeSelection(', 1)[1].split(
            'private fun finish(', 1)[0]
        self.assertNotIn('canvas.repaint()', change)

    def test_the_snapshot_is_fitted_once_and_never_inside_a_paint(self):
        engine = ENGINE.read_text(encoding='utf-8')
        self.assertEqual(1, engine.count('drawImage(source'))
        # Every paint is a 1:1 blit of a prepared layer.
        self.assertIn('graphics.drawImage(dimmed, 0, 0, null)', engine)
        self.assertIn('graphics.drawImage(bright, 0, 0, null)', engine)
        self.assertIn('createCompatibleImage(', engine)
        host = HOST.read_text(encoding='utf-8')
        for stale in ('snapshot, 0, 0, canvas.width, canvas.height',
                      'snapshot, 0, 0, bounds.width, bounds.height'):
            self.assertNotIn(stale, host)

    def test_a_selector_without_layers_still_draws_and_captures(self):
        engine = ENGINE.read_text(encoding='utf-8')
        # A surface the graphics configuration refuses still gets a usable software raster.
        self.assertIn('catch (_: Exception)', engine)
        host = HOST.read_text(encoding='utf-8')
        paint = host.split('private fun draw(graphics: Graphics) {', 1)[1].split(
            'private companion object', 1)[0]
        # A paint that throws is contained instead of leaving the window half drawn.
        self.assertIn('catch (_: Exception)', paint)
        self.assertIn('ScreenRegionOverlay.paintChrome(', host)
        # The region is reported whether or not the layers were built: the crop comes from the
        # snapshot the session owns, not from the display layers.
        self.assertIn('onRegion(region)', host)

    def test_the_pointer_is_answered_by_the_window_as_well_as_its_canvas(self):
        text = HOST.read_text(encoding='utf-8')
        self.assertIn('canvas.addMouseListener(mouse)', text)
        self.assertIn('canvas.addMouseMotionListener(mouse)', text)
        # A platform that hands the press to the heavyweight frame still draws the rectangle.
        self.assertIn('frame.addMouseListener(mouse)', text)
        self.assertIn('frame.addMouseMotionListener(mouse)', text)
        # Esc and Enter do not depend on which of the two holds focus.
        self.assertIn('canvas.addKeyListener(keys)', text)
        self.assertIn('frame.addKeyListener(keys)', text)
        # An undecorated full-screen window has no close button: the mouse itself can cancel, and
        # only the primary button starts a drag.
        pressed = text.split('override fun mousePressed(event: MouseEvent) {', 1)[1].split(
            'override fun mouseDragged', 1)[0]
        self.assertIn('MouseEvent.BUTTON3', pressed)
        self.assertIn('MouseEvent.BUTTON1', pressed)
        self.assertIn('finish(null)', pressed)

    def test_the_host_still_owns_the_selector_seam(self):
        compose = COMPOSE.read_text(encoding='utf-8')
        self.assertIn('AwtScreenRegionSelector(bounds, snapshot, callback)', compose)
        self.assertNotIn('ScreenRegionOverlay(', compose)


if __name__ == '__main__':
    unittest.main()
