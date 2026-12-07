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
translation. `values-night` and `values-v27` are **not** languages: they are overrides (a dark palette,
an API-level variant) and the report lists them apart.

At the commit this page was written:

| Measure | Value |
| --- | --- |
| Base string names | 981 |
| Of those, the shared Compose roster (`compose_*`) | 383 |
| Language directories | 30 |
| Base names a language names | 245 – 256 |
| `compose_*` names every language names | 7 |

## The decision on the 383 `compose_*` names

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
   `compose_email_password_field` and `compose_linscp_confirm_field` were the first names the shared
   modules needed; thirty directories carry them. They are pinned by name in
   `scripts/tests/test_locale_coverage.py` so a translation cannot silently disappear.
5. **The roster may only grow.** A shared surface that gains an Android face gains names here, and
   `test_locale_coverage.py` fails if the roster shrinks — that would mean a surface lost its words.

The audit's earlier figure — "0 across 32 `values-*` dirs" — was measured against
`values-*/strings_compose.xml` alone, before the seven translated names existed there; it is corrected
here and in `docs/shared-compose-remaining-audit-2026-12-05.md`.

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
