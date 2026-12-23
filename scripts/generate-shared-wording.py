#!/usr/bin/env python3
"""Generate the shared wording resolvers from the Android faces.

`app/.../ui/Android*Strings.kt` says which resource holds each field of a shared `*Strings` value.
Every other build needs the same answer from the generated catalogue (`ComposeLocales`), and until
this existed each dialog's mapping was copied by hand — or not at all, which is why a dialog could
be German on the phone and English on the desktop. The mapping has one source now: the face.

A field listed in KEEP_DEFAULT stays the shared default, for the reason beside it.

    python3 scripts/generate-shared-wording.py            # rewrite
    python3 scripts/generate-shared-wording.py --check    # exit 1 if stale
"""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
FACES = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui"
FOUNDATION = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui"
PACKAGE = "com.fairuniversal.offlineotp.ui"

KEEP_DEFAULT = {
    # An app-private directory on the phone, a folder the user chose everywhere else.
    ("StorageLocationStrings", "guidance"),
    # USB and NFC on the phone; the default describes the other builds' reader.
    ("HardwareCopyStrings", "transportNotice"),
    # Shown only where a host detects root, which only the phone does.
    ("SharedSetupWizardStrings", "rootWarning"),
    # A plural resource, which no locale translates; the default spells both forms.
    ("AutoLockStrings", "durationLabel"),
}

LOOKUP = r"(?:\w+\.)?getString\(\s*R\.string\.(\w+)\s*(?:,\s*([^()]*?))?\s*\)"


ARRAY = r"(?:\w+\.)?getStringArray\(\s*R\.array\.(\w+)\s*\)\[(\d+)\]"


def split_arguments(body):
    """The top-level `name = value` arguments of a constructor call."""
    parts, depth, current = [], 0, ""
    for character in body:
        if character in "({[":
            depth += 1
        elif character in ")}]":
            depth -= 1
        if character == "," and depth == 0:
            parts.append(current)
            current = ""
        else:
            current += character
    if current.strip():
        parts.append(current)
    return [tuple(piece.strip() for piece in part.split("=", 1)) for part in parts]


def call_body(text, start):
    depth = 0
    for index in range(start, len(text)):
        if text[index] == "(":
            depth += 1
        elif text[index] == ")":
            depth -= 1
            if depth == 0:
                return text[start + 1:index]
    raise ValueError("unbalanced constructor call")


def faces():
    """(strings class, [(field, android expression)]) for every face of a shared value."""
    found = []
    for path in sorted(FACES.glob("Android*Strings.kt")):
        text = re.sub(r"/\*.*?\*/", "", path.read_text(encoding="utf-8"), flags=re.S)
        text = re.sub(r"//[^\n]*", "", text)
        for match in re.finditer(r"fun of\(context: Context\).*?\b(\w+Strings)\(", text, re.S):
            package = declaring_package(match.group(1))
            if package:
                found.append((match.group(1), package, split_arguments(call_body(text, match.end() - 1))))
    return found


def declaring_package(name):
    for package in ("vault", "unlock"):
        for path in (FOUNDATION / package).glob("*.kt"):
            if re.search(rf"^(?:data )?class {name}\b", path.read_text(encoding="utf-8"), re.M):
                return package
    return None


def keys():
    """Every resource a generated resolver looks up; the locale catalogue must carry them all."""
    return sorted({key for name, _, fields in faces() for field, value in fields
                   if (name, field) not in KEEP_DEFAULT
                   for key in re.findall(r"R\.string\.(\w+)", value)})


def arrays():
    """The string arrays the faces index; the catalogue carries item N of `name` as `name_N`."""
    return sorted({name for _, _, fields in faces() for _, value in fields
                   for name, _ in re.findall(ARRAY, re.sub(r"\s+", " ", value))})


def lookup(match):
    arguments = match.group(2)
    return f'words("{match.group(1)}"' + (f", {arguments})" if arguments else ")")


def resolve(field, value):
    value = re.sub(r"\s+", " ", value)
    if value.startswith("listOf("):
        names = ", ".join(f'"{key}"' for key in re.findall(r"R\.string\.(\w+)", value))
        return f"listOf({names}).mapIndexed {{ index, key -> words(key) ?: d.{field}[index] }}"
    formatter = re.fullmatch(r"\{ ([\w, ]+) -> (.*) \}", value)
    if formatter:
        parameters, body = formatter.groups()
        body = re.sub(LOOKUP, lookup, body)
        body = f"({body})" if body.startswith("if") else body
        return f"{{ {parameters} -> {body} ?: d.{field}({parameters}) }}"
    item = re.fullmatch(ARRAY, value)
    if item:
        return f'words("{item.group(1)}_{item.group(2)}") ?: d.{field}'
    if not re.fullmatch(LOOKUP, value):
        raise ValueError(f"{field}: unsupported face expression {value!r}")
    return f"{re.sub(LOOKUP, lookup, value)} ?: d.{field}"


def render(package):
    lines = ["// Generated by scripts/generate-shared-wording.py from app/.../ui/Android*Strings.kt.",
             "// Do not edit by hand; change the Android face or the generator.",
             f"package {PACKAGE}.{package}", "",
             f"import {PACKAGE}.portable.ComposeLocales",
             *([] if package != "vault" else [""]),
             *([f"import {PACKAGE}.vault.SharedWordingLocale", ""] if package != "vault" else []),
             "private class CatalogueWords(private val locale: String?) {",
             "    operator fun invoke(key: String, vararg arguments: Any): String? =",
             "        ComposeLocales.format(locale, key, *arguments)",
             "}"]
    for name, owner, fields in faces():
        if owner != package:
            continue
        lines += ["", f"object {name.removesuffix('Strings')}Wording {{",
                  f"    fun of(locale: String? = SharedWordingLocale.tag): {name} {{",
                  f"        val d = {name}()", "        val words = CatalogueWords(locale)",
                  f"        return {name}("]
        lines += [f"            {field} = {resolve(field, value)}," for field, value in fields
                  if (name, field) not in KEEP_DEFAULT]
        lines += ["        )", "    }", "}"]
    return "\n".join(lines) + "\n"


def main():
    stale = False
    for package in ("vault", "unlock"):
        path, text = FOUNDATION / package / "SharedWording.kt", render(package)
        if not path.exists() or path.read_text(encoding="utf-8") != text:
            stale = True
            if "--check" not in sys.argv:
                path.write_text(text, encoding="utf-8")
                print("wrote", path)
    if "--check" in sys.argv and stale:
        sys.exit("stale shared wording: run python3 scripts/generate-shared-wording.py")


if __name__ == "__main__":
    main()
