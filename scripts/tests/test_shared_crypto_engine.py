"""Source ownership/caller ratchets; these do not establish native compilation or crypto proof."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain'
APP = ROOT / 'ios/App/Sources'


class SharedCryptoEngineTest(unittest.TestCase):
    def test_ios_production_tokens_use_shared_engine_without_legacy_fallback(self):
        for name in ('ComposeVaultHost.swift', 'VaultStore.swift'):
            text = (APP / name).read_text()
            self.assertIn('SharedTokenAdapter().code(for:', text)
            self.assertNotIn('entry.code(unixTime:', text)
            self.assertNotIn('store.entries[index].code(unixTime:', text)
        adapter = (APP / 'SharedTokenAdapter.swift').read_text()
        self.assertIn('IosOtpEngine()', adapter)
        self.assertIn('SharedEntryDocumentAdapter().encode([entry])', adapter)
        self.assertNotIn('TokenCalculator.', adapter)

    def test_jvm_callers_use_common_algorithms(self):
        base = ROOT / 'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities'
        self.assertIn('private val engine = OtpEngine(', (base / 'TokenCalculator.kt').read_text())
        self.assertIn('private val engine = PortableArgon2id(', (base / 'Argon2id.kt').read_text())
        self.assertFalse((base / 'Blake2b.kt').exists(), 'the JVM alias must stay deleted; callers use the common implementation')
        for name in ('OtpEngine.kt', 'PortableArgon2id.kt', 'Blake2b.kt', 'LegacyMotpDigest.kt'):
            text = (COMMON / name).read_text()
            for forbidden in ('import java.', 'import platform.', 'System.arraycopy', 'java.lang.'):
                self.assertNotIn(forbidden, text)

    def test_apple_adapter_uses_hmac_not_deprecated_digest_apis(self):
        text = (ROOT / 'shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosOtpEngine.kt').read_text()
        self.assertIn('CCHmac(', text)
        self.assertIn('import platform.CoreCrypto.CCHmac', text)
        self.assertNotIn('platform.CommonCrypto', text)
        self.assertNotIn('CC_MD5', text)
        self.assertIn('decoded.destroy()', text)
        self.assertTrue((ROOT / 'shared-domain/src/iosTest/kotlin/com/fairuniversal/offlineotp/domain/AppleEngineTest.kt').exists())
