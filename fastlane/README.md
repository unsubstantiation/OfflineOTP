# The fastlane store listing — refreshed 2026-12-10

`fastlane/metadata/android/en-US/` is the Google Play listing definition this repository carries.
The legacy imagery from the pre-rebrand app is gone; the listing now carries current artwork and
review-ready text, pinned by `scripts/tests/test_fastlane_listing.py`.

## What is here

| Path | State |
| --- | --- |
| `en-US/title.txt` | `OfflineOTP Authenticator` (24 chars; Play limit 30) |
| `en-US/short_description.txt` | one line, 72 chars (Play limit 80) |
| `en-US/full_description.txt` | ~2,300 chars (Play limit 4,000) — see below |
| `en-US/images/featureGraphic.png` | current artwork (byte-identical to `assets/feature_graphic.png`; pinned) |
| `en-US/images/icon.png` | current artwork (byte-identical to `app/src/main/ic_launcher-web.png`; pinned) |

The full description is written from this tree — [README.md](../README.md) and the docs it links —
and claims only what they claim: the supported entry types (TOTP/HOTP/Steam/mOTP, secure notes, SSH
keys, passwords, email accounts), the algorithms (Argon2id v1.3, AES-256-GCM), the backup kinds
(full backup, password-encrypted export, automatic backups), the platforms (Android, Debian,
Windows, macOS — iOS is in progress and the copy says so) and the noncommercial license. It promises
no independent audit, no certification, no "open source" and no availability it cannot back.

The copy is **for review, not for a release**: it has not been through a store upload, and Play may
reject or require edits (policy wording, contact details, screenshots) that only a Play Console
account can surface. Review it, then upload it in the normal release process.

## What is deliberately not here

- **No screenshots.** The legacy seven-inch screenshot set showed the pre-rebrand app and was removed 2026-12-10. Play requires phone screenshots for a listing; they must be
  captured from a current build on a current device. They were **not** re-created here — no part of
  this tree fabricates device renders — and this README does not treat the listing as shippable
  until a reviewed capture lands.
- **No localized listings.** Only `en-US` exists. Add locales deliberately, with translations, in a
  separate change.

## The pins

`scripts/tests/test_fastlane_listing.py` fails when any file in this tree changes without the guard
and this record moving with it, when a screenshot reappears that is not the two pinned artworks,
when the text violates Play's length limits, or or when it carries the pre-rebrand app's branding.
