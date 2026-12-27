"""URI/camera presentation transitions are common; capture and decoding stay native effects."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class UriImportFlowTest(unittest.TestCase):
    def test_desktop_has_no_camera_form_flag_or_direct_camera_dialog(self):
        host = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        self.assertNotIn('showCameraCapture', host)
        self.assertNotIn('CameraCaptureDialog(', host)
        block = host.split('val importRequest = uriImporter.pending', 1)[1].split('val restoreRequest = restorer.pending', 1)[0]
        for expected in ('UriImportFlowContent(ImportSurface.Uri(', 'camera = CameraCaptureRequest(',
                         'uriImporter.pending === importRequest', 'lifetime.checkActive() && !vault.isLocked',
                         'DesktopQrCamera.defaultDevice()', 'DesktopQrCamera.capture(device, permitted)',
                         'imageReader.submitCapture(', 'uriImporter.submit(importRequest, uri, allow, lifetime::checkActive)'):
            self.assertIn(expected, block)
        self.assertNotIn('val request = uriImporter.pending', block)

    def test_common_navigation_owns_epochs_validation_and_form_selection(self):
        owner = (COMMON / 'UriImportFlow.kt').read_text()
        for expected in ('remember(surface.inputKey)', 'onDispose { navigation.close() }',
                         'expected != epoch', '!showingCamera', 'showingCamera = false; epoch++',
                         'if (!admitted || !cancelCamera(expected)) return false',
                         'camera != null && navigation.showingCamera', 'CameraCaptureDialog(',
                         'surface.withCameraAction', 'camera.available()', 'CameraCaptureRequest(redacted)',
                         'device.length <= 256', 'device.none(Char::isISOControl)'):
            self.assertIn(expected, owner)
        for forbidden in ('import android.', 'import java.', 'DesktopQrCamera', 'ByteArray', 'Database.Entry', 'rememberSaveable'):
            self.assertNotIn(forbidden, owner)
        dialog = (COMMON / 'CameraCaptureDialog.kt').read_text()
        self.assertIn('confirmEnabled = CameraCapturePolicy.validDevice(device)', dialog)
        self.assertIn('if (CameraCapturePolicy.validDevice(device)) onCapture(device)', dialog)

    def test_mobile_keeps_its_native_live_scanner_callback_and_portable_review_values(self):
        owner = (COMMON / 'UriImportFlow.kt').read_text()
        self.assertIn('if (camera == null) surface else surface.withCameraAction', owner)
        portable = (COMMON / 'SharedPortableSurface.kt').read_text()
        block = portable.split('"uriImport" ->', 1)[1].split('"qr", "qrFromEdit" ->', 1)[0]
        self.assertIn('UriImportFlowContent(ImportSurface.Uri(', block)
        self.assertIn('onScanCamera = if (cameraSupported) { { allowAdditional ->', block)
        self.assertIn('surfaceActions.change("allowAdditional", if (allowAdditional) "true" else "false")', block)
        self.assertIn('onAction("qrCamera")', block)
        self.assertIn('allowAdditionalInitially = rowValue("allowAdditional") == "true"', block)
        self.assertNotIn('camera = CameraCaptureRequest', block)
        self.assertNotIn('onScanRegion =', block)
        android = (ROOT / 'ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        self.assertIn('UriImportFlowContent(ImportSurface.Uri(', android)
        self.assertNotIn('CameraCaptureRequest(', android)
        self.assertNotIn('onScanRegion =', android)
        request = (COMMON / 'ImportSurface.kt').read_text().split('fun withCameraAction(', 1)[1].split('class Password(', 1)[0]
        for field in ('inputKey', 'message', 'collecting', 'onSubmit', 'allowAdditionalInitially', 'onDismiss',
                      'imageBusy', 'imageReady', 'imageFailed', 'onChooseImage', 'onDiscardImage',
                      'onImportImage', 'onScanRegion', 'cameraInput', 'strings'):
            self.assertIn(field + ' = ' + field, request)
        self.assertIn('onScanCamera = action', request)
