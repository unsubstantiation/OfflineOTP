# The fastlane store listing — what is here, and what is known to be stale

`fastlane/metadata/android/en-US/` is the entire Google Play listing definition this repository
carries. It is **openly stale**, and this file is the record of that, so the state is known rather
than accidental.

## Inventory (pinned by `scripts/tests/test_fastlane_listing.py`)

| Path | State |
| --- | --- |
| `en-US/images/featureGraphic.png` | current artwork (byte-identical to `assets/feature_graphic.png`, pinned elsewhere) |
| `en-US/images/icon.png` | current artwork (byte-identical to `app/src/main/ic_launcher-web.png`, pinned elsewhere) |
| `en-US/images/sevenInchScreenshots/00_main_activity.png` … `04_main_activity_black.png` | **legacy** |

**Known-stale: the five seven-inch screenshots.** They show the pre-rebrand app — the green
"andOTP" toolbar, the yellow FAB and the andOTP-era settings layout — with the clock at 10:56/10:57
and 98% battery. They were captured from the old UI and re-tagged to the new package; they are not
renders of the current build. They are pinned in place (SHA-256) so they cannot churn or be
"refreshed" silently by an unrelated change, and because deleting the store's only screenshots is
not something to do unilaterally either.

**Known-missing: all text metadata.** There is no `title.txt`, `short_description.txt` or
`full_description.txt`, in `en-US` or any other locale, and no `phoneScreenshots` — only the
seven-inch set. Anyone uploading from this tree today ships an image-only listing and must supply
copy themselves. The README does not rely on any of this (it references only `./assets/logo.png`).

**Known-missing: localized listings.** Only `en-US` exists.

## What a real refresh looks like

1. Install a current debug build on an emulator or device (this workspace cannot run one).
2. Capture the same five states on the current UI, plus phone screenshots if the listing needs them.
3. Write `title.txt` / `short_description.txt` / `full_description.txt` (factual copy that matches
   the README — nothing that overclaims), per locale as needed.
4. Replace the phone/tablet images and update the pinned hashes in
   `scripts/tests/test_fastlane_listing.py` in the same commit, and delete this file's "known-stale"
   section.

Until then the store listing is legacy-branded on purpose-never, knowingly: it is recorded here
rather than refreshed, because inventing screenshots or marketing copy offline would be fabrication,
and removing the listing's only imagery would be destructive.
