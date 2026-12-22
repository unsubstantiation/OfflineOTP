"""Keep high-value cross-host decisions shared and Android flavors on one UI path."""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


class MainVaultBoundaryTest(unittest.TestCase):
    def test_empty_state_kind_is_decided_by_the_common_contract(self):
        policy = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortablePresentation.kt"
        portable_state = policy.read_text(encoding="utf-8")
        jvm_projection = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                         "VaultProjection.kt").read_text(encoding="utf-8")
        self.assertIn("fun vaultEmptyStateKind(", portable_state)
        self.assertIn("get() = vaultEmptyStateKind(", portable_state)
        for state in ("VAULT", "FILTERED", "CATEGORY"):
            self.assertIn(f"VaultEmptyStateKind.{state}", portable_state)
            self.assertIn(f"VaultEmptyStateKind.{state}", jvm_projection)
        self.assertIn("vaultEmptyStateKind(", jvm_projection)

    def test_play_and_fdroid_have_no_parallel_vault_ui_or_resource_trees(self):
        expected = {Path("kotlin/com/fairuniversal/offlineotp/Utilities/AboutFlavorLinks.kt")}
        for flavor in ("play", "fdroid"):
            root = ROOT / "app/src" / flavor
            files = {path.relative_to(root) for path in root.rglob("*") if path.is_file()}
            self.assertEqual(expected, files, f"{flavor} should vary only its flavor-specific links")
            self.assertFalse((root / "res").exists(), f"{flavor} must not fork shared UI resources")


class SecondaryPageShellBoundaryTest(unittest.TestCase):
    def test_android_keeps_native_activity_shell_around_shared_page_body(self):
        route = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/"
                 "MainActivityVaultView.kt").read_text(encoding="utf-8")
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/"
                    "SettingsActivity.kt").read_text(encoding="utf-8")
        backup = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/"
                  "BackupActivity.kt").read_text(encoding="utf-8")
        self.assertIn("startActivityForResult(launch, request)", route)
        for activity in (settings, backup):
            self.assertIn("VaultPageComposeView(", activity)
            self.assertIn("setContentView(overview)", activity)

        # Desktop/iOS keep those route bodies inside their own composition. This is an intentional
        # host-owned shell difference; the shared page body and route identities remain authoritative.
        workspace = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                     "VaultWorkspace.kt").read_text(encoding="utf-8")
        portable = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                    "SharedPortableSurface.kt").read_text(encoding="utf-8")
        self.assertIn("VaultSecondaryPageContent(", workspace)
        self.assertIn("VaultWorkspacePage(", portable)
        self.assertIn("VaultRoute.SETTINGS", route)
        self.assertIn("VaultRoute.BACKUPS", route)


if __name__ == "__main__":
    unittest.main()
