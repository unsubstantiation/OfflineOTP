import UIKit
import OfflineOTPPresentation

/// The UIKit side of the shared appearance: the colours, interface style and status bar of the
/// chrome around the Compose screens. Every answer comes from `ForestThemeState`; nothing is
/// decided here.
enum HostAppearance {
    /// Posted after the stored appearance reached `ForestThemeState`.
    static let didChange = Notification.Name("OfflineOTPAppearanceDidChange")

    static var background: UIColor { adaptive { IosHostPalette.shared.background(systemDark: $0) } }
    static var textHint: UIColor { adaptive { IosHostPalette.shared.textHint(systemDark: $0) } }
    static var scrim: UIColor { adaptive { IosHostPalette.shared.scrim(systemDark: $0) } }

    /// The style system-owned UI (alerts, pickers, the keyboard) takes; unspecified while the app
    /// follows iOS.
    static var interfaceStyle: UIUserInterfaceStyle {
        let onDark = ForestThemeState.shared.usesDarkChrome(systemDark: true)
        let onLight = ForestThemeState.shared.usesDarkChrome(systemDark: false)
        if onDark != onLight { return .unspecified }
        return onDark ? .dark : .light
    }

    static func statusBarStyle(for traits: UITraitCollection) -> UIStatusBarStyle {
        let systemDark = traits.userInterfaceStyle == .dark
        return ForestThemeState.shared.usesDarkChrome(systemDark: systemDark) ? .lightContent : .darkContent
    }

    private static func adaptive(_ color: @escaping (Bool) -> UIColor) -> UIColor {
        UIColor { traits in color(traits.userInterfaceStyle == .dark) }
    }
}
