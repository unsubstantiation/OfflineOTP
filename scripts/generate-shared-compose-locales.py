#!/usr/bin/env python3
"""Generate `ComposeLocales.kt` from the Android `compose_*` resource face.

The shared Compose screens' words are declared as *Strings data classes with English defaults. The
Android face maps them onto `compose_*` keys in `app/src/main/res/values*/strings_compose.xml`, which
is also where the app's only translations of those words live (thirty locale directories). Every
other host used to render the English defaults, so a translated phone and an untranslated desktop
diverged on every word the phone localized.

This generator copies the translated faces into the shared module (`ui-contract`) so every Compose
host renders the same words in the same languages. It is a *copy with a guard*, not a port:

* nothing is translated here; each value must already exist in this locale's own resources (the
  Android face is the source of truth for what a locale says);
* re-running it after any `values-*` change regenerates the file byte for byte, and
  `scripts/tests/test_compose_locales_generation.py` fails if the committed file drifts;
* a locale without an entry falls back to the English default on the *Strings value, exactly as a
  locale without an Android resource falls back on the phone.

The base `values/strings_compose.xml` is deliberately not copied: its English text is already the
default on the *Strings values, and a second copy would be a second place to drift.
"""
import importlib.util
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app/src/main/res"
OUT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/ComposeLocales.kt"

# Resource-directory tags that do not name a BCP-47 language subtag.
LEGACY_LANGUAGE = {"iw": "he", "in": "id", "ji": "yi"}
# The words the shared Compose screens render that live outside the compose_* face: the shared
# roster's mapped resources (`AndroidVaultStrings` carried the same mapping), the page chrome and
# the section headings the shared secondary pages draw, the navigation frame's back action and the
# language picker's system row. Each is copied under its own name, first `strings_*.xml` file in
# sorted order wins, exactly like the compose face — a locale without the key falls back to the
# English default on the *Strings value, which is what the phone does for an untranslated key.
# Nothing outside this list is copied, and the base `values/` files are deliberately not: their
# English text is already the default on the *Strings values.
EXTRA_KEYS = (
    # vault screen roster (the mapping AndroidVaultStrings uses; the compose face carries its own)
    "app_name", "menu_main_tools", "google_import_button",
    "compose_backup_tools", "compose_settings_tools", "compose_close_tools",
    "button_add", "email_add_title", "compose_add_password_entry",
    "settings_title_card_layout", "settings_title_hide_issuer",
    "settings_title_search_includes",
    "menu_main_auto_lock", "compose_automatic_backup",
    "menu_main_settings", "backup_activity_title", "compose_email_details",
    "compose_import_preferences", "compose_enroll_hardware_unlock", "compose_remove_hardware_unlock",
    "compose_hardware_copy", "compose_hardware_oath", "compose_storage_location",
    "menu_main_change_password", "compose_export_archives", "compose_export_passwords",
    "compose_export_email", "compose_export_thunderbird", "compose_export_preferences",
    "sshboss_export", "sshboss_import", "email_import", "compose_import_thunderbird",
    "compose_import_passwords", "compose_import_uri", "compose_restore_encrypted",
    "compose_export_encrypted", "menu_popup_edit", "compose_search_hint", "compose_lock_action",
    "compose_clear_filters",
    "compose_clear_filters_description",
    "compose_move_up", "compose_move_down",
    "compose_copy_content", "button_card_copy", "compose_copy_account", "compose_copy_password",
    "compose_reveal_token", "compose_hide_token",
    "compose_delete_action", "menu_popup_establish_pin", "compose_pin_required",
    "compose_code_description", "compose_code_previous_description", "compose_code_seconds",
    "compose_expiring_label", "compose_counter_label", "compose_next_code", "compose_no_code",
    "compose_unlock_title", "auth_button_unlock", "compose_unlocking",
    # the unlock screen's heading and line, translated on the phone since long ago but never
    # carried to the shared faces (chunk C8 wired them through UnlockWordingResolver); the
    # password field word, the security-key button and the enrolment checkbox joined them in
    # chunk C15, when the lock screen converged on the phone's sentences
    "auth_activity_title", "auth_msg_authenticate", "auth_hint_password",
    "hardware_unlock_button", "biometric_enable_checkbox",
    # the auto-lock re-lock label the portable preference face resolves (chunk C16)
    "compose_auto_lock_relock",
    "compose_empty_title", "compose_empty_description", "compose_no_matches_title",
    "compose_no_matches_description", "compose_empty_tab_title", "compose_empty_tab_description",
    "tab_otp", "tab_notes", "tab_ssh_keys", "tab_passwords", "tab_email",
    "label_issuer", "label_label",
    "format_custom_period", "settings_title_lang", "settings_title_appearance",
    # non-roster keys the compose face reuses
    "button_cancel", "button_save", "toast_copied_to_clipboard",
    # the shared pages' chrome: titles, section headings and the back action
    "settings_activity_title", "compose_navigation_back",
    "settings_category_title_security", "settings_category_title_vault", "hardware_title",
    "settings_category_title_preferences", "settings_category_title_ui",
    "settings_category_title_backup",
    "backups_section_other_formats", "backups_section_email_clients", "backups_section_links",
    # the language picker's system row
    "settings_lang_sys_default",
    # the settings page's about-section heading
    "about_tab_about",
    # the settings rows and dialog words the shared pages and the desktop's settings flows look up
    # by key; the phone resolves the same resources
    "settings_title_tap_to_reveal_timeout", "compose_card_layout_stay_visible",
    "settings_title_theme_mode", "settings_title_theme_black_auto", "settings_title_theme",
    "settings_title_tap_single", "settings_title_tap_double",
    "settings_title_backup_location",
    "settings_desc_auto_backup_password_enc", "button_ok",
    # the duplicate-issuer question the import flows ask as a dialog (`VaultControllerStrings`);
    # the keys already exist on the phone, so the shared faces reuse them under their own names
    "dialog_title_duplicate_issuer", "dialog_msg_duplicate_issuer", "button_add_anyway",
    # the appearance switch
    "settings_desc_theme_black_auto",
)



SETTINGS_WORDS = ("BooleanSettingsStrings.kt", "BackupSourceStrings.kt", "BackupPasswordStrings.kt",
                  "ChoiceSettingsFlow.kt", "SettingsFlows.kt")


def settings_words():
    """(strings, arrays) the shared settings dialogs look up; each names its key beside its English."""
    text = "\n".join((OUT.parent / name).read_text(encoding="utf-8") for name in SETTINGS_WORDS)
    found = re.findall(r'"((?:settings|button|compose)_[a-z][a-z_]*?)(?:_(?:\d+|\$\{[^}]*\}))?"', text)
    keys = dict.fromkeys(found)
    arrays = [key for key in keys if key.startswith("settings_entries_")]
    return [key for key in keys if key not in arrays], arrays


def wording_generator():
    """scripts/generate-shared-wording.py: it knows which resources its resolvers look up."""
    spec = importlib.util.spec_from_file_location("shared_wording", ROOT / "scripts/generate-shared-wording.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


STRING = re.compile(r'<string name="([a-z0-9_]+)">(.*?)</string>', re.S)
DIRECTORY = re.compile(r"values-([a-z]+)(?:-r([A-Za-z0-9]+))?")


def normalize_directory(dirname: str):
    match = DIRECTORY.fullmatch(dirname)
    if match is None:
        return None
    language = LEGACY_LANGUAGE.get(match.group(1), match.group(1))
    region = match.group(2)
    return f"{language}-{region.upper()}" if region else language


def xml_unescape(text: str) -> str:
    for entity, replacement in (("&lt;", "<"), ("&gt;", ">"), ("&quot;", '"'), ("&apos;", "'")):
        text = text.replace(entity, replacement)
    text = re.sub(r"&#(\d+);", lambda m: chr(int(m.group(1))), text)
    text = re.sub(r"&#x([0-9a-fA-F]+);", lambda m: chr(int(m.group(1), 16)), text)
    # last, so `&amp;lt;` stays the four characters it spells
    return text.replace("&amp;", "&")


# One token of a `<string>` body as aapt2 reads it: an escape, a quote, a run of XML whitespace
# (not Python's `\s`, which would also swallow the no-break spaces French typography relies on),
# or a run of anything else.
ANDROID_TOKEN = re.compile(r'\\u[0-9a-fA-F]{4}|\\.|"|[ \t\r\n]+|[^\\" \t\r\n]+', re.S)
ANDROID_ESCAPES = {"n": "\n", "t": "\t"}


STYLE_TAG = re.compile(r"</?[biu]\s*/?>")


def android_string(body: str) -> str:
    """The text the phone shows for a `<string>` body.

    After the XML entities, Android applies its own rules: a backslash escapes the next character
    (`\\'` is an apostrophe, `\\n` a line break, `\\uXXXX` a code point), unescaped double
    quotes are dropped and keep the whitespace between them, and other whitespace collapses to one
    space and is trimmed. Copying the raw body instead showed the backslash on every other host.
    `getString` also drops inline styling, so a tag is not text; an escaped `&lt;` still is.
    """
    body = STYLE_TAG.sub("", body)
    out, quoted, space = [], False, False
    for token in ANDROID_TOKEN.findall(xml_unescape(body)):
        if token == '"':
            quoted = not quoted
            continue
        if token.isspace() and not quoted:
            space = True
            continue
        if space and out:
            out.append(" ")
        space = False
        if len(token) == 6 and token.startswith("\\u"):
            out.append(chr(int(token[2:], 16)))
        elif token.startswith("\\"):
            out.append(ANDROID_ESCAPES.get(token[1:], token[1:]))
        else:
            out.append(token)
    return "".join(out)


def kotlin_escape(text: str) -> str:
    for raw, escaped in (("\\", "\\\\"), ('"', '\\"'), ("$", "\\$"),
                         ("\n", "\\n"), ("\r", "\\r"), ("\t", "\\t")):
        text = text.replace(raw, escaped)
    return text


def read_strings(path: Path):
    text = path.read_text(encoding="utf-8")
    return {name: android_string(value) for name, value in STRING.findall(text)}


def render() -> str:
    catalogue = {}
    locales = []
    wording = wording_generator()
    words, word_arrays = settings_words()
    faces = [*wording.keys(), *words]
    arrays = sorted({*wording.arrays(), *word_arrays})
    for directory in sorted(RES.iterdir()):
        if not directory.is_dir() or directory.name == "values":
            continue
        tag = normalize_directory(directory.name)
        if tag is None:
            # Nothing under res/ is expected beyond values*/, but an unexpected directory is not a locale.
            continue
        entries = read_strings(directory / "strings_compose.xml") if (directory / "strings_compose.xml").exists() else {}
        for name in dict.fromkeys((*EXTRA_KEYS, *faces)):
            for file in sorted(directory.glob("strings_*.xml")):
                if file.name == "strings_compose.xml":
                    continue
                value = read_strings(file).get(name)
                if value:
                    entries[name] = value
                    break
        for name in arrays:
            for file in sorted(directory.glob("strings_*.xml")):
                found = re.search(rf'<string-array name="{name}"[^>]*>(.*?)</string-array>',
                                  file.read_text(encoding="utf-8"), re.S)
                if found:
                    for index, item in enumerate(re.findall(r"<item[^>]*>(.*?)</item>", found.group(1), re.S)):
                        entries[f"{name}_{index}"] = android_string(item)
                    break
        if entries:
            catalogue[tag] = entries
            locales.append(tag)

    lines = []
    lines.append("// Generated by scripts/generate-shared-compose-locales.py from the Android")
    lines.append("// `values*/strings_compose.xml` face. Do not edit by hand; run the generator.")
    lines.append("// `scripts/tests/test_compose_locales_generation.py` keeps this file in step with it.")
    lines.append("package com.fairuniversal.offlineotp.ui.portable")
    lines.append("")
    lines.append("/**")
    lines.append(" * The translated faces of the shared Compose wording catalogue, keyed by language tag.")
    lines.append(" *")
    lines.append(" * The words a shared screen shows are declared on the *Strings roster with English defaults;")
    lines.append(" * the Android host resolves them from its string resources, which is where the app's")
    lines.append(" * translations live. Every other host reads the same faces from here and falls back to the")
    lines.append(" * English default when a key is absent — exactly what a locale without an Android resource")
    lines.append(" * does on the phone. The two base keys the Android faces reuse for the shared dialogs'")
    lines.append(" * buttons (`button_cancel`, `button_save`) are copied under their own names.")
    lines.append(" *")
    lines.append(" * Nothing is translated here. Values that arrived since this file was generated must be")
    lines.append(" * re-generated into it; a hand-edited file is overwritten.")
    lines.append(" */")
    lines.append("object ComposeLocales {")
    lines.append("    /** The language tags this catalogue carries, BCP-47 (e.g. `de`, `pt-BR`). */")
    lines.append("    val LANGUAGES: Set<String> = setOf(" +
                 ", ".join(f'"{tag}"' for tag in sorted(locales)) + ")")
    lines.append("")
    lines.append("    private val TRANSLATIONS: Map<String, Map<String, String>> = mapOf(")
    for tag in sorted(catalogue):
        lines.append(f'        "{tag}" to mapOf(')
        for key in sorted(catalogue[tag]):
            lines.append(f'            "{key}" to "{kotlin_escape(catalogue[tag][key])}",')
        lines.append("        ),")
    lines.append("    )")
    lines.append("")
    lines.append("    /**")
    lines.append("     * The translated value for [key] in [locale], or null when this catalogue carries none —")
    lines.append("     * the caller falls back to the English default on the *Strings value. [locale] may be")
    lines.append("     * `de`, `de-DE`, `de_DE`, `pt-rBR` or a legacy resource tag; the language subtag alone")
    lines.append("     * is tried last, so `de-AT` still finds `de`. `SYSTEM` resolves to null (the caller")
    lines.append("     * passes the OS tag to resolve a system-following store).")
    lines.append("     */")
    lines.append("    fun of(locale: String?, key: String): String? {")
    lines.append("        val normalized = PortableLocale.normalize(locale) ?: return null")
    lines.append("        if (normalized == PortableLocale.SYSTEM) return null")
    lines.append("        TRANSLATIONS[normalized]?.get(key)?.let { return it }")
    lines.append("        val language = normalized.substringBefore('-')")
    lines.append("        return TRANSLATIONS[language]?.get(key)")
    lines.append("    }")
    lines.append("")
    lines.append("    /** [of] with the resource's `%1\\$s`/`%d` placeholders filled, the way the phone formats it. */")
    lines.append("    fun format(locale: String?, key: String, vararg arguments: Any): String? {")
    lines.append("        val pattern = of(locale, key) ?: return null")
    lines.append("        if (arguments.isEmpty()) return pattern")
    lines.append("        var next = 0")
    lines.append("        return PLACEHOLDER.replace(pattern) { match ->")
    lines.append("            if (match.value == \"%%\") return@replace \"%\"")
    lines.append("            val index = match.groupValues[1].toIntOrNull()?.minus(1) ?: next++")
    lines.append("            arguments.getOrNull(index)?.toString() ?: match.value")
    lines.append("        }")
    lines.append("    }")
    lines.append("")
    lines.append("    private val PLACEHOLDER = Regex(\"%(?:([0-9]+)\\\\$)?[sd]|%%\")")
    lines.append("}")
    lines.append("")
    return "\n".join(lines)


def main():
    generated = render()
    if "--check" in sys.argv:
        current = OUT.read_text(encoding="utf-8") if OUT.exists() else ""
        if current != generated:
            print(f"{OUT} is out of date; run scripts/generate-shared-compose-locales.py", file=sys.stderr)
            return 1
        print("ComposeLocales.kt is in step with the Android compose_* resources.")
        return 0
    OUT.write_text(generated, encoding="utf-8")
    print(f"wrote {OUT}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
