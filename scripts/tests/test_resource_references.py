"""Resource-reference and translation-integrity guards.

* every ``R.<type>.<name>`` referenced from Kotlin resolves in the app resources (framework
  ``android.R`` and library-provided resources are excluded),
* no menu ids remain after the retired native popup menu,
* every style's ``parent`` resolves — AAPT reports a missing parent as
  ``resource style/Theme.Intro not found`` and fails resource linking before Kotlin is compiled,
  and a parent is not an ``@style/`` reference, so nothing else here looked at it,
* every string resource with positional format arguments has the same argument set in every
  translation (a missing placeholder silently drops the formatted value — the Arabic
  ``dialog_msg_confirm_delete`` lost the account name this way), and
* the translations define no ids the default locale does not define.
"""
import re
import unittest
from pathlib import Path
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
APP_SRC = ROOT / "app/src"
RES = APP_SRC / "main/res"
ANDROID = "{http://schemas.android.com/apk/res/android}"

# Resources supplied by the compiled dependencies (AppCompat, Material, design, AboutLibraries,
# zxing) rather than by this project's res/ tree.
LIBRARY_PROVIDED = {
    ("string", "appbar_scrolling_view_behavior"),
    ("style", "TextAppearance.AppCompat.Headline"),
    ("style", "TextAppearance.AppCompat.Subhead"),
    ("style", "TextAppearance.AppCompat.Widget.TextView.SpinnerItem"),
    ("style", "Widget.AppCompat.Button.Borderless.Colored"),
    ("style", "Widget.AppCompat.Button.ButtonBar.AlertDialog"),
    ("raw", "aboutlibraries"),
    ("attr", "actionBarPopupTheme"),
    ("attr", "actionBarSize"),
    ("attr", "colorPrimary"),
    ("attr", "editTextBackground"),
}


# Style parents that come from the compiled dependencies rather than this project's res/ tree. A
# parent is a bare style name, not an ``@style/`` reference, so it needs its own namespace list.
LIBRARY_STYLE_PARENTS = (
    "Theme.AppCompat.NoActionBar",
    "CardView",
    "ShapeAppearance.MaterialComponents",
    "TextAppearance.MaterialComponents",
    "Theme.MaterialComponents",
    "ThemeOverlay.MaterialComponents",
    "Widget.AppCompat",
    "Widget.MaterialComponents",
)


def collect_resources():
    """type -> set of names defined by the main, fdroid and play res trees."""
    resources = {}
    for res_dir in (RES, APP_SRC / "fdroid/res", APP_SRC / "play/res"):
        if not res_dir.is_dir():
            continue
        for directory in res_dir.iterdir():
            if not directory.is_dir():
                continue
            for file in directory.iterdir():
                if not file.is_file():
                    continue
                name, _, ext = file.name.partition(".")
                if directory.name.startswith("values"):
                    if ext != "xml":
                        continue
                    try:
                        root = ET.parse(file).getroot()
                    except ET.ParseError as error:
                        raise AssertionError(f"unparseable resource file {file}: {error}")
                    for element in root:
                        tag = "array" if element.tag in ("string-array", "integer-array") else element.tag
                        if tag in ("string", "color", "dimen", "style", "attr", "integer", "bool",
                                   "array", "plurals", "drawable", "id"):
                            # aapt turns a style's dotted name into an underscored constant.
                            name = element.attrib["name"].replace(".", "_") if tag == "style" \
                                else element.attrib["name"]
                            resources.setdefault(tag, set()).add(name)
                        elif element.tag == "declare-styleable":
                            styleable = element.attrib["name"]
                            resources.setdefault("styleable", set()).add(styleable)
                            for attribute in element.findall("attr"):
                                if "format" in attribute.attrib:
                                    attr_name = attribute.attrib["name"].replace(":", "_")
                                    resources.setdefault("attr", set()).add(attr_name)
                                    # R.styleable.<Styleable>_<attr> index constants.
                                    resources.setdefault("styleable", set()).add(
                                        f"{styleable}_{attr_name}")
                        elif element.tag == "item" and element.attrib.get("type"):
                            resources.setdefault(element.attrib["type"], set()).add(
                                element.attrib["name"])
                elif directory.name.startswith("drawable"):
                    if ext in ("xml", "png", "jpg", "webp", "gif"):
                        resources.setdefault("drawable", set()).add(name)
                elif directory.name.startswith("mipmap"):
                    if ext in ("xml", "png", "jpg", "webp"):
                        resources.setdefault("mipmap", set()).add(name)
                elif directory.name in ("layout", "menu", "xml", "raw", "anim", "animator", "font"):
                    resources.setdefault(directory.name, set()).add(name)
    # ids declared anywhere with @+id/
    for file in RES.rglob("*.xml"):
        for match in re.finditer(r"@\+id/([A-Za-z0-9_.]+)", file.read_text(encoding="utf-8")):
            resources.setdefault("id", set()).add(match.group(1))
    return resources


# `@type/name` inside a resource XML, which is a reference AAPT resolves at link time. Framework
# references (`@android:`), new-id declarations (`@+id/`) and theme attributes (`?attr/`) are not
# project resources and are skipped.
XML_REFERENCE = re.compile(r'"@(?!android:|\+)([a-zA-Z]+)/([A-Za-z0-9_.]+)"')


def kotlin_files():
    roots = [APP_SRC / "main/kotlin", APP_SRC / "fdroid/kotlin", APP_SRC / "play/kotlin"]
    for root in roots:
        yield from sorted(root.rglob("*.kt"))


def format_arguments(text):
    """The sorted set of positional format arguments in a resource string."""
    return tuple(sorted(re.findall(r"%\d+\$[sdf]", text)))


class ResourceReferenceTest(unittest.TestCase):
    def test_password_export_warning_escapes_apostrophe_for_android(self):
        root = ET.parse(RES / "values/strings_main.xml").getroot()
        warning = root.find("string[@name='password_export_csv_warning']")
        self.assertIsNotNone(warning)
        self.assertIn("%1$s\\'s format", warning.text)

    def test_kotlin_resource_references_resolve(self):
        resources = collect_resources()
        missing = {}
        for source in kotlin_files():
            text = source.read_text(encoding="utf-8")
            for match in re.finditer(r"(?<!android\.)\bR\.([a-zA-Z]+)\.([A-Za-z0-9_]+)", text):
                resource_type, name = match.groups()
                if (resource_type, name) in LIBRARY_PROVIDED:
                    continue
                if name not in resources.get(resource_type, set()):
                    missing.setdefault(f"R.{resource_type}.{name}", []).append(source.name)
        self.assertEqual({}, missing, "Kotlin references resources that are not defined")

    def test_xml_resource_references_resolve(self):
        """A dangling `@type/name` in a resource file fails AAPT before any Kotlin is read.

        `preferences.xml` kept `android:title="@string/settings_title_enable_android_backup_service"`
        after the string was deleted with the Android cloud-backup row. The sandbox stayed green
        because it compiles against an `R` stub, and the release APK build failed in
        `processFdroidReleaseResources` with `Android resource linking failed` — so this walks the
        XML the way AAPT does, not the way Kotlin does.
        """
        resources = collect_resources()
        xml_files = sorted(APP_SRC.rglob("AndroidManifest.xml"))
        for res_dir in (RES, APP_SRC / "fdroid/res", APP_SRC / "play/res"):
            if res_dir.is_dir():
                xml_files.extend(sorted(res_dir.rglob("*.xml")))
        missing = {}
        for file in xml_files:
            for match in XML_REFERENCE.finditer(file.read_text(encoding="utf-8")):
                resource_type, name = match.groups()
                if (resource_type, name) in LIBRARY_PROVIDED:
                    continue
                # AAPT takes a style by its dotted name; `R.style` turns the dots into underscores.
                defined = resources.get(resource_type, set())
                if resource_type == "style" and name.replace(".", "_") in defined:
                    continue
                if name not in defined:
                    missing.setdefault(f"@{resource_type}/{name}", []).append(
                        str(file.relative_to(APP_SRC)))
        self.assertEqual({}, missing,
                         "XML references resources that are not defined; AAPT fails the build on "
                         "these before Kotlin is compiled")

    def test_style_parents_resolve(self):
        """A missing parent style is an AAPT failure, not a warning: nothing compiles after it."""
        declared = set()
        parents = []
        for res_dir in (RES, APP_SRC / "fdroid/res", APP_SRC / "play/res"):
            if not res_dir.is_dir():
                continue
            for directory in sorted(res_dir.glob("values*")):
                for file in sorted(directory.glob("*.xml")):
                    for style in ET.parse(file).getroot().findall("style"):
                        declared.add(style.attrib["name"])
                        parent = style.attrib.get("parent")
                        if parent:
                            parents.append((style.attrib["name"], parent))
        self.assertTrue(parents, "no style declares a parent; this guard would check nothing")
        unresolved = sorted(
            f"{name} -> {parent}" for name, parent in parents
            if not parent.startswith("@")
            and not parent.startswith(LIBRARY_STYLE_PARENTS)
            and parent not in declared
        )
        self.assertEqual([], unresolved,
                         "a style inherits from a parent that neither this project nor a "
                         "dependency declares")

    def test_no_menu_ids_remain(self):
        # res/menu/ is gone with the retired native popup menu: no R.id.menu_* may linger either.
        declared = collect_resources().get("id", set())
        self.assertFalse(any(name.startswith("menu_") for name in declared),
                         "a dead menu id survived in ids.xml or a layout")
        used = set()
        for source in kotlin_files():
            used.update(re.findall(r"R\.id\.(menu_[A-Za-z0-9_]+)", source.read_text(encoding="utf-8")))
        self.assertEqual(set(), used, "a menu id is still referenced from Kotlin")


class TranslationIntegrityTest(unittest.TestCase):
    def translations(self):
        for directory in sorted(RES.iterdir()):
            if directory.is_dir() and directory.name.startswith("values-"):
                for file in sorted(directory.glob("*.xml")):
                    yield directory.name, file

    def test_format_arguments_match_default(self):
        """Every translated string must use the same positional format arguments as the default."""
        defaults = {}
        for file in sorted((RES / "values").glob("*.xml")):
            for element in ET.parse(file).getroot().findall("string"):
                defaults[element.attrib["name"]] = format_arguments("".join(element.itertext()))

        mismatches = []
        for language, file in self.translations():
            for element in ET.parse(file).getroot().findall("string"):
                name = element.attrib["name"]
                if name not in defaults:
                    continue
                arguments = format_arguments("".join(element.itertext()))
                if defaults[name] and arguments != defaults[name]:
                    mismatches.append(
                        f"{language}/{file.name}: {name} has {arguments or 'no placeholders'}, "
                        f"default has {defaults[name]}"
                    )
        self.assertEqual([], mismatches,
                         "translations must keep the default locale's format placeholders "
                         "(getString drops the argument otherwise)")

    def test_translations_define_no_unknown_strings(self):
        defaults = set()
        for file in (RES / "values").glob("*.xml"):
            defaults.update(element.attrib["name"] for element in ET.parse(file).getroot().findall("string"))
        unknown = []
        for language, file in self.translations():
            for element in ET.parse(file).getroot().findall("string"):
                if element.attrib["name"] not in defaults:
                    unknown.append(f"{language}/{file.name}: {element.attrib['name']}")
        self.assertEqual([], unknown, "translations must not define strings the default locale lacks")

    def test_resource_files_are_well_formed_xml(self):
        for file in sorted(RES.rglob("*.xml")):
            try:
                ET.parse(file)
            except ET.ParseError as error:
                self.fail(f"{file.relative_to(ROOT)} is not well-formed XML: {error}")


if __name__ == "__main__":
    unittest.main()
