# Store listing — refreshed documentation

`metadata/android/en-US/` contains draft Google Play copy and current icon/feature
artwork. It is not a published or release-approved listing.

- `title.txt`: app name (Play limit: 30 characters).
- `short_description.txt`: summary (80 characters).
- `full_description.txt`: features, recovery limits and license (4,000 characters).
- `images/featureGraphic.png` and `images/icon.png`: artwork pinned by
  `scripts/tests/test_fastlane_listing.py`.

The copy excludes retired tags, distinguishes current SSHBoss backup import from
application settings/trust, and does not promise verified cross-platform recovery
for the latest unvalidated changes. iOS remains in progress.

**No screenshots** or localized listings are supplied. Capture screenshots from a
current build using disposable data; do not fabricate device evidence. Review
policy, contact details, license and native validation before upload. The listing
guard checks file inventory, artwork hashes, wording and store length limits;
it does not establish Play acceptance or runtime correctness.
