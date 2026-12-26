# Desktop packaging

Compose is the only desktop UI. `:desktop` supplies JVM engine/AWT services;
`:desktop-compose` supplies the launcher and app image.

## Outputs and requirements

Use a **full JDK 25** with `jpackage`, Python 3 and the Android SDK required by root
Gradle configuration (JDK 25 because the Windows Hello provider uses the Foreign
Function API, final in JDK 22; the bytecode target stays Java 11). Dependencies resolve
from configured repositories; no Rust/OpenPGP build is required.

```sh
./gradlew --no-daemon :desktop-compose:distZip
./gradlew --no-daemon :desktop-compose:packageDesktop
```

- `distZip`/`installDist`: launcher scripts and dependency jars, with host-specific
  Compose/Skiko native artifacts. Not a universal distribution.
- `packageDesktop`: portable **app-image**, not a `.msi`, `.deb`, `.rpm` or `.pkg`
  installer. Build on the target OS. The task has no generic `--type` override.
- macOS output: `desktop-compose/build/release/OfflineOTP.app`. CI verifies/ad-hoc
  signs it; it is not Developer ID signed or notarized. OS security policy may
  require explicit user approval or proper distribution signing after download.

The Windows/Debian workflows produce x86-64 images; macOS produces ARM64. They
upload artifacts, not GitHub releases. Each desktop ZIP and its `SHA256SUMS.txt` are direct downloads, without an outer
artifact archive. Debian extraction must preserve executable bits and symlinks.

## Fresh install failures

`Failed to launch JVM` is a generic jpackage launcher error: it can indicate runtime loading
failure **or an exception after application code starts**. Do not assume it is environmental.
On Windows, enable launcher diagnostics in PowerShell before starting the extracted app:

```powershell
$env:JPACKAGE_DEBUG = "true"
.\OfflineOTP.exe 2>&1 | Tee-Object launch-debug.txt
```

A Java stack trace means the JVM started; inspect its deepest `Caused by` entry first.
For example, an empty `FontFamily()` in the shared theme caused an application initializer
exception that was followed by this same launcher dialog. A separate Java installation
is not required by the bundled image.

Other possible causes to investigate:

- **Truncated or damaged download.** Verify the archive against `SHA256SUMS.txt` before
  extracting; a missing or mismatched `runtime/bin/server/jvm.dll` (Windows),
  `runtime/lib/server/libjvm.so` (Linux) or the `Contents/runtime/` tree (macOS)
  reproduces exactly this dialog. Re-download on mismatch.
- **Partial or in-archive launch.** Extract the whole archive first; do not run
  `OfflineOTP.exe`/`OfflineOTP`/`OfflineOTP.app` from inside the zip, and do not copy
  individual files out of it. The launcher resolves `runtime/` relative to itself.
- **Wrong architecture.** Windows and Debian artifacts are x86-64; the macOS artifact is
  arm64. An x64 image on Windows/ARM under emulation, or the wrong zip on Apple Silicon,
  may have compatibility problems; confirm the actual failure in diagnostics.
- **Read-only or unwritable program folder.** The app keeps its vault in a `data/` folder
  next to the launcher by design and fails explicitly when it cannot create or write it.
  Point it elsewhere with `OFFLINEOTP_HOME=<writable folder>` or
  `-Dofflineotp.home=<folder>`; do not install under `C:\Program Files\…` or `/opt` as a
  non-root user without that variable. (This failure appears as an exception inside the
  JVM, and may also be followed by a generic launcher dialog.)
- **macOS Gatekeeper.** The bundle is ad-hoc signed, not Developer ID signed or notarized.
  A fresh install is blocked until the user approves it (right-click → Open, or
  `xattr -dr com.apple.quarantine /path/to/OfflineOTP.app`). Expect "cannot be opened" or
  a damaged-bundle message, not the launcher dialog, on this path.
- **Linux without desktop libraries.** A machine with no X11/GL/fontconfig libraries
  (minimal Debian/Ubuntu, headless-ish boxes) starts the JVM and then fails inside it.
  The CI image installs these libraries before building; a target machine without them
  needs the equivalent: `libgl1 libegl1 libxrandr2 libx11-6 libxext6 libxrender1 libxtst6
  libxi6 libfreetype6 libfontconfig1 libasound2 libpcsclite1` (PC/SC is only needed for
  hardware-key unlock). Every Debian 13/Ubuntu 24.04 desktop already ships them.
- **Antivirus/controlled-folder access** deleting or quarantining `jvm.dll` or the
  bundled runtime (Windows). Check the quarantine history; re-extract after allow-listing.

If the failure persists after all of the above, collect: the platform and artifact name,
the full text of the error, and the output of launching from a terminal
(`<app>/bin/OfflineOTP` for the Linux image, `<app>.app/Contents/MacOS/OfflineOTP` for
macOS, `OfflineOTP.exe` from `cmd` on Windows) — enable `JPACKAGE_DEBUG` as above on Windows so application exceptions are visible too.

## Icons and native dependencies

`scripts/branding/generate_icons.py` maintains the shared PNG/Windows ICO from
approved artwork. macOS uses `scripts/branding/generate-macos-icon.py` automatically
when packaging; `-PmacIconFile=/path/to/icon.icns` overrides it. A missing override
fails rather than silently using a Java icon. Archive macOS bundles with `ditto`
to preserve required links/metadata.

On Linux, jpackage copies `--icon` to `lib/OfflineOTP.png` but does not create a
`.desktop` entry or register an icon-theme icon. `packageDesktop` therefore also
stages `offlineotp.png`, `README-LINUX.txt` and `install-desktop-entry.sh` at the
app-image root. Run `./install-desktop-entry.sh` from the extracted `OfflineOTP`
folder to show the icon on a folder-local launcher and install the applications-menu
entry for the current user. The installer needs no root access and writes below
`XDG_DATA_HOME` (normally `~/.local/share`); re-run it after moving the folder.

The distribution includes shared domain/UI jars and host-specific Compose/Skiko
artifacts. ZXing and YubiKit retain their respective platform integrations. Unused
OpenPGP libraries, generated bindings and native staging are removed.

## Portable data folder

Desktop data defaults to `data/secrets.dat`, `data/secrets.dat.bck`,
`data/vault.properties` and local convenience-unlock records inside the program
folder. Resolution order: `-Dofflineotp.home`/`OFFLINEOTP_HOME`, packaged launcher,
running jar, then working directory. A read-only location fails explicitly instead
of silently moving the vault to a home directory.

Use a writable folder or an explicit data directory. Move/copy only while the app
is closed. Never let two clients write one vault concurrently; keep a tested backup.
Device-bound convenience grants are not a substitute for the recovery password.

## Reproducibility and checks

Run the desktop reproducibility check on a host with JDK 25 and network access:

```sh
REQUIRE_NATIVE_PACKAGE=1 scripts/packaging/verify-desktop-build.sh
```

It builds `:desktop-compose:distZip` twice from independent source copies and Gradle
homes, with one shared `SOURCE_DATE_EPOCH`, and requires byte-identical archives. With
`REQUIRE_NATIVE_PACKAGE=1`, the check also requires `jpackage` and runs the native
app-image smoke test; without it, a missing `jpackage` only skips that smoke test. It
does not launch the GUI or certify Windows/macOS behavior.

The root Gradle build keeps `writeDependencyInventory` available. It records resolved
graph edges and external artifact hashes in `build/reports/dependency-inventory.txt`;
it is provenance, not a dependency lockfile. `scripts/verify_reproducible_build.sh`
uses the same inventory while comparing independent Android release builds.

`scripts/kotlin-sandbox/compile-desktop.sh` and the Python packaging guards provide
headless/source coverage, not native package execution. `scripts/ci/desktop-ci.sh`
combines those local gates with a real Gradle distribution build.
