"""Dead surface has to be noticed when it appears, not a year later.

R7 of the shared-Compose audit is "dead surface area accumulates faster than it is pruned": by
2026-12-05 the tree held a host view (`RestoreModeComposeView`) with no construction site, a layout
(`dialog_encryption_progress.xml`) that no Kotlin, XML or test mentioned, another
(`component_authentication.xml`) that survived only because two guards listed it, and 52 catalogue names
nothing read. All four were found by hand, one at a time, in an audit.

These are the two gates that would have found them on the day they became dead:

* every `*ComposeView` host class must be constructed somewhere — a view class nobody instantiates is a
  screen that was retired without its file;
* every layout must be referenced by an `R.layout.*` use or an `<include>`/`@layout/` reference, or be
  listed in `UNREFERENCED_LAYOUTS` with the reason it is still on disk.

The layout rule counts `app/src/**`, `androidTest` included, on purpose: `component_card_*.xml` are
referenced only from the device suite, which inflates them through `EntriesCardAdapter`. That makes them
alive — and R6's problem rather than R7's — so they need no entry here. An entry in `UNREFERENCED_LAYOUTS`
is a claim that a file is worth keeping while nothing reaches it; the table is empty, and the first
entry added has to argue for itself.

What this does not prove: no Android build. A view constructed only by name in a layout tag
(`<view class="…">`), through reflection or from another module would read as dead here; the scan is
therefore over the repository's Kotlin and XML, not over a compiled app.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
LAYOUTS = ROOT / "app/src/main/res/layout"
VIEW_ROOTS = (ROOT / "app/src/main/kotlin", ROOT / "ui-foundation/src")
LAYOUT_ROOTS = (ROOT / "app/src",)
ANDROID = "{http://schemas.android.com/apk/res/android}"

# Layout file stem -> why it stays although nothing references it. Empty on purpose: the two files that
# stood here (`dialog_encryption_progress`, `component_authentication`) were deleted in the R7 slice.
UNREFERENCED_LAYOUTS = {}


def kotlin_files(roots=VIEW_ROOTS):
    for root in roots:
        if root.exists():
            yield from sorted(root.rglob("*.kt"))


def host_view_classes():
    """(name, defining file) for every Compose host view class."""
    found = {}
    pattern = re.compile(r"^(?:open |abstract |internal |private )*class (\w*ComposeView)\b", re.M)
    for path in kotlin_files():
        for match in pattern.finditer(path.read_text(encoding="utf-8", errors="ignore")):
            found.setdefault(match.group(1), path)
    return found


def view_references(name, definition):
    """Occurrences of `name` outside its own declaration, across the production Kotlin trees."""
    total = 0
    for path in kotlin_files():
        text = path.read_text(encoding="utf-8", errors="ignore")
        hits = len(re.findall(r"\b" + re.escape(name) + r"\b", text))
        if path == definition:
            hits -= len(re.findall(r"class " + re.escape(name) + r"\b", text))
        total += hits
    return total


def layout_references(stem):
    """True when any source set mentions R.layout.<stem> or @layout/<stem>."""
    patterns = (re.compile(r"R\.layout\." + re.escape(stem) + r"\b"),
                re.compile(r"@layout/" + re.escape(stem) + r"\b"))
    for root in LAYOUT_ROOTS:
        for path in root.rglob("*"):
            if not path.is_file() or path.suffix not in (".kt", ".java", ".xml"):
                continue
            text = path.read_text(encoding="utf-8", errors="ignore")
            if any(pattern.search(text) for pattern in patterns):
                return True
    return False


class HostViewTest(unittest.TestCase):
    def test_every_compose_view_is_constructed_somewhere(self):
        dead = sorted(name for name, definition in host_view_classes().items()
                      if view_references(name, definition) == 0)
        self.assertEqual([], dead,
                         "a Compose host view nothing constructs is a retired screen whose file "
                         "outlived it: delete the class or construct it")

    def test_the_scan_actually_sees_the_views(self):
        # A guard that silently finds nothing passes forever. The tree has had ~50 of these since the
        # migration; a collapse in that number means the pattern stopped matching, not that the views
        # went away.
        self.assertGreater(len(host_view_classes()), 40)


class LayoutTest(unittest.TestCase):
    def test_every_layout_is_referenced_or_recorded(self):
        unreferenced = sorted(path.stem for path in LAYOUTS.glob("*.xml")
                              if not layout_references(path.stem))
        unexplained = [stem for stem in unreferenced if stem not in UNREFERENCED_LAYOUTS]
        self.assertEqual([], unexplained,
                         "these layouts are inflated by nothing; delete them or record why they stay")

    def test_no_recorded_layout_has_become_live_again(self):
        live = [stem for stem in UNREFERENCED_LAYOUTS
                if not (LAYOUTS / f"{stem}.xml").exists() or layout_references(stem)]
        self.assertEqual([], live,
                         "these layouts are referenced again or gone: drop their entries so the "
                         "table keeps meaning what it says")


if __name__ == "__main__":
    unittest.main()
