"""The MainActivity host, after the wiring split.

`MainActivity.kt` was ~3,000 lines of class body. The dialog wiring, the import/export
workflows and the shared vault-view creation now live in three sibling extension files in
the same package: `MainActivityDialogs.kt`, `MainActivityImportExport.kt` and
`MainActivityVaultView.kt`. The host's text is the union; guards that pin what the host does
should read `read_main_activity()` rather than any single file.
"""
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
