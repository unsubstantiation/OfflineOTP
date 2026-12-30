"""Guards for the shared Compose Multiplatform UI: the ``:jvm-adapters`` frame layer and ``:ui`` widgets.

The frame layer is the contract between the vault and every renderer, so its boundary is what keeps
the UI shareable. Two kinds of check live here:

* source checks, because a template string, an import or a Gradle line can reintroduce a dependency
  that the compile gates only catch later; and
* wording parity against the Android resources, because the Compose screen, the Swing window and the
  phone must label the same tab the same way, and the Android values are the localised source of
  truth.
"""
import re
import unittest
from pathlib import Path
from xml.etree import ElementTree as ET
from host_sources import read_main_activity

from host_sources import read_portable_surface_chain

ROOT = Path(__file__).resolve().parents[2]
ADAPTER_MAIN = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui"
CONTRACT_MAIN = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui"
MODEL_MAIN = ADAPTER_MAIN  # the JVM engine-to-presentation adapters; the portable frame values live in CONTRACT_MAIN
MODEL_TEST = ROOT / "jvm-adapters/src/test/kotlin/com/fairuniversal/offlineotp/ui"
UI_MAIN = ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui"
UI_FOUNDATION = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui"
UI_ANDROID = ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui"
COMPOSE_HOST = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose"
SANDBOX = ROOT / "scripts/kotlin-sandbox"
COMPOSE_STUBS = SANDBOX / "stubs-compose"
ANDROID_STRINGS = ROOT / "app/src/main/res/values/strings_main.xml"

# Frame/model files: no Compose, no platform, testable on a plain JVM. The portable values live in
# :ui-contract; the JVM engine-coupled adapters live in :jvm-adapters.
FRAME_FILES = {
    "vault/VaultUiState.kt": ADAPTER_MAIN,
    "vault/VaultStrings.kt": ADAPTER_MAIN,
    "vault/VaultActions.kt": ADAPTER_MAIN,
    "vault/VaultProjection.kt": ADAPTER_MAIN,
    "vault/VaultCards.kt": ADAPTER_MAIN,
    "vault/VaultPresenter.kt": ADAPTER_MAIN,
    "vault/VaultFrameHost.kt": ADAPTER_MAIN,
    "vault/TokenDisplay.kt": CONTRACT_MAIN,
    "vault/VaultCardState.kt": CONTRACT_MAIN,
    "vault/VaultDialogs.kt": CONTRACT_MAIN,
    "vault/VaultClock.kt": CONTRACT_MAIN,
}

HOST_PACKAGES = (
    "com.fairuniversal.offlineotp.desktop",
    "com.fairuniversal.offlineotp.Activities",
    "com.fairuniversal.offlineotp.Tasks",
    "com.fairuniversal.offlineotp.Fragments",
    "com.fairuniversal.offlineotp.Dialogs",
    "com.fairuniversal.offlineotp.Preferences",
)


def kotlin_files(directory):
    return sorted(directory.rglob("*.kt"))


def imports(path):
    found = []
    for number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        stripped = line.strip()
        if stripped.startswith("import "):
            found.append((number, stripped[len("import "):].split()[0].strip(".")))
    return found


def android_strings():
    root = ET.parse(ANDROID_STRINGS).getroot()
    return {element.get("name"): "".join(element.itertext()) for element in root.findall("string")}


def kotlin_label_map(constant_function):
    """The `case -> label` pairs inside one `when` in VaultStrings.kt, labels resolved.

    The tab and sort labels became catalogue fields so a host can translate them: the `when` now
    answers `-> categoryOtp` and the wording is `val categoryOtp = "OTP"`, which the Android mapper
    points at `tab_otp`. Resolving the field keeps these parity checks about the text the user sees.
    """
    source = (MODEL_MAIN / "vault/VaultStrings.kt").read_text(encoding="utf-8")
    start = source.index(f"fun {constant_function}(")
    body = source[start:]
    body = body[:body.index("\n    }")]
    defaults = dict(re.findall(r'val (\w+): String = "([^"]*)"', source))
    pairs = re.findall(r"(\w+)\s*->\s*(?:\"([^\"]*)\"|(\w+))", body)
    return {key: (literal or defaults[field]) for key, literal, field in pairs}


# Chunk 9: assertions follow adapters into the sole portable card/list renderer.
def card_render_chain():
    return "\n".join((ROOT / path).read_text() for path in (
        "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultCardPresentation.kt",
        "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCardPresentation.kt",
        "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardCommandProjection.kt",
        "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/CardCommandStrings.kt",
        "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardRenderProjection.kt",
        "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardCodeProjection.kt",
        "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultRenderContract.kt",
        "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultRenderer.kt",
        "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultScreenContent.kt"))


class FrameLayerBoundaryTest(unittest.TestCase):

    def test_frame_layer_never_imports_a_toolkit_or_platform_api(self):
        """`:jvm-adapters` is the only UI code a non-Compose client may depend on."""
        forbidden = (
            "android", "androidx", "java.awt", "javax.swing", "java.io", "java.nio",
            "java.security", "javax.crypto", "org.json", "com.yubico",
        )
        offenders = []
        for path in kotlin_files(ADAPTER_MAIN) + kotlin_files(CONTRACT_MAIN):
            for number, imported in imports(path):
                if imported.split(".")[0] in forbidden or imported.startswith(tuple(f + "." for f in forbidden)):
                    offenders.append(f"{path.relative_to(ROOT)}:{number} {imported}")
        self.assertEqual([], offenders, "the frame layer must stay toolkit-free")

    def test_frame_layer_module_declares_no_compose(self):
        for name in ("jvm-adapters", "ui-contract"):
            build = (ROOT / f"{name}/build.gradle").read_text(encoding="utf-8")
            self.assertNotIn("org.jetbrains.compose", build, name)
            self.assertNotIn("org.jetbrains.kotlin.plugin.compose", build, name)
            self.assertNotIn("compose.", build, name)
        adapters = (ROOT / "jvm-adapters/build.gradle").read_text(encoding="utf-8")
        # The adapters depend on the contract and the domain, never on a UI toolkit.
        self.assertIn("api project(':ui-contract')", adapters)
        self.assertIn("api project(':shared-domain')", adapters)

    def test_frame_layer_is_the_only_ui_dependency_of_a_non_compose_client(self):
        desktop = (ROOT / "desktop/build.gradle").read_text(encoding="utf-8")
        self.assertIn("project(':jvm-adapters')", desktop)
        self.assertNotIn("project(':ui')", desktop)
        ui = (ROOT / "ui-foundation/build.gradle").read_text(encoding="utf-8")
        self.assertIn("api project(':jvm-adapters')", ui)

    def test_delete_action_requires_host_support_and_confirmation(self):
        widgets = (UI_MAIN / "vault/VaultComponents.kt").read_text() + card_render_chain()
        self.assertNotIn("strings.deleteAction", widgets)
        self.assertNotIn("strings.entryActions", widgets)
        manual_adapter = (UI_MAIN / "vault/ManualEntryDialog.kt").read_text()
        manual = (UI_FOUNDATION / "vault/SharedManualEntryDialog.kt").read_text()
        self.assertIn("SharedEntryEditorDialog(", manual_adapter)
        self.assertIn('text = strings.delete,', manual)
        self.assertIn('text = strings.showQrCode', manual)
        self.assertIn("text = strings.shareKeystrokes", manual)
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("dialogs.open(VaultDialogKind.DELETE, card.id)", host)
        self.assertIn("dialogs.open(VaultDialogKind.DELETE, editRequest.entryId)", host)
        wording = (CONTRACT_MAIN / "vault/VaultDialogs.kt").read_text()
        self.assertIn('deleteTitle: String = "Delete account?"', wording)
        owner = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEntryTransaction.kt").read_text()
        # Proposal construction now comes from common; adoption removes the live entry.
        self.assertIn("Kind.DELETE -> commits.prepareDelete(sourceDocument, index, admission)", owner)
        self.assertIn("Kind.DELETE -> { state.removeAt(index); Result.DELETED }", owner)
        self.assertIn("controller.detachedSave(exportWorker)", host)
        self.assertIn("transaction.submit(target, kind, lifetime::checkActive)", host)
        self.assertNotIn("entryDialogActions", host)
        self.assertIn("dialogs.close()", host)

    def test_pin_dialog_masks_and_does_not_save_input(self):
        # The `:ui` adapter that wrapped this dialog was never called — and what it did carry was
        # wrong: it passed `InputPolicy.MAX_TAG_CHARS` as a PIN length. Hosts call the shared dialog
        # directly, so the properties are asserted on the thing that is drawn.
        dialog = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedEntryPinDialog.kt").read_text()
        self.assertFalse((UI_MAIN / "vault/EntryPinDialog.kt").exists())
        self.assertIn("remember(inputKey)", dialog)
        self.assertNotIn("rememberSaveable", dialog)
        self.assertIn("PasswordVisualTransformation()", dialog)
        self.assertIn('val submitted = pin\n            pin = ""\n            onSubmit(submitted)', dialog)
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("transaction.submitPin(target, pin.toCharArray(), lifetime::checkActive)", host)
        self.assertIn("dialogs.close()", host)
        widgets = (UI_MAIN / "vault/VaultComponents.kt").read_text() + card_render_chain()
        self.assertIn("pin = card.pinRequired", widgets)
        self.assertIn("if (facts.pin) addCommand(PortableCardCommands.PIN, VaultCardCommandWord.PIN)", widgets)

    def test_counter_confirmation_is_shared_and_host_keeps_only_an_id(self):
        dialog = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EntryConfirmationDialog.kt").read_text()
        # The counter confirmation draws the one frame; the frame owns both action slots.
        self.assertIn("SharedDialogFrame(", dialog)
        self.assertIn("onDismiss = onDismiss", dialog)
        self.assertNotIn("rememberSaveable", dialog)
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("VaultEntryDialog(", host)
        self.assertIn("VaultDialogs { revision++ }", host)
        owner = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEntryTransaction.kt").read_text()
        # The shared advance rule is staged by common and adopted from the accepted proposal.
        self.assertIn("Kind.ADVANCE_COUNTER -> commits.prepareAdvanceCounter(sourceDocument, index, admission)", owner)
        self.assertIn("check(state.adoptCounter(target.getListId(), nextCounter))", owner)
        self.assertIn("dialogs.close()", host)

    def test_dialog_routing_and_failure_wording_live_in_shared_ui(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        # PIN/counter/delete routing remains shared; copy failure notices are host outcomes.
        routed = host.split("    val request = dialogs.pending", 1)[1]
        self.assertNotIn("EntryPinDialog(", routed)
        self.assertNotIn("EntryConfirmationDialog(", routed)
        self.assertNotIn("could not be saved", routed)
        owner = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEntryTransaction.kt").read_text()
        self.assertIn("dialogs.isCurrent(request)", host)
        self.assertIn("if (!live || state.isLocked || closed || !unchanged())", owner)
        renderer = (UI_MAIN / "vault/VaultEntryDialog.kt").read_text()
        for kind in ("PIN", "COUNTER", "DELETE"):
            self.assertIn("VaultDialogKind." + kind, renderer)
        self.assertIn("inputKey = request", renderer)
        self.assertIn("strings: VaultDialogStrings", renderer)

    def test_token_loop_resamples_host_wall_clock(self):
        countdown = (UI_MAIN / "vault/Countdown.kt").read_text()
        self.assertIn("LaunchedEffect(clock)", countdown)
        self.assertIn("val sample = clock.sample()", countdown)
        self.assertNotIn("TimeSource.Monotonic", countdown)
        self.assertNotIn("anchorMillis", countdown)
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("VaultClock(System::currentTimeMillis)", host)
        self.assertIn("rememberNowMillis(clock)", host)

    def test_host_gate_prefers_fresh_shared_classes(self):
        script = (SANDBOX / "compile-ui.sh").read_text()
        # The host must compile against this build's shared classes, listed before the desktop gate
        # output — not against whatever the last desktop gate left behind.
        self.assertRegex(script, r'\$OUT/jvm-adapters:\$OUT/jvmhost:[^"\n]*\$DESKTOP_OUT/desktop')

    def test_compose_host_delegates_interactions_to_presenter(self):
        host = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        self.assertIn("VaultPresenter(", host)
        self.assertIn("val vaultActions = presenter.actions(copyEntry =", host)
        self.assertIn("actions = vaultActions", host)
        self.assertNotIn("filter.withQuery", host)
        self.assertNotIn("mutableStateOf(emptySet<Long>())", host)

    def test_email_creation_is_optional_ephemeral_and_deadline_guarded(self):
        adapter = (UI_MAIN / "vault/EmailEntryDialog.kt").read_text()
        dialog = (UI_FOUNDATION / "vault/SharedEmailAccountDialog.kt").read_text()
        manual = (UI_MAIN / "vault/ManualEntryDialog.kt").read_text()
        shared_manual = (UI_FOUNDATION / "vault/SharedManualEntryDialog.kt").read_text()
        host = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        self.assertIn("EntryEditorSurfaceContent(EntryEditorSurface.Email(", adapter)
        self.assertIn("remember(inputKey)", dialog)
        self.assertNotIn("rememberSaveable", dialog)
        self.assertIn("secretFormSubmit(input, PortableEmailAccountDraft::withoutSecrets", dialog)
        self.assertIn("PasswordVisualTransformation()", dialog)
        self.assertIn("onEmailSubmit: ((EmailEntryInput) -> Unit)? = null", manual)
        self.assertIn("onEmailSubmit = onEmailSubmit?.let", manual)
        router = (UI_FOUNDATION / "vault/SharedEntryEditorDialog.kt").read_text()
        self.assertIn("onSwitchToEmail =", router)
        self.assertIn("input = PortableEntryDraft()", shared_manual)
        self.assertIn("onSwitchToEmail()", shared_manual)
        self.assertIn("creation.prepareEmail(addRequest, input, lifetime::checkActive, ::beginCreation)", host)

    def test_plaintext_email_export_warns_and_requires_current_confirmation(self):
        host = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        owner = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEmailExport.kt").read_text()
        self.assertIn("Export plaintext secrets", (UI_FOUNDATION / "vault/PlaintextExportNoticeStrings.kt").read_text())
        self.assertIn("including hidden or filtered-out accounts",
                      (UI_FOUNDATION / "vault/PlaintextExportNoticeStrings.kt").read_text())
        self.assertIn("kind = PlaintextExportKind.EMAIL,", host)
        self.assertIn("allAccounts = request.selectedIds == null,", host)
        self.assertIn("partial plaintext file may remain", (UI_FOUNDATION / "vault/PlaintextExportNoticeStrings.kt").read_text())
        self.assertIn("emailExporter.confirm(request, lifetime::checkActive)", host)
        self.assertGreaterEqual(host.count("emailExporter.close()"), 2)
        self.assertIn("request.status != PlaintextExportStatus.CONFIRM", owner)
        self.assertIn("ExclusiveExportFile::writeNew", owner)
        # The wipe rule lives in the shared control base that owns the write spine.
        shared = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/PlaintextExport.kt").read_text()
        self.assertIn("wipe = { it.fill(0) }", shared)
        spine = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/ExportWriteSession.kt").read_text()
        self.assertIn("finally { wipe(payload) }", spine)

    def test_email_credential_editor_is_optional_masked_and_live_guarded(self):
        dialog = (UI_MAIN / "vault/EmailPasswordDialog.kt").read_text()
        details = (UI_MAIN / "vault/EmailDetailsDialog.kt").read_text()
        host = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        self.assertIn("onEditPasswords: (() -> Unit)? = null", details)
        self.assertIn("val input = initial.withoutSecrets()", dialog)
        self.assertNotIn("mutableStateOf", dialog)
        self.assertNotIn("visualTransformation =", dialog)
        shared = (UI_FOUNDATION / "vault/SharedEmailPasswordDialog.kt").read_text()
        self.assertIn("remember(inputKey)", shared)
        self.assertNotIn("rememberSaveable", shared)
        self.assertIn("PasswordVisualTransformation()", shared)
        self.assertIn("secretFormSubmit(input, PortableEmailPasswordDraft::withoutSecrets", shared)
        self.assertIn("editing.submitEmailEdit(editRequest, input, presenter.isRevealed(editRequest.entryId), lifetime::checkActive)", host)
        self.assertIn("emailDetails.rows(detailsRequest, presenter.isRevealed(detailsRequest.entryId)) != null", host)

    def test_all_compose_add_edit_paths_supply_live_save_guard(self):
        host = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        for call in ("creation.prepare(addRequest, input, lifetime::checkActive, ::beginCreation)",
                     "creation.prepareEmail(addRequest, input, lifetime::checkActive, ::beginCreation)"):
            self.assertIn(call, host)
        for method in ("submit", "submitPassword", "submitEmailEdit"):
            self.assertIn(f"editing.{method}(editRequest, input, presenter.isRevealed(editRequest.entryId), lifetime::checkActive)", host)

    def test_password_export_is_explicit_plaintext_and_lifetime_guarded(self):
        host = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        dialog = (UI_FOUNDATION / "vault/PasswordExportDialog.kt").read_text()
        strings = (UI_FOUNDATION / "vault/PasswordExportStrings.kt").read_text()
        self.assertIn("passwordExporter.confirm(request, lifetime::checkActive)", host)
        self.assertIn("passwordExporter.choose(request, index, target, lifetime::checkActive)", host)
        self.assertGreaterEqual(host.count("passwordExporter.close()"), 2)
        self.assertIn("OTP seeds and provider-specific secrets", (UI_FOUNDATION / "vault/PlaintextExportNoticeStrings.kt").read_text())
        self.assertIn("spreadsheet formulas", strings)
        self.assertIn("password archives", strings)
        self.assertIn("Text(text = strings.note)", dialog)

    def test_archive_export_requires_plaintext_consent_and_ignores_stored_paths(self):
        host = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        picker = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/DesktopSavePicker.kt").read_text()
        dialog = (UI_FOUNDATION / "vault/ArchiveExportDialog.kt").read_text()
        self.assertIn("archiveExporter.confirm(request, lifetime::checkActive)", host)
        self.assertIn("archiveExporter.choose(request, index, target, lifetime::checkActive)", host)
        self.assertGreaterEqual(host.count("archiveExporter.close()"), 2)
        self.assertIn('pick(owner, FilePickerPurpose.EXPORT_ARCHIVE)', picker)
        presentation = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/FilePickerPresentation.kt").read_text()
        self.assertIn('FilePickerRequest(words.archive, true, "password-archive.bin")', presentation)
        self.assertIn('request.suggestedFilename?.let { native.file = it }', picker)
        self.assertIn("exact imported bytes",
                      (UI_FOUNDATION / "vault/ArchiveExportStrings.kt").read_text())
        self.assertIn("Text(text = strings.note)", dialog)
        self.assertIn("No encryption is added", (UI_FOUNDATION / "vault/PlaintextExportNoticeStrings.kt").read_text())

    def test_rekey_host_blocks_unlock_and_exit_and_uses_ephemeral_masked_form(self):
        host = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        dialog = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PasswordChangeDialog.kt").read_text()
        self.assertIn("if (storageAvailable() && rekey.canCloseWindow && enrollment?.busy != true && platformEnrollment?.busy != true)", host)
        self.assertIn("vault == null && rekey.canUnlock", host)
        self.assertIn("rekey.sessionLocked()", host)
        self.assertIn("onChangePassword(lifetime::checkActive, presenter::lock)", host)
        self.assertIn("if (!busy)", dialog)
        self.assertIn("PasswordVisualTransformation()", dialog)
        self.assertIn("remember(inputKey)", dialog)
        self.assertNotIn("rememberSaveable", dialog)
        self.assertIn("clear(); onSubmit(a, b, c)", dialog)

    def test_storage_location_uses_startup_path_and_plain_read_only_text(self):
        host = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        dialog = (UI_FOUNDATION / "vault/StorageLocationDialog.kt").read_text()
        self.assertIn("ComposeVaultApp(controller, DesktopStorageLocation(directory))", host)
        self.assertIn("directory = location.dataDirectory", host)
        self.assertIn("showStorageLocation = false", host)
        self.assertIn("Text(text = directory)", dialog)
        # The portable-folder paragraphs are the value's default (chunk 10ak).
        wording = (UI_FOUNDATION / "vault/StorageLocationStrings.kt").read_text()
        self.assertIn("data subfolder is appended automatically", wording)
        self.assertIn("DEFAULT_STORAGE_LOCATION_GUIDANCE", wording)
        self.assertNotIn("rememberSaveable", dialog)
        self.assertNotIn("Clipboard", dialog)

    def test_hardware_oath_ui_has_explicit_counter_action_and_lifetime_guard(self):
        host = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        dialog = (UI_FOUNDATION / "vault/HardwareOathDialog.kt").read_text()
        wording = (UI_FOUNDATION / "vault/HardwareOathDialogStrings.kt").read_text()
        self.assertIn("hardwareOath.submit(request, pin, index, lifetime::checkActive)", host)
        self.assertIn("onCopyCode = { index ->", host)
        self.assertIn("liveCode?.let { clipboard.copy(it) }", host)
        self.assertGreaterEqual(host.count("hardwareOath.close()"), 2)
        self.assertIn("val advanceHotp: String = \"Advance HOTP counter and show code\"", wording)
        self.assertIn("not the FIDO PIN", wording)
        self.assertIn("pin.toCharArray(); pin =", dialog)
        self.assertIn("text = strings.copyCode", dialog)
        self.assertNotIn("rememberSaveable", dialog)

    def test_hardware_copy_requires_explicit_seed_export_and_touch(self):
        host = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        dialog = (UI_FOUNDATION / "vault/HardwareCopyDialog.kt").read_text()
        # The desktop hides the choice and copies with the shared default instead of a literal of
        # its own; the default itself is pinned by test_hardware_copy_touch_default.py.
        self.assertIn("requireTouch = DEFAULT_HARDWARE_COPY_REQUIRE_TOUCH", host)
        self.assertIn("const val DEFAULT_HARDWARE_COPY_REQUIRE_TOUCH = true", dialog)
        self.assertIn("hardwareCopy.submit(request, pin, lifetime::checkActive)", host)
        self.assertIn("hardwareCopy.select(request, index, lifetime::checkActive)", host)
        self.assertGreaterEqual(host.count("hardwareCopy.close()"), 2)
        strings = (UI_FOUNDATION / "vault/HardwareCopyStrings.kt").read_text()
        self.assertIn("Export seed to connected key", strings)
        # The notice is the value's default now (chunk 10ak); the dialog only renders it.
        self.assertIn("Cancellation cannot undo", strings)
        self.assertIn("Text(text = transportNotice ?: strings.transportNotice)", dialog)
        self.assertIn("confirmLabel = if (confirming && transportActions == null) confirmLabel ?: strings.confirm else null", dialog)
        self.assertIn("pin.toCharArray(); pin =", dialog)
        self.assertNotIn("rememberSaveable", dialog)

    def test_hardware_unlock_is_optional_serialized_and_ephemeral(self):
        host = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        screen = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedUnlockScreen.kt").read_text()
        dialog = (UI_FOUNDATION / "unlock/HardwareUnlockDialog.kt").read_text()
        self.assertIn("onSecurityKeyUnlock: (() -> Unit)? = null", screen)
        self.assertNotIn("onHardwareUnlock", screen)
        self.assertIn("DesktopHardwareUnlock(worker", host)
        self.assertIn("!busy && !hardwareDialog", host)
        self.assertIn("hardwareUnlock.close(); operation.close(); worker.shutdown()", host)
        self.assertIn("pin.toCharArray(); pin =", dialog)
        self.assertIn("PasswordVisualTransformation()", dialog)
        self.assertNotIn("rememberSaveable", dialog)

    def test_hardware_removal_requires_consent_and_distinguishes_local_record(self):
        host = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        self.assertIn("hardwareRemoval.confirm(request, lifetime::checkActive)", host)
        self.assertGreaterEqual(host.count("hardwareRemoval.close()"), 2)
        # The consent copy and the local-record failure notice come from the shared catalogue
        # (VaultHardwareStrings), the same words every other build shows.
        self.assertIn("HardwareSurface.Removal(", host)
        common = (UI_FOUNDATION / "vault/HardwareOperationStrings.kt").read_text()
        self.assertIn("VaultSentences.hardware.removeConfirm", common)
        self.assertIn("VaultSentences.hardware.removeRecordFailed", common)

    def test_hardware_enrollment_blocks_unlock_exit_and_serializes_old_hardware_work(self):
        host = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        dialog = (UI_FOUNDATION / "unlock/HardwareEnrollmentDialog.kt").read_text()
        self.assertIn("rekey.canCloseWindow && enrollment?.busy != true && platformEnrollment?.busy != true", host)
        self.assertIn("rekey.canUnlock && enrollment == null", host)
        self.assertIn("DesktopHardwareEnrollment(vault, hardwareWorker", host)
        self.assertIn("onEnrollHardware(lifetime::checkActive, presenter::lock, exportWorker)", host)
        wording = (UI_FOUNDATION / "unlock/HardwareEnrollmentStrings.kt").read_text()
        self.assertIn("Lock and replace local enrollment", wording)
        self.assertIn("REPLACES", wording)
        self.assertIn("submitLabel ?: strings.submitLabel", dialog)
        self.assertIn("PasswordVisualTransformation()", dialog)
        self.assertNotIn("rememberSaveable", dialog)

    def test_drag_reordering_replaces_move_buttons_and_rechecks_current_frame(self):
        components = (UI_MAIN / "vault/VaultComponents.kt").read_text() + card_render_chain()
        screen = (UI_MAIN / "vault/VaultView.kt").read_text() + card_render_chain()
        self.assertNotIn("text = strings.moveUp", components)
        self.assertNotIn("text = strings.moveDown", components)
        for guard in ("SharedVaultList(", "detectDragGesturesAfterLongPress", "rememberUpdatedState(cards)",
                      "rememberUpdatedState(onMove)", "onDragCancel = { endDrag() }", "current == awaiting",
                      "current != expected", "current != order", "LaunchedEffect(filterKey)",
                      "listState.scrollBy(step)", "latestOnMove(item, direction)"):
            self.assertIn(guard, screen)
        portable = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortablePresentation.kt").read_text()
        self.assertIn("val canReorder: Boolean = false", portable)
        renderer = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultScreen.kt").read_text() + card_render_chain()
        # The keys and labels come from the shared command vocabulary.
        self.assertIn("addCommand(PortableCardCommands.MOVE_UP, VaultCardCommandWord.MOVE_UP)", renderer)
        self.assertIn("addCommand(PortableCardCommands.MOVE_DOWN, VaultCardCommandWord.MOVE_DOWN)", renderer)
        self.assertIn('MOVE_UP("Move up"), MOVE_DOWN("Move down")', renderer)
        ios = (ROOT / "ios/App/Sources/ComposeVaultHost.swift").read_text()
        self.assertIn("canReorder: store.canReorder", ios)
        self.assertIn('case "moveUp", "moveDown":', ios)
        self.assertIn("store.moveDisplayed(from: origin, to: destination)", ios)

    def test_projection_tests_live_with_the_frame_layer(self):
        names = {path.name for path in kotlin_files(MODEL_TEST)}
        self.assertEqual(
            {"EntryDragTargetTest.kt", "TokenDisplayTest.kt", "PortableCodeFormatTest.kt", "PortableSurfaceNavigationTest.kt", "VaultPreferenceSurfacesTest.kt", "VaultOperationSurfacesTest.kt", "VaultPreferenceSubmissionTest.kt", "VaultFileImportSubmissionTest.kt", "VaultOtpFieldSubmissionTest.kt", "VaultPasswordSubmissionTest.kt", "VaultEmailPasswordsSubmissionTest.kt", "VaultEmailEditSubmissionTest.kt", "VaultEmailSettingsSubmissionTest.kt", "VaultEmailAccountSubmissionTest.kt", "VaultEntrySubmissionTest.kt", "VaultRekeySubmissionTest.kt", "VaultRestoreSubmissionTest.kt", "NewVaultRestoreSubmissionTest.kt", "VaultEmailExportSubmissionTest.kt", "VaultSshBossExportSubmissionTest.kt", "VaultSshBossImportSubmissionTest.kt", "VaultPayloadImportSubmissionTest.kt", "VaultFileArrivalSubmissionTest.kt", "VaultFilePreviewSubmissionTest.kt", "VaultAutomaticBackupSubmissionTest.kt", "VaultAutomaticBackupResumeSubmissionTest.kt", "VaultProjectionTest.kt", "VaultSessionStateTest.kt", "VaultFilterTest.kt",
             "VaultCardsTest.kt", "VaultPresenterTest.kt", "VaultDialogsTest.kt", "VaultFrameHostTest.kt", "VaultRenderParityTest.kt", "VaultClockTest.kt", "VaultAppearanceTest.kt", "VaultAppearanceDefaultsTest.kt", "ManualEntryInputTest.kt", "ManualEntryBuildTest.kt", "ManualEntryParityTest.kt", "EmailEntryInputTest.kt", "EmailEditInputTest.kt", "EmailPasswordInputTest.kt", "EmailSettingsInputTest.kt", "PasswordEntryInputTest.kt", "VaultToolsTest.kt", "PortablePresentationTest.kt", "VaultRenderContractTest.kt", "HardwarePageActionTest.kt", "AccountNameTest.kt", "PortableCardDetailTest.kt"}, names
        )
        # A host that paints one row at a time (the Swing table) asks for a single card; the same
        # per-entry rules must therefore be reachable without building a frame.
        projection = (MODEL_MAIN / "vault/VaultProjection.kt").read_text(encoding="utf-8")
        self.assertIn("VaultCards.of(entry", projection)
        cards = (MODEL_MAIN / "vault/VaultCards.kt").read_text(encoding="utf-8")
        # One row needs nothing but the entry, the clock and the reveal flag: no list, no filter, no
        # frame, and no clock of its own.
        self.assertIn("nowMillis: Long", cards)
        self.assertNotIn("VaultFilter", cards)
        self.assertNotIn("System.currentTimeMillis", cards)
        filter_test = (MODEL_TEST / "vault/VaultFilterTest.kt").read_text(encoding="utf-8")
        for expected in ("clearedFilters", "clearRemovesSearchButKeepsTheTabOrderAndSearchFields",
                         "singleFieldChangesPreserveTheRest", "defaultSearchCoversTheOfferedFields"):
            self.assertIn(expected, filter_test)

    def test_frame_files_are_all_present_and_compose_free(self):
        missing = [name for name, base in FRAME_FILES.items() if not (base / name).is_file()]
        self.assertEqual([], missing, "a frame-layer file was renamed or removed")
        offenders = []
        for name, base in FRAME_FILES.items():
            for number, imported in imports(base / name):
                if imported.startswith("androidx.compose"):
                    offenders.append(f"{name}:{number} {imported}")
        # HardwarePageAction moved to the platform-free contract; keep its original
        # presence/Compose-import assertions at the canonical source, plus its new projection.
        for name in ("HardwarePageAction.kt", "HardwarePageProjection.kt"):
            path = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault" / name
            self.assertTrue(path.is_file(), name)
            for number, imported in imports(path):
                if imported.startswith("androidx.compose"):
                    offenders.append(f"{name}:{number} {imported}")
        self.assertEqual([], offenders)

    def test_codes_are_masked_until_revealed(self):
        """A card's digits are drawn only through the reveal flag, never by default."""
        cards = (MODEL_MAIN / "vault/VaultCards.kt").read_text(encoding="utf-8")
        components = (UI_MAIN / "vault/VaultComponents.kt").read_text(encoding="utf-8") + card_render_chain()
        self.assertIn("token = token?.let(VaultCardContent::mask)", cards)
        self.assertIn("token = card.token, previousToken = card.previousToken, revealed = card.revealed", components)
        self.assertIn("VaultCardRenderProjection.project(", components)
        render = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardRenderProjection.kt").read_text(encoding="utf-8")
        self.assertIn("token = code.token, tokenVisible = code.tokenVisible", render)
        projection = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardCodeProjection.kt").read_text(encoding="utf-8")
        self.assertIn("val tokenVisible: Boolean = facts.token != null && facts.revealed", projection)

    def test_secret_bearing_state_redacts_its_diagnostics(self):
        card = (CONTRACT_MAIN / "vault/VaultCardState.kt").read_text(encoding="utf-8")
        state = (MODEL_MAIN / "vault/VaultUiState.kt").read_text(encoding="utf-8")
        self.assertIn('"VaultCardState(id=$id, kind=$kind, redacted)"', card)
        self.assertIn("override fun toString(): String", state)

    def test_neither_module_reads_a_wall_clock(self):
        """The host supplies the clock anchor; the shared code only counts elapsed time."""
        offenders = []
        for directory in (ADAPTER_MAIN, CONTRACT_MAIN, UI_MAIN, UI_ANDROID):
            for path in kotlin_files(directory):
                text = path.read_text(encoding="utf-8")
                for marker in ("System.currentTimeMillis()", "System.nanoTime()",
                               "java.util.Date", "Calendar.getInstance"):
                    if marker in text:
                        offenders.append(f"{path.relative_to(ROOT)} uses {marker}")
                if re.search(r"^\s*expect\s", text, re.MULTILINE):
                    offenders.append(f"{path.relative_to(ROOT)} declares an expect declaration")
        self.assertEqual([], offenders)


class VaultWordingParityTest(unittest.TestCase):
    """The shared defaults are the Android resources' own words, so no client can relabel a tab.

    There is no sort row to compare any more: the order list was deleted, so the only wording the
    catalogue publishes for the list's order is none at all.
    """

    def test_tab_labels_match_the_android_resources(self):
        strings = android_strings()
        labels = kotlin_label_map("categoryTitle")
        expected = {
            "OTP": strings["tab_otp"],
            "NOTES": strings["tab_notes"],
            "SSH_KEYS": strings["tab_ssh_keys"],
            "PASSWORDS": strings["tab_passwords"],
            "EMAILS": strings["tab_email"],
        }
        self.assertEqual(expected, labels)


class ComposeUiWiringTest(unittest.TestCase):

    def test_modules_are_listed_and_layered(self):
        settings = (ROOT / "settings.gradle").read_text(encoding="utf-8")
        for module in ('":jvm-adapters"', '":ui-foundation"', '":desktop-compose"'):
            self.assertIn(f"include {module}", settings)
        self.assertNotIn('include ":ui"', settings)

        adapters = (ROOT / "jvm-adapters/build.gradle").read_text(encoding="utf-8")
        self.assertIn("org.jetbrains.kotlin.jvm", adapters)
        self.assertIn("project(':shared-domain')", adapters)
        self.assertIn("project(':ui-contract')", adapters)
        self.assertNotIn("project(':ui')", adapters)

        # The Compose widgets are ui-foundation's jvmHostMain/androidMain layers now.
        foundation = (ROOT / "ui-foundation/build.gradle").read_text(encoding="utf-8")
        for plugin in (
            "org.jetbrains.kotlin.multiplatform",
            "org.jetbrains.compose",
            "org.jetbrains.kotlin.plugin.compose",
            "com.android.kotlin.multiplatform.library",
        ):
            self.assertIn(f"apply plugin: '{plugin}'", foundation)
        self.assertIn("project(':jvm-adapters')", foundation)
        self.assertIn("applyDefaultHierarchyTemplate { hierarchy ->", foundation)
        self.assertIn("jvmHostMain {", foundation)
        self.assertIn("android {", foundation)
        self.assertIn("jvm('desktop')", foundation)
        # The widget module must not depend on either host.
        self.assertNotIn("project(':app')", foundation)
        self.assertNotIn("project(':desktop')", foundation)
        self.assertNotIn("project(':desktop-compose')", foundation)
        self.assertFalse((ROOT / "ui/build.gradle").exists())

        host = (ROOT / "desktop-compose/build.gradle").read_text(encoding="utf-8")
        self.assertIn("project(':ui-foundation')", host)
        self.assertIn("project(':desktop')", host)
        self.assertIn("project(':jvm-adapters')", host)
        self.assertIn("compose.desktop.currentOs", host)

    def test_compose_versions_are_pinned_and_the_compiler_matches_kotlin(self):
        root = (ROOT / "build.gradle").read_text(encoding="utf-8")
        kotlin_version = re.search(r"kotlin-gradle-plugin:([0-9.]+)", root).group(1)
        self.assertIn("org.jetbrains.compose:compose-gradle-plugin:", root)
        self.assertIn(
            f"org.jetbrains.kotlin:compose-compiler-gradle-plugin:{kotlin_version}", root,
            "the Compose compiler plugin must match the Kotlin compiler version",
        )
        for path in ("build.gradle", "ui-foundation/build.gradle", "desktop-compose/build.gradle"):
            text = (ROOT / path).read_text(encoding="utf-8")
            self.assertNotRegex(text, r"compose[^'\n]*:[\.\+]")

    def test_swing_client_stays_compose_free(self):
        """`:desktop` stays toolkit-free while the Compose host uses its shared engine."""
        offenders = []
        for path in kotlin_files(ROOT / "desktop/src"):
            for number, imported in imports(path):
                if imported.startswith("androidx.compose"):
                    offenders.append(f"{path.relative_to(ROOT)}:{number} {imported}")
        self.assertEqual([], offenders)

    def test_shared_ui_never_references_a_host_package(self):
        offenders = []
        for directory in (ADAPTER_MAIN, CONTRACT_MAIN, UI_MAIN, UI_ANDROID):
            for path in kotlin_files(directory):
                for number, imported in imports(path):
                    if imported.startswith(HOST_PACKAGES):
                        offenders.append(f"{path.relative_to(ROOT)}:{number} {imported}")
        self.assertEqual([], offenders, "the shared UI must not import a host package")

    def test_ui_widgets_never_import_a_platform_toolkit(self):
        forbidden = ("android", "androidx.activity", "androidx.appcompat", "androidx.recyclerview",
                     "java.awt", "javax.swing", "java.io", "java.nio", "java.security",
                     "javax.crypto", "org.json", "com.yubico")
        offenders = []
        for path in kotlin_files(UI_MAIN):
            for number, imported in imports(path):
                if imported.split(".")[0] == "android" or imported.startswith(
                    tuple(f + "." for f in forbidden)
                ):
                    offenders.append(f"{path.relative_to(ROOT)}:{number} {imported}")
        self.assertEqual([], offenders)

    def test_host_renders_the_shared_screen_instead_of_reimplementing_it(self):
        text = (COMPOSE_HOST / "ComposeMain.kt").read_text(encoding="utf-8")
        self.assertIn("        VaultView(", text)
        self.assertIn("StartupPresentationContent(StartupPresentation(", text)
        # Rows come from the state's shared projection, not a host-built second one.
        self.assertIn("projection = vault.projection,", text)
        # No toolkit-level layout, drawing or a second card implementation in the host: every
        # widget comes from :ui, so the two clients cannot drift apart again.
        for marker in ("Canvas(", "Column(", "Row(", "VaultEntryCard(", "material3."):
            self.assertNotIn(marker, text)

    def test_compose_artwork_uses_host_loaders_and_preserves_privacy(self):
        widgets = (UI_MAIN / "vault/VaultComponents.kt").read_text() + card_render_chain()
        shared_artwork = (UI_FOUNDATION / "vault/VaultArtwork.kt").read_text()
        self.assertIn("showThumbnails = appearance.showThumbnails,", widgets)
        render = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardRenderProjection.kt").read_text()
        self.assertIn("val hideMark = identity.hideIssuer && !identity.revealed", render)
        self.assertIn("showThumbnail = identity.showThumbnails,", render)
        self.assertIn('thumbnailName = if (hideMark) "" else identity.mark', render)
        self.assertIn("if (hideMark) identity.concealedMark else identity.mark", render)
        self.assertIn("SharedIssuerArtwork(", widgets)
        self.assertIn("remember(artwork, thumbnailName)", shared_artwork)
        self.assertIn("contentScale = ContentScale.Fit", shared_artwork)
        self.assertIn("contentDescription = null", shared_artwork)
        self.assertIn("if (image == null)", shared_artwork)
        self.assertIn("VaultLetterTile(", shared_artwork)
        desktop = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("IssuerIcons.artwork(name)?.toComposeImageBitmap()", desktop)
        android = read_main_activity()
        # The bitmap adaptation is Compose API, so it crosses the same module boundary as the mount.
        self.assertIn("vaultArtworkLoader(artwork::load)", android)
        self.assertNotIn("asImageBitmap", android)
        for path in kotlin_files(ADAPTER_MAIN) + kotlin_files(CONTRACT_MAIN):
            self.assertNotIn("ImageBitmap", path.read_text(), "images must not enter the toolkit-free frame layer")

    def test_android_layout_preferences_reach_the_shared_renderer(self):
        controller = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt").read_text()
        # The controller's appearance *is* the mapper applied to its stored selection; the readings
        # themselves live in the one projection (`AndroidPreferencesPort.currentCardDisplaySelection`).
        port = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AndroidPreferencesPort.kt").read_text()
        for call in ("getLabelSize()", "R.string.settings_default_thumbnail_size", "getCardLayout()"):
            self.assertIn(call, port)
        widgets = (UI_MAIN / "vault/VaultComponents.kt").read_text() + card_render_chain()
        shared_widgets = (UI_FOUNDATION / "vault/SharedVaultComponents.kt").read_text() + card_render_chain()
        self.assertIn("SharedVaultEntryCard(", widgets)
        self.assertIn("Modifier.basicMarquee", shared_widgets)
        for marker in ("appearance.scrollLabels", "appearance.labelSizeSp", "appearance.labelMaxLines",
                       "appearance.thumbnailSizeDp", "appearance.codeBelowIdentity"):
            self.assertIn(marker, widgets)

    def test_android_token_display_preferences_reach_the_shared_model(self):
        port = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AndroidPreferencesPort.kt").read_text()
        for expression in ("tokenGroupSize = groupSize",
                           "hideIssuer = isHideIssuerEnabled()",
                           "showPreviousToken = getShowPrevToken()",
                           "showIndividualCountdowns = isShowIndividualTimeoutsEnabled()",
                           "CardDisplayFields.storedGroupSize(getTokenSplitGroupSize())"):
            self.assertIn(expression, port)
        widgets = (UI_MAIN / "vault/VaultComponents.kt").read_text() + card_render_chain()
        self.assertIn("card.hasCountdown && card.showCountdown", widgets)

    def test_activity_publishes_compose_frames_instead_of_attaching_recycler(self):
        activity = read_main_activity()
        self.assertNotIn("EntriesCardAdapter", activity)
        self.assertNotIn("RecyclerView", activity)
        self.assertNotIn("touchHelperCallback", activity)
        self.assertIn("VaultViewHost(\n                strings, VaultActions()", activity)
        # The mount is a :ui factory: :app compiles without the Compose plugin, so a composable
        # lambda written here would link to setContent(Function0) and die at the first frame.
        self.assertIn("vaultComposeView(this, view)", activity)
        self.assertNotIn("setContent {", activity)
        self.assertIn("view.render(published.state, actions, snapshot, surfaces,", activity)
        self.assertIn("composeVaultGeneration != generation", activity)
        self.assertIn("val appearance = controller.composeAppearance()", activity)
        # The vault frame is a FrameLayout built in the activity, so there is no layout that could
        # hold a RecyclerView and no RecyclerView in the activity either.
        self.assertFalse((ROOT / "app/src/main/res/layout/activity_main.xml").exists())
        self.assertNotIn("FrameLayout(this).addView", activity)
        self.assertIn("project(':ui-foundation')", (ROOT / "app/build.gradle").read_text())

    def test_android_frame_bridge_keeps_async_publication_and_live_identity_checks(self):
        controller = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt").read_text()
        # One projection per unlocked session, and the concealment rule is the shared one: the frame
        # is read, never rebuilt per call, Android applies no filter of its own here, and what a card
        # shows follows the entry's own `details_visible`, which the shared row builder reads.
        self.assertIn("private val projection = VaultProjection(entries, presentation)", controller)
        self.assertIn("val revealed = entry.areDetailsVisible()", (MODEL_MAIN / "vault/VaultCards.kt").read_text())
        self.assertNotIn("VaultProjection(entries, presentation).snapshot(", controller)
        self.assertNotIn(".applyFilter(", controller)
        # The selection-to-filter mapping and the auxiliary line are the frame's.
        self.assertIn("VaultFilter.of(presentation.selection())", controller)
        self.assertIn("presentation.selection()", controller)
        self.assertNotIn("VaultFilterCombination", controller)
        self.assertNotIn("copy(cards =", controller)
        self.assertIn("target.resolve(entries, generation)", controller)
        self.assertIn("!VaultSession.isCurrent(generation)", controller)
        self.assertIn("if (!establishPinIfNeeded(position)) copyHandler(position, settings.isMinimizeAppOnCopyEnabled())", controller)
        self.assertIn("project(':jvm-adapters')", (ROOT / "app/build.gradle").read_text())

    def test_creation_and_copy_use_shared_forms_and_save_before_clipboard(self):
        activity = read_main_activity()
        self.assertNotIn("ManualEntryDialog.show(this", activity)
        self.assertIn("fun MainActivity.showSharedCreation(type: Entry.OTPType = Entry.OTPType.TOTP)", activity)
        self.assertIn("adapter?.openSharedCreation(type)", activity)
        self.assertNotIn("menu_fab", activity)
        controller = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt").read_text()
        self.assertIn("view.showEntryEditor(initial, editing = false)", controller)
        self.assertIn("importEntries(arrayListOf(it), publishCategory = false)?.added == 1", controller)
        self.assertIn("if (!recordCopyUse(selected))", controller)
        self.assertIn("candidate.forEach { it.destroy() }", controller)
        renderer = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultScreen.kt").read_text() + card_render_chain()
        self.assertIn("if (facts.hasCode) VaultCardCommandWord.COPY_TOKEN else VaultCardCommandWord.COPY_CONTENT", renderer)
        self.assertIn('previousToken = content.previousToken', renderer)
        host = (ROOT / "ios/App/Sources/ComposeVaultHost.swift").read_text()
        self.assertIn("guard store.recordUse(at: index), store.isUnlocked else", host)
        self.assertIn("entry?.compact() == openedFields && openedGeneration == store.generation", host)
        self.assertIn("store.isRevealed(store.entries[index])", host)
        self.assertNotIn('Button("Copy code")', host)

    def test_android_otp_notes_share_desktop_edit_form_and_validation(self):
        view = (ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultView.kt").read_text()
        self.assertIn("ManualEntryDialog(inputKey = request, initial = request.initial, editing = request.editing", view)
        self.assertIn("if (editor === request)", view)
        self.assertIn("clearEntryEditor()", view)
        controller = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt").read_text()
        self.assertIn("ManualEntryInput.forEntryEdit(entry)", controller)
        self.assertIn("input.build(actual)", controller)
        self.assertIn("replaceEntry(checkNotNull(actual), it, preserveMissingPin = false)", controller)
        self.assertIn("composeEditTarget === target", controller)
        self.assertIn("openSharedEditor(target, entry)", controller)
        host = (ROOT / "ios/App/Sources/ComposeVaultHost.swift").read_text()
        # The form's rows are the contract's now: the host used to spell every field title here.
        self.assertIn("controller.manualEntrySurface(editing:", host)
        self.assertNotIn('row("hiddenLabel", "Password"', host)
        self.assertIn("SharedEntryDraftAdapter.preservingMetadata(of: entry, in: built)", host)
        self.assertNotIn('draft["tags"]', host)
        self.assertNotIn('controller.tagsSurface(', host)
        shared = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultOperationSurfaces.kt').read_text()
        self.assertIn('fun manualEntry(draft: Map<String, String>, editing: Boolean', shared)
        self.assertIn('field("label", text.account)', shared)
        self.assertIn('field("hiddenLabel", text.password)', shared)
        self.assertNotIn('fun tags(', shared)

    def test_note_and_otp_edit_controls_are_consistent(self):
        activity = read_main_activity()
        self.assertIn("onDelete = { published.perform(it.id, AndroidCardCommand.DELETE) }", activity)
        self.assertIn("onCopyAccount = { published.perform(it.id, AndroidCardCommand.COPY_ACCOUNT) }", activity)
        self.assertIn("onCopyPassword = { published.perform(it.id, AndroidCardCommand.COPY_PASSWORD) }", activity)
        widgets = (UI_MAIN / "vault/VaultComponents.kt").read_text() + card_render_chain()
        self.assertNotIn("strings.deleteAction", widgets)
        self.assertIn("account = card.canCopyAccount, password = card.canCopyPassword", widgets)
        self.assertEqual(2, widgets.count("if (facts.revealed) {"))
        self.assertIn("if (facts.account) addCommand(PortableCardCommands.COPY_ACCOUNT", widgets)
        self.assertIn("if (facts.password) addCommand(PortableCardCommands.COPY_PASSWORD", widgets)
        # One gate decides the code row for both adapters (see `test_code_area_gate.py`).
        code_projection = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardCodeProjection.kt").read_text()
        self.assertIn("val showCodeArea: Boolean = VaultCardContent.showsCodeArea(", code_projection)
        self.assertNotIn("card.kind == VaultEntryKind.OTP || card.token != null", widgets)
        adapter = (UI_MAIN / "vault/ManualEntryDialog.kt").read_text()
        form = (UI_FOUNDATION / "vault/SharedManualEntryDialog.kt").read_text()
        self.assertIn("SharedEntryEditorDialog(", adapter)
        self.assertIn('if (note) strings.hiddenNoteField', form)
        self.assertIn('if (note) strings.subtitleField else strings.accountField', form)
        self.assertIn('strings.passwordField, input.hiddenLabel', form)
        # OTPs are added by QR codes only: the kind menu (totp/hotp/motp/steam) is gone from the form.
        self.assertNotIn("PORTABLE_OTP_KINDS", form)
        self.assertNotIn("PORTABLE_OFFERABLE_KINDS", form)
        # The note field's label is the shared one; the native dialog that had a second copy is gone.
        self.assertIn("hiddenNoteField", strings := (UI_FOUNDATION / "vault/SharedManualEntryStrings.kt").read_text())

    def test_otp_copy_edit_and_previous_token_parity(self):
        activity = read_main_activity()
        self.assertIn("onEditEntry = { published.perform(it.id, AndroidCardCommand.EDIT) }", activity)
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("copyAccount = { card ->", host)
        self.assertIn("copyPassword = { card ->", host)
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/Settings.kt").read_text()
        self.assertIn("getBoolean(R.string.settings_key_show_prev_token, true)", settings)
        self.assertIn('val copyAction: String = "Token"', (MODEL_MAIN / "vault/VaultStrings.kt").read_text())
        self.assertIn('val copyAccount: String = "Account"', (MODEL_MAIN / "vault/VaultStrings.kt").read_text())
        self.assertIn('val copyPassword: String = "Password"', (MODEL_MAIN / "vault/VaultStrings.kt").read_text())
        self.assertIn('<string name="button_card_copy">Token</string>', (ROOT / "app/src/main/res/values/strings_main.xml").read_text())
        editor = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEntryEditing.kt").read_text()
        self.assertIn("ManualEntryInput.forEntryEdit(request.target)", editor)
        form = (UI_FOUNDATION / "vault/SharedManualEntryDialog.kt").read_text()
        self.assertIn("masked = !note && (!editing || ssh)", form)
        self.assertIn("input.pin, masked = !editing", form)

    def test_android_has_one_explicit_reveal_action(self):
        activity = read_main_activity()
        self.assertNotIn("onTogglePrivacy =", activity)
        self.assertIn("onToggleReveal = { published.perform(it.id, AndroidCardCommand.TOGGLE_REVEAL) }", activity)
        controller = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt").read_text()
        self.assertIn("if (command !in CONCEALED_COMMANDS && !entry.areDetailsVisible()) return false", controller)
        concealed = controller.split("val CONCEALED_COMMANDS = setOf(", 1)[1].split(")", 1)[0]
        self.assertEqual({"TOGGLE_REVEAL", "MOVE_UP", "MOVE_DOWN", "SINGLE_TAP", "DOUBLE_TAP"},
                         set(re.findall(r"AndroidCardCommand\.(\w+)", concealed)))
        tap = controller.split("private fun performCardTap(", 1)[1].split("\n    }\n", 1)[0]
        self.assertLess(tap.index("if (!entry.areDetailsVisible()) return false"), tap.index("copyHandler("))

    def test_every_host_keeps_reveal_in_the_entry_and_expires_it_on_the_shared_clock(self):
        clock = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/RevealClock.kt").read_text()
        self.assertIn("fun expired(revealed: List<Long>, timeoutSeconds: Int, nowMillis: Long, held: Long? = null)", clock)
        presenter = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultPresenter.kt").read_text()
        desktop = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        android = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt").read_text()
        ios = (ROOT / "ios/App/Sources/VaultStore.swift").read_text()
        for host in (presenter, android, ios):
            self.assertIn("RevealClock()", host)
            self.assertRegex(host, r"\b[cC]lock\.expired\(|revealClock\.expired\(")
        # Nothing beside the vault remembers which cards are open.
        for host, forbidden in ((presenter, "initialRevealedIds"), (android, "composeReveal"), (ios, "sessionVisibility")):
            self.assertNotIn(forbidden, host)
        self.assertIn("EntryEditor(controller, vault).setDetailsVisible(ids, visible)", desktop)
        self.assertIn("persistence.save(entries.getEntries(), key, false, null)", android)
        self.assertIn("commit(proposed, contentChanged: false)", ios)

    def test_ten_minute_inactivity_lockdown_is_default_across_android_desktop_and_ios(self):
        options = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AutoLockOptions.kt").read_text()
        self.assertIn("const val DEFAULT_SECONDS = 600", options)
        desktop_ctrl = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/VaultController.kt").read_text()
        self.assertIn("AutoLockOptions.DEFAULT_SECONDS", desktop_ctrl)
        ios_store = (ROOT / "ios/App/Sources/VaultStore.swift").read_text()
        self.assertIn("public static let defaultInactivityLockSeconds = 600", ios_store)
        ios_window = (ROOT / "ios/App/Sources/AppDelegate.swift").read_text()
        self.assertIn("ActivityTrackingWindow", ios_window)
        android_settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/Settings.kt").read_text()
        self.assertIn("getBoolean(R.string.settings_key_auth_inactivity, true)", android_settings)
        android_values = (ROOT / "app/src/main/res/values/settings.xml").read_text()
        self.assertIn('<integer name="settings_default_auth_inactivity_delay">600</integer>', android_values)

    def test_shared_custom_period_uses_android_localization_and_privacy_gating(self):
        # The period unit is formatted by the catalogue's Android face, not by the Activity.
        mapper = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultStrings.kt").read_text()
        self.assertIn('format(locale, "format_custom_period", seconds)', mapper)
        widgets = (UI_MAIN / "vault/VaultComponents.kt").read_text() + card_render_chain()
        shared_widgets = (UI_FOUNDATION / "vault/SharedVaultComponents.kt").read_text() + card_render_chain()
        self.assertIn("customPeriodLabel = details.customPeriodLabel.takeIf { identity.revealed }", widgets)
        self.assertIn("strings.customPeriod(it)", widgets)
        self.assertIn("Text(text = customPeriodLabel", shared_widgets)
        controller = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt").read_text()
        self.assertNotIn("customPeriodSeconds", controller)

    def test_legacy_card_renderer_is_test_only(self):
        app = ROOT / "app/src/main/kotlin"
        legacy = {"EntriesCardAdapter", "EntryViewHolder", "SimpleDoubleClickListener",
                  "ItemTouchHelperAdapter", "ItemTouchHelperViewHolder", "SimpleItemTouchHelperCallback"}
        for path in app.rglob("*.kt"):
            text = path.read_text()
            for name in legacy:
                self.assertNotIn(name, text, f"{path} depends on a legacy renderer fixture")
            self.assertNotIn("androidx.recyclerview", text)
        gradle = (ROOT / "app/build.gradle").read_text()
        self.assertNotIn("recyclerview", gradle)
        harness = (ROOT / "scripts/kotlin-sandbox/run.sh").read_text()
        production = harness.split("APP_SOURCES=(", 1)[1].split("\n)", 1)[0]
        self.assertNotIn("androidTest", production)
        for name in legacy:
            self.assertNotIn(name, production)
        self.assertIn('-Xfriend-paths="$OUT/app"', harness)

    def test_android_controller_owns_vault_rules_without_recycler_dependencies(self):
        view = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View"
        controller = (view / "AndroidVaultController.kt").read_text()
        # The card renderer is retired; the sandbox harness is the only remaining caller facade, and it
        # must stay a pure forwarder so the rules below cannot quietly move out of the controller again.
        harness = (SANDBOX / "Harness.kt").read_text()
        for forbidden in ("RecyclerView", "EntryViewHolder", "LayoutInflater", "component_card_"):
            self.assertNotIn(forbidden, controller)
        for rule in ("VaultSession.MutationLock", "presentation.publishSearch", "persistence.save("):
            self.assertIn(rule, controller)
            self.assertNotIn(rule, harness)
        self.assertIn("val controller = AndroidVaultController(", harness)
        self.assertIn(") = controller.", harness)
        self.assertFalse((ROOT / "app/src/androidTest/kotlin/com/fairuniversal/offlineotp/View").exists(),
                         "the test-only card renderer is retired")

    def test_manual_editor_accepts_a_renderer_independent_host(self):
        app = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"
        # The editor host contract is what the Compose editor is built against; the native dialog
        # that first used it is gone, so the contract stays and the view is checked nowhere.
        self.assertFalse((app / "Dialogs/ManualEntryDialog.kt").exists())
        contract = (app / "View/EntryEditorHost.kt").read_text()
        self.assertIn("interface EntryEditorHost", contract)
        for method in ("addEntry", "replaceEntry"):
            self.assertIn("fun " + method + "(", contract)
        self.assertNotIn("import android", contract)
        self.assertIn('"$KOTLIN_APP/View/EntryEditorHost.kt"', (SANDBOX / "run.sh").read_text())

    def test_preferences_import_refreshes_only_mentioned_settings_after_lifetime_check(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("DesktopPreferencesImport(vault, exportWorker", host)
        self.assertIn("preferencesImporter.confirm(preferencesRequest, lifetime::checkActive)", host)
        # A preferences file carries no list order any more: the order lives in the vault itself.
        for key in ("UI_INACTIVITY_LOCK_SECONDS", "UI_CARD_LAYOUT"):
            self.assertIn(f"plan.contains(PreferencesExport.{key})", host)
        self.assertIn("preferencesImporter.close()", host)
        form = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PreferencesImportDialog.kt").read_text()
        self.assertIn("A file may disable auto-lock",
                      (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PreferencesImportStrings.kt").read_text())
        self.assertIn("applyDetail ?: strings.applyDetail", form)
        self.assertIn("confirmEnabled = !busy && count != null && !failed", form)
        self.assertIn('platformName: String = "desktop"', form)

    def test_preferences_export_uses_worker_and_rechecks_lifetime(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("DesktopPreferencesExport(vault, exportWorker", host)
        self.assertIn("preferencesExporter.submit(it, current)", host)
        self.assertIn("val current = { preferencesDisclosure === activePreferencesDisclosure &&", host)
        self.assertIn("preferencesExporter.close()", host)
        self.assertIn("VaultOperationNotice.SettingsExport(", host)
        words = (UI_FOUNDATION / "vault/VaultOperationNoticeStrings.kt").read_text()
        self.assertIn("No vault entries, passwords or authentication material", words)

    def test_window_checks_live_write_gate_before_close_unlock_and_hardware_actions(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("override fun busy() = controller.persistenceBusy", host)
        recovery = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/WriteRecoveryFlow.kt").read_text()
        self.assertIn("if (!port.busy()) return WriteRecoveryDecision.READY", recovery)
        self.assertIn("if (storageAvailable() && rekey.canCloseWindow && enrollment?.busy != true && platformEnrollment?.busy != true)", host)
        self.assertIn("if (closing || !storageAvailable()) DesktopUnlockOperation.discard(loaded)", host)
        self.assertIn("if (storageAvailable()) rekey.submit(owner, current, next, confirmation)", host)
        self.assertIn("if (enrollment === owner && !closing && storageAvailable()) owner.submit(pin)", host)
        self.assertIn("!busy && !hardwareDialog && storageAvailable()", host)
        self.assertIn("if (!busy && storageAvailable()) { failure = null; hardwareUnlock.submit(pin) } else pin.fill(' ')", host)
        self.assertIn('kind = VaultAcknowledgementKind.WRITE_PENDING', host)
        words = (UI_FOUNDATION / "vault/VaultOperationNoticeStrings.kt").read_text()
        self.assertIn('writePendingTitle: String = "Vault write pending"', words)
        # Do not conditionally dispose an in-progress unlock screen on its own controller lease.
        self.assertIn("if (vault == null && rekey.canUnlock && enrollment == null && platformEnrollment == null)", host)

    def test_background_delete_quiesces_session_and_keeps_lifetime_during_progress(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("controller.detachedSave(exportWorker)", host)
        self.assertIn("transactionHolder[0]?.close()", host)
        self.assertIn("transaction.close()", host)
        self.assertIn("transaction.submit(target, kind, lifetime::checkActive)", host)
        self.assertIn("quiesceForTransaction()", host)
        self.assertIn("dialogs.close()", host)
        self.assertIn("copier.close(); mover.close()", host)
        # The consequence sentence belongs to the shared delete prompt now, not to one host.
        dialogs = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultDialogs.kt").read_text()
        self.assertIn("unlock again afterwards", dialogs)
        busy = host.index("    if (transactionMode) {")
        self.assertLess(host.index("    DisposableEffect(presenter)"), busy)
        self.assertLess(busy, host.index("    VaultView("))
        self.assertIn("return", host[busy:host.index("    val artwork", busy)])


    def test_sshboss_export_uses_detached_worker_path_and_explains_scope(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("seal = DesktopSshBossExport::seal", host)
        self.assertIn("snapshot = { DesktopSshBossExport.snapshot(vault, sshBossSelectedIds) }", host)
        self.assertIn("plainSeal = DesktopSshBossExport::plain", host)
        self.assertIn("sshBossExporter.close()", host)
        self.assertIn("sshBossExporter.submit(sshBossExportRequest, password, confirmation, plainText)", host)

    def test_secondary_tools_are_grouped_scrolled_and_closed_before_dispatch(self):
        screen = (UI_MAIN / "vault/VaultView.kt").read_text() + card_render_chain()
        self.assertIn("toolGroups = vaultToolGroups(actions, appearance, state, settingsSnapshot, settingsSurfaces, backupAppendDateTime)", screen)
        self.assertNotIn("actions.onImportSshBoss", screen)
        tools = (UI_MAIN / "vault/VaultToolsBar.kt").read_text()
        shared_tools = (UI_FOUNDATION / "vault/SharedVaultToolsDialog.kt").read_text()
        self.assertIn("VaultTool.unavailablePageKeys(actions)", tools)
        self.assertIn("toolGroups(resolvedSnapshot, backupAppendDateTime", tools)
        self.assertNotIn("SharedVaultToolsBar(", screen)
        self.assertIn("actions.onAddEntry", screen)
        self.assertIn("SharedDialogFrame(", shared_tools)
        # The rows live in the dialog frame's scroll column: the band that scrolled sideways is gone.
        dialog_frame = (UI_FOUNDATION / "vault/DialogComponents.kt").read_text()
        self.assertIn("verticalScroll(rememberScrollState())", dialog_frame)
        self.assertNotIn("horizontalScroll", shared_tools)
        # The dialog is the header's overflow now, so the screen closes it before dispatching.
        self.assertIn("onSelectTool = { pageKey -> toolsOpen = false; onTool(pageKey) }", screen)
        self.assertNotIn("rememberSaveable", tools)
        self.assertNotIn("rememberSaveable", shared_tools)

    def test_sshboss_import_guards_native_key_selection_and_confirmation(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("DesktopSshBossImport(vault, exportWorker", host)
        self.assertIn("sshBossImporter.confirmSelected(sshBossRequest, selected, lifetime::checkActive)", host)
        self.assertIn("sshBossImporter.confirmSelected(sshBossRequest, selected, lifetime::checkActive)", host)
        import_base = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopFileImport.kt").read_text()
        self.assertIn("if (!valid(request)) return false", import_base)
        self.assertIn("private fun valid(request: Request) = ", import_base)
        self.assertIn("sshBossImporter.close()", host)
        form = (UI_FOUNDATION / "vault/SshBossImportDialog.kt").read_text()
        self.assertIn("PasswordVisualTransformation()", form)
        self.assertNotIn("rememberSaveable", form)
        self.assertIn('password = ""; onRead(submitted)', form)

    def test_layout_settings_load_persist_and_apply_without_recreating_presenter(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        # One stored selection, one mapper: the host no longer seeds the layout here and then pushes
        # fourteen more fields through a second list (which is how the two hosts drifted apart).
        self.assertIn("val storedDisplay = remember(vault) { layoutSettings.storedSelection() }", host)
        self.assertIn("appearance = VaultAppearance.from(storedDisplay),", host)
        self.assertIn("it.setDisplaySelection(storedDisplay)", host)
        self.assertNotIn("presenter.setDisplaySettings(", host)
        self.assertIn("CardDisplayFlowContent(displayFlow,", host)
        self.assertIn("layoutSettings.flow(it, lifetime::checkActive)", host)
        self.assertIn("presenter.setDisplaySelection(displayFlow.selection)", host)
        self.assertIn("layoutSettings.close()", host)
        adapter = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopLayoutSettings.kt").read_text()
        form = (UI_FOUNDATION / "vault/SharedCardLayoutDialog.kt").read_text()
        self.assertIn("PortableCardLayout.valueOf(controller.savedCardLayout().name)", adapter)
        self.assertIn("fun storedSelection(): PortableCardDisplaySelection = read()", adapter)
        self.assertFalse((UI_MAIN / "vault/CardLayoutDialog.kt").exists())
        owner = (UI_FOUNDATION / "vault/SettingsSurface.kt").read_text()
        self.assertIn("is SettingsSurface.CardDisplay -> SharedCardLayoutDialog(", owner)
        self.assertIn("confirmLabel = strings.save,", form)

    def test_email_details_rechecks_reveal_and_password_edit_is_reachable(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("emailDetails.rows(detailsRequest, presenter.isRevealed(detailsRequest.entryId))", host)
        self.assertIn("emailDetails.close()", host)
        # The password-edit capability is a shared card value now; the host no longer re-derives it.
        cards = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultCards.kt").read_text()
        self.assertLess(cards.index("if (!revealed) return VaultCardState("), cards.index("canEditPassword ="))
        self.assertIn("PasswordEntryInput.supports(entry)", cards)
        self.assertNotIn("PasswordEntryInput.supports(it)", host)
        components = (UI_MAIN / "vault/VaultComponents.kt").read_text() + card_render_chain()
        self.assertIn("card.kind != VaultEntryKind.PASSWORDS || card.canEditPassword", components)
        adapter = (UI_MAIN / "vault/EmailDetailsDialog.kt").read_text()
        form = (UI_FOUNDATION / "vault/SharedEmailDetailsDialog.kt").read_text()
        self.assertIn("EmailEditorSurfaceContent(EmailEditorSurface.Details(", adapter)
        self.assertIn("is EmailEditorSurface.Details -> SharedEmailDetailsDialog(",
                      (UI_FOUNDATION / "vault/EmailEditorSurface.kt").read_text())
        self.assertIn("strings.showSecrets",
                      (UI_FOUNDATION / "vault/SharedEmailDetailsStrings.kt").read_text() + form)
        self.assertNotIn("rememberSaveable", form)
        self.assertNotIn("SelectionContainer", form)

    def test_email_import_uses_worker_confirmation_and_clears_password_draft(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("DesktopEmailImport(vault, exportWorker", host)
        self.assertIn("emailImporter.confirm(emailRequest, lifetime::checkActive)", host)
        self.assertIn("emailImporter.close()", host)
        form = (UI_FOUNDATION / "vault/EmailImportDialog.kt").read_text()
        self.assertIn("PasswordVisualTransformation()", form)
        self.assertNotIn("rememberSaveable", form)
        self.assertIn('password = ""; onRead(submitted)', form)

    def test_password_import_uses_worker_confirmation_and_terminal_cleanup(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("DesktopPasswordImport(vault, exportWorker", host)
        self.assertIn("passwordImporter.confirm(passwordRequest, lifetime::checkActive)", host)
        self.assertIn("passwordImporter.close()", host)
        adapter = (UI_MAIN / "vault/PasswordImportDialog.kt").read_text()
        form = (UI_FOUNDATION / "vault/SharedPasswordImportDialog.kt").read_text()
        self.assertIn("PasswordImport.Mode.INDIVIDUAL", adapter)
        self.assertIn("PasswordImport.Mode.ARCHIVE", adapter)
        self.assertIn("ImportSurfaceContent(ImportSurface.Password(", adapter)
        owner = (UI_FOUNDATION / "vault/ImportSurface.kt").read_text()
        self.assertIn("SharedPasswordImportDialog(", owner)
        wording = (UI_FOUNDATION / "vault/SharedPasswordImportStrings.kt").read_text()
        self.assertIn("does not delete or protect the source file", wording)
        self.assertIn("No current entries will be replaced", wording)
        self.assertIn("strings.readyLine(count)", form)

    def test_password_edit_clears_drafts_and_checks_live_reveal(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("editing.submitPassword(editRequest, input, presenter.isRevealed(editRequest.entryId), lifetime::checkActive)", host)
        adapter = (UI_MAIN / "vault/PasswordEntryDialog.kt").read_text()
        form = (UI_FOUNDATION / "vault/SharedPasswordEntryDialog.kt").read_text()
        self.assertIn("EntryEditorSurfaceContent(passwordEntryPresentation(", adapter)
        self.assertIn("PasswordVisualTransformation()", form)
        self.assertIn("input = input.withoutPassword()", form)
        self.assertNotIn("rememberSaveable", form)

    def test_qr_image_read_is_guarded_and_requires_explicit_import(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("DesktopQrImageRead(exportWorker", host)
        self.assertIn("imageReader.close()", host)
        self.assertIn("lifetime.checkActive() && !vault.isLocked && uriImporter.pending === importRequest", host)
        self.assertIn("onImportImage = { allow ->", host)
        form = (UI_FOUNDATION / "vault/UriImportDialog.kt").read_text()
        self.assertIn("enabled = !imageBusy && !imageReady", form)
        wording = (UI_FOUNDATION / "vault/UriImportStrings.kt").read_text(encoding="utf-8")
        self.assertIn('val discardImage: String = "Discard image payload"', wording)
        self.assertIn("Choose Import to validate and save it", wording)
        self.assertIn("strings.discardImage", form)
        self.assertIn("strings.imageReadyNote", form)

    def test_uri_import_bounds_masks_and_clears_seed_payloads(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("uriImporter.submit(importRequest, uri, allow, lifetime::checkActive)", host)
        self.assertIn("uriImporter.close()", host)
        form = (UI_FOUNDATION / "vault/UriImportDialog.kt").read_text()
        self.assertIn("PortableInputBounds.MAX_URI_CHARS", form)
        self.assertIn("PasswordVisualTransformation()", form)
        self.assertNotIn("rememberSaveable", form)
        self.assertIn('val submitted = uri; uri = ""; onSubmit', form)
        self.assertIn("enabled = !collecting", form)

    def test_optional_secret_removal_is_explicit_edit_only_and_undoable(self):
        form = (UI_FOUNDATION / "vault/SharedManualEntryDialog.kt").read_text()
        wording = (UI_FOUNDATION / "vault/SharedManualEntryStrings.kt").read_text(encoding="utf-8")
        self.assertIn("Removal choices apply only when you Save", wording)
        for flag in ("clearPin", "clearHiddenLabel", "clearSshPassword"):
            self.assertIn(f"if (!input.{flag}) EntryInputField", form)
            self.assertIn(f"{flag} = !input.{flag}", form)
        self.assertIn('val undoRemovePin: String = "Will remove PIN — undo"', wording)
        self.assertIn('val undoRemoveSshPassword: String = "Will remove SSH password — undo"', wording)
        self.assertIn('val undoRemovePassword: String = "Will remove Password — undo"', wording)
        self.assertIn("strings.undoRemovePin", form)
        self.assertIn("strings.undoRemoveSshPassword", form)
        self.assertIn("strings.undoRemovePassword", form)

    def test_encrypted_restore_requires_confirmation_and_lifetime_checks(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("DesktopEncryptedRestore(vault, exportWorker", host)
        self.assertIn("selectFile(FilePickerPurpose.OPEN_ENCRYPTED_BACKUP,", host)
        self.assertIn("override fun authorized() = lifetime.checkActive() && !vault.isLocked", host)
        self.assertIn("restorer.confirm(restoreRequest, replace, lifetime::checkActive)", host)
        self.assertIn("restorer.close()", host)
        form = (UI_FOUNDATION / "vault/EncryptedRestoreDialog.kt").read_text()
        self.assertIn("mutableStateOf(false)", form)
        self.assertIn("PasswordVisualTransformation()", form)
        self.assertNotIn("rememberSaveable", form)
        self.assertIn("strings.replaceAllEntries", form)
        self.assertIn('val text = password; password = "";', form)
        # The dialog hands over the source format and nothing else: the andOTP encoding is fixed.
        self.assertIn('onDecodeSelected(text, format)', form)
        self.assertNotIn('variant', form)
        self.assertIn('else onDecode(text)', form)

    def test_encrypted_export_uses_a_worker_and_rechecks_after_native_picker(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("DesktopEncryptedExport(vault, exportWorker", host)
        self.assertIn("selectFile(FilePickerPurpose.EXPORT_ENCRYPTED_BACKUP,", host)
        self.assertIn("override fun authorized() = lifetime.checkActive() && !vault.isLocked", host)
        self.assertIn("exporter.close()", host)
        self.assertIn("exportWorker.shutdown()", host)
        picker = (COMPOSE_HOST / "DesktopSavePicker.kt").read_text()
        self.assertIn("FileDialog.SAVE", picker)
        self.assertNotIn("javax.swing", picker)
        form = (UI_FOUNDATION / "vault/EncryptedExportDialog.kt").read_text()
        self.assertIn("PasswordVisualTransformation()", form)
        self.assertNotIn("rememberSaveable", form)
        self.assertIn('password = ""; confirmation = ""', form)
        self.assertIn("if (!busy && EncryptedExportInput.valid(password, confirmation))", form)
        self.assertIn("confirmEnabled = !busy && EncryptedExportInput.valid(password, confirmation)", form)

    def test_auto_lock_settings_are_guarded_and_do_not_recreate_the_session(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("controller::trySaveAutoLockSettings", host)
        self.assertIn("autoLock.flow(it, lifetime)", host)
        adapter = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopAutoLockSettings.kt").read_text()
        self.assertIn("fun submit(request: Request, seconds: Int, relockOnBackground: Boolean, lifetime: DesktopSessionLifetime): Boolean", adapter)
        self.assertIn("val saved = flow.submit(seconds, relockOnBackground)", adapter)
        self.assertIn("autoLock.close()", host)
        self.assertIn("val lifetime = remember(presenter)", host)
        form = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AutoLockDialog.kt").read_text()
        self.assertIn("remember(inputKey)", form)
        self.assertIn("onSave(selected)", form)
        self.assertNotIn("VaultController", form)

    def test_compose_manual_ordering_binds_the_frame_and_checks_drag_policy(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("DesktopEntryMove(vault, EntryEditor(controller, vault)::move)", host)
        self.assertIn("val moveFrame = mover.bind(state.cards)", host)
        # Move affordances come from the shared frame, not from a host-side mapping of the rows.
        projection = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultProjection.kt").read_text()
        # The affordance is the shared reorder predicate, the same one a press is decided by.
        self.assertIn("val canMove = canMoveNow()", projection)
        self.assertIn("EntryMovePolicy.canMove(", projection)
        self.assertNotIn("presentation.canDrag()", projection)
        self.assertIn("canMoveUp = canMove && index > 0", projection)
        self.assertNotIn("canMoveUp = vault.presentation.canDrag()", host)
        self.assertIn("var outcome = mover.moveOutcome(moveFrame, card, delta, lifetime::checkActive)", host)
        # A press that outlived its frame is re-planned against the live rows, carrying its own row.
        self.assertIn("mover.bind(state.cards, card)", host)
        # Only a refused write is reported as one; a stale press keeps its own sentence.
        self.assertIn("DesktopEntryMove.Outcome.NOT_SAVED -> VaultAcknowledgementKind.MOVE_NOT_SAVED", host)
        self.assertIn("else -> VaultAcknowledgementKind.MOVE_FAILED", host)
        owner = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEntryMove.kt").read_text()
        # The decision itself is shared: this adapter may not carry a second copy of the gate, the
        # neighbour check or the position arithmetic (see test_entry_move_is_shared.py).
        self.assertIn("EntryMovePolicy.plan(", owner)
        self.assertNotIn("presentation.canDrag()", owner)
        self.assertIn("enum class Outcome { MOVED, POSITION_CHANGED, NOT_ALLOWED, NOT_SAVED }", owner)

    def test_unlock_keyboard_buttons_and_enrollment_visibility(self):
        screen = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedUnlockScreen.kt").read_text()
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertNotIn("strings.unlockTitle", screen)
        self.assertNotIn("ForestTextAction", screen)
        field = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedCredentialField.kt").read_text()
        self.assertIn("SharedCredentialField(", screen)
        self.assertIn("onSubmit = submitPassword", screen)
        self.assertIn("Key.Enter || event.key == Key.NumPadEnter", field)
        self.assertIn("enabled && event.type == KeyEventType.KeyUp) onSubmit()", field)
        self.assertIn("KeyboardActions(onDone = { if (enabled) onSubmit() }, onNext = { if (enabled) onSubmit() })", field)
        self.assertIn("val canSubmit = if (hostField != null) {", screen)
        self.assertIn("!busy && password.isNotEmpty()", screen)
        self.assertNotIn("creating", screen)
        self.assertIn("onClick = submitPassword", screen)
        # Three action buttons when no host field or biometric action is supplied (unlock,
        # security key, biometric), gated alike. Chunk C15 deleted the fourth, host-ambiguous
        # hardware slot; the security-key dialog is onSecurityKeyUnlock everywhere.
        self.assertGreaterEqual(screen.count("colors = buttonColors"), 3)
        self.assertIn("if (onSecurityKeyUnlock != null) Button(", screen)
        self.assertNotIn("strings.restoreAction", screen)
        self.assertLess(screen.index("strings.unlockAction"),
                        screen.index("Text(text = strings.securityKeyUnlockAction)"))
        self.assertNotIn("onHardwareUnlock", screen)
        self.assertIn("onSecurityKeyUnlock = if (hardwareEnrolled)", host)
        self.assertIn("DesktopHardwareUnlockStore(java.io.File(location.dataDirectory)).readEnvelope()", host)

    def test_desktop_unlock_runs_off_ui_thread_and_releases_late_results(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("DesktopUnlockOperation(worker", host)
        self.assertIn("completionDelivery.dispatch(task)", host)
        delivery = (COMPOSE_HOST / "DesktopCompletionDelivery.kt").read_text()
        self.assertIn("CompletionDeliveryQueue(JvmOperationLock())", delivery)
        self.assertIn("EventQueue::invokeLater", delivery)
        self.assertIn("delivery.drain()", delivery)
        self.assertIn("onDispose { delivery.close() }", delivery)
        self.assertIn("operation.close(); worker.shutdown()", host)
        self.assertIn("if (closing || !storageAvailable()) DesktopUnlockOperation.discard(loaded)", host)
        unlock = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedUnlockScreen.kt").read_text()
        self.assertIn('password = ""\n                onSubmit(submitted)', unlock)
        self.assertIn("enabled = !busy", unlock)

    def test_compose_copy_is_live_persisted_and_expires(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertNotIn("copyCode = ::copyToken", host)
        self.assertIn("val copyFrame = copier.bind(state.cards)", host)
        self.assertIn("ExpiringClipboard(scheduler, AwtClipboard)", host)
        self.assertIn("copier.close()", host)
        self.assertIn("else if (request.immediate && request.fields.size == 1) performCopy(request, request.fields.single())", host)
        route = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/CredentialCopyPresentation.kt").read_text()
        self.assertIn('"SSH_KEY" -> CredentialCopyRoute.SSH_CHOOSER', route)
        self.assertIn('"EMAIL" -> CredentialCopyRoute.EMAIL_CHOOSER', route)
        chooser = (UI_FOUNDATION / "vault/EntryCopyDialog.kt").read_text()
        self.assertNotIn("VaultCardState", chooser)
        self.assertNotIn("EntryEditor", chooser)

    def test_manual_thumbnail_picker_uses_catalog_and_host_artwork_without_live_mutation(self):
        shared_picker = (UI_FOUNDATION / "vault/SharedThumbnailPickerDialog.kt").read_text()
        shared_artwork = (UI_FOUNDATION / "vault/VaultArtwork.kt").read_text()
        editor_owner = (UI_FOUNDATION / "vault/EntryEditorSurface.kt").read_text()
        self.assertIn("SharedThumbnailPickerContent(", editor_owner)
        self.assertIn("is EntryActionSurface.Artwork -> SharedThumbnailPickerDialog(",
                      (UI_FOUNDATION / "vault/EntryActionSurface.kt").read_text())
        self.assertIn("SharedCatalogArtworkIcon(name = name, artwork = artwork)", shared_picker)
        self.assertIn("remember(artwork, name)", shared_artwork)
        self.assertIn("ignoreCase = true", shared_picker)
        self.assertIn("LazyColumn(modifier = Modifier.height(240.dp))", shared_picker)
        self.assertNotIn("EntryEditor", shared_picker)
        adapter = (UI_MAIN / "vault/ManualEntryDialog.kt").read_text()
        form = (UI_FOUNDATION / "vault/SharedManualEntryDialog.kt").read_text()
        self.assertIn("artwork = artwork", adapter)
        self.assertIn("artwork = artwork", form)
        self.assertIn("SharedArtworkThumbnailPicker(", form)
        self.assertIn("keepOnBlank = editing,", form)
        self.assertIn("input = input.copy(thumbnail = thumbnail)", form)
        self.assertIn("{ pickingThumbnail = false }", form)
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("inputKey = addRequest, artwork = artwork", host)
        self.assertIn("manualEditPresentation(", host)
        self.assertIn("initial = initial.toPortable(), editing = true", adapter)

    def test_desktop_editing_reuses_the_form_and_rechecks_live_reveal(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("DesktopEntryEditing(vault, EntryEditor(controller, vault)::replace)", host)
        self.assertIn("presenter.isRevealed(editRequest.entryId)", host)
        self.assertIn("editing.close()", host)
        form = (UI_FOUNDATION / "vault/SharedManualEntryDialog.kt").read_text()
        self.assertIn("if (!editing)", form)
        # OTPs are added by QR codes only: the add-time kind menu and the edit-form type switcher are
        # both gone. OTP type is whatever the QR payload declares. The hash-algorithm rows remain.
        self.assertNotIn("PORTABLE_OTP_KINDS", form)
        self.assertNotIn("PORTABLE_OFFERABLE_KINDS", form)
        self.assertNotIn("EntryKindPolicy.manualCreationKindNames", form)
        self.assertNotIn("EntryKindPolicy.otpKindNames", form)
        self.assertNotIn("PORTABLE_OFFERABLE_KINDS = listOf(", form)
        self.assertIn("for (algorithm in PORTABLE_HASH_ALGORITHMS)", form)
        owner = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEntryEditing.kt").read_text()
        self.assertIn("it === request.target", owner)
        self.assertIn("release = { if (!state.containsEntry(it)) it.destroy() }", owner)

    def test_desktop_manual_creation_uses_shared_form_and_guarded_persistence(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("DesktopEntryCreation(vault)", host)
        self.assertIn("creation.close()", host)
        self.assertIn("ManualEntryDialog(", host)
        adapter = (UI_MAIN / "vault/ManualEntryDialog.kt").read_text()
        form = (UI_FOUNDATION / "vault/SharedManualEntryDialog.kt").read_text()
        self.assertIn("SharedEntryEditorDialog(", adapter)
        self.assertIn("remember(inputKey)", form)
        self.assertNotIn("rememberSaveable", form)
        self.assertIn("secretFormSubmit(input, PortableEntryDraft::withoutSecrets", form)
        self.assertIn("PasswordVisualTransformation()", form)

    def test_desktop_compose_session_lifetime_is_wired_without_swing_widgets(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text()
        self.assertIn("DesktopSessionLifetime(scheduler, controller.savedInactivityLockSeconds(), startImmediately = false)", host)
        self.assertIn("lifetime.start()", host)
        self.assertIn("DisposableEffect(presenter)", host)
        self.assertIn("presenter.lock()", host)
        self.assertIn("toolkit.removeAWTEventListener(listener)", host)
        self.assertIn("try { lifetime.close() } finally { scheduler.close(); exportWorker.shutdown() }", host)
        self.assertIn("session?.lock()", host)
        self.assertIn("source === window", host)
        for source in COMPOSE_HOST.glob("*.kt"):
            self.assertNotIn("javax.swing", source.read_text())
        gate = (ROOT / "scripts/kotlin-sandbox/compile-ui.sh").read_text()
        self.assertIn('JvmTestRunnerKt "$OUT/host-tests"', gate)

    def test_one_shared_vault_view_and_no_android_subclass(self):
        """The vault is one shared file; Android mounts it in a plain ComposeView."""
        seam = UI_MAIN / "vault/VaultView.kt"
        self.assertTrue(seam.is_file(), "missing the shared vault view")
        self.assertFalse((UI_ANDROID / "vault/VaultView.kt").exists(),
                         "the vault view must not live in androidMain")
        self.assertFalse((UI_MAIN / "vault/VaultScreen.kt").exists(),
                         "VaultScreen must not exist beside VaultView")
        text = seam.read_text(encoding="utf-8")
        self.assertIn("fun VaultView(", text)
        self.assertIn("class VaultViewHost(", text)
        self.assertIn(") : NoticePage {", text)
        self.assertIn("    fun Content() {", text)
        self.assertNotIn("AbstractComposeView", text)
        self.assertIn("fun render(next: VaultUiState)", text)
        self.assertIn("fun clear()", text)
        self.assertIn("host.close()", text)
        self.assertIn("if (host.render(next))", text)
        self.assertIn("actions = renderedActions", text)
        for forbidden in ("SecretKey", "VaultSession", "DesktopVaultState", "PasswordVault",
                          "SharedPreferences"):
            self.assertNotIn(forbidden, text)
        # No host settings object renders here (word-boundary: the portable
        # VaultSettingsSnapshot the tools menu reads is a shared contract type, not a store).
        self.assertNotRegex(text, r"(?<!Vault)\bSettings\b")
        self.assertNotIn("VaultEntryCard(", text)
        self.assertNotIn("Column(", text)

    def test_android_stub_does_not_allow_subclassing_final_compose_view(self):
        stub = (COMPOSE_STUBS / "android/androidx/compose/ui/platform/ComposeView.kt").read_text()
        self.assertIn("abstract class AbstractComposeView(", stub)
        self.assertIn("abstract fun Content()", stub)
        self.assertIn("class ComposeView(", stub)
        self.assertNotIn("open class ComposeView", stub)
        self.assertIn(": AbstractComposeView(context, attrs, defStyleAttr)", stub)

    def test_sandbox_gate_compiles_the_frame_layer_without_compose(self):
        gate = SANDBOX / "compile-ui.sh"
        self.assertTrue(gate.is_file(), "missing the ui-foundation sandbox compile gate")
        text = gate.read_text(encoding="utf-8")
        self.assertIn("stubs-compose", text)
        self.assertIn("JVM_ADAPTERS_MAIN", text)
        self.assertIn("no android/androidx/Compose stubs", text)
        self.assertIn("JvmTestRunnerKt", text)
        # Discovery is by find, so a new source file cannot silently sit outside the gate.
        self.assertIn('find "$JVM_ADAPTERS_MAIN" -name', text)
        self.assertIn('find "$UI_MAIN" -name', text)
        self.assertIn('find "$ROOT/ui-foundation/src/commonMain/kotlin" -name', text)
        self.assertIn('find "$ROOT/ui-contract/src/commonMain/kotlin" -name', text)
        # The host is part of the same gate: it is compiled against the compiled :desktop engine
        # and the Compose Desktop stubs, not left to the first real Gradle build.
        self.assertIn("desktop-compose/src/main/kotlin", text)
        self.assertTrue((COMPOSE_STUBS / "desktop").is_dir(), "missing Compose Desktop window stubs")
        # The Android seam is type-checked too, against the app's own Android stubs.
        self.assertIn("ui-foundation/src/androidMain/kotlin", text)
        self.assertIn("stubs/android", text)
        self.assertTrue((COMPOSE_STUBS / "android").is_dir(), "missing Compose Android platform stubs")
        self.assertTrue((COMPOSE_STUBS / "README.md").is_file(), "Compose stubs need their own limits note")

    def test_desktop_entry_actions_and_tag_rule_cycling_use_shared_dialogs(self):
        actions = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEntryActions.kt").read_text(encoding="utf-8")
        self.assertIn("QrCodeImage.matrixFor", actions)
        self.assertNotIn("state.setTags(", actions)
        self.assertIn("state.setCounter(", actions)

        host = (COMPOSE_HOST / "ComposeMain.kt").read_text(encoding="utf-8")
        self.assertIn("DesktopEntryActions(", host)
        self.assertIn("EntryActionPresentationContent(EntryActionPresentation(", host)
        self.assertIn("kind = actionRequest.surface", host)
        self.assertNotIn("when (actionRequest.surface)", host)
        owner = (UI_FOUNDATION / "vault/EntryActionSurface.kt").read_text()
        for kind in ("QR", "COUNTER"):
            self.assertIn("PortableEntryActionKind." + kind + " ->", owner)
        self.assertNotIn("saveTagFunctionality", host)

        components = (UI_MAIN / "vault/VaultComponents.kt").read_text(encoding="utf-8") + card_render_chain()
        self.assertNotIn("onCycleTagRule", (UI_MAIN / "vault/VaultView.kt").read_text())

    def test_cross_platform_credential_copy_and_desktop_hide_issuer_parity(self):
        prefs = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PreferencesExport.kt").read_text(encoding="utf-8")
        self.assertIn('const val UI_HIDE_ISSUER = "ui_hide_issuer"', prefs)
        self.assertIn("Setting(UI_HIDE_ISSUER, Kind.BOOLEAN)", prefs)

        copy_ctrl = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEntryCopy.kt").read_text(encoding="utf-8")
        self.assertIn("CredentialCopyPresentation.route(", copy_ctrl)
        self.assertIn("PASSWORD_USERNAME", copy_ctrl)
        editor_fields = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/EntryEditor.kt").read_text(encoding="utf-8")
        for field in ("EMAIL_INCOMING_PASSWORD", "EMAIL_OUTGOING_PASSWORD"):
            self.assertIn(field, editor_fields)

        android_ctrl = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt").read_text(encoding="utf-8")
        self.assertIn("chooseEmailPasswordToCopy(", android_ctrl)
        self.assertIn("choosePasswordFieldToCopy(", android_ctrl)

    def test_selective_email_export_per_entry_exports_and_display_search_parity(self):
        prefs = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PreferencesExport.kt").read_text(encoding="utf-8")
        for key in ("UI_SHOW_PREV_TOKEN", "UI_SPLIT_GROUP_SIZE", "UI_SEARCH_INCLUDES"):
            self.assertIn(key, prefs)

        email_exp = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEmailExport.kt").read_text(encoding="utf-8")
        self.assertIn("fun openSelective(", email_exp)
        shared_ctrl = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/PlaintextExport.kt").read_text(encoding="utf-8")
        self.assertIn("fun choose(", shared_ctrl)

        entry_actions = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEntryActions.kt").read_text(encoding="utf-8")
        self.assertIn("fun openQr(", entry_actions)
        self.assertNotIn("EXPORT_PASSWORD_CSV", entry_actions)
        self.assertNotIn("EXPORT_PASSWORD_ARCHIVE", entry_actions)
        pw_exp = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopPasswordExport.kt").read_text(encoding="utf-8")
        self.assertNotIn("fun openSingle(", pw_exp)
        arch_exp = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopArchiveExport.kt").read_text(encoding="utf-8")
        self.assertNotIn("fun openSingle(", arch_exp)
        portable_screen = (UI_FOUNDATION / "vault/PortableVaultScreen.kt").read_text(encoding="utf-8") + card_render_chain()
        self.assertNotIn('onCard(card.index, "more")', portable_screen)
        self.assertNotIn('onCard(card.index, "details")', portable_screen)

        shared_layout = (UI_FOUNDATION / "vault/SharedCardLayoutDialog.kt").read_text(encoding="utf-8")
        self.assertIn("showPreviousToken", shared_layout)
        self.assertIn("tokenGroupSize", shared_layout)
        self.assertIn("onSaveSelection: (PortableCardDisplaySelection) -> Unit", shared_layout)
        self.assertNotIn("onSaveDisplay:", shared_layout)

        ios_vc = read_portable_surface_chain()
        self.assertIn('"searchIncludes"', ios_vc)
        self.assertIn("SettingsSurfaceContent(SettingsSurface.CardDisplay(", ios_vc)
        self.assertIn("CardDisplayFields.values(selection).forEach { (key, value) ->", ios_vc)
        self.assertIn("surfaceActions.change(key, value)", ios_vc)
        fields = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/CardDisplayFlow.kt").read_text()
        self.assertIn('"showPreviousToken" to showPreviousToken.toString(), "tokenGroupSize" to (tokenGroupSize ?: 3).toString()', fields)

    def test_shared_email_editors_drag_reordering_and_individual_countdown_parity(self):
        for shared_name in ("SharedEmailEditDialog.kt", "SharedEmailPasswordDialog.kt", "SharedEmailSettingsDialog.kt"):
            shared_file = UI_FOUNDATION / "vault" / shared_name
            self.assertTrue(shared_file.is_file(), f"missing {shared_name} in :ui-foundation")

        for adapter_name, shared_call in (
            ("EmailEditDialog.kt", "fun emailEditPresentation("),
            ("EmailPasswordDialog.kt", "EmailEditorSurfaceContent(emailPasswordPresentation("),
            ("EmailSettingsDialog.kt", "EmailEditorSurfaceContent(emailSettingsPresentation("),
        ):
            adapter_text = (UI_MAIN / "vault" / adapter_name).read_text(encoding="utf-8")
            self.assertIn(shared_call, adapter_text)

        host = (COMPOSE_HOST / "ComposeMain.kt").read_text(encoding="utf-8")
        self.assertIn("editing.openEmailPasswords(detailsRequest.entryId)", host)
        self.assertIn("editing.submitEmailSettings(editRequest, input, presenter.isRevealed(editRequest.entryId), lifetime::checkActive)", host)
        self.assertIn("editing.submitEmailPasswords(editRequest, input, presenter.isRevealed(editRequest.entryId), lifetime::checkActive)", host)
        self.assertIn("layoutSettings.flow(it, lifetime::checkActive)", host)
        self.assertIn("showIndividualCountdowns = controller.savedShowIndividualTimeouts()",
                      (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopLayoutSettings.kt").read_text())

        android_dialogs = (UI_ANDROID / "host/ComposeDialogViews.kt").read_text(encoding="utf-8")
        self.assertIn("class EmailSettingsComposeView(", android_dialogs)
        self.assertIn("class EmailPasswordComposeView(", android_dialogs)
        self.assertIn("var secretsVisible by remember { mutableStateOf(false) }", android_dialogs)

        android_ctrl = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt").read_text(encoding="utf-8")
        self.assertIn("AndroidCardCommand.EMAIL_DETAILS ->", android_ctrl)
        self.assertIn("openEmailSettingsEditor(", android_ctrl)
        self.assertIn("openEmailPasswordEditor(", android_ctrl)

        drag_contract = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableEntryDrag.kt").read_text(encoding="utf-8")
        self.assertIn("fun portableEntryDragDirection(", drag_contract)
        portable_screen = (UI_FOUNDATION / "vault/PortableVaultScreen.kt").read_text(encoding="utf-8") + card_render_chain()
        self.assertIn("detectDragGesturesAfterLongPress(", portable_screen)
        self.assertIn("portableEntryDragDirection(", portable_screen)

        prefs = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PreferencesExport.kt").read_text(encoding="utf-8")
        self.assertIn('const val UI_SHOW_INDIVIDUAL_TIMEOUTS = "ui_show_individual_timeouts"', prefs)
        self.assertIn("Setting(UI_SHOW_INDIVIDUAL_TIMEOUTS, Kind.BOOLEAN)", prefs)

    def test_all_ui_module_forms_and_components_delegate_to_ui_foundation(self):
        for adapter_rel, shared_calls in (
            ("unlock/UnlockScreen.kt", ("StartupSurface.Unlock(",)),
            ("vault/EmailDetailsDialog.kt", ("EmailEditorSurfaceContent(EmailEditorSurface.Details(",)),
            ("vault/EmailEditDialog.kt", ("fun emailEditPresentation(",)),
            ("vault/EmailEntryDialog.kt", ("EntryEditorSurfaceContent(EntryEditorSurface.Email(",)),
            ("vault/EmailPasswordDialog.kt", ("EmailEditorSurfaceContent(emailPasswordPresentation(",)),
            ("vault/EmailSettingsDialog.kt", ("EmailEditorSurfaceContent(emailSettingsPresentation(",)),
            ("vault/ManualEntryDialog.kt", ("SharedEntryEditorDialog(",)),
            ("vault/PasswordEntryDialog.kt", ("EntryEditorSurfaceContent(passwordEntryPresentation(",)),
            ("vault/PasswordImportDialog.kt", ("ImportSurfaceContent(ImportSurface.Password(",)),
            ("vault/VaultEntryDialog.kt", ("SharedVaultEntryDialog(",)),
            ("vault/VaultView.kt", ("SharedVaultScreenContent(",)),
        ):
            adapter_text = (UI_MAIN / adapter_rel).read_text(encoding="utf-8") + (card_render_chain() if adapter_rel == "vault/VaultComponents.kt" else "")
            for call in shared_calls:
                self.assertIn(call, adapter_text, f"{adapter_rel} must delegate to {call}")
            self.assertNotIn("AlertDialog(", adapter_text, f"{adapter_rel} should not own a second AlertDialog")

        portable_screen = (UI_FOUNDATION / "vault/PortableVaultScreen.kt").read_text(encoding="utf-8") + card_render_chain()
        for call in ("SharedVaultTopBar(", "SharedVaultEmptyState(",
                     "SharedVaultEntryCard(", "SharedVaultCodeArea("):
            self.assertIn(call, portable_screen)
        self.assertIn('longPress = PortableCardCommands.COUNTER', portable_screen)
        self.assertIn("card.visibleRevealedContent()", portable_screen)
        self.assertIn("card.visibleDetailLabel()", portable_screen)

        ios_host = (ROOT / "ios/App/Sources/ComposeVaultHost.swift").read_text(encoding="utf-8")
        self.assertIn('EntryModalPresentation.shared.plan(action: action,', ios_host)
        # The effect word, not the enum: `EntryModalEffect.DELETE` exports as `delete`, a C++ keyword
        # the framework header cannot offer Swift, so the host switches on `plan.effectWord`.
        self.assertIn('case "counter": draft = ["counter": String(entry.counter)]', ios_host)
        self.assertIn('switch plan.effectWord {', ios_host)
        self.assertIn("revealedContent: revealedContent", ios_host)
        self.assertIn("detailLabel: detailLabel", ios_host)

    def test_end_to_end_email_details_archive_export_and_desktop_edit_reveal_parity(self):
        host = (COMPOSE_HOST / "ComposeMain.kt").read_text(encoding="utf-8")
        self.assertIn("viewEmailDetails = { card ->", host)
        self.assertIn("emailDetails.open(card.id, presenter.isRevealed(card.id))", host)
        self.assertIn("plan.contains(PreferencesExport.UI_SHOW_INDIVIDUAL_TIMEOUTS)", host)
        self.assertNotIn("presenter.entryRemoved(editRequest.entryId)", host)
        self.assertIn("archiveExporter.openForEntry(editRequest.entryId, target, lifetime::checkActive)", host)

        components = (UI_MAIN / "vault/VaultComponents.kt").read_text(encoding="utf-8") + card_render_chain()
        self.assertIn("email = card.kind == VaultEntryKind.EMAILS", components)
        self.assertIn("if (actions.onViewEmailDetails != null) add(PortableCardCommands.EMAIL_DETAILS)", components)
        self.assertIn("if (facts.email) addCommand(PortableCardCommands.EMAIL_DETAILS, VaultCardCommandWord.EMAIL_DETAILS)", components)
        self.assertIn("VaultCardCommandWord.EMAIL_DETAILS -> strings.emailDetails", components)

        email_edit = (UI_FOUNDATION / "vault/SharedEmailEditDialog.kt").read_text(encoding="utf-8")
        self.assertIn("onViewDetails: (() -> Unit)? = null", email_edit)
        # The email editor takes its action words from `EmailDialogStrings`; the other two still
        # carry the literal, which is why they are the next slices of this work.
        self.assertIn("text = strings.viewDetails", email_edit)

        password_edit = (UI_FOUNDATION / "vault/SharedPasswordEntryDialog.kt").read_text(encoding="utf-8")
        self.assertIn("onExportArchive: (() -> Unit)? = null", password_edit)
        self.assertIn("text = strings.exportArchive,", password_edit)

    def test_the_drag_carry_walks_one_card_and_a_swap_starts_the_rest_over(self):
        """Two reports of a dragged row running away; the second on the merged first fix.

        The rule is a pure function, so the numbers that decide the pace are asserted here as
        source and behaviourally in `SharedFrameRulesTest`: a walking pace of 1.2 card heights a
        second, and a clock whose swap clears the rest so the next row has to earn it again.
        """
        shared_screen = (UI_FOUNDATION / "vault/SharedVaultScreen.kt").read_text(encoding="utf-8")
        self.assertIn("rowsPerSecond: Float = 1.2f,", shared_screen)
        renderer = (UI_FOUNDATION / "vault/SharedVaultRenderer.kt").read_text(encoding="utf-8")
        self.assertIn("fun swapped() { zoneMs = 0L; settleMs = 1L }", renderer)
        self.assertIn("dragScroll.swapped()", renderer)
        # A crawl is a fraction of a pixel a frame, and the list moves in whole pixels: the
        # remainder has to be carried to the next frame rather than rounded away every frame.
        self.assertIn("pendingPx.toInt().toFloat()", renderer)
        self.assertIn("listState.scrollBy(step)", renderer)

    def test_cross_platform_manage_tags_password_details_and_portable_sort_bar_parity(self):
        shared_screen = (UI_FOUNDATION / "vault/SharedVaultScreen.kt").read_text(encoding="utf-8")
        self.assertIn("fun sharedVaultViewportScroll(", shared_screen)
        self.assertIn("fun SharedVaultDraggedItemBox(", shared_screen)

        vault_screen = (UI_MAIN / "vault/VaultView.kt").read_text(encoding="utf-8") + card_render_chain()
        portable_screen = (UI_FOUNDATION / "vault/PortableVaultScreen.kt").read_text(encoding="utf-8") + card_render_chain()
        for screen in (vault_screen, portable_screen):
            self.assertIn("sharedVaultViewportScroll(", screen)
            self.assertIn("SharedVaultDraggedItemBox(", screen)
        # There is no sort bar and no order chip left to draw: the rows carry the arrows instead.
        self.assertNotIn("SharedVaultSortBar(", portable_screen)
        self.assertNotIn('onTool("sortIndex:', portable_screen)
        self.assertIn("reorder = SharedReorderStrings(strings.moveUp, strings.moveDown)", portable_screen)

        for rel in (
            "vault/SharedManualEntryDialog.kt",
            "vault/SharedEmailEditDialog.kt",
            "vault/SharedPasswordEntryDialog.kt",
        ):
            src = (UI_FOUNDATION / rel).read_text(encoding="utf-8")
            self.assertNotIn("onManageTags", src)
            # Tag editing is retired on every platform, not a hidden native-only action.
            expected = "text = strings.manageTags"
            self.assertNotIn(expected, src)

        password_edit = (UI_FOUNDATION / "vault/SharedPasswordEntryDialog.kt").read_text(encoding="utf-8")
        self.assertIn("onViewDetails: (() -> Unit)? = null", password_edit)
        self.assertIn('text = strings.viewDetails', password_edit)

        desktop_actions = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEntryActions.kt").read_text(encoding="utf-8")
        self.assertIn("PASSWORD_DETAILS", desktop_actions)
        self.assertIn("fun openPasswordDetails(", desktop_actions)

        desktop_host = (COMPOSE_HOST / "ComposeMain.kt").read_text(encoding="utf-8")
        self.assertNotIn("entryActions.openTags(", desktop_host)
        self.assertIn("entryActions.openPasswordDetails(editRequest.entryId, presenter.isRevealed(editRequest.entryId), lifetime::checkActive)", desktop_host)
        self.assertIn("detailsText = actionRequest.detailsText.takeIf { revealed }", desktop_host)
        self.assertIn("PortableEntryActionKind.PASSWORD_DETAILS", (UI_FOUNDATION / "vault/EntryActionSurface.kt").read_text())

        android_controller = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt").read_text(encoding="utf-8")
        self.assertNotIn("manageTagsFromComposeEditor", android_controller)
        self.assertIn("openPasswordDetailsDialog(actual)", android_controller)

        ios_vc = read_portable_surface_chain()
        self.assertNotIn('onAction("tags")', ios_vc)

        ios_host = (ROOT / "ios/App/Sources/ComposeVaultHost.swift").read_text(encoding="utf-8")
        self.assertNotIn("sortOptions:", ios_host)
        self.assertNotIn('action.hasPrefix("sortIndex:")', ios_host)
        self.assertNotIn('case "sort"', ios_host)

    def test_shared_filter_header_and_card_label_thumbnail_display_parity(self):
        shared_components = (UI_FOUNDATION / "vault/SharedVaultComponents.kt").read_text(encoding="utf-8") + card_render_chain()
        self.assertIn("fun SharedVaultFilterHeader(", shared_components)

        page = (UI_FOUNDATION / "vault/SharedVaultPage.kt").read_text(encoding="utf-8")
        self.assertEqual(1, page.count("SharedVaultFilterHeader("),
                         "the one vault page owns the only filter band")
        for name, screen in (
            ("vault/VaultView.kt", UI_MAIN / "vault/VaultView.kt"),
            ("vault/PortableVaultScreen.kt", UI_FOUNDATION / "vault/PortableVaultScreen.kt"),
        ):
            text = screen.read_text(encoding="utf-8") + card_render_chain()
            self.assertNotIn("SharedVaultFilterHeader(", text,
                             f"{name} must not lay out a second filter band")

        prefs = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PreferencesExport.kt").read_text(encoding="utf-8")
        self.assertIn('const val UI_LABEL_DISPLAY = "ui_label_display"', prefs)
        self.assertIn('const val UI_SHOW_THUMBNAILS = "ui_show_thumbnails"', prefs)
        self.assertIn("Setting(UI_LABEL_DISPLAY, Kind.STRING)", prefs)
        self.assertIn("Setting(UI_SHOW_THUMBNAILS, Kind.BOOLEAN)", prefs)

        shared_layout = (UI_FOUNDATION / "vault/SharedCardLayoutDialog.kt").read_text(encoding="utf-8")
        self.assertIn("labelDisplay: PortableLabelDisplay? = null", shared_layout)
        self.assertIn("showThumbnails: Boolean? = null", shared_layout)
        self.assertIn("onSaveSelection: (PortableCardDisplaySelection) -> Unit", shared_layout)
        self.assertNotIn("onSaveFullDisplay:", shared_layout)

        desktop_host = (COMPOSE_HOST / "ComposeMain.kt").read_text(encoding="utf-8")
        # The controller bindings live in the shared layout-settings factory the host calls.
        desktop_settings = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopLayoutSettings.kt").read_text(encoding="utf-8")
        self.assertIn("DesktopLayoutSettings.from(vault, controller)", desktop_host)
        self.assertIn("controller.savedLabelDisplay()", desktop_settings)
        self.assertIn("controller.savedShowThumbnails()", desktop_settings)
        self.assertIn("plan.contains(PreferencesExport.UI_LABEL_DISPLAY)", desktop_host)
        self.assertIn("plan.contains(PreferencesExport.UI_SHOW_THUMBNAILS)", desktop_host)

    def test_complete_card_display_tap_modes_and_uri_camera_scan_are_shared(self):
        portable = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortablePresentation.kt").read_text(encoding="utf-8")
        self.assertIn("enum class PortableTapMode", portable)
        self.assertIn("val labelSizeSp: Int = PortableCardDisplayDefaults.labelSizeSp", portable)
        self.assertIn("val highlightExpiringTokens: Boolean = PortableCardDisplayDefaults.highlightExpiringTokens", portable)
        self.assertIn("val tapSingleName: String = PortableCardDisplayDefaults.tapSingle.name", portable)
        self.assertIn("val tapDoubleName: String = PortableCardDisplayDefaults.tapDouble.name", portable)

        shared_layout = (UI_FOUNDATION / "vault/SharedCardLayoutDialog.kt").read_text(encoding="utf-8")
        self.assertIn("labelSizeSp: Int? = null", shared_layout)
        self.assertIn("highlightExpiringTokens: Boolean? = null", shared_layout)
        self.assertIn("tapSingle: PortableTapMode? = null", shared_layout)
        self.assertIn("tapDouble: PortableTapMode? = null", shared_layout)
        self.assertIn("onSaveSelection: (PortableCardDisplaySelection) -> Unit", shared_layout)
        self.assertNotIn("onSaveCompleteDisplay:", shared_layout)

        uri_dialog = (UI_FOUNDATION / "vault/UriImportDialog.kt").read_text(encoding="utf-8")
        self.assertIn("onScanCamera: ((Boolean) -> Unit)? = null", uri_dialog)
        self.assertIn("text = strings.scanCamera", uri_dialog)

        compose_views = (ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text(encoding="utf-8")
        self.assertIn("private val onScanCamera: ((allowAdditional: Boolean) -> Unit)? = null", compose_views)

        prefs = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PreferencesExport.kt").read_text(encoding="utf-8")
        self.assertIn('const val UI_LABEL_SIZE_SP = "ui_label_size_sp"', prefs)
        self.assertIn('const val UI_HIGHLIGHT_TOKEN = "ui_highlight_token"', prefs)
        self.assertIn('const val UI_TAP_SINGLE = "ui_tap_single"', prefs)
        self.assertIn('const val UI_TAP_DOUBLE = "ui_tap_double"', prefs)

        desktop_host = (COMPOSE_HOST / "ComposeMain.kt").read_text(encoding="utf-8")
        desktop_settings = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopLayoutSettings.kt").read_text(encoding="utf-8")
        self.assertIn("DesktopLayoutSettings.from(vault, controller)", desktop_host)
        self.assertIn("controller.savedLabelSizeSp()", desktop_settings)
        self.assertIn("controller.savedHighlightToken()", desktop_settings)
        self.assertIn("controller.savedTapSingle()", desktop_settings)
        self.assertIn("controller.savedTapDouble()", desktop_settings)
        self.assertIn("CardDisplayFlowContent(displayFlow,", desktop_host)
        self.assertIn("presenter.setDisplaySelection(displayFlow.selection)", desktop_host)
        for field in ("labelSizeSp = controller.savedLabelSizeSp()", "highlightExpiringTokens = controller.savedHighlightToken()",
                      "tapSingle = controller.savedTapSingle()", "tapDouble = controller.savedTapDouble()"):
            self.assertIn(field, desktop_settings)

    def test_shared_artwork_global_progress_reveal_timeout_and_entry_details_parity(self):
        self.assertFalse((UI_MAIN / "vault/VaultArtwork.kt").exists())
        foundation_artwork = (UI_FOUNDATION / "vault/VaultArtwork.kt").read_text(encoding="utf-8")
        self.assertIn("fun interface VaultArtwork", foundation_artwork)
        self.assertIn("fun SharedIssuerArtwork(", foundation_artwork)
        self.assertIn("fun SharedCatalogArtworkIcon(", foundation_artwork)

        shared_components = (UI_FOUNDATION / "vault/SharedVaultComponents.kt").read_text(encoding="utf-8") + card_render_chain()
        self.assertIn("fun SharedVaultGlobalProgressBar(", shared_components)

        vault_screen = (UI_MAIN / "vault/VaultView.kt").read_text(encoding="utf-8") + card_render_chain()
        portable_screen = (UI_FOUNDATION / "vault/PortableVaultScreen.kt").read_text(encoding="utf-8") + card_render_chain()
        self.assertIn("SharedVaultGlobalProgressBar(", vault_screen)
        self.assertIn("SharedVaultGlobalProgressBar(", portable_screen)

        shared_manual = (UI_FOUNDATION / "vault/SharedManualEntryDialog.kt").read_text(encoding="utf-8")
        self.assertIn("onViewDetails: (() -> Unit)? = null", shared_manual)
        self.assertIn("ForestTextAction(text = strings.viewDetails, onClick = {", shared_manual)
        self.assertIn("if (EntryEditorActionPolicy.manualDetails(editing, input.kind, busy)) viewDetails()", shared_manual)

        main_activity = read_main_activity()
        self.assertIn("onViewEmailDetails = { published.perform(it.id, AndroidCardCommand.EMAIL_DETAILS) }", main_activity)

        android_controller = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt").read_text(encoding="utf-8")
        self.assertIn("EntryEditorAction.DETAILS) { openManualEntryDetailsDialog(it) }", android_controller)

        desktop_actions = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEntryActions.kt").read_text(encoding="utf-8")
        self.assertIn("ENTRY_DETAILS", desktop_actions)
        self.assertIn("fun openEntryDetails(", desktop_actions)

        desktop_host = (COMPOSE_HOST / "ComposeMain.kt").read_text(encoding="utf-8")
        self.assertIn("entryActions.openEntryDetails(", desktop_host)
        desktop_settings = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopLayoutSettings.kt").read_text(encoding="utf-8")
        self.assertIn("controller.savedHideGlobalTimeout()", desktop_settings)
        self.assertIn("controller.savedTapToRevealTimeoutSeconds()", desktop_settings)
        # The hideable token-usage notice is retired with the sort menu on every host.
        self.assertNotIn("showUsedTokensNotice", desktop_host)

    def test_unified_entry_creation_supports_website_passwords_artwork_and_empty_state_cta(self):
        shared_pw = (UI_FOUNDATION / "vault/SharedPasswordEntryDialog.kt").read_text(encoding="utf-8")
        self.assertIn("editing: Boolean = true", shared_pw)
        self.assertIn("!editing -> strings.addTitle", shared_pw)
        self.assertIn("confirmLabel = if (editing) strings.save else strings.add,", shared_pw)
        self.assertIn("text = strings.switchToManual,", shared_pw)

        shared_manual = (UI_FOUNDATION / "vault/SharedManualEntryDialog.kt").read_text(encoding="utf-8")
        self.assertIn("onSwitchToPassword: (() -> Unit)? = null", shared_manual)
        self.assertIn("ForestTextAction(text = strings.switchToPassword", shared_manual)

        shared_email = (UI_FOUNDATION / "vault/SharedEmailAccountDialog.kt").read_text(encoding="utf-8")
        self.assertIn("thumbnailNames: List<String> = emptyList()", shared_email)
        self.assertIn("ForestTextAction(text = strings.chooseArtwork", shared_email)
        self.assertIn("onSwitchToPassword: (() -> Unit)? = null", shared_email)

        manual_adapter = (UI_MAIN / "vault/ManualEntryDialog.kt").read_text(encoding="utf-8")
        router = (UI_FOUNDATION / "vault/SharedEntryEditorDialog.kt").read_text()
        self.assertIn("enum class EntryCreationMode { MANUAL, PASSWORD, EMAIL }", (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EntryCreationMode.kt").read_text())
        self.assertNotIn("enum class EntryCreationMode", manual_adapter)
        self.assertIn("onPasswordSubmit: ((PasswordEntryInput) -> Unit)? = null", manual_adapter)

        vault_screen = (UI_MAIN / "vault/VaultView.kt").read_text(encoding="utf-8") + card_render_chain()
        self.assertIn("val addLabel = strings.addEntryTitle(state.filter.category)", vault_screen)
        self.assertIn("actions.onAddEntry?.let { VaultScreenAction(addLabel, invoke = it) } else null", vault_screen)
        self.assertIn("actionLabel = emptyAction?.label", vault_screen)

        desktop_creation = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEntryCreation.kt").read_text(encoding="utf-8")
        self.assertIn("fun preparePassword(", desktop_creation)

        desktop_host = (COMPOSE_HOST / "ComposeMain.kt").read_text(encoding="utf-8")
        self.assertIn("creation.preparePassword(addRequest, input, lifetime::checkActive, ::beginCreation)", desktop_host)
        # Adding opens the creation form; the otpauth:// route is a tools row, so the add action
        # does not launch the URI importer any more.
        self.assertIn("creation.open(presenterHolder[0]?.filter?.category)", desktop_host)
        self.assertNotIn("EntryEditorRouting.qrImportForAdd", desktop_host)

        android_controller = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt").read_text(encoding="utf-8")
        self.assertIn("fun openPasswordCreation(): Boolean", android_controller)
        self.assertIn("onPasswordSubmit = { input ->", android_controller)

    def test_unlock_creation_password_change_and_vault_card_tag_parity(self):
        unlock_adapter = (UI_MAIN / "unlock/UnlockScreen.kt").read_text(encoding="utf-8")
        # The unlock adapter is unlock-only: creation is the shared wizard's job on every build.
        self.assertNotIn("creating", unlock_adapter)
        self.assertNotIn("onCreate", unlock_adapter)

        desktop_host = (COMPOSE_HOST / "ComposeMain.kt").read_text(encoding="utf-8")
        # First run is the shared wizard on every build; this host no longer owns a creating form.
        self.assertIn("creating = !controller.isInitialized()", desktop_host)
        self.assertIn("setup = {", desktop_host)
        self.assertIn("StartupSurface.Setup(", desktop_host)
        self.assertNotIn("UnlockScreen(", desktop_host)
        self.assertNotIn("SharedUnlockScreen(", desktop_host)
        self.assertIn("onCreate = { password, _ ->", desktop_host)

        components = (UI_MAIN / "vault/VaultComponents.kt").read_text(encoding="utf-8") + card_render_chain()
        # Both screen-reader descriptions come from the value, so a translated vault reads its controls
        # aloud in its own language. They were English literals in this adapter until the R1 slice.
        self.assertNotIn("strings.tagRuleDescription", (UI_MAIN / "vault/VaultView.kt").read_text())
        self.assertIn("contentDescription = action.description", components)
        self.assertIn("strings.clearFiltersDescription", (UI_MAIN / "vault/VaultView.kt").read_text())
        self.assertNotIn("card.tags", components)
        # The description is a formatter in the shared value, not a prefix glued on in the renderer.
        self.assertIn("strings.codeDescription(token.toCharArray().joinToString(\" \"))", components)
        area = (UI_FOUNDATION / "vault/SharedCodeAreaStrings.kt").read_text(encoding="utf-8")
        self.assertIn('val codeDescription: (String) -> String = { spaced -> "Code $spaced" }', area)
        self.assertIn('previousToken = content.previousToken', components)

        portable_screen = (UI_FOUNDATION / "vault/PortableVaultScreen.kt").read_text(encoding="utf-8") + card_render_chain()
        self.assertIn("if (facts.counter) addCommand(PortableCardCommands.STEP, VaultCardCommandWord.STEP,", portable_screen)
        self.assertIn('STEP("Next code")', portable_screen)

        compose_views = (UI_ANDROID / "host/ComposeDialogViews.kt").read_text(encoding="utf-8")
        self.assertIn("class PasswordChangeComposeView(", compose_views)
        self.assertIn("PasswordChangeSurfaceContent(PasswordChangeSurface.Form(", compose_views)

        android_vault = (UI_MAIN / "vault/VaultView.kt").read_text(encoding="utf-8")
        self.assertIn("onSwitchToManual = creatingEmail.onSwitchToManual?.let", android_vault)
        self.assertIn("onSwitchToPassword = creatingEmail.onSwitchToPassword?.let", android_vault)
        self.assertIn("onSwitchToManual = creatingPassword.onSwitchToManual?.let", android_vault)
        self.assertIn("onSwitchToEmail = creatingPassword.onSwitchToEmail?.let", android_vault)

        main_activity = read_main_activity()
        self.assertIn("onAddEntry = { controller.openAddEntry() }", main_activity)
        self.assertNotIn("controller.openAddEntry {", main_activity)
        self.assertIn("fun MainActivity.openPasswordChangeDialog()", main_activity)
        self.assertIn("PasswordChangeComposeView(", main_activity)
        self.assertIn("passwordChangePrompt?.dismiss()", main_activity)


if __name__ == "__main__":
    unittest.main()
