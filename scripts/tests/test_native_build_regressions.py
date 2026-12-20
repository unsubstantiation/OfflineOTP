"""Regression guards for concrete Android/iOS build failures on candidate 011d190.

These guards do not replace real Android resource linking or Swift/Xcode compilation.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]


class NativeBuildRegressionTest(unittest.TestCase):
    def test_android_credential_lifecycle_flag_cannot_resolve_to_view_foreground_drawable(self):
        host = (ROOT / 'ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        auth = host.split('class AuthenticationComposeView(', 1)[1].split('class ConfirmedSecretPreferenceComposeView', 1)[0]
        protected = auth.split('private val protectedContent = object : AbstractComposeView(context)', 1)[1].split('fun render(', 1)[0]
        self.assertIn('private var hostForeground by mutableStateOf(false)', auth)
        self.assertNotIn('private var foreground', auth)
        self.assertIn('hostForeground && !busy && !closed', protected)
        self.assertNotRegex(protected, r'(?<![\w.])foreground\s*&&')
        self.assertIn('this.hostForeground = foreground', auth)
        self.assertIn('if (!foreground) { feedback = null; credential.clear() }', auth)
        self.assertIn('closed || !hostForeground || busy || blockAutofill', auth)
        self.assertIn('closed || !hostForeground || busy || key !in', auth)
        self.assertIn('closed = true; hostForeground = false', auth)
        stub = (ROOT / 'scripts/kotlin-sandbox/stubs/android/android_view.kt').read_text()
        self.assertIn('var foreground: android.graphics.drawable.Drawable? = null', stub)

    def test_swift_tests_use_shared_token_engine_without_reintroducing_entry_calculator(self):
        paths = [* (ROOT / 'ios/App/Tests').rglob('*.swift'), * (ROOT / 'ios/Tests').rglob('*.swift')]
        self.assertTrue(paths)
        for path in paths:
            self.assertNotRegex(path.read_text(), r'\.code\(unixTime:', str(path))
        for relative, entry, timestamp in (
            ('ios/App/Tests/VaultStoreTests.swift', 'store.entries[0]', '1_700_000_000'),
            ('ios/Tests/OfflineOTPKitTests/VaultRoundTripTests.swift', 'reopened.entries[0]', '1700000000'),
        ):
            source = (ROOT / relative).read_text()
            self.assertIn(f'XCTAssertEqual(try SharedTokenAdapter().code(for: {entry}, unixTime: {timestamp}), "324550")', source)
        store = (ROOT / 'ios/App/Tests/VaultStoreTests.swift').read_text()
        self.assertIn('XCTAssertNil(store.code(for: store.entries[0], at:', store)
        adapter = (ROOT / 'ios/App/Sources/SharedTokenAdapter.swift').read_text()
        self.assertIn('IosOtpEngine()', adapter)
        self.assertIn('engine.code(document: document, unixTime: unixTime)', adapter)

    def test_ios_search_checks_use_live_shared_projection_not_removed_index_api(self):
        test = (ROOT / 'ios/App/Tests/VaultStoreTests.swift').read_text()
        self.assertNotIn('displayedIndices', test)
        self.assertIn('XCTAssertTrue(store.visibleIndices.isEmpty)', test)
        self.assertIn('XCTAssertEqual(store.visibleIndices.count, 1)', test)
        store = (ROOT / 'ios/App/Sources/VaultStore.swift').read_text()
        self.assertIn('public var visibleIndices: [Int]', store)
        self.assertIn('SharedEntryListAdapter.visibleIndices(entries, query: listQuery)', store)

    def test_framed_ios_fixtures_use_bundled_valid_material_without_relaxing_the_decoder(self):
        fixtures = (ROOT / 'ios/App/Tests/SharedModelFixtures.swift').read_text()
        self.assertIn('func fixtureEntry(kind: EntryKind) throws -> Entry', fixtures)
        self.assertIn('Bundle(for: SharedModelFixtureResources.self)', fixtures)
        self.assertIn('portable-entry-documents', fixtures)
        self.assertIn('corpus.valid.first { $0.kind == kind.rawValue }', fixtures)
        self.assertIn('SharedEntryDocumentAdapter().decode(record.document)', fixtures)
        self.assertIn('XCTAssertEqual(entries.count, 1, kind.rawValue)', fixtures)
        categories = (ROOT / 'ios/Tests/OfflineOTPKitTests/EntryListProjectionTests.swift').read_text()
        self.assertIn('fixtureEntry(kind: kind)', categories)
        self.assertIn('(.sshKey, .sshKeys)', categories)
        self.assertNotIn('Base32.encode(Array("material".utf8))', categories)
        persistence = (ROOT / 'ios/Tests/OfflineOTPKitTests/VaultRoundTripTests.swift').read_text()
        self.assertIn('fixtureEntry(kind: .email)', persistence)
        self.assertIn('XCTAssertEqual(reopened.entries[0].compact(), preserved.compact())', persistence)
        self.assertNotIn('"MZXW6==="', persistence)

    def test_atomic_settings_checks_swift_set_emptiness_as_a_property(self):
        source = (ROOT / 'ios/Tests/OfflineOTPKitTests/PropertyListSettingsAtomicTests.swift').read_text()
        self.assertIn('XCTAssertTrue(settings.keys().isEmpty)', source)
        self.assertNotIn('settings.keys().isEmpty()', source)
        # Keep the failed-write/reopen checks; do not bypass the persistence failure.
        self.assertIn('XCTAssertThrowsError(try settings.mergeAtomic', source)
        self.assertIn('try recovered.mergeAtomic', source)

    def test_debian_installs_gpg_before_java_signature_verification(self):
        workflow = (ROOT / '.github/workflows/debian.yml').read_text()
        prerequisites = workflow.split('- name: Install build prerequisites', 1)[1].split('- uses: actions/checkout@', 1)[0]
        self.assertRegex(prerequisites, r'python3\s+gpg\s+\\')
        self.assertLess(workflow.index('apt-get install'), workflow.index('uses: actions/setup-java@'))
        self.assertNotIn('verify-signature: false', workflow)
