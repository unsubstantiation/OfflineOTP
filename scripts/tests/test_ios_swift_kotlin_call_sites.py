"""Swift call sites of the exported Kotlin shapes.

The iOS app is Swift over the Kotlin framework built from `ui-contract`, `ui-foundation` and
`shared-domain`. Locally that Swift is never compiled — no Xcode in the sandbox, and the iOS workflow
is a `workflow_dispatch` on a macOS runner — so a Kotlin value that grows or renames a member breaks
the Swift call site and nothing says so until someone dispatches a build.

Kotlin default arguments are *not* exported to Swift: the generated initializer takes every member,
and a Swift call that names four of six is a compile error ("missing arguments for parameters …").
That is exactly how the iOS build has failed twice — `UnlockStrings` grew to ten members, then lost
four of them again when the first-run wizard took its own strings, and `ComposeUnlockHost` still
passed the original four.

This guard reads the exported data shapes and the Swift calls that construct them, and fails when a
call is missing a member. What it does not prove: that the Swift compiles, that argument *values* are
right, that functions or properties match (only constructors), or anything about Xcode/Swift version
behaviour. It catches the one mismatch the log showed.
"""

import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
EXPORTED = (
    ROOT / "ui-contract/src/commonMain",
    ROOT / "ui-foundation/src/commonMain",
    ROOT / "ui-foundation/src/iosMain",
    ROOT / "shared-domain/src/commonMain",
    ROOT / "shared-domain/src/iosMain",
)
IOS = ROOT / "ios"


def _arguments(text, start):
    """The text between `(` at [start]-1 and its matching `)`."""
    depth = 1
    index = start
    while index < len(text) and depth:
        if text[index] == "(":
            depth += 1
        elif text[index] == ")":
            depth -= 1
        index += 1
    return text[start:index - 1]


def _split_top_level(text):
    parts, depth, current = [], 0, ""
    for character in text:
        if character in "([<{":
            depth += 1
        elif character in ")]>}":
            depth -= 1
        if character == "," and depth == 0:
            parts.append(current)
            current = ""
        else:
            current += character
    parts.append(current)
    return parts


def exported_constructors():
    """Kotlin class name -> the parameter names its initializer exports, for val/var shapes."""
    shapes = {}
    for directory in EXPORTED:
        for path in sorted(directory.rglob("*.kt")):
            text = path.read_text(encoding="utf-8")
            for match in re.finditer(r"(?:data |value |sealed |open |abstract )*class ([A-Z]\w*)\s*\(", text):
                parameters = _arguments(text, match.end())
                if "val " not in parameters and "var " not in parameters:
                    continue
                names = []
                for parameter in _split_top_level(parameters):
                    name = re.match(r"\s*(?:@\w+\s+)*(?:val|var)\s+(\w+)", parameter)
                    if name:
                        names.append(name.group(1))
                if names:
                    shapes.setdefault(match.group(1), set()).update(names)
    return shapes


def swift_constructions():
    """(file, line, class, labels passed) for Swift calls that construct an exported Kotlin shape."""
    shapes = exported_constructors()
    found = []
    for path in sorted(IOS.rglob("*.swift")):
        text = path.read_text(encoding="utf-8")
        for match in re.finditer(r"\b([A-Z]\w*)\s*\(", text):
            name = match.group(1)
            if name not in shapes:
                continue
            arguments = _arguments(text, match.end())
            labels = set(re.findall(r"(?:^|,)\s*([A-Za-z_]\w*)\s*:(?!=)", arguments))
            # Only a call that already names a member is a call of this shape; a same-named Swift
            # type with unrelated labels is not one, and saying so would be noise.
            if not labels & shapes[name]:
                continue
            line = text[:match.start()].count("\n") + 1
            found.append((path.relative_to(ROOT), line, name, labels))
    return found


class SwiftKotlinCallSiteTest(unittest.TestCase):
    def test_every_exported_shape_is_constructed_with_every_member(self):
        missing = {}
        for path, line, name, labels in swift_constructions():
            absent = exported_constructors()[name] - labels
            if absent:
                missing.setdefault(f"{path}:{line} {name}()", []).append(sorted(absent))
        self.assertEqual({}, missing,
                         "Kotlin default arguments are not exported to Swift: name every member")

    def test_the_scan_sees_the_call_sites_it_guards(self):
        """A parse that stops matching would pass the guard above while proving nothing."""
        calls = swift_constructions()
        self.assertTrue(calls, "no Swift call of an exported Kotlin shape was found")
        hosts = {str(path) for path, _, _, _ in calls}
        self.assertIn("ios/App/Sources/ComposeUnlockHost.swift", hosts,
                      "the unlock host constructs UnlockStrings; the scan must see it")

    def test_the_unlock_wording_is_not_spelled_in_swift(self):
        """The host takes the value itself, so a member can never be missing from the call again."""
        for path in sorted(IOS.rglob("*.swift")):
            text = path.read_text(encoding="utf-8")
            self.assertNotIn("UnlockStrings(", text,
                             f"{path.relative_to(ROOT)} constructs the shared value; it cannot name "
                             "Kotlin's default arguments, so it must take the host's instance")
        presentation = (ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/"
                        "UnlockViewController.kt").read_text(encoding="utf-8")
        self.assertIn("val strings: UnlockStrings = UnlockStrings()", presentation)
        host = (IOS / "App/Sources/ComposeUnlockHost.swift").read_text(encoding="utf-8")
        self.assertIn("strings: coordinator.presentation.strings", host)


if __name__ == "__main__":
    unittest.main()
