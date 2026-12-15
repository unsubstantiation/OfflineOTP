# Translation coverage: what is translated, what is English by decision

The app ships thirty language directories under `app/src/main/res/values-*`. The shared Compose
surfaces hand their words to the host as `*Strings` values, and Android resolves those values from
`R.string` in `app/…/ui/Android*Strings.kt`. That part is complete: every shared value the phone
renders has an Android mapper, or a recorded reason why it does not
(`scripts/tests/test_shared_strings_android_face.py`).

What is *not* complete is the translations themselves. This page records the decision rather than
leaving it to be rediscovered, and `scripts/string-coverage-report.py` measures it.

## How to read the coverage

```
python3 scripts/string-coverage-report.py             # per-locale summary
python3 scripts/string-coverage-report.py --missing de  # every key `values-de` lacks
```

The report treats `app/src/main/res/values/` as the base catalogue and every `values-*` directory as a
translation. No qualifier directory ships today — `values-night` and `values-v27` are both gone
(the first with the themed-alias removal, the second because `minSdk = 28`, so the
`windowLightNavigationBar` items they carried live in the base catalogue) — and the report lists a
qualifier section only when one exists.

Measured on 2026-12-14 against the working tree (after entry tags were removed):

| Measure | Value |
| --- | --- |
| Base string names | 972 |
| Of those, the shared Compose roster (`compose_*`) | 382 (380 `<string>` entries + 2 plural arrays) |
| Language directories | 30 |
| Base names a language names | 231 – 242 |
| `compose_*` names every language names | 7 |

Since `values-night/` was deleted (see the ninth-pass audit), the report prints
"qualifier directories (overrides, not translations): none present" — there is no
night overlay left to list. The per-locale base roster is 231 for `values-hu`, 242
for `values-bg`, `values-fa`, `values-hi` and `values-sr`, and 234 everywhere else.

The 382 roster names are 380 `<string>` entries plus two `<plurals>` arrays,
`compose_auto_lock_minutes` and `compose_auto_lock_seconds`, which exist because a
language owns the unit word and its agreement (`%1$d minute` / `%1$d minutes`).
They belong in the roster: a locale that translates the surrounding dialog would
otherwise leave the timeout sentences half-translated. The report's matcher counts
`<string>`, `<string-array>` and `<plurals>` names alike, which is why it reports
382; a scan of `<string>` elements alone reports 380. The difference is the two
plural arrays, not a counting artefact.

A separate artefact does affect the base total: the header comment of
`strings_compose.xml` contains a literal `<string name="...">` that the naive
matcher counts as a name, so the 972 base names are really 971. The artefact does
not start with `compose_`, so it never enters the roster.

## The decision on the 382 `compose_*` names

1. **They stay English in the base catalogue.** Each is the Android face of a `*Strings` default that
   the shared module already carries in English. Making one translatable means adding a
   `values-<lang>/strings_compose.xml` entry, exactly like the seven that already exist.
2. **They are not machine-translated.** A wrong security-adjacent word ("Reveal", "Concealed",
   "Panic actions") is worse than an English one, and there is no reviewer for a generated table.
3. **They are not marked `translatable="false"`.** That would make the gap invisible and would stop a
   translator from ever filling it. Their English text *is* the fallback the platform uses, and the
   roster is enumerable by the report above.
4. **The seven that are translated stay translated.** `compose_cancel`, `compose_auto_lock_save`,
   `compose_counter_label`, `compose_backup_mode_title`, `compose_backup_confirm_password_field`,
   `compose_email_password_field` and `compose_sshboss_confirm_field` (renamed from the LinSCP
   name in `c38d34e`) were the first names the shared
   modules needed; thirty directories carry them. They are pinned by name in
   `scripts/tests/test_locale_coverage.py` so a translation cannot silently disappear.
5. **The roster may only grow.** A shared surface that gains an Android face gains names here, and
   `test_locale_coverage.py` fails if the roster shrinks — that would mean a surface lost its words.

The audit's earlier figure — "0 across 32 `values-*` dirs" — was measured against
`values-*/strings_compose.xml` alone, before the seven translated names existed there; it is corrected
here and in `docs/shared-compose-remaining-audit-2026-12-05.md`.

## The decision on the six security-adjacent English names

`res/values/security.xml` holds the six sentences for the import-confirmation and vault-unavailable
dialogs (`security_vault_error_title`, `security_vault_error`, `security_import_title`,
`security_import_details`, `security_import_motp_details`, `security_import_period`). They are the
same class of sentence the compose roster keeps English on purpose — a mistranslated "before this
is added to your vault" is worse than none — and they carry the same decision: they stay English,
they are not machine-translated, and they are not marked `translatable="false"`, so the gap stays
visible and a translator can fill it under review, exactly like the seven translated `compose_*`
names. They were missing from this page by omission, not by policy; this section is the record.

## The decision on the names no language carries: the rest of the base catalogue

The "How to read the coverage" table above leaves one number implicit: **730 base names are absent
from every `values-*` directory** (re-measured 2026-12-15 with the report's own matcher; the
2026-12-10 figure was 726). 375 of them are the `compose_*` roster recorded above — 382 roster names
less the seven translated. The "376" that appeared in earlier revisions was the pre-2026-12-14 count,
when the roster still held 383 names before the entry-tag removal (the same 383 → 382 step is
recorded in `scripts/tests/test_locale_coverage.py`); the "350" alongside it was 726 − 376. The remaining **355** are recorded here, because until now they were the largest set of
English-only names with no stated decision. The per-file split below is from the 2026-12-10 measurement
and was not re-derived; its buckets overlap where one name is defined in more than one file.

| File | Names (2026-12-10 split) |
| --- | ---: |
| `strings_main.xml` | 98 |
| `settings.xml` | 99 |
| `strings_settings.xml` | 74 |
| `strings_hardware.xml` | 37 |
| `strings_about.xml` | 14 |
| `strings_intro.xml` | 13 |
| `security.xml` | 6 (recorded above) |
| `strings_auth.xml` | 4 |
| `strings_backup.xml` | 4 |

Of the 355, six are the `security_*` sentences recorded above. **20 are the Android faces of the
biometric quick-unlock wording** — `biometric_disable_confirmation`, `biometric_disable_setting`,
`biometric_enable_checkbox`, `biometric_prompt_title`, `biometric_prompt_subtitle`,
`biometric_prompt_enable_subtitle`, `biometric_unlock_button`, `settings_title_biometric`,
`settings_desc_biometric`, `settings_key_biometric_enabled`, `settings_dialog_biometric_enable`,
and every `settings_toast_biometric_*` (turned_on/turned_off/unavailable/not_enrolled/save_failed/
cancelled/locked_out/stale/wrong_password). They are the same class as the security six, and they
are called out by name because they are the surface a wrong translation would mislead most. (The
2026-12-10 measurement counted 17; the three `biometric_disable_*` and `biometric_enable_checkbox`
sentences account for the difference.)

The remaining 329 are the English face of the settings screen, the import/export flows, the SSH and
password surfaces and the About page. In `strings_about.xml` several are proper nouns, project names
and URLs (author names, licence and website labels) that stay English by construction regardless of
locale; the prose ones (`about_description`, `about_dialog_special_features`) are translatable like
everything else here.

The decision is identical to the two above: they stay English, they are not machine-translated,
they are not marked `translatable="false"`, and the gap stays visible — `--missing <lang>` lists
them. A translator takes them from that list, in review, exactly like the roster. Nothing in this
section changes what a host renders; it records that the English in front of the user is a
deliberate fallback, not an oversight.

(One matcher artefact, left alone: `strings_compose.xml`'s own header comment contains a literal
`<string name="...">`, which the naive scan counts as a name. It accounts for the "1" in that file's
bucket; the pinned 976 does not move for it.)

## What a translator does

* Take a name from the report's `--missing` list, or a `compose_*` name from the base catalogue.
* Add it to `app/src/main/res/values-<lang>/strings_compose.xml` (or the file the missing key came
  from, which the report names).
* Keep placeholders (`%1$d`, `%1$s`) exactly as they are.
* Nothing else: no code change, no Kotlin change, no new mapper.

## What this page does not claim

That any language is complete. It records what each one covers, why the largest group of names is
English on purpose, and how to add one. The iPhone is a separate gap with no string table at all —
see R1's fourth remaining item in the audit.
