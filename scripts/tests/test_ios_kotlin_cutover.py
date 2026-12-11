"""Cutover source guards, not Kotlin/Native compilation or Apple service tests."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "ios/App/Sources"
NATIVE = ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/platform"


class IosKotlinCutoverTest(unittest.TestCase):
    def test_removed_native_services_are_called_through_kotlin(self):
        for retired in ("CodeFormat.swift", "Clipboard.swift", "QrImageReader.swift", "ForestPalette.swift", "AboutInfo.swift"):
            self.assertFalse((APP / retired).exists(), retired)
        vault = (APP / "ComposeVaultHost.swift").read_text()
        self.assertIn("PortableCodeFormat.shared.grouped(code:", vault)
        self.assertIn("PortableCodeFormat.shared.secondsRemaining(kind:", vault)
        self.assertIn("IosClipboard.shared.writeCode(code:", vault)
        self.assertIn("IosClipboard.shared.writeCodeUntil(code:", vault)
        root = (APP / "AppRootViewController.swift").read_text()
        self.assertIn("import OfflineOTPPresentation", root)
        self.assertIn("IosQrImageReader.shared.payload(image:", root)

    def test_the_entry_form_is_called_through_the_contract(self):
        """
        The entry form's rows belong to the contract; the host supplies values only. Nothing here compiles
        Swift (no toolchain in this environment, and `ios.yml` is dispatch-only), so this pins the call
        site to the Kotlin signature instead: the two cannot drift apart silently.
        """
        controller = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"
                      / "PortableVaultController.kt").read_text(encoding="utf-8")
        self.assertIn("fun manualEntrySurface(editing: Boolean, catalog: List<String>, canShowQr: Boolean = false,\n"
                      "                           qrSize: Int = 0, qrBits: String = \"\"): PortableSurfaceState", controller)
        host = (APP / "ComposeVaultHost.swift").read_text(encoding="utf-8")
        call = host[host.index("controller.manualEntrySurface("):]
        call = call[:call.index(")\n")]
        for label in ("editing:", "catalog:", "canShowQr:", "qrSize: Int32(", "qrBits:"):
            self.assertIn(label, call, label)
        # The rows, their order and the mode are the contract's now, so the builder spells none of them.
        block = host[host.index("private func editorSurface()"):]
        block = block[:block.index("private func")]
        self.assertNotIn("row(", block)
        self.assertNotIn('"Add entry"', host)
        self.assertNotIn('"Edit entry"\n            sections', host)

    def test_the_per_entry_surfaces_are_the_contract_s(self):
        """
        The action sheet, details page, copy pickers, password editor and QR overlay were built in
        `ComposeVaultHost.swift`, titles included, which is why they existed only on iOS. They are
        `VaultOperationSurfaces` now and the host hands over a `PortableEntrySummary` instead.
        """
        surfaces = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"
                    / "VaultOperationSurfaces.kt").read_text(encoding="utf-8")
        for function in ("fun entryActions(summary: PortableEntrySummary)",
                         "fun entryDetails(summary: PortableEntrySummary, secretsVisible: Boolean)",
                         "fun copySelect(summary: PortableEntrySummary)",
                         "fun copyPasswordSelect(summary: PortableEntrySummary)",
                         "fun passwordEdit(draft: Map<String, String>, summary: PortableEntrySummary",
                         "fun qr(payload: String, matrixSize: Int, matrixBits: String, key: String)"):
            self.assertIn(function, surfaces, function)
        controller = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"
                      / "PortableVaultController.kt").read_text(encoding="utf-8")
        for call in ("entryActionsSurface(", "entryDetailsSurface(", "selectCopySurface(",
                     "selectPasswordCopySurface(", "passwordEditSurface(", "qrSurface("):
            self.assertIn(call, controller, call)
        host = (APP / "ComposeVaultHost.swift").read_text(encoding="utf-8")
        for call in ("controller.entryActionsSurface(summary:", "controller.entryDetailsSurface(summary:",
                     "controller.selectCopySurface(summary:", "controller.selectPasswordCopySurface(summary:",
                     "controller.passwordEditSurface(summary:", "controller.qrSurface(payload:"):
            self.assertIn(call, host, call)
        # The five builders are calls now: no row, no title and no condition of their own.
        def block(name):
            start = host.index(name) + len(name)
            return host[start:host.index("\n    private func", start)]

        for builder in ("private func actionSurface(", "private func detailsSurface(",
                        "private func selectCopySurface(", "private func selectPasswordCopySurface(",
                        "private func passwordEditSurface(", "private func qrSurface("):
            body = block(builder)
            self.assertTrue(body.strip(), builder)
            self.assertNotIn("row(", body, builder)
            self.assertNotIn("PortableRow(", body, builder)
            self.assertNotIn('title: "', body, builder)
        # What is left is the one builder that reads the entry: values and flags, never a label.
        summary = block("private func entrySummary(")
        self.assertIn("summary.kind = entry.kind?.rawValue", summary)
        self.assertNotIn("row(", summary)
        self.assertNotIn('title: "', summary)

    def test_no_surface_is_constructed_in_the_swift_host(self):
        """
        The two empty fallbacks (an unknown key and the email editor's vanished entry) were the last
        surfaces built in Swift, and with them the `row`/`surface` helpers had no callers left. A
        `row(` or a `surface(key:` anywhere in this host means a surface has grown back.
        """
        host = (APP / "ComposeVaultHost.swift").read_text(encoding="utf-8")
        for gone in ("PrivateFuncRow",):
            self.assertNotIn(gone, host)
        self.assertEqual(0, host.count("row("), "a row is built in the Swift host again")
        self.assertEqual(0, host.count("PortableRow("), "a row is built in the Swift host again")
        self.assertEqual(0, host.count("PortableSection("), "a section is built in the Swift host again")
        self.assertEqual(0, host.count("PortableSurfaceState("), "a surface is built in the Swift host")
        self.assertIn("return controller.unsupportedSurface(key: key)", host)
        self.assertIn("return controller.staleEmailEditSurface()", host)

    def test_the_export_prompts_are_the_contract_s(self):
        """
        The four export windows were built in Swift: the preferences export and import prompts, the
        plaintext browser-password export and the password-archive export. Their rows and words are
        `VaultExportSurfaces` now; the host counts, inspects the file and names the entries.
        """
        surfaces = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"
                    / "VaultExportSurfaces.kt").read_text(encoding="utf-8")
        for builder in ("fun preferencesExport()", "fun preferencesImport(summary: PortableExportSummary)",
                        "fun passwords(summary: PortableExportSummary)",
                        "fun archives(summary: PortableExportSummary)"):
            self.assertIn(builder, surfaces, builder)
        controller = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"
                      / "PortableVaultController.kt").read_text(encoding="utf-8")
        for call in ("fun preferencesExportSurface()",
                     "fun preferencesImportSurface(summary: PortableExportSummary)",
                     "fun passwordExportSurface(summary: PortableExportSummary)",
                     "fun archiveExportSurface(summary: PortableExportSummary)"):
            self.assertIn(call, controller, call)
        host = (APP / "ComposeVaultHost.swift").read_text(encoding="utf-8")
        for call in ("controller.preferencesExportSurface()",
                     "controller.preferencesImportSurface(summary: summary)",
                     "controller.passwordExportSurface(summary: summary)",
                     "controller.archiveExportSurface(summary: summary)"):
            self.assertIn(call, host, call)
        # Each case is a call: the row, the title and the condition are the contract's.
        for case, end in (('case "prefsExportConfirm":', 'case "prefsConfirm":'),
                          ('case "prefsConfirm":', 'case "backupExportDialog":'),
                          ('case "passwordExport":', 'case "thumbnailEdit":'),
                          ('case "archiveExport":', 'case "storageLocation":')):
            block = host[host.index(case):host.index(end)]
            self.assertNotIn("row(", block, case)
            self.assertNotIn('title: "', block, case)
            self.assertNotIn("PortableRow(", block, case)
        # What the host still decides is the file and the numbers, never the wording.
        prefs = host[host.index('case "prefsConfirm":'):host.index('case "backupExportDialog":')]
        self.assertIn("try SharedPreferences.inspect(pendingImport)", prefs)
        self.assertIn("summary.preferencesApplied", prefs)

    def test_the_hardware_screens_are_the_contract_s_too(self):
        """
        Enrollment and removal were built in Swift with their explanations, their transport rows and
        their enabled conditions. They are `VaultHardwareSurfaces` now; the host fills a
        `PortableHardwareSummary` with what its reader knows and keeps the reader, the transport and
        the FIDO call.
        """
        surfaces = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"
                    / "VaultHardwareSurfaces.kt").read_text(encoding="utf-8")
        self.assertIn("fun enroll(summary: PortableHardwareSummary)", surfaces)
        self.assertIn("fun remove(summary: PortableHardwareSummary)", surfaces)
        self.assertIn('PortableRow("hardwareEnrollNFC", text.enrollNfc, enabled = enabled && summary.supportedNfc)',
                      surfaces)
        controller = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"
                      / "PortableVaultController.kt").read_text(encoding="utf-8")
        self.assertIn("fun hardwareEnrollSurface(summary: PortableHardwareSummary)", controller)
        self.assertIn("fun hardwareRemoveSurface(summary: PortableHardwareSummary)", controller)
        for builder in ("fun seedCopy(summary: PortableHardwareSummary)",
                        "fun oath(summary: PortableHardwareSummary)"):
            self.assertIn(builder, surfaces, builder)
        self.assertIn("fun hardwareOathSurface(summary: PortableHardwareSummary)", controller)
        self.assertIn("fun hardwareSeedCopySurface(summary: PortableHardwareSummary)", controller)
        host = (APP / "ComposeVaultHost.swift").read_text(encoding="utf-8")
        for call in ("controller.hardwareEnrollSurface(summary: hardwareSummary())",
                     "controller.hardwareRemoveSurface(summary: hardwareSummary())",
                     "controller.hardwareOathSurface(summary: hardwareSummary())",
                     "controller.hardwareSeedCopySurface(summary: hardwareSummary())"):
            self.assertIn(call, host)
        # The two cases are calls: no row, no title and no condition of their own.
        start = host.index('case "hardwareEnroll":')
        end = host.index('case "hardwareOath":')
        block = host[start:end]
        self.assertNotIn("row(", block)
        self.assertNotIn('title: "', block)
        # What is left reads values and capabilities, never a label.
        summary = host[host.index("private func hardwareSummary()"):]
        summary = summary[:summary.index("\n    private func")]
        self.assertIn("summary.supportedNfc = HardwareNativeOperation.supportsNFC", summary)
        self.assertNotIn("row(", summary)
        self.assertNotIn('title: "', summary)

    def test_native_clipboard_uses_shared_bounded_policy_and_os_expiry(self):
        adapter = (NATIVE / "IosClipboard.kt").read_text()
        for required in ("PortableClipboardPolicy.expiry(", "UIPasteboard.generalPasteboard.setItems(",
                         "UIPasteboardOptionExpirationDate", "UIPasteboardOptionLocalOnly to true"):
            self.assertIn(required, adapter)
        # Refusing an expired value must happen before touching the system pasteboard.
        self.assertLess(adapter.index("?: return false"), adapter.index("generalPasteboard.setItems"))

    def test_native_image_adapter_remains_qr_only_and_fail_closed(self):
        adapter = (NATIVE / "IosQrImageReader.kt").read_text()
        self.assertIn("request.symbologies = listOf(VNBarcodeSymbologyQR)", adapter)
        self.assertIn("if (!handler.performRequests(listOf(request), error = null)) return null", adapter)
        self.assertIn("filterIsInstance<VNBarcodeObservation>()", adapter)
        self.assertNotIn("AVCaptureDevice", adapter)

    def test_clipboard_imports_foundation_extension_property(self):
        adapter = (NATIVE / "IosClipboard.kt").read_text()
        self.assertIn("import platform.Foundation.timeIntervalSince1970", adapter)
        stub = (ROOT / "scripts/kotlin-sandbox/stubs-compose/ios/platform/Foundation/NSDate.kt").read_text()
        self.assertIn("val NSDate.timeIntervalSince1970", stub)
        self.assertNotIn("    val timeIntervalSince1970", stub)

    def test_ci_backed_images_render_to_owned_cgimage_for_vision(self):
        adapter = (NATIVE / "IosQrImageReader.kt").read_text()
        self.assertIn("import platform.CoreImage.CIContext", adapter)
        self.assertIn("import platform.CoreImage.createCGImage", adapter)
        core_image_stub = (ROOT / "scripts/kotlin-sandbox/stubs-compose/ios/platform/CoreImage/CIContext.kt").read_text()
        self.assertIn("fun CIContext.createCGImage(", core_image_stub)
        self.assertNotIn("    fun createCGImage(", core_image_stub)
        self.assertIn("CIContext().createCGImage(ciImage, fromRect = ciImage.extent) ?: return null", adapter)
        self.assertIn("sourceCgImage ?: renderedCgImage ?: return null", adapter)
        self.assertIn("finally {", adapter)
        self.assertIn("if (renderedCgImage != null) CGImageRelease(renderedCgImage)", adapter)
        self.assertNotIn("VNImageRequestHandler(ciImage", adapter)
        self.assertNotIn(" as ", adapter)
        # Do not let a fictitious overload make this exact metadata error pass again.
        stub = (ROOT / "scripts/kotlin-sandbox/stubs-compose/ios/platform/Vision/Barcode.kt").read_text()
        self.assertNotIn("StubCIImage", stub)

    def test_ci_validates_shared_kotlin_and_the_app_not_retired_package_tests(self):
        workflow = (ROOT / ".github/workflows/ios.yml").read_text()
        self.assertIn(":ui-foundation:assembleOfflineOTPPresentationReleaseXCFramework", workflow)
        # The JVM half of the same policy runs in the workflow that is not on a scarce runner; the
        # dispatched iOS build spends its runner on the app. The Kotlin/Native iOS validation lane was
        # deleted: it reported green while the iOS builds kept failing and consumed a macOS runner.
        desktop = (ROOT / ".github/workflows/compose-desktop-validation.yml").read_text()
        self.assertIn(":ui-model:desktopTest", desktop)
        self.assertIn(":ui-foundation:desktopTest", desktop)
        self.assertIn("xcodebuild", workflow)
        tests = ROOT / "ui-model/src/desktopTest/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableCodeFormatTest.kt"
        self.assertIn("clipboardExpiryIsBoundedByBothTimeoutAndTokenExpiry", tests.read_text())
        self.assertFalse((ROOT / "ios/App/Tests/CodeFormatTests.swift").exists())

    def test_swift_export_names_avoid_objc_copy_family_and_reserved_identifiers(self):
        vault = (APP / "ComposeVaultHost.swift").read_text()
        clipboard = (NATIVE / "IosClipboard.kt").read_text()
        self.assertIn("fun writeCode(code: String)", clipboard)
        self.assertIn("fun writeCodeUntil(code: String, expiresAtEpochSeconds: Double)", clipboard)
        self.assertNotIn("IosClipboard.shared.copy", vault)
        self.assertNotIn("plan.message", vault)
        self.assertIn("controller.completeRestore(request: request", vault)
        self.assertNotIn("openedGeneration.map {", vault)
        interchange = (APP / "SharedInterchangeAdapter.swift").read_text()
        self.assertIn("value.secretBytesSnapshot(); defer { clear(seed) }", interchange)
        self.assertNotIn("value.copySecret()", interchange)
        session = (APP / "VaultStore.swift").read_text()
        self.assertIn("sessionAuthority.lockByUser()", session)
        self.assertNotIn("reason: .explicit", session)
