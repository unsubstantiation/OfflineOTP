"""Source boundary regressions; scripted camera lifecycle checks live in Kotlin sandbox.

These are not emulator camera, accessibility, hit-testing or resource-linker certification.
"""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
ACTIVITY = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SecureCaptureActivity.kt'
UI = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class ScannerSurfaceOwnershipTest(unittest.TestCase):
    def test_android_uses_raw_capture_without_dependency_application_chrome(self):
        activity = ACTIVITY.read_text()
        self.assertIn('BarcodeView(this)', activity)
        self.assertIn('DefaultDecoderFactory(listOf(BarcodeFormat.QR_CODE))', activity)
        self.assertIn('ScannerComposeView(this, preview,', activity)
        for retired in ('CaptureActivity()', 'DecoratedBarcodeView', 'initializeContent', 'AlertDialog', 'Toast'):
            self.assertNotIn(retired, activity)

    def test_android_preview_adapter_does_not_own_application_layout(self):
        adapter = (ROOT / 'ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ScannerComposeView.kt').read_text()
        self.assertIn('SharedScannerSurface(', adapter)
        self.assertIn('AndroidView(factory = { preview }', adapter)
        for geometry in ('Row(', 'Column(', 'Box(', '.padding(', '.dp'):
            self.assertNotIn(geometry, adapter)
        common = (UI / 'SharedScannerSurface.kt').read_text()
        self.assertIn('if (failureMessage == null) preview()', common)
        self.assertIn('SharedScannerControls(', common)
        self.assertIn('SharedStatusMessage(failureMessage)', common)
        self.assertNotIn('android.', common)

    def test_cancel_overlay_has_common_placement_and_an_opaque_readable_surface(self):
        overlay = (UI / 'SharedScannerControls.kt').read_text()
        self.assertIn('horizontalArrangement = Arrangement.End', overlay)
        self.assertIn('Modifier.background(ForestPalette.surface)', overlay)
        self.assertIn('ForestTextAction(strings.cancel, onClick = onCancel)', overlay)
        apple = (ROOT / 'ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ScannerControlsViewController.kt').read_text()
        self.assertIn('SharedScannerControls(', apple)
        self.assertNotIn('ForestTextAction(', apple)

    def test_permission_and_decode_delivery_remain_explicit_lifecycle_effects(self):
        activity = ACTIVITY.read_text()
        self.assertIn('checkSelfPermission(Manifest.permission.CAMERA)', activity)
        self.assertIn('requestPermissions(arrayOf(Manifest.permission.CAMERA)', activity)
        self.assertIn('ticket != epoch', activity)
        self.assertIn('if (!foreground || lifecycle.closed || ticket != epoch', activity)
        self.assertIn('if (isFinishing() || !lifecycle.finish()) return', activity)
        self.assertNotIn('failed', activity)
        self.assertIn('lifecycle.pauseScanning()', activity)
        self.assertIn('if (!lifecycle.finish()) return', activity)
        ios = (ROOT / 'ios/App/Sources/QrCameraScanner.swift').read_text()
        self.assertIn('private var lifecycle = QrCaptureLifecycle()', ios)
        self.assertIn('guard lifecycle.finish() else { return }', ios)
        self.assertNotIn('delivered', ios)
        self.assertIn('scanner?.pauseAndWait()', activity)
        self.assertIn('setResult(RESULT_CANCELED)', activity)
        self.assertIn('"SCAN_RESULT", payload', activity)
        self.assertNotIn('onSaveInstanceState', activity)
        self.assertNotIn('error.message', activity)
        self.assertEqual(3, activity.count('Tools.setSecure(getWindow(), true)'))
