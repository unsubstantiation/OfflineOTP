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

## The simple hash path (sha256 only), and the one remaining gap

**Decision (2026-12-10): simple sha256 checking is the chosen mechanism for artifact bytes.** No PGP
ceremony, no keyserver fetches, no new CI machinery, no per-build flags. Gradle applies
`gradle/verification-metadata.xml` to every build automatically once the file is committed — there is
nothing to wire into the workflows and nothing to remember to enable. The gap below is only that the
file does not exist yet; it needs one networked run to generate, and this workspace cannot reach
`dl.google.com`, `repo.maven.apache.org` or `services.gradle.org` (verified 2026-12-10 — the wrapper
itself cannot download the distribution from here, SSL reset).

How to close it, on any networked host, from the repository root:

```bash
# One command. `writeDependencyInventory` (already in the root build) resolves the complete set of
# classpaths — every variant's compile/runtime, the instrumented-test classpaths, all JVM-shaped
# modules (including their test classpaths and Kotlin tooling), and the root buildscript classpath —
# so passing it to --write-verification-metadata records every artifact a build can fetch.
./gradlew --write-verification-metadata sha256 writeDependencyInventory
# -> gradle/verification-metadata.xml is written (hundreds of <sha256> entries, mostly transitive)
git add gradle/verification-metadata.xml && git commit
```

That is the whole mechanism. Points to keep in view, in the order they will bite:

* **Coverage.** The file is complete for the futures a build can have. The inventory covers:
  `:app` fdroid/play × debug/release compile+runtime; the same variants' AndroidTest
  compile/runtime (added 2026-12-10 to cover the compose-validation lane); the eight JVM-shaped
  modules' `*CompileClasspath`/`*RuntimeClasspath` including tests, their Kotlin compiler and
  build-tools classpaths, and the root buildscript classpath. If a future module or variant is
  added, it must be added to `gradle/dependency-inventory.gradle` in the same change, or the
  inventory guard and the verification bootstrap both miss it.
* **What it proves.** The bytes Gradle resolves from then on are the bytes this file pins. A
  swapped/poisoned artifact served by a repository, a mirror (the CI Central mirror included) or a
  cache detour changes bytes and fails the build — including for `ci-maven-mirror.init.gradle`,
  which stops mattering for artifact integrity the moment this file lands (trusting Google's mirror
  becomes trusting TLS + a hash, not trusting content).
* **What it does not prove.** A hash of a malicious artifact is still that artifact's hash. If the
  publisher's build was already compromised before the pin was taken, every build faithfully
  reproduces it. Compromise of signing keys, publishers and runners is out of scope for sha256; the
  threat-model section above is the honest boundary. Advisory review (a dependency refresh checklist)
  is the human half and stays manual.
* **PGP is deliberately not the default.** It pins provenance, needs reachable keyservers and a
  review pass over entries that cannot verify, and buys protection only against republishing by
  someone without the publisher's key. If a future decision adds it, it is an addition to — never a
  replacement for — the sha256 entries, and the generation command gains `,pgp`.
* **Failure playbook.** If verification fails on the first build after committing the metadata,
  **do not** "fix" it by deleting lines. A failing line is either a corrupted cache (clear it) or an
  artifact that changed underneath you (stop, investigate; if upstream republished, take that
  decision with the change visible, deliberately, in a reviewed commit that rewrites those exact
  entries — never silently).
* **Smoke test.** `./gradlew --refresh-dependencies help` on the host after committing confirms the
  file is applied and consistent.

Nothing in this gap was papered over by hand: no checksums in this repository are hand-written, and
no `verification-metadata.xml` exists at the time of writing. The guard `test_supply_chain.py` fails
if a placeholder ever appears (empty file, or a file without `<sha256>` entries).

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
