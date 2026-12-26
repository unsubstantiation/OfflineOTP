"""Behavioral checks for the Linux desktop-entry installer shipped in app images."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
INSTALLER = ROOT / "scripts/packaging/install-desktop-entry.sh"


@unittest.skipIf(os.name != "posix", "the shipped installer requires a POSIX shell")
class LinuxDesktopEntryInstallerTest(unittest.TestCase):

    def make_app(self, root: Path, name: str = "OfflineOTP with spaces") -> Path:
        app = root / name
        (app / "bin").mkdir(parents=True)
        launcher = app / "bin/OfflineOTP"
        launcher.write_text("#!/bin/sh\nexit 0\n", encoding="utf-8")
        launcher.chmod(0o755)
        (app / "offlineotp.png").write_bytes(b"\x89PNG\r\n\x1a\ntest-icon")
        installer = app / INSTALLER.name
        shutil.copy2(INSTALLER, installer)
        installer.chmod(0o755)
        return app

    def run_installer(self, app: Path, root: Path, data_home: Path):
        environment = os.environ.copy()
        environment["XDG_DATA_HOME"] = str(data_home)
        environment["HOME"] = str(root / "home")
        return subprocess.run(
            [str(app / INSTALLER.name)], cwd=root, env=environment,
            text=True, capture_output=True, check=False,
        )

    def test_installs_folder_and_user_entries_and_copies_the_icon(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            app = self.make_app(root)
            data_home = root / "xdg data"
            result = self.run_installer(app, root, data_home)
            self.assertEqual(0, result.returncode, result.stderr)

            folder_entry = app / "OfflineOTP.desktop"
            user_entry = data_home / "applications/OfflineOTP.desktop"
            themed_icon = data_home / "icons/hicolor/256x256/apps/offlineotp.png"
            self.assertTrue(folder_entry.is_file())
            self.assertTrue(user_entry.is_file())
            self.assertEqual((app / "offlineotp.png").read_bytes(), themed_icon.read_bytes())

            folder_text = folder_entry.read_text(encoding="utf-8")
            user_text = user_entry.read_text(encoding="utf-8")
            self.assertIn(f'Exec="{app}/bin/OfflineOTP"', folder_text)
            self.assertIn(f'Exec="{app}/bin/OfflineOTP"', user_text)
            self.assertIn(f"Icon={app}/offlineotp.png", folder_text)
            self.assertIn(f"Icon={app}/offlineotp.png", user_text)
            self.assertIn("Type=Application\n", user_text)
            self.assertIn("Terminal=false\n", user_text)

            # Installation is repeatable after a rebuild or a moved extraction.
            first = user_entry.read_bytes()
            result = self.run_installer(app, root, data_home)
            self.assertEqual(0, result.returncode, result.stderr)
            self.assertEqual(first, user_entry.read_bytes())

    def test_escapes_desktop_exec_metacharacters(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            app = self.make_app(root, 'OfflineOTP $cash `tick` "quote" \\folder %f')
            result = self.run_installer(app, root, root / "xdg")
            self.assertEqual(0, result.returncode, result.stderr)
            text = (app / "OfflineOTP.desktop").read_text(encoding="utf-8")
            self.assertIn(r"\$cash", text)
            self.assertIn(r"\`tick\`", text)
            self.assertIn(r'\"quote\"', text)
            self.assertIn("%%f", text)
            self.assertIn(r"\\\\folder", text)

    def test_missing_launcher_is_refused_without_a_partial_entry(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            app = self.make_app(root)
            (app / "bin/OfflineOTP").unlink()
            result = self.run_installer(app, root, root / "xdg")
            self.assertNotEqual(0, result.returncode)
            self.assertIn("missing or not executable", result.stderr)
            self.assertFalse((app / "OfflineOTP.desktop").exists())
            self.assertFalse((root / "xdg/applications/OfflineOTP.desktop").exists())


if __name__ == "__main__":
    unittest.main()
