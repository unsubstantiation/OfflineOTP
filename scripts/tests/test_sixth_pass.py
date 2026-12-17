"""The sixth pass, pinned: one QR contract, one appearance resolution, no dead weight.

* **One QR contract.** Every build generates the entry's `otpauth://` code at error correction
  level L with a four-module quiet zone. The phone passes `inputCorrectionLevel` "L" to CoreImage
  and pads its bare matrix by four modules; the phone and the desktop let zxing pick the default
  (L) and its 4-module margin. Every reader accepts L, M, Q and H by construction — no reader may
  grow an error-correction filter.
* **One appearance resolution.** All three builds resolve a stored `ui_theme` through the shared
  mapping. The desktop calls the same `forestAppearanceFrom` at startup and after a preferences
  import that the iPhone's `switch` and Android's `getComposeAppearance` mirror — the desktop used
  to hand-map `system` to Dark while the iPhone followed the OS for the same stored value.
* **No dead weight.** The thirty-two drawables no source referenced (packaged regardless, because
  the release build has `minifyEnabled = false`) stay deleted; the dormant
  `preferences_special.xml` screen stays deleted; the desktop's unused `BufferedImage` QR renderer
  stays deleted.

No build here: the iOS half is source-verified only.
"""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "app/src/main"
RES = APP / "res"
DEAD_DRAWABLES = [
    "ic_account_circle_gray", "ic_add_white", "ic_alarm_gray", "ic_arrow_down_accent",
    "ic_arrow_up_accent", "ic_camera_white", "ic_code_gray", "ic_content_copy_gray",
    "ic_copyright_gray", "ic_edit_white", "ic_email_export_white", "ic_email_import_white",
    "ic_email_white", "ic_heart_gray", "ic_help_gray", "ic_history_gray", "ic_image_white",
    "ic_info_outline_gray", "ic_key_white", "ic_sshboss_export_white", "ic_sshboss_import_white",
    "ic_more_vert_gray", "ic_note_white", "ic_password_export_white", "ic_password_import_white",
    "ic_search_white", "ic_sort_inverted_label_white", "ic_sort_inverted_time_white",
    "ic_sort_inverted_white", "ic_visibility_invisible", "ic_visibility_visible",
]
DEAD_MIPS = ["ic_author_flocke"]


def read(path):
    return (ROOT / path).read_text(encoding="utf-8")


class QrContractTest(unittest.TestCase):
    def test_the_iphone_encodes_at_level_L_with_a_quiet_zone(self):
        swift = read("ios/App/Sources/ComposeVaultHost.swift")
        self.assertIn('filter.setValue("L", forKey: "inputCorrectionLevel")', swift)
        self.assertNotIn('"inputCorrectionLevel", "M")', swift)
        self.assertIn("static let qrQuietZoneModules = 4", swift)
        self.assertIn("let side = width + quiet * 2", swift,
                      "the iPhone no longer pads CoreImage's bare matrix by four modules")

    def test_the_desktop_encodes_through_zxing_without_an_error_correction_hint(self):
        source = read("desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/qr/QrCodeImage.kt")
        self.assertIn("QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 0, 0)", source)
        self.assertNotIn("ERROR_CORRECTION", source)

    def test_the_android_bitmap_encoders_carry_no_error_correction_hint(self):
        source = read("app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt")
        self.assertIn("BarcodeEncoder().encodeBitmap(uri.toString(), BarcodeFormat.QR_CODE, 0, 0)", source)
        self.assertNotIn("EncodeHintType", source)

    def test_no_reader_narrows_the_error_correction_levels_it_accepts(self):
        readers = [
            "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/ScanQRCodeFromFile.kt",
            "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SecureCaptureActivity.kt",
            "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/qr/ZxingQrDecoder.kt",
            "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/platform/IosQrImageReader.kt",
            "ios/App/Sources/QrCameraScanner.swift",
        ]
        for reader in readers:
            text = read(reader)
            for token in ("ERROR_CORRECTION", "ErrorCorrectionLevel", "inputCorrectionLevel",
                          "VNBarcodeSymbology.qr"):
                self.assertNotIn(token, text, f"{reader} narrows the QR levels it decodes")

    def test_the_shared_dialog_renders_host_matrices_verbatim(self):
        source = read("ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/QrCodeDialog.kt")
        self.assertNotIn("CIQRCodeGenerator", source)
        self.assertNotIn("QRCodeWriter", source)


class AppearanceResolutionTest(unittest.TestCase):
    def test_the_desktop_resolves_the_stored_appearance_through_the_shared_mapper(self):
        source = read("desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt")
        self.assertEqual(3, source.count("applyStored(controller.savedTheme(), controller.savedThemeBlackAuto())"),
                         "one call site per appearance decision: boot, preferences import and the "
                         "settings snapshot's appearance detail")
        self.assertNotIn("ForestAppearance.Dark", source,
                         "the desktop grew its own dark-pin again instead of the shared mapper")
        self.assertNotIn("savedTheme().trim().lowercase()", source)

    def test_the_desktops_theme_write_path_stays_dead_code_free(self):
        source = read("desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/VaultController.kt")
        self.assertNotIn("trySaveTheme", source)

    def test_the_iphone_maps_the_stored_value_onto_all_four_appearances(self):
        swift = read("ios/App/Sources/VaultStore.swift")
        self.assertIn("ForestThemeState.shared.applyStored(theme: theme, blackAuto: blackAuto)", swift)
        common = read("ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/ForestTheme.kt")
        self.assertIn("appearance = forestAppearanceFrom(theme)", common)
        self.assertIn("blackInAuto = blackAuto", common)


class DeadWeightTest(unittest.TestCase):
    def test_the_unreferenced_drawables_stay_deleted(self):
        for path in RES.rglob("*"):
            if path.is_file():
                self.assertNotIn(path.stem, DEAD_DRAWABLES + DEAD_MIPS,
                                 f"{path.relative_to(ROOT)} is back; it ships in the APK unreferenced")

    def test_the_dormant_preferences_screen_stays_deleted(self):
        self.assertFalse((RES / "xml/preferences_special.xml").exists())

    def test_the_desktop_qr_renderer_stays_single_path(self):
        source = read("desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/qr/QrCodeImage.kt")
        self.assertNotIn("fun render(", source)
        self.assertNotIn("BufferedImage", source)
        self.assertNotIn("DEFAULT_SCALE", source)
        self.assertIn("fun matrixFor(", source)


if __name__ == "__main__":
    unittest.main()
