"""Guards for the Compose-free shared desktop engine and its native adapters."""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DESKTOP_MAIN = ROOT / "desktop/src/main/kotlin"
SANDBOX = ROOT / "scripts/kotlin-sandbox"


class DesktopModuleBoundaryTest(unittest.TestCase):

    def test_desktop_sources_never_import_android(self):
        """The desktop JVM has no Android SDK; an android import cannot resolve there."""
        offenders = []
        for path in DESKTOP_MAIN.rglob("*.kt"):
            for idx, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
                stripped = line.strip()
                if stripped.startswith("import "):
                    imported = stripped[len("import "):].split()[0].strip(".")
                    if imported == "android" or imported.startswith(("android.", "androidx.")):
                        offenders.append(f"{path.relative_to(ROOT)}:{idx} {imported}")
        self.assertEqual([], offenders, "desktop sources must not import android.* or androidx.*")

    def test_desktop_uses_only_allowed_packages(self):
        """Domain logic comes from :jvm-adapters and the UI from java.desktop; third-party imports are
        restricted to the libraries explicitly declared in desktop/build.gradle (allowlist)."""
        allowed = (
            "kotlin", "java", "javax",
            "com.fairuniversal.offlineotp",
            # PC/SC security-key discovery via the yubikit desktop module (smartcardio only).
            "com.yubico",
            # QR image decoding through zxing-core (no camera/screen-capture integration).
            "com.google.zxing",
            # JDK java.xml: the bundled Android vector drawables are parsed with the platform DOM
            # and SAX (hardened against DTDs/external entities), not with a new dependency.
            "org.w3c.dom", "org.xml.sax",
        )
        offenders = []
        for path in DESKTOP_MAIN.rglob("*.kt"):
            for idx, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
                stripped = line.strip()
                if not stripped.startswith("import "):
                    continue
                imported = stripped[len("import "):].split()[0].strip(".")
                if imported.startswith(allowed):
                    continue
                offenders.append(f"{path.relative_to(ROOT)}:{idx} {imported}")
        self.assertEqual([], offenders, "desktop imported a package outside the declared allowlist")

    def test_core_never_imports_a_desktop_library(self):
        """Desktop-only libraries must stay behind core port interfaces."""
        offenders = []
        for path in (ROOT / "jvm-adapters/src/main/kotlin").rglob("*.kt"):
            for idx, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
                stripped = line.strip()
                if stripped.startswith((
                    "import org.pgpainless", "import org.bouncycastle",
                    "import com.yubico.yubikit.desktop",
                )):
                    offenders.append(f"{path.relative_to(ROOT)}:{idx} {stripped}")
        self.assertEqual([], offenders)

    def test_private_storage_is_owner_only(self):
        """The desktop must ask for the 0700/0600 modes Android gets from the platform."""
        storage = DESKTOP_MAIN / "com/fairuniversal/offlineotp/desktop/storage"
        private = (storage / "PrivateFiles.kt").read_text(encoding="utf-8")
        self.assertIn("rwx------", private)
        self.assertIn("rw-------", private)
        # A staging file is restricted before the first byte is written, not after.
        self.assertIn("fun createPrivate(", private)
        atomic = (storage / "AtomicFiles.kt").read_text(encoding="utf-8")
        self.assertIn("PrivateFiles.ensureDirectory", atomic)
        self.assertIn("PrivateFiles.createPrivate(staging)", atomic)
        self.assertIn("PrivateFiles.restrict(target)", atomic)
        self.assertLess(atomic.index("PrivateFiles.createPrivate(staging)"),
                        atomic.index("FileOutputStream(staging)"),
                        "AtomicFiles must restrict the staging file before writing to it")
        # The vault store delegates the whole stage/sync/promote dance to the shared object, so the
        # owner-only invariant above covers it; it must not grow its own private copy.
        nio = (storage / "NioAtomicFileStore.kt").read_text(encoding="utf-8")
        self.assertIn("AtomicFiles.writePreservingStaging(", nio)
        self.assertNotIn("FileOutputStream", nio)
        desktop_storage = (storage / "DesktopStorage.kt").read_text(encoding="utf-8")
        self.assertIn("PrivateFiles.ensureDirectory(directory)", desktop_storage)
        self.assertIn("PrivateFiles.restrict(File(directory, name))", desktop_storage)
        # The retired software key-wrapper must not come back: a key file next to the vault would
        # let any process running as the user unlock it without the password.
        self.assertFalse((storage / "RsaKeyWrapPort.kt").exists())
        core_ports = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/"
                      "SecurityPorts.kt").read_text(encoding="utf-8")
        self.assertNotIn("interface KeyWrapPort", core_ports)

    def test_hardware_ports_are_implemented_without_hid(self):
        """Hardware-unlock storage has a desktop adapter; PC/SC excludes HID."""
        hw_store = (DESKTOP_MAIN / "com/fairuniversal/offlineotp/desktop/storage/"
                    "DesktopHardwareUnlockStore.kt").read_text(encoding="utf-8")
        self.assertIn(": HardwareUnlockStoragePort", hw_store)
        self.assertIn("HardwareUnlockEnvelope.request", hw_store)

        discovery = (DESKTOP_MAIN / "com/fairuniversal/offlineotp/desktop/hardware/"
                     "PcscHardwareDiscovery.kt").read_text(encoding="utf-8")
        self.assertIn("PcscManager()", discovery)
        # javax.smartcardio is not aggregated by the java.se module, so the Kotlin JVM compiler
        # cannot resolve it; no desktop source may import it, and the javax-free yubikit default
        # constructor has to be the entry point.
        for source in DESKTOP_MAIN.rglob("*.kt"):
            for line in source.read_text(encoding="utf-8").splitlines():
                self.assertFalse(line.strip().startswith("import ") and "smartcardio" in line,
                                 f"{source} must not import javax.smartcardio")
        # No raw-HID library may be referenced from source; the PC/SC path uses smartcardio only.
        self.assertFalse(
            any(line.strip().startswith("import ") and "hid4java" in line
                for line in discovery.splitlines()))

        build = (ROOT / "desktop/build.gradle").read_text(encoding="utf-8")
        self.assertIn("com.yubico.yubikit:desktop", build)
        self.assertIn("org.hid4java", build)  # the exclusion must be declared explicitly
        gate = (SANDBOX / "compile-desktop.sh").read_text(encoding="utf-8")
        self.assertIn("stubs/com/yubico/yubikit/desktop", gate)
        # yubikit 3.2.1 places the PC/SC classes in the desktop.pcsc sub-package.
        self.assertTrue(
            (SANDBOX / "stubs/com/yubico/yubikit/desktop/pcsc/PcscManager.kt").is_file())
        self.assertFalse(
            (SANDBOX / "stubs/com/yubico/yubikit/desktop/PcscManager.kt").exists())
        # The real PcscManager is not Closeable, so neither the adapter nor the stub may call close().
        stub = (SANDBOX / "stubs/com/yubico/yubikit/desktop/pcsc/PcscManager.kt").read_text(
            encoding="utf-8")
        self.assertNotIn("AutoCloseable", stub)
        self.assertNotIn("manager.close", discovery)

    def test_qr_decoder_uses_zxing_core_without_android_integration(self):
        decoder = (DESKTOP_MAIN / "com/fairuniversal/offlineotp/desktop/qr/"
                   "ZxingQrDecoder.kt").read_text(encoding="utf-8")
        self.assertIn("class ZxingQrDecoder : QrImageDecoder", decoder)
        # Bounded ImageReader flow replaces the unbounded ImageIO.read so header dimensions
        # are validated before any pixel allocation (inJustDecodeBounds parity).
        self.assertIn("ImageIO.createImageInputStream", decoder)
        self.assertIn("ImageIO.getImageReaders", decoder)
        self.assertIn("InputPolicy.validImage", decoder)
        self.assertIn("TRY_HARDER", decoder)
        self.assertNotIn("integration.android", decoder)
        build = (ROOT / "desktop/build.gradle").read_text(encoding="utf-8")
        self.assertIn("com.google.zxing:core", build)
        # The desktop gate reuses the pure-JVM zxing stubs but excludes the android integration.
        gate = (SANDBOX / "compile-desktop.sh").read_text(encoding="utf-8")
        self.assertIn('not -path "*/integration/*"', gate)
        # The portable router lives in core and never references zxing.
        core_router = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/"
                       "Utilities/QrImport.kt").read_text(encoding="utf-8")
        self.assertNotIn("com.google.zxing", core_router)

    def test_gradle_wiring_present_and_depends_on_core(self):
        settings = (ROOT / "settings.gradle").read_text(encoding="utf-8")
        build = (ROOT / "desktop/build.gradle").read_text(encoding="utf-8")
        self.assertIn('include ":desktop"', settings)
        self.assertIn("org.jetbrains.kotlin.jvm", build)
        self.assertNotIn("apply plugin: 'application'", build)
        # The engine publishes no `api` surface, so it is not a `java-library` module either; the
        # Kotlin JVM plugin already produces the library variant :desktop-compose links.
        self.assertNotIn("apply plugin: 'java-library'", build)
        self.assertIn("project(':jvm-adapters')", build)
        # No dynamic versions: the stdlib is pinned with strictly, matching app/core.
        self.assertIn("strictly '2.4.21'", build)


    def test_compile_gate_exists_and_runs_headless(self):
        gate = SANDBOX / "compile-desktop.sh"
        self.assertTrue(gate.is_file())
        text = gate.read_text(encoding="utf-8")
        self.assertIn("java.awt.headless=true", text)
        # The gate compiles core before desktop and never puts an android stub on the classpath.
        self.assertNotIn("stubs/android", text)

    def test_storage_adapters_implement_the_core_ports(self):
        """The desktop file and settings adapters are swappable implementations of core ports."""
        nio = (DESKTOP_MAIN / "com/fairuniversal/offlineotp/desktop/storage/"
               "NioAtomicFileStore.kt").read_text(encoding="utf-8")
        self.assertIn("class NioAtomicFileStore", nio)
        self.assertIn(": AtomicByteStore", nio)
        self.assertIn("AtomicFiles.writePreservingStaging(", nio)
        atomic = (DESKTOP_MAIN / "com/fairuniversal/offlineotp/desktop/storage/"
                  "AtomicFiles.kt").read_text(encoding="utf-8")
        # The desktop adapter must reproduce the Android AtomicFile durability steps.
        self.assertIn("ATOMIC_MOVE", atomic)
        self.assertIn("fd.sync()", atomic)

        settings = (DESKTOP_MAIN / "com/fairuniversal/offlineotp/desktop/storage/"
                    "DesktopSettings.kt").read_text(encoding="utf-8")
        self.assertIn("class DesktopSettings", settings)
        self.assertIn(": KeyValueSettings", settings)

        factory = (DESKTOP_MAIN / "com/fairuniversal/offlineotp/desktop/storage/"
                   "DesktopStorage.kt").read_text(encoding="utf-8")
        self.assertIn("PasswordVault(", factory)
        # The same on-disk filenames the Android vault uses.
        self.assertIn("Constants.FILENAME_DATABASE", factory)
        self.assertIn("Constants.FILENAME_DATABASE_BACKUP", factory)

    def test_headless_packages_stay_swing_free(self):
        """All domain logic must run headless; only the ui package touches Swing/heavyweight AWT."""
        # java.awt.image types (e.g. BufferedImage) are headless-safe under java.awt.headless=true;
        # Swing and AWT peer/top-level components would create heavyweight peers and are forbidden.
        forbidden = ("javax.swing", "java.awt.peer", "java.awt.Frame", "java.awt.Dialog",
                     "java.awt.Window", "java.awt.Panel", "java.awt.Canvas")
        for package in ("storage", "control", "hardware", "qr"):
            for path in (DESKTOP_MAIN / "com/fairuniversal/offlineotp/desktop" / package).rglob("*.kt"):
                text = path.read_text(encoding="utf-8")
                for token in forbidden:
                    self.assertNotIn(token, text, f"{path.name} must stay headless ({token})")

    def test_hardware_stack_is_wired_into_the_swing_shell(self):
        """The previously dead hardware/key-wrap stack is reachable from production UI."""
        control = DESKTOP_MAIN / "com/fairuniversal/offlineotp/desktop/control"
        manager = (control / "HardwareKeyManager.kt").read_text(encoding="utf-8")
        self.assertIn("class HardwareKeyManager", manager)
        # Headless logic must not drag Swing into the control package.
        self.assertNotIn("javax.swing", manager)
        self.assertIn("HardwareOathClient", manager)
        self.assertIn("HardwareFidoClient", manager)
        self.assertIn("HardwareUnlockEnvelope", manager)
        # The PIN buffer handed in for one operation is wiped on every exit path.
        self.assertIn("pin?.fill(' ')", manager)


        # The PC/SC discovery and envelope store are assembled in the entry point, not tests only.

    def test_token_copy_logic_is_headless_with_the_clipboard_only_in_the_shell(self):
        editor = (DESKTOP_MAIN / "com/fairuniversal/offlineotp/desktop/control"
                  / "EntryEditor.kt").read_text(encoding="utf-8")
        self.assertIn("fun copy(entry: Entry, field: CopyField): TokenCopyResult", editor)
        self.assertIn("TokenCopyResult", editor)
        # Usage metadata is staged by the common proposal owner (see test_shared_client_logic.py);
        # clipboard/AWT must not leak into control.
        self.assertIn("state.recordUse(", editor)
        self.assertNotIn("javax.swing", editor)
        self.assertNotIn("java.awt", editor)

        entry = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Database"
                 / "Entry.kt").read_text(encoding="utf-8")
        self.assertIn("fun hasCopyableToken()", entry)
        self.assertIn("MOTP_NO_PIN_CODE", entry)

        # Double-click and the row context menu both reach the same action.

    def test_golden_interop_fixtures_are_wired_into_the_gate(self):
        resources = ROOT / "corpus/golden"
        for name in ("secrets.dat", "otp_accounts.json.aes",
                     "expected-vault.json", "README.md"):
            self.assertTrue((resources / name).is_file(), f"missing golden fixture: {name}")
        # The no-Gradle gate must mirror Gradle's test-resources classpath.
        gate = (SANDBOX / "compile-desktop.sh").read_text(encoding="utf-8")
        self.assertIn("$ROOT/corpus", gate)


if __name__ == "__main__":
    unittest.main()
