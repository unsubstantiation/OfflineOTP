"""Swift call sites of the exported Kotlin shapes.

The iOS app is Swift over the Kotlin framework built from `ui-contract`, `ui-foundation` and
`shared-domain`. Locally that Swift is never compiled — no Xcode in the sandbox, and the iOS workflow
is a `workflow_dispatch` on a macOS runner — so a Kotlin value that grows, renames or reorders a
member breaks the Swift call site and nothing says so until someone dispatches a build.

Two rules of the Kotlin/Native export break a call site that reads correctly as Swift:

1. Default arguments are not exported. The generated initializer takes *every* member, so a Swift
   call that names four of six is "missing arguments for parameters …". `UnlockStrings` did that
   twice: it grew to ten members, then lost four when the first-run wizard took its own strings, and
   `ComposeUnlockHost` still passed the original four.
2. Argument labels are matched as a *sequence*. `PortableCard` declares `isOtp` last "so every
   existing positional construction still lines up"; the Swift host named it in the middle, and got
   "incorrect argument labels in call" even though every member was there.

Objective-C naming is the third rule, and it costs a member outright: a method whose name begins
with `copy`, `mutableCopy`, `new`, `init` or `alloc` belongs to an Objective-C method family, and
Kotlin/Native exports it under a different Swift name. The host called
`controller.copySelectSurface(summary:)` and was told "value of type 'PortableVaultController' has no
member 'copySelectSurface'" — the method existed, the selector did not. Such members are named
`selectCopySurface`/`selectPasswordCopySurface` instead, and the last test here keeps it that way.

This guard reads the exported shapes and the Swift calls that construct them, and fails when a
call's labels are not exactly some declared constructor's parameter list, in order. What it does not
prove: that the Swift compiles, that argument *values* are right, that functions or properties match
(only constructors and class names), or anything about Xcode/Swift version behaviour.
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

# The Objective-C method families, as prefixes: `copySelectSurface` is in the `copy` family.
OC_FAMILIES = ("copy", "mutableCopy", "new", "init", "alloc")


def blank_comments(text):
    """The text with every comment replaced by spaces, so offsets and line numbers survive.

    Both languages put parentheses and commas in prose ("An OTP row (TOTP, HOTP, mOTP or Steam),
    whether or not a code is available yet"), and a splitter that counts them balances the comment's
    parentheses and then splits the parameter list on the comma inside it. String literals are
    copied through untouched, because `"https://…"` is not a comment.
    """
    out = []
    index, length = 0, len(text)
    while index < length:
        if text.startswith('"""', index):
            end = text.find('"""', index + 3)
            end = length if end < 0 else end + 3
            out.append(text[index:end])
            index = end
        elif text[index] == '"':
            end = index + 1
            while end < length and text[end] != '"':
                end += 2 if text[end] == "\\" else 1
            end = min(end + 1, length)
            out.append(text[index:end])
            index = end
        elif text.startswith("//", index):
            end = text.find("\n", index)
            end = length if end < 0 else end
            out.append(" " * (end - index))
            index = end
        elif text.startswith("/*", index):
            end = text.find("*/", index + 2)
            end = length if end < 0 else end + 2
            out.append("".join("\n" if character == "\n" else " " for character in text[index:end]))
            index = end
        else:
            out.append(text[index])
            index += 1
    return "".join(out)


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


def _parameter_names(parameters):
    names = []
    for parameter in _split_top_level(parameters):
        name = re.match(r"\s*(?:@\w+\s+)*(?:(?:private|internal|protected|public)\s+)*"
                        r"(?:val\s+|var\s+)?(\w+)\s*:(?!=)", parameter)
        if name:
            names.append(name.group(1))
    return tuple(names)


def exported_constructors():
    """Kotlin class name -> every declared constructor's parameter list, in order.

    A class with several constructors exports all of them, so a Swift call may match any one; it may
    not match none of them, which is what a reordered or shortened call does.
    """
    shapes = {}
    for directory in EXPORTED:
        for path in sorted(directory.rglob("*.kt")):
            text = blank_comments(path.read_text(encoding="utf-8"))
            for match in re.finditer(r"(?:data |value |sealed |open |abstract )*class ([A-Z]\w*)\s*\(", text):
                parameters = _arguments(text, match.end())
                if "val " not in parameters and "var " not in parameters:
                    continue
                names = _parameter_names(parameters)
                if names:
                    shapes.setdefault(match.group(1), []).append(names)
            for match in re.finditer(r"\bconstructor\s*\(", text):
                owners = list(re.finditer(r"class ([A-Z]\w*)\s*[({:]", text[:match.start()]))
                if not owners:
                    continue
                names = _parameter_names(_arguments(text, match.end()))
                if names:
                    shapes.setdefault(owners[-1].group(1), []).append(names)
    return shapes


def swift_constructions():
    """(file, line, class, labels passed in order) for Swift calls constructing an exported shape."""
    shapes = exported_constructors()
    found = []
    for path in sorted(IOS.rglob("*.swift")):
        raw = path.read_text(encoding="utf-8")
        text = blank_comments(raw)
        for match in re.finditer(r"\b([A-Z]\w*)\s*\(", text):
            name = match.group(1)
            if name not in shapes:
                continue
            arguments = _arguments(text, match.end())
            labels = []
            for part in _split_top_level(arguments):
                label = re.match(r"\s*([A-Za-z_]\w*)\s*:(?!=)", part)
                if label:
                    labels.append(label.group(1))
            known = {parameter for parameters in shapes[name] for parameter in parameters}
            # Only a call that already names a member is a call of this shape; a same-named Swift
            # type with unrelated labels is not one, and saying so would be noise.
            if not set(labels) & known:
                continue
            found.append((path.relative_to(ROOT), raw[:match.start()].count("\n") + 1, name, labels))
    return found


def exported_types():
    """Every class name the exported modules declare, since a Swift property can hold any of them."""
    names = set()
    for directory in EXPORTED:
        for path in sorted(directory.rglob("*.kt")):
            text = blank_comments(path.read_text(encoding="utf-8"))
            names |= set(re.findall(r"\bclass\s+([A-Z]\w*)", text))
    return names


def kotlin_members():
    """Every function, property and constructor parameter name the exported modules declare."""
    names = set()
    for directory in EXPORTED:
        for path in sorted(directory.rglob("*.kt")):
            text = blank_comments(path.read_text(encoding="utf-8"))
            names |= set(re.findall(r"\bfun\s+(\w+)\s*\(", text))
            names |= set(re.findall(r"\b(?:val|var)\s+(\w+)\s*[:=]", text))
    return names


def kotlin_receivers(text, types):
    """Swift properties of one file that hold an exported Kotlin object, by name.

    `NativeFilePicker.swift` calls `controller.delegate`, where `controller` is a UIKit picker; the
    name alone is not enough, so a receiver is what the file declares from a Kotlin type.
    """
    receivers = {}
    for match in re.finditer(r"\b(?:let|var)\s+(\w+)\s*(?::\s*([\w<>\[\]?.]+))?\s*=\s*([^\n]+)", text):
        name, annotated, initializer = match.group(1), match.group(2) or "", match.group(3)
        found = re.search(r"\b([A-Z]\w*)\s*\(", initializer)
        if annotated in types:
            receivers[name] = annotated
        elif found and found.group(1) in types:
            receivers[name] = found.group(1)
    return receivers


def _oc_family(name):
    """The Objective-C method family [name] belongs to, if any: `copy` and `copyX` both count."""
    for family in OC_FAMILIES:
        if name.startswith(family) and (len(name) == len(family) or not name[len(family)].islower()):
            return family
    return None


class SwiftKotlinCallSiteTest(unittest.TestCase):
    def test_every_swift_call_matches_a_declared_constructor_in_order(self):
        shapes = exported_constructors()
        wrong = {}
        for path, line, name, labels in swift_constructions():
            if tuple(labels) in shapes[name]:
                continue
            missing = sorted({p for parameters in shapes[name] for p in parameters} - set(labels))
            note = f"missing {missing}" if missing else "labels out of order or unknown"
            wrong[f"{path}:{line} {name}()"] = note
        self.assertEqual({}, wrong,
                         "Kotlin/Native exports every constructor argument and matches labels in "
                         "order: name every member, in the declared order")

    def test_the_scan_sees_the_call_sites_it_guards(self):
        """A parse that stops matching would pass the guard above while proving nothing."""
        shapes = exported_constructors()
        self.assertIn("PortableVaultState", shapes)
        self.assertIn("PortableCard", shapes)
        # The six tag-era secondary constructors of PortableVaultState went with the tag feature
        # in 0935655; the primary constructor is the whole exported shape now. A class that still
        # declares several constructors (`PortableCardDisplaySelection`, `PortableToolItem`) proves
        # the secondary-constructor scan is intact.
        self.assertEqual(1, len(shapes["PortableVaultState"]))
        self.assertIn("strings", shapes["PortableVaultState"][0])
        self.assertGreaterEqual(len(shapes["PortableCardDisplaySelection"]), 3,
                                "the secondary constructors are part of the exported surface")
        self.assertNotIn("untaggedCount", shapes["PortableVaultState"][0],
                         "tags were removed, and with them the untagged chip count")
        calls = swift_constructions()
        self.assertTrue(calls, "no Swift call of an exported Kotlin shape was found")
        hosts = {str(path) for path, _, _, _ in calls}
        self.assertIn("ios/App/Sources/ComposeVaultHost.swift", hosts)
        self.assertIn("ios/App/Sources/ComposeUnlockHost.swift", hosts)
        # The splitter this all rests on: a comment's comma is not a parameter separator.
        card = shapes["PortableCard"][0]
        self.assertIn("isOtp", card, "the last member is declared after a comment holding commas")
        self.assertIn("stableId", card)
        self.assertEqual(len(card), 27, card)

    def test_no_swift_call_asks_for_a_member_that_is_not_there(self):
        """A selector that does not exist reads like any other call, so the names are checked.

        This is the shape of the `copy…` failure: the Kotlin member was there but Objective-C
        renamed the selector, and Swift only said "has no member". Any member the Swift host calls
        on a Kotlin object has to exist under that exact name in the exported sources.
        """
        # The Kotlin objects the Swift host holds. A `KotlinByteArray` or a Swift `Result` is not
        # one: their members (`set`, `credential`) are stdlib and Foundation, not this contract.
        types = {"PortableVaultController", "PortableVaultPresentation", "PortableUnlockPresentation",
                 "PortableSurfaceNavigation", "VaultHostWording", "VaultPreferenceSurfaces",
                 "VaultOperationSurfaces", "VaultSettingsSurfaces"}
        members = kotlin_members()
        self.assertIn("PortableVaultController", exported_types(), "the host's controller is exported")
        self.assertIn("selectCopySurface", members)
        self.assertIn("draftSnapshot", members)
        unknown = []
        for path in sorted(IOS.rglob("*.swift")):
            text = blank_comments(path.read_text(encoding="utf-8"))
            receivers = kotlin_receivers(text, types)
            if not receivers:
                continue
            for match in re.finditer(r"\b(\w+)\s*\.\s*(\w+)", text):
                receiver, member = match.group(1), match.group(2)
                if receiver not in receivers or member in members:
                    continue
                line = text[:match.start()].count("\n") + 1
                unknown.append(f"{path.relative_to(ROOT)}:{line} {receiver}.{member}")
        self.assertEqual([], unknown,
                         "the Swift host calls a member the exported Kotlin does not declare under "
                         "that name; Objective-C renames members in its init/copy/new/alloc families")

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
        self.assertIn("strings: coordinator.presentation.localizedStrings(locale:", host)

    def test_no_swift_call_names_a_method_in_an_objective_c_method_family(self):
        """`copySomething` is not callable by that name from Swift; name it `selectSomething`."""
        exported = set()
        for directory in EXPORTED:
            for path in sorted(directory.rglob("*.kt")):
                text = blank_comments(path.read_text(encoding="utf-8"))
                for match in re.finditer(r"\bfun\s+(\w+)\s*\(", text):
                    family = _oc_family(match.group(1))
                    # A bare `copy` is how every Swift type spells its own duplication and how
                    # Kotlin spells a data class's; only a longer family-prefixed name is a Kotlin
                    # member someone is trying to call from Swift.
                    if family and len(match.group(1)) > len(family):
                        exported.add(match.group(1))
        self.assertIn("copySelect", exported, "the scan must see the family-prefixed members")
        self.assertNotIn("copy", exported)

        offenders = []
        for path in sorted(IOS.rglob("*.swift")):
            text = blank_comments(path.read_text(encoding="utf-8"))
            for match in re.finditer(r"\.\s*(\w+)\s*\(", text):
                if match.group(1) in exported:
                    line = text[:match.start()].count("\n") + 1
                    offenders.append(f"{path.relative_to(ROOT)}:{line} .{match.group(1)}(")
        self.assertEqual([], offenders,
                         "Objective-C puts these in a method family, so Kotlin/Native does not export "
                         "that selector; the members are named selectCopySurface/selectPasswordCopySurface")

    def test_the_copy_pickers_keep_their_family_free_names(self):
        controller = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/"
                      "PortableVaultController.kt").read_text(encoding="utf-8")
        self.assertIn("fun selectCopySurface(summary: PortableEntrySummary)", controller)
        self.assertIn("fun selectPasswordCopySurface(summary: PortableEntrySummary)", controller)
        host = (IOS / "App/Sources/ComposeVaultHost.swift").read_text(encoding="utf-8")
        self.assertIn("controller.selectCopySurface(summary:", host)
        self.assertIn("controller.selectPasswordCopySurface(summary:", host)


if __name__ == "__main__":
    unittest.main()
