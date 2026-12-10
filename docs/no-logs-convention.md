# The no-logs convention

**Rule: production code in this repository never writes to a log, a console or a
stack-trace sink — not "secret-free" logs, no logs.** It is a product promise enforced in two
layers: `scripts/tests/test_no_production_logs.py` fails the build on any occurrence in production
sources, and this document states the convention so authors know *what to do instead* and reviewers
know what to reject — including the places a pattern test cannot see.

## Why the rule is absolute

A log is the cheapest way to move a secret across a trust boundary the app does not control.
logcat is readable by other tooling; a desktop console ends up in terminal scrollback and CI
artifacts; crash reporters bundle and ship. Every "this line is safe to log" judgement is a
classification someone has to get right every time, for the life of the app, in code they may not
have written. The cheapest complete answer is that there is nothing to leak: no logs, no discussion.

## What is banned in production sources

The guard scans `app`, `core`, `desktop`, `desktop-compose`, `shared-domain`, `ui`, `ui-foundation`,
`ui-model`, and the iOS app and kit (`ios/App`, `ios/Sources`), excluding test and tooling source
sets. It rejects:

- `android.util.Log` at any level (`v/d/i/w/e/wtf`)
- Kotlin `println` / `print`
- `System.out` / `System.err` (JVM)
- `printStackTrace`
- `NSLog`, `os_log*` (Swift)
- `Console.*` (if JavaScript/TypeScript ever appears)

## What to do instead

1. **Return the outcome.** The failure is a value the caller handles — a typed result, a
   status enum, or an exception the caller explicitly catches. `UI` state renders it (busy flag,
   notice text) like any other state.
2. **Say it on screen.** A user-visible sentence is the supported channel for a failure the user
   can act on. The first-run wizard's restore-failure notice and the settings page's
   "Could not save settings" are the pattern: typed once, shared, visible.
3. **Fatal at startup: a plain dialog.** The desktop-compose entry point reports the
   vault-directory failure with a bare AWT dialog rather than stderr, because that build is
   Swing-free by guard and because a silent exit helps nobody.
4. **Best-effort by design, visible by default.** A path that genuinely cannot report (e.g. a
   persistence bridge that failed inside a callback) still leaves a breadcrumb the UI can read —
   e.g. the persistence failure counter the Swift bridge exposes — never a written log line.
5. **Debug locally; don't commit the print.** A temporary `println` for a local repro is fine.
   It is not fine in the commit — the guard is the reviewer of that rule.

## What reviewers additionally reject (the blind spots of a pattern test)

- **Any logging dependency or framework** — Timber, Crashlytics, Bugsnag, Firebase Analytics,
  `android.util.*` aliased loggers, wraps of `Log.e` under a different name, `log()` helpers on
  vault types. Adding a logging capability is a design decision that needs explicit maintainer
  sign-off; it is never a convenience commit.
- **Stack traces as control flow or as "diagnostics"** in dialog text, `render()` state, or
  clipboard content. Exceptions carry causes for in-memory handling only.
- **"Just one line" in a hot path** — the hot paths hold the most secret material (derived keys,
  decrypted payloads, typed passwords); they get the same rule, not a relaxed one.
- **Test helpers that reach into production internals to assert** — test `assertEquals` failures
  print through the test runner, which is fine; production code calling into test print paths is not.

## Scope and history

The rule was adopted after the 2026-12-10 zero-logs sweep: every production log site the sweep
found (11 `Log` calls and 7 stack-trace/print sites, across the Android sources and the
desktop-compose entry point, per the #259 change record) was removed, and the guard now makes the
absence continuous rather than historical. The contents of those removed call sites are not
characterised in this document; the sweep's record is CHANGELOG.md and the commit it shipped from.
The convention is deliberately written down because "we don't log" was, for a time, an oral
tradition — and oral traditions drift at exactly the boundary this rule guards.

If a genuine need for observability appears later (e.g. crash-free-rate measurement), it arrives as
a **new, reviewed, explicit design decision** — separate from this convention, with its own
threat-model note in [vault security hardening](vault-security-hardening.md) — never as a quiet
in-line `Log.d`.

Not covered by this rule: the guard's own output, CI workflow logs (which must stay free of
secrets on their own account), generator scripts under `scripts/`, and test source sets — those
may print, and do.
