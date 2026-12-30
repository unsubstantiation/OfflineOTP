"""Guard the entry drag-to-reorder settle gate.

The drag swap math (VaultDragSession / portableEntryDragDirection / heldCenterY) is correct in
isolation: one finger crossing of a neighbour's midpoint commits one swap. The cycling the user
reported — the first entry dragged down one space shuffling the whole list — comes from the
gesture/LazyColumn layer delivering repeated events while the lifted card is still past a
midpoint, so a swap commits on every event.

The fix is a settle gate in SharedVaultList.moveIfNeeded: after a swap, refuse further swaps until
the lifted card returns to its own band (direction 0). These tests mirror that state machine in
Python and assert one crossing means one swap — no rapid cycling — and that the gate clears once
the card settles so a fresh crossing still moves it.
"""

from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
RENDERER = 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultRenderer.kt'


def read(rel):
    return (ROOT / rel).read_text()


class _FakeDrag:
    """Mirrors VaultDragSession: identity-based, one requested swap at a time."""

    def __init__(self):
        self.held = None
        self.order = []
        self.awaiting = None
        self.expected = None

    def start(self, id, order):
        self.cancel()
        if id not in order or len(set(order)) != len(order):
            return False
        self.held = id
        self.order = list(order)
        return True

    def adopt(self, current):
        if self.held is None:
            return False
        if self.awaiting is not None:
            if current == self.awaiting:
                return False
            if current != self.expected:
                self.cancel()
                return False
            self.order = list(current)
            self.awaiting = None
            self.expected = None
        if current != self.order:
            self.cancel()
            return False
        return True

    def request(self, direction, current):
        if direction not in (-1, 1) or not self.adopt(current):
            return False
        index = current.index(self.held)
        if index < 0 or index + direction not in range(len(current)):
            return False
        nxt = list(current)
        nxt[index] = current[index + direction]
        nxt[index + direction] = current[index]
        self.awaiting = list(current)
        self.expected = nxt
        return True

    def cancel(self):
        self.held = None
        self.order = []
        self.awaiting = None
        self.expected = None


def _visible(cards, height=100, spacing=4):
    return [(id, i * (height + spacing), height) for i, id in enumerate(cards)]


def _direction(id, pointer_y, order, visible):
    """Mirrors portableEntryDragDirection."""
    if id not in order:
        return 0
    index = order.index(id)
    previous = next((b for b in visible if b[0] == order[index - 1]), None) if index - 1 >= 0 else None
    next_ = next((b for b in visible if b[0] == order[index + 1]), None) if index + 1 < len(order) else None
    if previous is not None and pointer_y < previous[1] + previous[2] / 2:
        return -1
    if next_ is not None and pointer_y > next_[1] + next_[2] / 2:
        return 1
    return 0


def _held_center(state, visible):
    held = next((b for b in visible if b[0] == state['dragging_id']), None)
    if held is None:
        return state['pointer_y']
    return state['pointer_y'] - state['grab_offset'] + held[2] / 2


def _move_if_needed(state, drag, cards, visible, settle_gate):
    """Mirrors SharedVaultList.moveIfNeeded, with the settle gate optionally disabled."""
    id = state['dragging_id']
    if id is None:
        return False
    order = list(cards)
    if not drag.adopt(order):
        if drag.held is None:
            state['dragging_id'] = None
            state['awaiting_settle'] = False
        return False
    direction = _direction(id, _held_center(state, visible), order, visible)
    if settle_gate and state['awaiting_settle']:
        if direction == 0:
            state['awaiting_settle'] = False
        else:
            return False
    if direction == 0:
        return False
    pos = order.index(id)
    if pos + direction not in range(len(order)):
        return False
    if not drag.request(direction, order):
        return False
    # host swap: the two positions exchange in the published list
    cards[pos], cards[pos + direction] = cards[pos + direction], cards[pos]
    state['awaiting_settle'] = True
    return True


def _simulate(finger_positions, settle_gate=True, start_y=50.0):
    cards = ['A', 'B', 'C', 'D']
    state = {
        'dragging_id': 'A',
        'pointer_y': start_y,
        'grab_offset': start_y - 0.0,  # grabbed at A's top (offset 0)
        'awaiting_settle': False,
    }
    drag = _FakeDrag()
    drag.start('A', cards)
    swaps = 0
    for y in finger_positions:
        state['pointer_y'] = y
        if _move_if_needed(state, drag, cards, _visible(cards), settle_gate):
            swaps += 1
    return swaps, list(cards)


class VaultDragSettleTest(unittest.TestCase):

    def test_settle_gate_is_present_in_the_renderer(self):
        renderer = read(RENDERER)
        self.assertIn('awaitingSettle', renderer)
        self.assertIn('var awaitingSettle by remember', renderer)
        # the gate: block while past a midpoint, clear when the card returns to its band
        self.assertIn('if (awaitingSettle) {', renderer)
        self.assertIn('if (direction == 0) awaitingSettle = false', renderer)
        self.assertIn('else return false', renderer)
        self.assertIn('awaitingSettle = true', renderer)
        # reset on a fresh drag start and on drag end
        self.assertIn('draggingId = key(item); pointerY = position.y; grabOffset = position.y - checkNotNull(hit).offset\n                        awaitingSettle = false', renderer)
        self.assertIn('fun endDrag() { drag.cancel(); draggingId = null; awaitingSettle = false }', renderer)

    def test_first_entry_one_space_drag_moves_exactly_one_space(self):
        # Finger travels from A's centre down past B's midpoint, then a little further — one slot.
        positions = [50, 80, 110, 140, 155, 160, 165, 170]
        swaps, cards = _simulate(positions, settle_gate=True)
        self.assertEqual(swaps, 1, 'a one-space drag must commit exactly one swap')
        # A moved down one slot: B first, then A.
        self.assertEqual(cards, ['B', 'A', 'C', 'D'])

    def test_gate_blocks_cycling_when_finger_keeps_crossing(self):
        # Finger crosses B's midpoint, then jumps straight past C's midpoint on the next event — no
        # settling in between. Without the gate this commits a swap on every crossing and cycles the
        # list; the gate holds it to one swap because the card never returns to its own band.
        positions = [50, 110, 155, 260, 320]
        swaps_gated, cards_gated = _simulate(positions, settle_gate=True)
        self.assertEqual(swaps_gated, 1, 'the gate must prevent rapid cycling past one swap')
        # Sanity: without the gate the same drag cycles (more than one swap), so the gate is what
        # holds it — the test would not pass if the gate were a no-op.
        swaps_raw, _ = _simulate(positions, settle_gate=False)
        self.assertGreater(swaps_raw, 1, 'without the gate the drag cycles; the gate is load-bearing')

    def test_gate_clears_after_the_card_settles(self):
        # Cross B's midpoint (one swap), return to A's own band (direction 0, gate clears), then
        # cross again — a fresh crossing still moves the card, so the gate is not a permanent lock.
        cards = ['A', 'B', 'C', 'D']
        state = {
            'dragging_id': 'A',
            'pointer_y': 50.0,
            'grab_offset': 50.0,
            'awaiting_settle': False,
        }
        drag = _FakeDrag()
        drag.start('A', cards)
        swaps = 0
        for y in [50, 110, 155, 160, 150, 140, 200, 260]:
            state['pointer_y'] = y
            if _move_if_needed(state, drag, cards, _visible(cards), settle_gate=True):
                swaps += 1
        # First crossing (155) swaps A/B; returning to the band (150, 140) clears the gate; the
        # second crossing (260) swaps again. Two swaps, not one — the gate released.
        self.assertEqual(swaps, 2, 'the gate must clear once the card returns to its band')
        self.assertEqual(cards, ['B', 'C', 'A', 'D'])


if __name__ == '__main__':
    unittest.main()
