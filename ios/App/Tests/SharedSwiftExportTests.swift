import XCTest
import OfflineOTPPresentation
import OfflineOTPKit
@testable import OfflineOTP

/// Compile against the real generated Kotlin framework, not Swift stand-ins.
final class SharedSwiftExportTests: XCTestCase {
    func testAboutLinkGateUsesTheSharedCatalog() {
        let trust = AboutLinkTrust.shared
        let website = AboutInfo.shared.url(id: "website")
        XCTAssertTrue(trust.isKnownLink(url: website))
        XCTAssertFalse(trust.isKnownLink(url: website + ".invalid"))
        XCTAssertFalse(trust.isKnownLink(url: "file:///tmp/example"))
    }

    func testSaveSheetNamesComeFromTheSharedDomain() {
        let names = ExportFileNames.shared
        XCTAssertEqual(names.browserPasswords, "browser-passwords.csv")
        XCTAssertEqual(names.thunderbirdCredentials, "thunderbird-credentials.csv")
        XCTAssertEqual(names.fairEmailAccounts, "fairemail-accounts.json")
    }

    func testBrowserExportNamesUseSharedDialectVocabulary() {
        let codec = CredentialPresentationCodec()
        let cases: [(PasswordCsvExport.Dialect, String)] = [
            (.chrome, "Chrome"), (.firefox, "Firefox"), (.safari, "Safari")
        ]
        for (dialect, expected) in cases {
            XCTAssertEqual(codec.browserName(dialect: dialect.rawValue), expected)
        }
        XCTAssertEqual(codec.browserName(dialect: "UNKNOWN"), "")
    }

    func testNativeInputLimitsUseTheSharedDomainBounds() {
        let limits = PortableInputLimits.shared
        XCTAssertEqual(limits.maxEntries, 2_000)
        XCTAssertEqual(limits.maxDocumentBytes, 16 * 1024 * 1024)
        XCTAssertEqual(limits.maxTextChars, 1_024)
        XCTAssertEqual(limits.maxSecretBytes, 2_048)
    }

    func testExpiredClipboardValueIsRejectedWithoutWritingPasteboard() {
        XCTAssertFalse(IosClipboard.shared.writeCodeUntil(code: "expired", expiresAtEpochSeconds: 0))
    }

    func testUserLockInvalidatesPriorGeneration() {
        let authority = SessionAuthority()
        let ticket = authority.beginUnlock()
        XCTAssertNil(authority.activate(expected: ticket, keyChanged: false))
        let unlocked = authority.generation
        XCTAssertEqual(unlocked + 1, authority.lockByUser())
        XCTAssertFalse(authority.isUnlocked(expected: unlocked))
    }

    func testLocalizedVaultWordingCrossesTheGeneratedFrameworkBoundary() {
        let words = VaultWordingResolver.shared.of(locale: "de-DE")
        XCTAssertEqual(words.surface.operations.save, "Speichern")
        XCTAssertEqual(words.surface.card.counter, "Zähler")
        let controller = words.assignController(to: PortableVaultController())
        XCTAssertEqual(controller.surfaceStrings.operations.save, "Speichern")
        let fallback = VaultWordingResolver.shared.of(locale: "zz")
        XCTAssertEqual(fallback.surface.operations.save, "Save")
    }

    func testSshCreationRespectsAnExplicitArtworkChoice() throws {
        let entry = try SharedEntryDraftAdapter.submit(existing: nil, kind: "SSH_KEY",
            fields: ["issuer": "GitHub", "label": "server", "publicKey": "public"], thumbnail: "Default", now: 1)
        XCTAssertEqual(entry.thumbnail, "Default")
        let direct = try SharedEntryDraftAdapter.create(kind: .sshKey, issuer: "GitHub", label: "server",
            publicKey: "public", thumbnailName: "Default", newEntry: true, now: 1)
        XCTAssertEqual(direct.thumbnail, "Default")
    }

    func testIosPresentationAcceptsExplicitLocalizedWording() {
        let words = VaultWordingResolver.shared.of(locale: "de-DE")
        let vault = PortableVaultPresentation()
        vault.updateWording(wording: words, locale: "de-DE")
        let unlock = UnlockPresentation()
        XCTAssertEqual(unlock.localizedStrings(locale: "de-DE").unlockAction, "Entsperren")
        vault.close()
        unlock.close()
    }

    func testCardDisplayPreferenceRulesCrossGeneratedFrameworkBoundary() {
        let fields = CardDisplayFields.shared
        let defaults = PortableCardDisplayDefaults.shared.selection()
        XCTAssertEqual(fields.storedLayout(raw: nil), defaults.layout.name)
        XCTAssertEqual(fields.storedLabelDisplay(raw: " multiline "), "MULTILINE")
        XCTAssertEqual(fields.storedTapMode(raw: nil, fallback: defaults.tapSingle.name), "NOTHING")
        XCTAssertFalse(defaults.showIndividualCountdowns)
        XCTAssertEqual(defaults.labelSizeSp, 18)
        XCTAssertEqual(defaults.thumbnailSizeDp, 46)
        XCTAssertEqual(PortableAppearance.shared.value(stored: " AUTO "), "system")
        XCTAssertEqual(fields.storedTapMode(raw: " copy_background ", fallback: "REVEAL"), "COPY")
        XCTAssertEqual(fields.storedTapToken(chosen: "COPY", existing: "send_keystrokes"), "send_keystrokes")
        XCTAssertNil(fields.storedTapToken(chosen: "COPY_BACKGROUND", existing: nil))
        XCTAssertEqual(fields.storedGroupSize(value: 9), 3)
        let rules = VaultPreferenceSurfaces()
        XCTAssertNil(rules.cardChanges(draft: ["layout": "FULL", "labelSizeSp": "99"]))
        XCTAssertEqual(rules.cardChanges(draft: ["layout": "FULL", "unknown": "ignored"]), ["layout": "FULL"])
    }

}
