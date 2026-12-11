"""The desktop's tools-bar routing test, measured here instead of on a macOS runner.

`VaultToolsTest` (in `ui-model`'s desktop test set) is the test that says every tool row in the
desktop's tools bar exists once, in a stable grouped order, and routes somewhere. It says so with a
fixture that lists the callbacks by hand, and it compares `VaultTool.available(actions)` against
`VaultTool.values()` — so the fixture has to cover the whole enum.

When `HIDE_ISSUER` became a desktop tools row (`VaultSurfaceCatalogue.kt`, "It is a row of its own
now"), the enum grew and the fixture did not. The test went red — and nobody saw it, because that test
set only ran in the `Kotlin Native iOS validation` workflow (since deleted, 2026-11-20), which is
why nobody saw it go red for a stale fixture, not a product fault. The same desktop test set now
runs in the dispatch-only `compose-desktop-validation.yml` and on the developer host, not in any
pull-request gate.

A fixture that enumerates thirty callbacks by hand is a fixture that goes stale silently. These checks
compute the same three answers from the sources — the enum's order, the enum-to-callback map, the
fixture's labels — and compare them with the test's own expectations, so the next row added fails here,
in seconds, instead of on a runner in another workflow.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TOOLS = ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultTools.kt"
ACTIONS = ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultActions.kt"
TEST = ROOT / "ui-model/src/desktopTest/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultToolsTest.kt"

# The test is named "…WithoutInvokingAdd": the fixture *does* supply the add callback, to prove that an
# action which is not a tool row still routes nowhere through the bar. It must never be invoked.
NOT_A_ROW = "onAddEntry"


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def tool_order():
    """`VaultTool`'s constants, in the order a bar draws them."""
    tools = read(TOOLS)
    body = tools[tools.index("enum class VaultTool"):tools.index("enum class Group")]
    return re.findall(r"([A-Z][A-Z_0-9]+)\(Group\.", body)


def callbacks():
    """Each tool's `VaultActions` callback: {tool: onSomething}."""
    tools = read(TOOLS)
    body = tools[tools.index("private fun callback("):]
    body = body[:body.index("fun invoke(")]
    return dict(re.findall(r"([A-Z][A-Z_0-9]+) -> actions\.(on\w+)", body))


def fixture():
    """The labels the test's `actions(...)` fixture routes each callback to."""
    test = read(TEST)
    body = test[test.index("private fun actions("):test.index("@Test")]
    return dict(re.findall(r'(on\w+) = \{ calls\.add\("([^"]*)"\) \}', body))


def expected_calls():
    """The call sequence the test expects, as written in its `assertEquals(listOf(…), calls)`."""
    test = read(TEST)
    body = test[test.index("everyToolRoutesOnceInStableGroupedOrderWithoutInvokingAdd"):
               test.index("storedToolIdsDoNotRetainCallbacks")]
    literal = body[body.index("assertEquals(listOf("):body.index(", calls)")]
    return re.findall(r'"([^"]*)"', literal)


class VaultToolRoutingTest(unittest.TestCase):
    def test_every_tool_has_one_callback(self):
        self.assertEqual(len(tool_order()), len(set(tool_order())), "a tool is declared twice")
        self.assertEqual(sorted(tool_order()), sorted(callbacks()),
                         "a tool has no callback in `VaultTool.callback`, or a callback names no tool")

    def test_the_fixture_covers_every_tool(self):
        missing = sorted(set(callbacks().values()) - set(fixture()))
        self.assertEqual([], missing,
                         "the desktop test's fixture does not supply these callbacks, so the test's "
                         "`available(actions) == values()` assertion cannot hold")
        self.assertEqual(len(tool_order()), len(set(callbacks().values())), "two tools share a callback")

    def test_an_action_without_a_row_is_never_invoked(self):
        self.assertIn(NOT_A_ROW, fixture(),
                      "the fixture no longer supplies the add callback, so it no longer proves that an "
                      "action without a row routes nowhere")
        self.assertNotIn(fixture()[NOT_A_ROW], expected_calls(),
                         "the test's expected calls include an add, so a tool row was added for it")

    def test_the_expected_order_follows_the_enum(self):
        names, labels = callbacks(), fixture()
        expected = [labels[names[tool]] for tool in tool_order()]
        self.assertEqual(expected, expected_calls(),
                         "the test's expected call order is not the enum's order and the fixture's labels")

    def test_the_count_matches_the_rows(self):
        counts = re.findall(r"assertEquals\((\d+), current\.size\)", read(TEST))
        self.assertTrue(counts, "the routing test no longer counts its calls")
        for count in set(counts):
            self.assertEqual(len(tool_order()), int(count),
                             f"the test expects {count} calls but the bar has {len(tool_order())} rows")


if __name__ == "__main__":
    unittest.main()
