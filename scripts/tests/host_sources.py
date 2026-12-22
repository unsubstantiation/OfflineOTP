"""The MainActivity host, after the wiring split.

`MainActivity.kt` was ~3,000 lines of class body. The dialog wiring, the import/export
workflows and the shared vault-view creation now live in three sibling extension files in
the same package: `MainActivityDialogs.kt`, `MainActivityImportExport.kt` and
`MainActivityVaultView.kt`. The host's text is the union; guards that pin what the host does
should read `read_main_activity()` rather than any single file.
"""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
HOST_DIR = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities"

MAIN_ACTIVITY_FILES = (
    "MainActivity.kt",
    "MainActivityDialogs.kt",
    "MainActivityImportExport.kt",
    "MainActivityVaultView.kt",
)


def read_main_activity() -> str:
    return "\n".join((HOST_DIR / name).read_text(encoding="utf-8") for name in MAIN_ACTIVITY_FILES)


def read_portable_surface_chain() -> str:
    """Follow the Apple bridge into the common portable and typed settings dispatchers.

    Use this for feature/wording reachability checks, not to assert source-set ownership;
    ownership guards must read their files separately.
    """
    return "\n".join((ROOT / path).read_text(encoding="utf-8") for path in (
        "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultViewController.kt",
        "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPortableSurface.kt",
        "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SettingsSurface.kt",
        "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PasswordChangeSurface.kt",
        "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EntryEditorSurface.kt",
        "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EmailEditorSurface.kt",
        "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ImportSurface.kt",
        "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/UriImportFlow.kt",
        "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ConfirmationSurface.kt",
        "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/CredentialExportSelection.kt",
        "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PlaintextExportPresentation.kt",
        "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ActionChooserSurface.kt",
        "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EntryActionSurface.kt",
        "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwareSurface.kt",
        "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/TransferSurface.kt",
    ))


PORTABLE = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"


def ios_unavailable_settings_rows() -> set:
    """The settings rows `ComposeVaultHost` draws disabled because the iPhone cannot act on them yet."""
    host = (ROOT / "ios/App/Sources/ComposeVaultHost.swift").read_text(encoding="utf-8")
    assert "unavailable: Self.unavailableSettingsRows" in host, "the host's list no longer reaches the page"
    block = host.split("unavailableSettingsRows: Set<String> = [", 1)[1].split("]", 1)[0]
    return set(re.findall(r'"(\w+)"', block))


def ios_settings_rows() -> set:
    """The settings rows the iPhone offers live.

    Its settings page is built from `SettingsOverviewProjection`, so a row is there when the
    projection emits it, and it is live unless the host lists it as unavailable.
    """
    surfaces = (PORTABLE / "VaultSettingsSurfaces.kt").read_text(encoding="utf-8")
    assert "SettingsOverviewProjection.groups(" in surfaces, "the iPhone's page left the shared projection"
    projection = (PORTABLE / "SettingsOverviewProjection.kt").read_text(encoding="utf-8")
    return set(re.findall(r'items\["(\w+)"\] = PortableToolItem', projection)) - ios_unavailable_settings_rows()
