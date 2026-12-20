"""Every portable symbol belongs to a host, and the host-only sets are stated deliberately.

`ui-contract`'s `portable` package is the shared vocabulary: flows, projections and policies that a
host drives from its own storage and windows. A symbol nobody consumes is a rule that was written
and never wired — the drift this project keeps finding (a shared flow exists, one host adopts it and
the other hand-rolls the same thing). The opposite is fine and is recorded here: a symbol may belong
to *one* host, because the feature is that host's (the desktop picks files from a filesystem it owns;
the iPhone resumes automatic backups through Swift).

So this guard computes, from the sources, which host can reach each symbol — Android, desktop or iOS —
following one hop through the other portable files a symbol names, and then:

  * fails when a symbol reaches no host at all (dead shared code), and
  * fails when the desktop-only or iOS-only set differs from the list recorded below, so a symbol
    that moves between hosts, or a host that stops using one, has to be stated rather than absorbed.

Reachability is textual and one hop wide; it is a statement about wiring, not a proof that a flow is
correctly driven. Nothing here compiles, runs, or looks at a device.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PORTABLE = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"

HOSTS = {
    "android": ["app/src/main", "ui-foundation/src/androidMain", "ui-foundation/src/commonMain",
                "jvm-adapters/src/main"],
    "desktop": ["desktop/src", "desktop-compose/src/main"],
    "ios": ["ui-foundation/src/iosMain", "shared-domain/src/iosMain", "ios/App/Sources"],
}

DEFINITION = re.compile(
    r"^(?:abstract |open |sealed |internal |data |value )*"
    r"(?:class|object|interface|enum class) (\w+)", re.M)
TOKEN = re.compile(r"\b[A-Za-z_]\w*\b")

# Recorded, not derived: the desktop's own things — filesystem pickers, the desktop-only transfer and
# hardware-launch routes, its preferences write recovery, and the iOS/desktop overview snapshot it
# renders. Each is a capability Android answers differently (SAF, intents) rather than a missing wire.
DESKTOP_ONLY = {
    "FilePickerAuthority", "FilePickerFailureStrings", "FilePickerFlow", "FilePickerPresentation",
    "FilePickerPurpose", "FilePickerRequest", "FilePickerStrings",
    "HardwareLaunchNavigation", "HardwareLaunchPort", "HardwareLaunchRoute",
    "PortableVaultOverview",
    "VaultTransferNavigation", "VaultTransferNavigationPort", "VaultTransferRoute",
    "WriteRecoveryDecision", "WriteRecoveryFlow", "WriteRecoveryPort",
}

# The iPhone's, driven from Swift: automatic-backup resume, a file arriving from the document picker,
# and the settings drafts an iPhone editor seeds.
IOS_ONLY = {
    "EditorDraftSeeds",
    "PortableAutomaticBackupResumeConfiguration", "PortableAutomaticBackupResumeContext",
    "PortableAutomaticBackupResumeController", "PortableAutomaticBackupResumeLoad",
    "PortableAutomaticBackupResumePort",
    "PortableFileArrivalCompletion", "PortableFileArrivalContext", "PortableFileArrivalController",
    "PortableFileArrivalPort", "PortableFileArrivalRequest", "PortableFileAutoImport",
    "PortableFileInspection",
    "PreferencesTransferPort", "PreferencesTransferResult", "PreferencesTransferSubmission",
}


def portable_definitions():
    """Symbol name -> the files that declare it."""
    defined = {}
    for path in PORTABLE.glob("*.kt"):
        for name in DEFINITION.findall(path.read_text()):
            defined.setdefault(name, set()).add(path)
    return defined


def host_tokens():
    tokens = {}
    for host, roots in HOSTS.items():
        names = set()
        for root in roots:
            directory = ROOT / root
            if not directory.exists():
                continue
            for path in list(directory.rglob("*.kt")) + list(directory.rglob("*.swift")):
                names.update(TOKEN.findall(path.read_text()))
        tokens[host] = names
    return tokens


def reachable(defined, tokens):
    """The symbols a host can reach, following one hop through the portable files they name."""
    def closure(named):
        seen, frontier = set(), set()
        for name in named:
            frontier |= defined.get(name, set())
        while True:
            new = {path for path in frontier if path not in seen}
            if not new:
                return seen
            seen |= new
            for path in new:
                for name in TOKEN.findall(path.read_text()):
                    frontier |= defined.get(name, set())

    reached = set()
    for host, names in tokens.items():
        files = closure(names & set(defined))
        reached.add(host)
        yield host, {name for name, homes in defined.items() if homes & files}


class PortableSymbolOwnershipTest(unittest.TestCase):
    def test_every_shared_symbol_belongs_to_a_host(self):
        defined = portable_definitions()
        owners = dict(reachable(defined, host_tokens()))
        dead = sorted(name for name in defined if not any(name in owned for owned in owners.values()))
        self.assertEqual([], dead,
                         "shared portable code no host consumes; either wire it or delete it")

    def test_the_host_only_sets_are_the_recorded_ones(self):
        defined = portable_definitions()
        owners = dict(reachable(defined, host_tokens()))
        desktop_only = {n for n in defined
                        if n in owners["desktop"] and n not in owners["android"] and n not in owners["ios"]}
        ios_only = {n for n in defined
                    if n in owners["ios"] and n not in owners["android"] and n not in owners["desktop"]}
        self.assertEqual(sorted(DESKTOP_ONLY), sorted(desktop_only),
                         "the desktop-only set changed: state the move here")
        self.assertEqual(sorted(IOS_ONLY), sorted(ios_only),
                         "the iOS-only set changed: state the move here")

    def test_android_consumes_the_flows_this_row_moved_there(self):
        """The two flows row 3 adopted are reached from the app, not from the other hosts."""
        defined = portable_definitions()
        owners = dict(reachable(defined, host_tokens()))
        for symbol in ("PendingPlaintextExport", "EncryptedBackupExportFlow", "RestorePreviewFlow",
                       "PlaintextExportFlow", "AppearanceFlow", "HardwareOathCommandFlow"):
            self.assertIn(symbol, owners["android"], f"{symbol} is no longer reached from Android")


if __name__ == "__main__":
    unittest.main()
