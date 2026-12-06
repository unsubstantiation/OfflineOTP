"""Every callback a host may supply must survive guarded(), or a stale-frame rule silently eats it.

`VaultActions.guarded { active }` is the one place a host's callbacks are wrapped so a callback invoked
after its frame is gone does nothing. A callback added to the constructor but forgotten here does not
just skip the guard: a tool or row that routes through it stops answering at all, which is what made
`VaultToolsTest` fail on desktop after the backups row landed (28 tools, 27 calls).

This is a source census, not a compile: it pins the *shape* of guarded() to the class's own callback
list, so a new callback without a guard line fails here instead of on a device.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
ACTIONS = ROOT / 'ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultActions.kt'

CALLBACK = re.compile(r'^    val (on[A-Za-z]+):', re.M)


def guarded_body(text):
    declaration = text.index('fun guarded(isActive: () -> Boolean): VaultActions = VaultActions(')
    start = text.index('VaultActions(', declaration) + len('VaultActions')
    depth = 0
    for index in range(start, len(text)):
        if text[index] == '(':
            depth += 1
        elif text[index] == ')':
            depth -= 1
            if depth == 0:
                return text[start:index]
    raise AssertionError('guarded() has no closing parenthesis')


class VaultActionsGuardedTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.text = ACTIONS.read_text(encoding='utf-8')
        cls.callbacks = CALLBACK.findall(cls.text)
        cls.body = guarded_body(cls.text)
        cls.guarded = re.findall(r'^        (on[A-Za-z]+) =', cls.body, re.M)

    def test_the_census_sees_the_callbacks_at_all(self):
        self.assertGreaterEqual(len(self.callbacks), 40)

    def test_guarded_wraps_every_callback_once(self):
        self.assertEqual(sorted(set(self.callbacks)), sorted(self.callbacks), 'a callback is declared twice')
        missing = [name for name in self.callbacks if name not in self.guarded]
        self.assertEqual([], missing, 'guarded() drops these callbacks')
        self.assertEqual(sorted(self.callbacks), sorted(self.guarded), 'guarded() wraps something undeclared')

    def test_every_guarded_callback_consults_the_liveness_check(self):
        # Each line must be either a nullable wrap or an always-present wrap; either way the callback only
        # fires when the frame is still active.
        for line in self.body.splitlines():
            if not re.match(r'^        on[A-Za-z]+ = ', line):
                continue
            self.assertIn('isActive()', line, line)


if __name__ == '__main__':
    unittest.main()
