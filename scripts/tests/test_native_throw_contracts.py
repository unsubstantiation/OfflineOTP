"""Native override contract regression guard, not a native compilation substitute."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
DOMAIN = ROOT / 'shared-domain/src'


class NativeThrowContractsTest(unittest.TestCase):
    def test_storage_overrides_inherit_common_throws_filters(self):
        for name in ['IosAtomicFileStore.kt', 'IosAutomaticBackupCredentials.kt',
                     'IosBackupCoordinator.kt', 'IosManagedBackupDirectory.kt']:
            source = (DOMAIN / 'iosMain/kotlin/com/fairuniversal/offlineotp/domain' / name).read_text()
            self.assertNotRegex(source, r'@Throws\([^\n]*\)\s+override\s+fun', name)
        # The port still declares the exception boundary. Do not fix native compilation by
        # removing NSError bridging from the common contract or non-overriding facades.
        for name in ['VaultPersistenceExecutor.kt', 'AutomaticBackupExecutor.kt',
                     'AutomaticBackupCredentials.kt', 'BackupCoordination.kt']:
            source = (DOMAIN / 'commonMain/kotlin/com/fairuniversal/offlineotp/domain' / name).read_text()
            self.assertIn('@Throws(Exception::class)', source)
        source = (DOMAIN / 'iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosAtomicFileStore.kt').read_text()
        self.assertRegex(source, r'@Throws\(Exception::class\)\s+fun delete\(')
        app = (ROOT / 'ios/App/Tests/SharedPersistenceAdapterTests.swift').read_text()
        self.assertIn('XCTAssertThrowsError(try file.read())', app)

    def test_coordinator_requires_nonnull_accessor_url_before_dereferencing(self):
        source = (DOMAIN / 'iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosBackupCoordinator.kt').read_text()
        self.assertIn('val coordinatedUrl = checkNotNull(coordinated)', source)
        self.assertNotIn('coordinated.scheme', source)
        self.assertNotIn('coordinated.path', source)
        self.assertRegex(source, r'catch \(_: Exception\) \{\s+accessorFailed = true')
        self.assertIn('IosBackupCoordinationStage.INVALID_URL else IosBackupCoordinationStage.ACCESSOR_FAILED', source)
