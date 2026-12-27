import XCTest
import UIKit
import CoreImage
import OfflineOTPPresentation
@testable import OfflineOTP

/// Real Core Image -> Vision image decoding. This is an image-import test, not a camera test:
/// the simulator has no physical camera and does not certify AVCapture/Vision camera delivery.
final class QrImageReaderTests: XCTestCase {
    @MainActor
    func testVisionDecodesGeneratedOtpAndMigrationQrImages() throws {
        let payloads = [
            "otpauth://totp/CCP:123456?secret=3KJPWL4V4MSKDPD6",
            "otpauth-migration://offline?data=ChYKA%2BD7%2FxIFYWxpY2UaACAAKAAwADgAEAIYASAAKAA%3D",
        ]
        for payload in payloads {
            let image = try makeQrImage(payload: payload)
            XCTAssertEqual(payload, IosQrImageReader.shared.payload(image: image))
        }
    }

    /// Generate the same kind of QR pixels as the app, with a white quiet zone, and hand the
    /// resulting UIImage to the production Kotlin/Native Vision adapter.
    @MainActor
    private func makeQrImage(payload: String) throws -> UIImage {
        let filter = try XCTUnwrap(CIFilter(name: "CIQRCodeGenerator"))
        filter.setValue(Data(payload.utf8), forKey: "inputMessage")
        filter.setValue("L", forKey: "inputCorrectionLevel")
        let output = try XCTUnwrap(filter.outputImage)
        let context = CIContext(options: [.useSoftwareRenderer: true])
        let codeImage = try XCTUnwrap(context.createCGImage(output, from: output.extent))
        let code = UIImage(cgImage: codeImage)
        let side = CGFloat(400)
        let renderer = UIGraphicsImageRenderer(size: CGSize(width: side, height: side))
        return renderer.image { _ in
            UIColor.white.setFill()
            UIRectFill(CGRect(x: 0, y: 0, width: side, height: side))
            let scale = CGFloat(320) / max(code.size.width, code.size.height)
            let size = code.size.applying(CGAffineTransform(scaleX: scale, y: scale))
            code.draw(in: CGRect(x: (side - size.width) / 2, y: (side - size.height) / 2,
                                 width: size.width, height: size.height))
        }
    }
}
