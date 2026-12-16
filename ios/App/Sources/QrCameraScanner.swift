import UIKit
import VisionKit
import Vision
import OfflineOTPPresentation

/// Live QR-only camera reader. VisionKit supplies the camera lifecycle and permission UI; the
/// scanned payload goes unchanged to the same offline OTP/migration parser as image imports.
/// Shared Compose owns the app controls; this adapter embeds the native preview and control host.
final class QrCaptureViewController: UIViewController {
    private let onPayload: (String) -> Void
    private let onUnavailable: () -> Void
    private var scanner: DataScannerViewController?
    private var lifecycle = QrCaptureLifecycle()
    private let controls = ScannerControlsPresentation()

    init(onPayload: @escaping (String) -> Void, onUnavailable: @escaping () -> Void) {
        self.onPayload = onPayload
        self.onUnavailable = onUnavailable
        super.init(nibName: nil, bundle: nil)
    }

    required init?(coder: NSCoder) { fatalError("use init(onPayload:onUnavailable:)") }

    override func loadView() {
        guard lifecycle.begin() else {
            view = UIView(frame: UIScreen.main.bounds)
            return
        }
        guard DataScannerViewController.isSupported, DataScannerViewController.isAvailable else {
            view = UIView(frame: UIScreen.main.bounds)
            view.backgroundColor = IosHostPalette.shared.background
            DispatchQueue.main.async {
                guard self.lifecycle.finish() else { return }
                self.dismiss(animated: false)
                self.onUnavailable()
            }
            return
        }
        let container = UIView(frame: UIScreen.main.bounds)
        container.backgroundColor = IosHostPalette.shared.background
        let scanner = DataScannerViewController(
            recognizedDataTypes: [.barcode(symbologies: [.qr])],
            qualityLevel: .accurate,
            recognizesMultipleItems: false,
            isHighFrameRateTrackingEnabled: false,
            isPinchToZoomEnabled: true,
            isGuidanceEnabled: true,
            isHighlightingEnabled: true)
        scanner.delegate = self
        self.scanner = scanner
        addChild(scanner)
        scanner.view.frame = container.bounds
        scanner.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        container.addSubview(scanner.view)
        scanner.didMove(toParent: self)

        let cancel = controls.viewController(actions: self)
        addChild(cancel)
        cancel.view.translatesAutoresizingMaskIntoConstraints = false
        container.addSubview(cancel.view)
        NSLayoutConstraint.activate([
            cancel.view.topAnchor.constraint(equalTo: container.safeAreaLayoutGuide.topAnchor),
            cancel.view.leadingAnchor.constraint(equalTo: container.safeAreaLayoutGuide.leadingAnchor),
            cancel.view.trailingAnchor.constraint(equalTo: container.safeAreaLayoutGuide.trailingAnchor),
            cancel.view.heightAnchor.constraint(equalToConstant: CGFloat(controls.preferredHeightDp))
        ])
        cancel.didMove(toParent: self)
        view = container

        guard lifecycle.beginScanning() else { return }
        do {
            try scanner.startScanning()
        } catch {
            DispatchQueue.main.async {
                guard self.lifecycle.finish() else { return }
                self.dismiss(animated: false)
                self.onUnavailable()
            }
        }
    }

    func cancel() {
        lifecycle.cancel()
        controls.close()
        scanner?.stopScanning()
        dismiss(animated: true)
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        lifecycle.cancel()
        controls.close()
        scanner?.stopScanning()
    }
}

extension QrCaptureViewController: ScannerControlActions, DataScannerViewControllerDelegate {
    func dataScanner(_ dataScanner: DataScannerViewController,
                     didAdd addedItems: [RecognizedItem], allItems: [RecognizedItem]) {
        guard !lifecycle.closed else { return }
        for item in addedItems {
            if case .barcode(let barcode) = item, let payload = barcode.payloadStringValue,
               !payload.isEmpty {
                guard lifecycle.finish() else { return }
                dataScanner.stopScanning()
                dismiss(animated: true)
                onPayload(payload)
                return
            }
        }
    }
}
