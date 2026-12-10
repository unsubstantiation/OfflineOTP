# Supply-chain integrity

What pins the inputs to a release, what does not yet, and what closes the gap. Measured on
2026-12-10 against this checkout. This is a record of the build's trust model, not a certification;
it pairs with [dependency refresh and validation limits](dependency-refresh.md) and
[signed release APKs](release-signing.md).

**Threat model.** The inputs to every release are: the Gradle distribution, the build plugins, the
library dependencies (direct and transitive), the CI actions that fetch and build them, and the
repository hosts that serve all of the above. The attacks this defends against are a swapped or
poisoned artifact served by a host or mirror, a retagged action, a silently newer dependency, and a
dependency-confusion/typosquat pull. It does not defend against a compromised publisher's signing
key (mitigated only by PGP verification where publishers sign), a compromised GitHub organization,
or a compromised CI runner image — those are noted where they apply.

## The pins (enforced by `scripts/tests/test_supply_chain.py`)

| Input | Pin |
| --- | --- |
| Gradle distribution | `gradle/wrapper/gradle-wrapper.properties`: HTTPS `gradle-9.7.0-all.zip`, `distributionSha256Sum` (64 hex), `validateDistributionUrl=true` |
| Root build plugins | Exact versions in `build.gradle` (AGP 9.3.1, Kotlin Gradle plugin + compose compiler 2.4.21 with `strictly '2.4.21'`, Compose Gradle plugin 1.12.2, AboutLibraries plugin 15.3.0) |
| Dynamic/changing versions | Refused everywhere: `failOnDynamicVersions()` + `failOnChangingVersions()` on the buildscript classpath and on every configuration of every project |
| Repositories | `google()`, `mavenCentral()`, `gradlePluginPortal()` only — no `exclusiveContent`, no JitPack (its one subscriber, `com.github.aakira:ExpandableLayout`, was dropped from the graph and the repository with it), no HTTP URLs, no mirrors outside the documented CI one |
| CI actions | All `uses:` in `.github/workflows/*.yml` are 40-hex commit SHAs with the version in a comment — never tags, branches, or `latest` |
| Installs in CI | No `pip install` without `--require-hashes`, no bare `npm install` (lockfile `npm ci` only), no `curl \| bash` / pipe-to-shell |
| Locale/vault release checks | `test_app_security_invariants.py` additionally pins the runtime invariants (no debuggable builds, no `<service>`/`<provider>`, platform backup off) — see [vault security hardening](vault-security-hardening.md) |

The guard also forbids the historically tempting "fixes": widening a version range back, adding a
mirror without recording it here, or letting an unpinned action back in.

## What still needs a networked host (the one open gap)

**Gradle does not verify artifact bytes at build time in this checkout.** There is no
`gradle/verification-metadata.xml`. The version pins above freeze *which* artifacts resolve; only
dependency-verification metadata freezes *their bytes* and (with PGP) *their provenance*. Generating
it is a one-time, networked operation that cannot be run from this workspace, because the sandbox
cannot reach `dl.google.com` or `repo.maven.apache.org`:

```bash
# on a networked host, from the repository root:
./gradlew --write-verification-metadata sha256,pgp help
# → gradle/verification-metadata.xml is written (hundreds of entries, mostly transitive)
git add gradle/verification-metadata.xml && git commit
# every build from then on fails closed if any resolved artifact's SHA-256/PGP differs
```

Notes, in the order they will bite:

* `sha256` pins bytes; `pgp` additionally pins provenance but needs keyservers reachable
  (`keyserver.ubuntu.com` or `keys.openpgp.org`) and will print entries it cannot verify — for a
  first generation, use `--write-verification-metadata sha256,pgp` and expect a review pass. A
  sha256-only file still defeats artifact swapping and is a legitimate fallback if keyservers are
  unreachable; record that it was the fallback in the commit message.
* If verification fails on the first build after committing the metadata, **do not** "fix" it by
  deleting lines. A line that fails is either a corrupted cache (clear it) or an artifact that
  changed underneath you (stop, investigate, and if it is upstream republishing, decide with it
  visible rather than trust it silently).
* `--refresh-dependencies` after enabling verification is the cheap smoke test.

Nothing in this gap was papered over by hand: checksums are not fabricated in this repository, and
no verification file exists that was not produced by Gradle itself.

## Provenance beyond pins

`./gradlew writeDependencyInventory` (task in `gradle/dependency-inventory.gradle`, applied at the
root build) records the full resolved graph of `:app`, `:core` and `:desktop` plus the SHA-256 of
every external artifact into `build/reports/dependency-inventory.txt`. `scripts/verify_reproducible_build.sh`
uses it to compare two independent unsigned-release builds (artifacts and inventory must match), and
`scripts/packaging/verify-desktop-build.sh` captures it for the desktop. Keep both comparisons part
of release verification; they catch runner-image and mirror drift that static pins cannot see.

Archive reproducibility is configured at the root (`preserveFileTimestamps = false`,
`reproducibleFileOrder = true`). Signing is v1 + v4 (`app/build.gradle`); see
[signed release APKs](release-signing.md).

## The CI mirror, stated plainly

`android.yml` passes `--init-script gradle/ci-maven-mirror.init.gradle`. That script rewrites
`repo.maven.apache.org`/`repo1.maven.org` (and only those) to Google's Maven Central mirror,
`https://maven-central.storage-download.googleapis.com/maven2/`, before settings/plugin resolution.
It exists because CI transfers from Central time out; it does not bypass TLS, checksums or
signature checks (there are none to bypass — Gradle verifies nothing by default here, see the open
gap), and it is strictly opt-in: a build without the flag uses Central directly. The trust decision
is Google-as-mirror versus Central-direct, it is the same bytes Google serves for its own builds,
and it is reversible by dropping the flag. Any other mirror is a new hole in this table until
someone records it here.

## Ecosystems with nothing to pin (and why that stays true)

* **Python:** the test suite uses the standard library plus PyYAML only; there is no
  `requirements.txt`, no lockfile, and no `pip install` anywhere in CI. PyYAML-gated tests skip when
  it is absent. Nothing to pin; `test_supply_chain.py` fails if an unhashed install appears.
* **npm/Node:** no `package.json` anywhere in the tree; no Node tooling in CI. Nothing to pin.
* **SwiftPM:** `ios/Package.swift` declares no external dependencies (the kit's only packages are
  in-tree targets). Nothing to pin. If a dependency is ever added, pin it by tag **and** add the
  binary's checksum where the manifest allows, and revisit this file.
* **Docker:** no Dockerfile, no image references. Nothing to pin.

## What is deliberately not claimed

* A pinned dependency had a vulnerability is discovered by *advisory* tooling, not by pinning;
  dependency review belongs to the release checklist, not to this file.
* This file does not prove the release APK a user installs is bit-identical to a build from this
  tree — [signed release APKs](release-signing.md) covers what signing proves; reproducible-build
  comparison covers the rest, and it must be run on an equipped host.
* CI action SHAs defend against retagged actions, not against maintainer-account compromise; the
  comment beside each SHA records the intended version for review.
