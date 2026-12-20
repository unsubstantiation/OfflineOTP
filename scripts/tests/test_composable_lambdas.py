"""A composable slot has to say `@Composable`, and only a real Compose build can tell.

`SharedPreVaultFrame` took `content: ColumnScope.() -> Unit` and passed it to `Column`, whose slot is
`@Composable ColumnScope.() -> Unit`. The Compose compiler plugin turns a `@Composable` lambda into
`ComposableFunction1`, so the Android target failed with

    Argument type mismatch: actual type is 'ColumnScope.() -> Unit',
    but 'ComposableFunction1<ColumnScope, Unit>' was expected.

`scripts/kotlin-sandbox/run.sh` compiles the same file against the Compose stubs, where `@Composable`
is a plain annotation with no plugin behind it — both types are `Function1` there, so the sandbox
compiled it happily while every Gradle build stopped in ~90 seconds. Nothing else could see it either:
the annotation is not a word a prose guard reads.

So this is the guard the compiler cannot be: a scope-receiver lambda parameter inside a `@Composable`
declaration must carry `@Composable`. It is deliberately narrow — the shape it checks is the one the
plugin transforms, and the checked directories are the ones both hosts compile.
"""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]

# The modules a Compose build compiles for more than one host. The sandbox stubs cover part of them,
# which is exactly why the plugin's rules need a text guard.
SOURCES = [
    ROOT / "ui-foundation/src/commonMain",
    ROOT / "ui-foundation/src/iosMain",
    ROOT / "ui-foundation/src/androidMain",
    ROOT / "ui-foundation/src/jvmHostMain",
    ROOT / "app/src/main/kotlin",
]

SCOPE = r"(?:ColumnScope|RowScope|BoxScope|LazyListScope|LazyGridScope)"

# A parameter typed as a scope-receiver lambda: `content: ColumnScope.() -> Unit` or
# `content: @Composable ColumnScope.() -> Unit`.
PARAMETER = re.compile(r"^\s*(?:private |internal |public )?(\w+):\s*(@Composable\s+)?" + SCOPE + r"\.\(\) -> Unit")


def parameters(path):
    """Every scope-receiver lambda parameter a file declares, with its line number."""
    for number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), start=1):
        match = PARAMETER.match(line)
        if match:
            yield number, match.group(1), bool(match.group(2))


class ComposableLambdaTest(unittest.TestCase):
    def test_a_scope_lambda_parameter_is_composable(self):
        checked = 0
        for root in SOURCES:
            for path in sorted(root.rglob("*.kt")):
                for number, name, composable in parameters(path):
                    checked += 1
                    self.assertTrue(
                        composable,
                        "%s:%d passes `%s` as a plain scope lambda; without `@Composable` the Compose "
                        "plugin sees a Function1 where it expects ComposableFunction1 and the Android "
                        "target will not compile" % (path.relative_to(ROOT), number, name))
        self.assertGreater(checked, 0, "the scan found no scope lambdas; it is not reading the files")

    def test_the_frame_that_failed_says_composable(self):
        frame = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/"
                 "SharedPreVaultFrame.kt").read_text(encoding="utf-8")
        self.assertIn("content: @Composable ColumnScope.() -> Unit", frame)


if __name__ == "__main__":
    unittest.main()
