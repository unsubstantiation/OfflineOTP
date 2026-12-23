# Visual captures (C9) — procedure and status

Acceptance evidence for “looks the same” beyond contract parity: matched
synthetic-data captures of the named screens per platform, compared with
`scripts/compare_ui.py`. This is also the gate for the C7 host-discipline
migrations recorded in `docs/ui-convergence-plan.md` §C7 — they land only
once captures exist.

## Screens

One PNG per screen, same file name in every platform folder:

| File | Screen |
| --- | --- |
| `locked.png` | Unlock screen, before unlock |
| `empty-vault.png` | Vault with zero entries |
| `populated-vault.png` | Vault with entries |
| `settings.png` | Vault settings page |
| `backups.png` | Backups page |
| `editor.png` | Entry editor open on a populated entry |

## Fixture (synthetic data only)

- Never capture a production vault frame. All captures use a synthetic
  vault created for the purpose, with a fixed password.
- The **same vault file** is opened on every platform.
- Populated means at least six entries with fixed issuers and account
  names (include one long issuer/account pair); the editor capture opens
  the first of those entries with its fields filled as stored.
- Empty is the same vault with all entries removed.
- Locale English, light theme, font scale 1.0 on every platform.

## Time discipline

TOTP codes rotate every 30 seconds, so the three captures of a screen
must be taken back-to-back **within the same 30-second window**. If a
window boundary crosses mid-set, retake the whole screen set.

## Size contract

`compare_ui.py` raises on viewport mismatch, so every platform renders
content-only at exactly **1080×1920** pixels per screen name:

- Android: Paparazzi (or an instrumented Compose test via
  `captureToImage()`) rendering the screen composables at that size —
  content only, no status bar.
- Desktop: headless `ImageComposeScene` at that size, or a window
  screenshot with the window sized to it.
- iOS: simulator screenshot (`xcrun simctl io <device> screenshot`),
  cropped to the app-content area (drop the status bar and home
  indicator) and scaled to 1080×1920 so all three sets are
  content-only at the same size.

No capture harness exists yet (no Paparazzi setup, no desktop render
test, no iOS snapshot target); building the per-platform harness above
is part of executing this procedure.

## Layout and comparison

Captures live in the gitignored `captures/` tree (`.gitignore` covers
the directory name; captures are local evidence, never committed):

```
captures/
  android/   locked.png  empty-vault.png  populated-vault.png  settings.png  backups.png  editor.png
  desktop/   …
  ios/       …
```

Compare with Android as reference, at the comparator's current
thresholds (per-channel tolerance 12, at most 1% of pixels changed):

```
python3 scripts/compare_ui.py captures/android captures/desktop captures/ios
```

Requires Pillow (`pip install pillow`). The comparator refuses
unmatched capture sets and reports the changed-pixel fraction per
screen and platform; `scripts/tests/test_compare_ui.py` pins those
semantics on synthetic images.

## Filing differences

Every screen/platform over threshold becomes a new register entry
(DV-*) in `docs/ui-convergence-plan.md` describing the pixel
difference — differences are filed, not fixed blind. After a fix,
re-capture the affected screen and re-run the comparison.

## Status (C9 audit, 2026-12-22)

- Comparator verified: `test_compare_ui.py` runs (not skipped) once
  Pillow is installed and pins matched-set, tolerance, threshold,
  viewport-mismatch and missing-capture behaviour.
- No captures and no capture harness exist yet, and none can be
  produced in an environment without an Android rendering path, a
  macOS runner for iOS, and desktop Compose runtime/display honouring
  the size contract above. Producing them is the remaining C9 work;
  until then pixel parity is unverified and the C7 migrations stay
  gated (plan §C7).
