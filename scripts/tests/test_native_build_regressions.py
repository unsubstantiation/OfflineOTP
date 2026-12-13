"""Regression guards for concrete Android/iOS build failures on candidate 011d190.

These guards do not replace real Android resource linking or Swift/Xcode compilation.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]


class NativeBuildRegressionTest(unittest.TestCase):
    def test_android_credential_lifecycle_flag_cannot_resolve_to_view_foreground_drawable(self):
        host = (ROOT / 'ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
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
