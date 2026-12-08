"""The app may only call initializers the Kotlin framework actually exports to Swift.

`ScannerControlsPresentation` declared its strings parameter with a Kotlin default —
`private val strings: CameraCaptureStrings = CameraCaptureStrings()` — and the app writes
`ScannerControlsPresentation()`. Kotlin/Native does not export default arguments, so the framework
carried only `init(strings:)` and the Swift call site failed with

    ios/App/Sources/QrCameraScanner.swift:14:28: error: 'init()' is unavailable

That error is invisible to every gate that runs without a Swift compiler: the Kotlin compiles, the
framework links, the Swift kit tests never touch that file, and the only place the mistake surfaces
is the iOS build — twenty-seven minutes into a run on the runner we have the hardest time getting,
after nineteen green steps. This test reads the two halves of the boundary instead: it collects the
public Kotlin classes the framework exposes with their constructor arity, collects the initializer
calls the Swift sources make, and reports a call that cannot compile.

The same reading covers the label side of the boundary, which is how a *rename* breaks the app:
`PortableVaultState`'s `tagRule` became `tagFunctionality` when the state stopped carrying a sentence,
and Swift writing the old label fails to compile with `incorrect argument label`. So each
`Name(...)` is checked against the argument names of every constructor the class exports, not only
against how many it takes.

It is a static approximation, not a compiler. A renamed method, a changed parameter type or a type
that moved between frameworks still needs the real build. What it covers is the two failure modes
that have cost a dispatched run.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]

KOTLIN_SOURCES = (
    "ui-contract/src/commonMain",
    "ui-foundation/src/commonMain",
    "ui-foundation/src/iosMain",
    "shared-domain/src/commonMain",
)
SWIFT_SOURCES = ("ios/App/Sources", "ios/Sources", "ios/Tests")

CLASS = re.compile(
    r"^(?:@\w+(?:\([^)]*\))?\s*)*"
    r"(?:public |internal )?(?:data |value |sealed |abstract |open )*"
    r"class (\w+)\s*(?:<[^>]*>)?\s*\(",
    re.M,
)
OBJECT = re.compile(r"^(?:public |internal )?object (\w+)", re.M)
SWIFT_TYPE = re.compile(r"^(?:public |internal |private |fileprivate |final |open )*"
                        r"(?:struct|class|enum|protocol|typealias|actor) (\w+)", re.M)
CALL = re.compile(r"(?<![\w.])([A-Z]\w*)\s*\(")


def _split_top_level(text: str) -> list[str]:
    """Split a parameter or argument list on the commas that are not inside a nested type or string."""
    parts, depth, angle, current = [], 0, 0, []
    quoted = None
    for index, char in enumerate(text):
        if quoted:
            current.append(char)
            if char == quoted and text[index - 1] != "\\":
                quoted = None
            continue
        if char in "\"'":
            quoted = char
        elif char in "(<[{":
            depth += 1
        elif char in ")>]}":
            depth -= 1
        # A generic argument list is part of a type, so its commas separate nothing. It only opens
        # where a type can appear: after a `:` and before any `=` (a default value is an expression).
        elif char == "<" and depth == 0 and ":" in "".join(current) and "=" not in "".join(current):
            angle += 1
        elif char == ">" and depth == 0 and angle:
            angle -= 1
        elif char == "," and depth == 0 and angle == 0:
            parts.append("".join(current))
            current = []
            continue
        current.append(char)
    tail = "".join(current).strip()
    if tail:
        parts.append(tail)
    return [part.strip() for part in parts if part.strip()]


LEADING_DECORATION = re.compile(r"\A(?:\s*(?://[^\n]*\n|/\*.*?\*/|@\w+(?:\([^)]*\))?))*", re.S)


def _strip_leading_decoration(parameter: str) -> str:
    """A parameter can be preceded by a KDoc comment or an annotation; neither makes it optional."""
    return LEADING_DECORATION.sub("", parameter).strip()


def _has_default(parameter: str) -> bool:
    depth = 0
    for index, char in enumerate(parameter):
        if char in "(<[{":
            depth += 1
        elif char in ")>]}":
            depth -= 1
        elif char == "=" and depth == 0:
            before = parameter[index - 1] if index else ""
            after = parameter[index + 1] if index + 1 < len(parameter) else ""
            if before not in "=!<>" and after != "=":
                return True
    return False


def _without_comments(text: str) -> str:
    """Drop `//` and `/* */` comments, keeping the characters around them."""
    return re.sub(r"/\*.*?\*/|//[^\n]*", " ", text, flags=re.S)


def _parameter_name(parameter: str) -> str:
    """The name Swift has to use for this parameter: the identifier before its type."""
    head = parameter.split(":", 1)[0]
    head = re.sub(r"^(?:(?:private|internal|public|protected|override|vararg|noinline|crossinline|val|var)\s+)+",
                  "", head.strip())
    return head.split()[-1] if head.split() else ""


def kotlin_initializers(root: Path) -> dict[str, dict]:
    """Public Kotlin classes as Swift sees them: parameters, whether `init()` exists, and their names."""
    initializers: dict[str, dict] = {}
    for source in KOTLIN_SOURCES:
        for path in sorted((root / source).rglob("*.kt")):
            text = path.read_text(encoding="utf-8")
            for match in CLASS.finditer(text):
                name, opening = match.group(1), match.end() - 1
                depth = 0
                for index in range(opening, min(len(text), opening + 4000)):
                    if text[index] == "(":
                        depth += 1
                    elif text[index] == ")":
                        depth -= 1
                        if depth == 0:
                            break
                else:
                    continue
                # A KDoc between two parameters can hold a colon of its own (`PortableChip(label: …)`),
                # which would split one parameter into two and hide the label check below.
                parameters = [p for p in map(_strip_leading_decoration,
                                             _split_top_level(_without_comments(text[opening + 1:index]))) if p]
                body_start = text.find("{", index)
                body = text[body_start:body_start + 3000] if body_start != -1 else ""
                # Every public constructor is an initializer; the argument *labels* have to match
                # one of them, which is how a renamed parameter becomes a Swift compile error.
                labels = [[_parameter_name(p) for p in parameters]]
                for ctor in re.finditer(r"\bconstructor\s*\(", body):
                    start = ctor.end() - 1
                    depth = 0
                    for offset in range(start, len(body)):
                        if body[offset] == "(":
                            depth += 1
                        elif body[offset] == ")":
                            depth -= 1
                            if depth == 0:
                                break
                    else:
                        continue
                    labels.append([_parameter_name(p) for p in
                                   map(_strip_leading_decoration,
                                       _split_top_level(_without_comments(body[start + 1:offset]))) if p])
                initializers[name] = {
                    "file": path.relative_to(root).as_posix(),
                    "total": len(parameters),
                    "required": sum(1 for p in parameters if not _has_default(p)),
                    "labels": labels,
                    # Kotlin's default arguments are not exported, so `init()` exists only when the
                    # class has no parameters or declares a real no-argument constructor.
                    "empty": not parameters or bool(re.search(r"\bconstructor\s*\(\s*\)", body)),
                }
            for match in OBJECT.finditer(text):
                initializers.setdefault(match.group(1), {
                    "file": path.relative_to(root).as_posix(), "total": 0, "required": 0, "empty": True,
                    "labels": [[]],
                })
    return initializers


def swift_types(root: Path) -> set[str]:
    """Type names Swift declares itself, which the Kotlin scan must not claim as its own."""
    names: set[str] = set()
    for source in SWIFT_SOURCES:
        for path in (root / source).rglob("*.swift"):
            names.update(SWIFT_TYPE.findall(path.read_text(encoding="utf-8")))
    return names


def swift_calls(root: Path):
    """Every `Name(...)` in the Swift sources with the number of arguments it passes."""
    for source in SWIFT_SOURCES:
        for path in sorted((root / source).rglob("*.swift")):
            text = path.read_text(encoding="utf-8")
            for match in CALL.finditer(text):
                depth = 0
                opening = match.end() - 1
                for index in range(opening, min(len(text), opening + 6000)):
                    if text[index] == "(":
                        depth += 1
                    elif text[index] == ")":
                        depth -= 1
                        if depth == 0:
                            break
                else:
                    continue
                arguments = [a for a in _split_top_level(text[opening + 1:index]) if a.strip()]
                labels = [re.match(r"\s*([A-Za-z_]\w*)\s*:(?!:)", a).group(1)
                          if re.match(r"\s*([A-Za-z_]\w*)\s*:(?!:)", a) else None for a in arguments]
                yield path, text[:match.start()].count("\n") + 1, match.group(1), len(arguments), labels


def unexported_initializers(root: Path) -> list[str]:
    """Initializer calls the Kotlin framework cannot satisfy, as `path:line: what` strings."""
    initializers = kotlin_initializers(root)
    declared_in_swift = swift_types(root)
    problems = []
    for path, line, name, arguments, labels in swift_calls(root):
        info = initializers.get(name)
        if info is None or name in declared_in_swift:
            continue
        where = f"{path.relative_to(root).as_posix()}:{line}"
        if arguments == 0 and info["empty"]:
            continue
        # A label Swift writes has to be the Kotlin parameter's name: `tagRule:` where the Kotlin
        # constructor says `tagFunctionality:` is a rename, and Swift will not compile it.
        if arguments and None not in labels and info["required"] <= arguments <= info["total"]:
            same_arity = [names for names in info["labels"] if len(names) == arguments]
            if same_arity and labels not in same_arity:
                problems.append(
                    f"{where}: {name}({', '.join(f'{l}:' for l in labels)}) but {info['file']} names "
                    f"its {arguments} parameters {', '.join(same_arity[0])}")
        if arguments == 0 and not info["empty"]:
            problems.append(
                f"{where}: {name}() but {info['file']} exports no no-argument initializer "
                f"(it takes {info['required']}..{info['total']} arguments; Kotlin default arguments "
                f"are not exported to Swift — add `constructor() : this(...)` or pass them)")
        elif arguments < info["required"] or arguments > info["total"]:
            problems.append(
                f"{where}: {name}({arguments} arguments) but {info['file']} exports "
                f"{info['required']}..{info['total']}")
    return problems


class SwiftKotlinInitializerTest(unittest.TestCase):
    def test_the_app_only_calls_initializers_the_framework_exports(self):
        problems = unexported_initializers(ROOT)
        self.assertEqual([], problems, "the iOS app would not compile:\n" + "\n".join(problems))

    def test_the_scan_sees_a_real_boundary(self):
        """A guard that silently stops scanning would pass everything, so it counts its own work."""
        initializers = kotlin_initializers(ROOT)
        self.assertGreater(len(initializers), 100)
        self.assertIn("ScannerControlsPresentation", initializers)
        self.assertTrue(initializers["ScannerControlsPresentation"]["empty"])
        calls = [name for _, _, name, _, _ in swift_calls(ROOT) if name in initializers]
        self.assertGreater(len(calls), 10)
        self.assertIn("ScannerControlsPresentation", calls)

    def test_a_renamed_parameter_is_caught(self):
        """A Kotlin rename is a Swift compile error, and the labels are the only place it shows."""
        import tempfile

        kotlin = """
package com.example

data class PortableVaultState(
    val tabs: List<String>,
    val tagFunctionality: String = "OR",
    val cards: List<String>
)
"""
        swift = "let state = PortableVaultState(tabs: [], tagRule: \"OR\", cards: [])\n"
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            (root / KOTLIN_SOURCES[0]).mkdir(parents=True)
            (root / KOTLIN_SOURCES[0] / "PortablePresentation.kt").write_text(kotlin, encoding="utf-8")
            (root / SWIFT_SOURCES[0]).mkdir(parents=True)
            (root / SWIFT_SOURCES[0] / "ComposeVaultHost.swift").write_text(swift, encoding="utf-8")
            problems = unexported_initializers(root)
            self.assertEqual(1, len(problems), problems)
            self.assertIn("tagRule:", problems[0])
            self.assertIn("tagFunctionality", problems[0])
            # The same call with the right label is accepted.
            (root / SWIFT_SOURCES[0] / "ComposeVaultHost.swift").write_text(
                swift.replace("tagRule:", "tagFunctionality:"), encoding="utf-8")
            self.assertEqual([], unexported_initializers(root))

    def test_the_rule_catches_the_break_that_failed_the_ios_build(self):
        """The exact pair that broke the build, and the constructor that fixes it."""
        import tempfile

        kotlin = """
package com.example

class ScannerControlsPresentation(
    private val strings: CameraCaptureStrings = CameraCaptureStrings()
) {
    private var active = true
}
"""
        swift = "private let controls = ScannerControlsPresentation()\n"
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            (root / KOTLIN_SOURCES[1]).mkdir(parents=True)
            (root / KOTLIN_SOURCES[1] / "ScannerControlsViewController.kt").write_text(kotlin, encoding="utf-8")
            (root / SWIFT_SOURCES[0]).mkdir(parents=True)
            app = root / SWIFT_SOURCES[0] / "QrCameraScanner.swift"
            app.write_text(swift, encoding="utf-8")
            problems = unexported_initializers(root)
            self.assertEqual(1, len(problems), problems)
            self.assertIn("no no-argument initializer", problems[0])
            self.assertIn("ScannerControlsPresentation()", problems[0])

            app.write_text("private let controls = ScannerControlsPresentation(strings: CameraCaptureStrings())\n",
                           encoding="utf-8")
            self.assertEqual([], unexported_initializers(root))

    def test_a_swift_type_with_the_same_name_is_not_kotlin(self):
        import tempfile

        kotlin = "package com.example\n\nclass Palette(val dark: Boolean = false)\n"
        swift = "struct Palette { let dark: Bool }\nlet palette = Palette()\n"
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            (root / KOTLIN_SOURCES[1]).mkdir(parents=True)
            (root / KOTLIN_SOURCES[1] / "Palette.kt").write_text(kotlin, encoding="utf-8")
            (root / SWIFT_SOURCES[0]).mkdir(parents=True)
            (root / SWIFT_SOURCES[0] / "Palette.swift").write_text(swift, encoding="utf-8")
            self.assertEqual([], unexported_initializers(root))


if __name__ == "__main__":
    unittest.main()
